#!/usr/bin/env python3
"""Summarise an exported watts up detector telemetry session.

Usage:
    python3 tools/analyze_detector_telemetry.py /path/to/wattsup-telemetry-*.json

The script is dependency-free (Python 3.8+ standard library only). It prints the session
metadata, workout events, overall signal statistics, and a per-descent table explaining why
each push-up was counted or missed. "Missed: return above up line" means the face never came
back below the UP threshold relative to the calibrated baseline, which is the most common
reason a fully-up position is not registered.
"""

from __future__ import annotations

import argparse
import json
import math
import statistics
import sys
from pathlib import Path
from typing import Any, Dict, List, Optional


def as_float(value: Any, default: float = 0.0) -> float:
    try:
        if value is None:
            return default
        result = float(value)
        return result if math.isfinite(result) else default
    except (TypeError, ValueError):
        return default


def fmt(value: Optional[float], digits: int = 4) -> str:
    if value is None or not math.isfinite(value):
        return "—"
    return f"{value:.{digits}f}"


def percentile(values: List[float], pct: float) -> Optional[float]:
    if not values:
        return None
    ordered = sorted(values)
    index = (len(ordered) - 1) * pct / 100.0
    lower = int(math.floor(index))
    upper = int(math.ceil(index))
    if lower == upper:
        return ordered[lower]
    weight = index - lower
    return ordered[lower] * (1 - weight) + ordered[upper] * weight


def load_session(path: Path) -> Dict[str, Any]:
    try:
        raw = json.loads(path.read_text(encoding="utf-8"))
    except Exception as error:  # noqa: BLE001 - report friendly parse errors
        raise SystemExit(f"could not read {path}: {error}")
    if not isinstance(raw, dict):
        raise SystemExit("file is not a telemetry object")
    if raw.get("format") != "wattsup-detector-telemetry":
        raise SystemExit("not a watts up detector telemetry file")
    if raw.get("schemaVersion") != 1:
        raise SystemExit(f"unsupported telemetry schema version: {raw.get('schemaVersion')!r}")
    if not isinstance(raw.get("samples"), list):
        raise SystemExit("telemetry file is missing its samples list")
    return raw


def analyze(path: Path) -> None:
    session = load_session(path)
    meta = session.get("meta") or {}
    events: List[Dict[str, Any]] = session.get("events") or []
    samples: List[Dict[str, Any]] = session.get("samples") or []
    down_ratio = as_float(meta.get("downRatio"), 1.12)
    up_ratio = as_float(meta.get("upRatio"), 1.035)
    confirm_frames = int(meta.get("confirmFrames") or 0)

    print(f"file: {path}")
    print("== session ==")
    print(f"  sessionId: {session.get('sessionId')}")
    print(f"  app: {meta.get('appVersion')}  device: {meta.get('deviceManufacturer')} {meta.get('deviceModel')}  sdk: {meta.get('androidSdk')}")
    print(
        "  sensitivity: {s}  down > {d}x  up < {u}x  confirmFrames: {c}  confirmMinMs: {cm}  cooldown: {cd}ms".format(
            s=meta.get("sensitivity"),
            d=fmt(down_ratio, 3),
            u=fmt(up_ratio, 3),
            c=confirm_frames,
            cm=meta.get("confirmMinMs", "—"),
            cd=meta.get("cooldownMs"),
        )
    )
    print(
        "  analysis: {w}x{h}  probe: {fps} fps  duration: {dur:.1f}s  samples: {count}".format(
            w=meta.get("analysisWidth"),
            h=meta.get("analysisHeight"),
            fps=fmt(as_float(meta.get("probeSamplesPerSecond")), 1),
            dur=as_float(session.get("durationMs")) / 1000.0,
            count=len(samples),
        )
    )

    if events:
        print("\n== events ==")
        for event in events:
            detail = f"  {event.get('detail')}" if event.get("detail") else ""
            print(f"  t={as_float(event.get('tMs')) / 1000.0:7.3f}s  {event.get('type')}{detail}")

    if not samples:
        print("\nno samples recorded (camera was off, paused, or no frames were analysed).")
        return

    valid = [sample for sample in samples if sample.get("validFace")]
    found = [sample for sample in samples if sample.get("faceFound")]
    dt_values = [as_float(sample.get("dtMs")) for sample in samples if as_float(sample.get("dtMs")) > 0]
    latency_values = [
        as_float(sample.get("detectLatencyMs"))
        for sample in samples
        if sample.get("detectLatencyMs") is not None
    ]
    phases: Dict[str, int] = {}
    for sample in samples:
        phase = str(sample.get("phase", "?"))
        phases[phase] = phases.get(phase, 0) + 1
    baseline_values = [as_float(sample.get("baseline")) for sample in valid if as_float(sample.get("baseline")) > 0]

    print("\n== signal ==")
    print(
        "  valid face: {valid}/{total} ({pct:.1f}%)  phase samples: {phases}".format(
            valid=len(valid),
            total=len(samples),
            pct=100.0 * len(valid) / len(samples),
            phases=", ".join(f"{key}={value}" for key, value in sorted(phases.items())),
        )
    )
    if dt_values:
        print(
            "  sample dt: median {med:.1f}ms  p95 {p95:.1f}ms  effective {fps:.1f} fps".format(
                med=statistics.median(dt_values),
                p95=percentile(dt_values, 95) or 0.0,
                fps=1000.0 / max(statistics.median(dt_values), 1e-6),
            )
        )
    if latency_values:
        print(
            "  detector latency: median {med:.1f}ms  p95 {p95:.1f}ms".format(
                med=statistics.median(latency_values),
                p95=percentile(latency_values, 95) or 0.0,
            )
        )
    if baseline_values:
        print(
            "  baseline: first {first}  last {last}  min {lo}  max {hi}".format(
                first=fmt(baseline_values[0], 5),
                last=fmt(baseline_values[-1], 5),
                lo=fmt(min(baseline_values), 5),
                hi=fmt(max(baseline_values), 5),
            )
        )

    # ---------------------------------------------------------------------------------------
    # Descent episodes: each starts when the phase enters DOWN and ends when a rep is counted
    # or the state returns/drops out of DOWN without counting.
    # ---------------------------------------------------------------------------------------
    episodes: List[Dict[str, Any]] = []
    active: Optional[Dict[str, Any]] = None
    previous_phase = None
    for index, sample in enumerate(samples):
        phase = str(sample.get("phase", ""))
        if active is None:
            if phase == "DOWN":
                active = {"startIndex": index, "samples": [sample]}
            previous_phase = phase
            continue

        active["samples"].append(sample)
        rep_counted = bool(sample.get("repCounted"))
        if rep_counted:
            active["result"] = "counted"
            active["endIndex"] = index
            episodes.append(active)
            active = None
        elif phase != "DOWN":
            active["result"] = "dropped"
            active["endIndex"] = index
            episodes.append(active)
            active = None
        previous_phase = phase

    if active is not None:
        active["result"] = "open"
        active["endIndex"] = len(samples) - 1
        episodes.append(active)

    print("\n== descent episodes ==")
    if not episodes:
        print("  none (phase never entered DOWN; check calibration and the down threshold).")
        return

    print(
        "  #    t(s)    dur   peakS  peakR    minS   minR  maxMin  vsUp   upC  lost  result"
    )
    print(
        "        start     ms  smooth    raw  smooth    raw   max  vsUp   max   frm"
    )

    counted = 0
    missed_reasons: Dict[str, int] = {}
    required_up_ratios: List[float] = []

    for number, episode in enumerate(episodes, start=1):
        episode_samples: List[Dict[str, Any]] = episode["samples"]
        start_ts = as_float(episode_samples[0].get("timestampMs"))
        end_ts = as_float(episode_samples[-1].get("timestampMs"))
        duration_ms = max(0.0, end_ts - start_ts)
        start_rel_ms = as_float(episode_samples[0].get("tMs"))
        valid_episode = [sample for sample in episode_samples if sample.get("validFace")]
        ratios_s = [as_float(sample.get("smoothedRatio")) for sample in valid_episode]
        ratios_r = [as_float(sample.get("rawRatio")) for sample in valid_episode]
        peak_s = max(ratios_s) if ratios_s else None
        peak_r = max(ratios_r) if ratios_r else None
        min_s = min(ratios_s) if ratios_s else None
        min_r = min(ratios_r) if ratios_r else None
        max_min = max(min_s, min_r) if min_s is not None and min_r is not None else None
        margin = (max_min - up_ratio) if max_min is not None else None
        max_up_confirm = max((int(sample.get("upConfirm") or 0) for sample in episode_samples), default=0)
        lost_frames = sum(1 for sample in episode_samples if not sample.get("validFace"))

        if episode["result"] == "counted":
            counted += 1
            label = "COUNTED"
        else:
            if max_min is not None and max_min >= up_ratio:
                reason = "return above up line"
                required = max_min + 0.01
                required_up_ratios.append(required)
                missing = []
                if min_s is not None and min_s >= up_ratio:
                    missing.append("smooth")
                if min_r is not None and min_r >= up_ratio:
                    missing.append("raw")
                label = f"MISSED ({reason}: {'+'.join(missing) or 'both'})"
            elif lost_frames > 0:
                reason = "face lost / reset"
                label = "MISSED (face lost / reset)"
            elif episode["result"] == "open":
                reason = "still down at end"
                label = "MISSED (still down at end)"
            else:
                reason = "confirmation not reached"
                label = f"MISSED (confirmation not reached, max upConfirm {max_up_confirm}/{confirm_frames})"
            missed_reasons[reason] = missed_reasons.get(reason, 0) + 1

        print(
            "  {n:>2}  {start:>7.2f}  {dur:>6.0f}  {peak_s:>6}  {peak_r:>6}  "
            "{min_s:>6}  {min_r:>6}  {max_min:>6}  {margin:>7}  {upc:>4}  {lost:>4}  {label}".format(
                n=number,
                start=start_rel_ms / 1000.0,
                dur=duration_ms,
                peak_s=fmt(peak_s, 3),
                peak_r=fmt(peak_r, 3),
                min_s=fmt(min_s, 3),
                min_r=fmt(min_r, 3),
                max_min=fmt(max_min, 3),
                margin=("+" if margin is not None and margin >= 0 else "") + fmt(margin, 3) if margin is not None else "—",
                upc=max_up_confirm,
                lost=lost_frames,
                label=label,
            )
        )

    total = len(episodes)
    missed = total - counted
    print("\n== summary ==")
    print(f"  descents: {total}  counted: {counted}  missed: {missed}")
    if missed_reasons:
        for reason, count in sorted(missed_reasons.items()):
            print(f"  missed reason · {reason}: {count}")
    if required_up_ratios:
        suggested = max(required_up_ratios)
        print(
            "  suggested upRatio to close the recorded missed returns: >= {s:.3f}x "
            "(current {c:.3f}x, downRatio {d:.3f}x; keep it below downRatio)".format(
                s=suggested,
                c=up_ratio,
                d=down_ratio,
            )
        )
        if suggested >= down_ratio:
            print("  note: the recorded return plateau is at/above downRatio, so threshold tweaks alone will not fix it; check camera positioning and baseline adaptation.")
    else:
        print("  no return-plateau misses recorded in this session.")


def main() -> int:
    parser = argparse.ArgumentParser(description="Analyze a watts up detector telemetry session.")
    parser.add_argument("files", nargs="+", type=Path, help="telemetry JSON file(s) to analyze")
    args = parser.parse_args()
    for index, path in enumerate(args.files):
        if index:
            print("\n" + "=" * 80 + "\n")
        analyze(path)
    return 0


if __name__ == "__main__":
    sys.exit(main())
