import type { CounterStore } from "./rateLimit.js";

/** The slice of `@upstash/redis` this store uses, so tests can substitute a fake. */
export interface TransactionClient {
  multi(): {
    incr(key: string): unknown;
    expire(key: string, seconds: number): unknown;
    exec(): Promise<unknown[]>;
  };
}

/** CounterStore on Upstash Redis: INCR + EXPIRE in one MULTI, so a counter can never be left without an expiry. */
export function createUpstashCounterStore(client: TransactionClient): CounterStore {
  return {
    async increment(key, ttlSeconds) {
      const tx = client.multi();
      tx.incr(key);
      tx.expire(key, ttlSeconds);
      const [count] = await tx.exec();
      if (typeof count !== "number") {
        throw new Error(`Unexpected INCR reply: ${JSON.stringify(count)}`);
      }
      return count;
    },
  };
}
