/** A realtime aggregate of the global counter. All values are plain integers. */
export interface Snapshot {
  /** Every opted-in rep ever accepted by this server. */
  total: number;
  /** Reps completed on the current UTC calendar day. */
  today: number;
  /** Workouts completed on the current UTC calendar day. */
  workoutsToday: number;
  /** Server time when this snapshot was produced, epoch milliseconds. */
  updatedAt: number;
}

export interface StoredContribution {
  workoutId: string;
  deviceHash: string;
  reps: number;
  completedAt: string;
}

export const DEFAULT_PEPPER = "wattsup-local-pepper";
export const MAX_BODY_BYTES = 8 * 1024;
export const MAX_REPS_PER_WORKOUT = 2000;
