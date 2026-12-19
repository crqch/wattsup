import { MAX_REPS_PER_WORKOUT } from "./types.ts";

const UUID_PATTERN = /^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i;
const ISO_TIMESTAMP_PATTERN = /^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}:\d{2}(\.\d{1,9})?(Z|[+-]\d{2}:\d{2})$/;

const FIVE_MINUTES_MS = 5 * 60 * 1000;
const SEVEN_DAYS_MS = 7 * 24 * 60 * 60 * 1000;

export interface ValidContribution {
  deviceId: string;
  workoutId: string;
  reps: number;
  /** Epoch ms after clamping implausible timestamps to server time. */
  completedAtMs: number;
}

export type ValidationResult =
  | { ok: true; value: ValidContribution }
  | { ok: false; message: string };

/**
 * Validate and normalise a contribution request body.
 *
 * Timestamps more than five minutes in the future or more than seven days in the past are
 * clamped to `nowMs` rather than rejected: the former catches clock skew, the latter lets a device
 * that was offline for a long time still deliver its queued reps.
 */
export function validateContribution(raw: unknown, nowMs: number): ValidationResult {
  if (typeof raw !== "object" || raw === null || Array.isArray(raw)) {
    return { ok: false, message: "body must be a JSON object" };
  }
  const input = raw as Record<string, unknown>;

  if (typeof input.deviceId !== "string" || !UUID_PATTERN.test(input.deviceId)) {
    return { ok: false, message: "deviceId must be a UUID" };
  }
  if (typeof input.workoutId !== "string" || !UUID_PATTERN.test(input.workoutId)) {
    return { ok: false, message: "workoutId must be a UUID" };
  }
  if (
    typeof input.reps !== "number" ||
    !Number.isInteger(input.reps) ||
    input.reps < 1 ||
    input.reps > MAX_REPS_PER_WORKOUT
  ) {
    return {
      ok: false,
      message: `reps must be an integer between 1 and ${MAX_REPS_PER_WORKOUT}`,
    };
  }
  if (typeof input.completedAt !== "string" || !ISO_TIMESTAMP_PATTERN.test(input.completedAt)) {
    return { ok: false, message: "completedAt must be an ISO-8601 timestamp with a timezone" };
  }
  const parsed = Date.parse(input.completedAt);
  if (!Number.isFinite(parsed)) {
    return { ok: false, message: "completedAt is not a valid timestamp" };
  }

  let completedAtMs = parsed;
  if (completedAtMs > nowMs + FIVE_MINUTES_MS || completedAtMs < nowMs - SEVEN_DAYS_MS) {
    completedAtMs = nowMs;
  }

  return {
    ok: true,
    value: {
      deviceId: input.deviceId.toLowerCase(),
      workoutId: input.workoutId.toLowerCase(),
      reps: input.reps,
      completedAtMs,
    },
  };
}
