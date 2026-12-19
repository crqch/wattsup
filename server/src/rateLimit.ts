export interface RateLimitDecision {
  allowed: boolean;
  reason: "count" | "reps" | null;
  retryAfterSeconds: number;
}

interface Bucket {
  countTimes: number[];
  repEvents: { at: number; reps: number }[];
  lastSeen: number;
}

export interface RateLimiterOptions {
  /** Maximum accepted contribution requests per key inside the count window. */
  maxContributions: number;
  countWindowMs: number;
  /** Maximum accepted reps per key inside the reps window. */
  maxReps: number;
  repsWindowMs: number;
  now?: () => number;
}

/**
 * In-memory sliding-window limits keyed by salted install-ID hash. Designed to stop a single
 * misbehaving client from distorting a community counter without needing accounts. State is reset
 * on restart, which is acceptable for this threat model.
 */
export class RateLimiter {
  private readonly buckets = new Map<string, Bucket>();
  private readonly maxContributions: number;
  private readonly countWindowMs: number;
  private readonly maxReps: number;
  private readonly repsWindowMs: number;
  private readonly now: () => number;
  private lastPruneAt = 0;

  constructor(options: RateLimiterOptions) {
    this.maxContributions = options.maxContributions;
    this.countWindowMs = options.countWindowMs;
    this.maxReps = options.maxReps;
    this.repsWindowMs = options.repsWindowMs;
    this.now = options.now ?? Date.now;
  }

  /** Check whether a new contribution of `reps` is allowed. Records it when allowed. */
  check(key: string, reps: number): RateLimitDecision {
    const now = this.now();
    this.maybePrune(now);

    const bucket = this.buckets.get(key) ?? { countTimes: [], repEvents: [], lastSeen: now };
    bucket.lastSeen = now;
    const countCutoff = now - this.countWindowMs;
    const repsCutoff = now - this.repsWindowMs;
    bucket.countTimes = bucket.countTimes.filter((at) => at > countCutoff);
    bucket.repEvents = bucket.repEvents.filter((event) => event.at > repsCutoff);
    this.buckets.set(key, bucket);

    if (bucket.countTimes.length >= this.maxContributions) {
      const oldest = bucket.countTimes[0] ?? now;
      return {
        allowed: false,
        reason: "count",
        retryAfterSeconds: Math.max(1, Math.ceil((oldest + this.countWindowMs - now) / 1000)),
      };
    }

    const repsUsed = bucket.repEvents.reduce((sum, event) => sum + event.reps, 0);
    if (repsUsed + reps > this.maxReps) {
      // Find when enough old rep events expire for this contribution to fit.
      let freed = 0;
      let retryAt = now + this.repsWindowMs;
      for (const event of bucket.repEvents) {
        freed += event.reps;
        if (repsUsed + reps - freed <= this.maxReps) {
          retryAt = event.at + this.repsWindowMs;
          break;
        }
      }
      return {
        allowed: false,
        reason: "reps",
        retryAfterSeconds: Math.max(1, Math.ceil((retryAt - now) / 1000)),
      };
    }

    bucket.countTimes.push(now);
    bucket.repEvents.push({ at: now, reps });
    return { allowed: true, reason: null, retryAfterSeconds: 0 };
  }

  private maybePrune(now: number): void {
    if (now - this.lastPruneAt < 60_000 && this.buckets.size < 5000) return;
    this.lastPruneAt = now;
    const maxWindow = Math.max(this.countWindowMs, this.repsWindowMs);
    for (const [key, bucket] of this.buckets) {
      if (now - bucket.lastSeen > maxWindow) this.buckets.delete(key);
    }
  }

  get size(): number {
    return this.buckets.size;
  }
}
