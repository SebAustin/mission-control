/** Per-install daily Briefing limit (spec: "Limits & security"). Expand counts as one Briefing. */

export const DAILY_BRIEFING_LIMIT = 20;

/** Keys outlive their UTC day by a margin so a request at 23:59 still has a live counter. */
const KEY_TTL_SECONDS = 2 * 24 * 60 * 60;

/** Anything that can atomically add one to a counter and give it an expiry. */
export interface CounterStore {
  /** Adds 1 to `key` (creating it at 0) and returns the new count. Sets the key's expiry to `ttlSeconds`. */
  increment(key: string, ttlSeconds: number): Promise<number>;
}

export interface RateDecision {
  allowed: boolean;
  /** Count for today including this request, or null when the store couldn't be reached. */
  used: number | null;
}

export interface RateLimiter {
  /** Counts one Briefing for `installId` today and says whether it may go ahead. */
  consume(installId: string): Promise<RateDecision>;
}

interface RateLimiterOptions {
  now: () => Date;
  limit?: number;
}

const utcDay = (date: Date): string => date.toISOString().slice(0, 10);

export function createRateLimiter(store: CounterStore, options: RateLimiterOptions): RateLimiter {
  const limit = options.limit ?? DAILY_BRIEFING_LIMIT;
  return {
    async consume(installId) {
      const key = `briefings:${installId}:${utcDay(options.now())}`;
      try {
        const used = await store.increment(key, KEY_TTL_SECONDS);
        return { allowed: used <= limit, used };
      } catch (error) {
        // Fail open: a store outage shouldn't take the app down. The Console spend cap is the backstop.
        console.error("[rate-limit] counter store unavailable; allowing request", error);
        return { allowed: true, used: null };
      }
    },
  };
}
