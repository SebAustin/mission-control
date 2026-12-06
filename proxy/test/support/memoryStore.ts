import type { CounterStore } from "../../src/rateLimit.js";

/** In-memory CounterStore for tests; records the TTL each key was given. */
export const memoryStore = () => {
  const counts = new Map<string, number>();
  const ttls = new Map<string, number>();
  const store: CounterStore = {
    increment: async (key, ttlSeconds) => {
      const next = (counts.get(key) ?? 0) + 1;
      counts.set(key, next);
      ttls.set(key, ttlSeconds);
      return next;
    },
  };
  return { store, counts, ttls };
};
