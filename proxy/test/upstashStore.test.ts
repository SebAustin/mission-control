import { describe, expect, it } from "vitest";
import { createUpstashCounterStore, type TransactionClient } from "../src/upstashStore.js";

/** Records the commands queued on each transaction and replies like Upstash would. */
const fakeClient = (reply: unknown[]) => {
  const calls: string[][] = [];
  const client: TransactionClient = {
    multi: () => {
      const queued: string[] = [];
      const tx = {
        incr: (key: string) => (queued.push(`incr ${key}`), tx),
        expire: (key: string, seconds: number) => (queued.push(`expire ${key} ${seconds}`), tx),
        exec: async () => (calls.push(queued), reply),
      };
      return tx;
    },
  };
  return { client, calls };
};

describe("Upstash counter store", () => {
  it("increments and sets the expiry in one atomic transaction, returning the new count", async () => {
    const { client, calls } = fakeClient([7, 1]);
    const store = createUpstashCounterStore(client);

    expect(await store.increment("briefings:abc:2026-12-06", 172800)).toBe(7);
    expect(calls).toEqual([["incr briefings:abc:2026-12-06", "expire briefings:abc:2026-12-06 172800"]]);
  });

  it("throws when the reply isn't a count, so the limiter can log it and fail open", async () => {
    const { client } = fakeClient([null, 1]);
    await expect(createUpstashCounterStore(client).increment("k", 1)).rejects.toThrow();
  });
});
