import { describe, expect, it } from "vitest";
import { createRateLimiter, DAILY_BRIEFING_LIMIT, type CounterStore } from "../src/rateLimit.js";
import { memoryStore } from "./support/memoryStore.js";

const INSTALL_ID = "3f6c1a52-9a0e-4c1e-8f3c-2b8f9c1d7e41";
const OTHER_ID = "0b1d2c3e-4f50-4a6b-8c7d-9e0f1a2b3c4d";

const at = (iso: string) => () => new Date(iso);

describe("rate limiter", () => {
  it("allows 20 Briefings a day per install", () => {
    expect(DAILY_BRIEFING_LIMIT).toBe(20);
  });

  it("allows the 20th request and refuses the 21st", async () => {
    const { store } = memoryStore();
    const limiter = createRateLimiter(store, { now: at("2026-12-06T10:00:00Z") });
    for (let i = 1; i <= 19; i++) await limiter.consume(INSTALL_ID);

    expect(await limiter.consume(INSTALL_ID)).toEqual({ allowed: true, used: 20 });
    expect(await limiter.consume(INSTALL_ID)).toEqual({ allowed: false, used: 21 });
  });

  it("resets at the start of the next UTC day", async () => {
    const { store } = memoryStore();
    let now = new Date("2026-12-06T23:59:59Z");
    const limiter = createRateLimiter(store, { now: () => now });
    for (let i = 1; i <= 21; i++) await limiter.consume(INSTALL_ID);
    expect((await limiter.consume(INSTALL_ID)).allowed).toBe(false);

    now = new Date("2026-12-07T00:00:00Z");
    expect(await limiter.consume(INSTALL_ID)).toEqual({ allowed: true, used: 1 });
  });

  it("counts each install separately", async () => {
    const { store } = memoryStore();
    const limiter = createRateLimiter(store, { now: at("2026-12-06T10:00:00Z") });
    for (let i = 1; i <= 21; i++) await limiter.consume(INSTALL_ID);

    expect(await limiter.consume(OTHER_ID)).toEqual({ allowed: true, used: 1 });
  });

  it("keys counters by install and UTC day and lets them expire after the day is over", async () => {
    const { store, ttls } = memoryStore();
    await createRateLimiter(store, { now: at("2026-12-06T10:00:00Z") }).consume(INSTALL_ID);

    expect([...ttls.keys()]).toEqual([`briefings:${INSTALL_ID}:2026-12-06`]);
    expect(ttls.get(`briefings:${INSTALL_ID}:2026-12-06`)).toBeGreaterThanOrEqual(24 * 60 * 60);
  });

  it("lets requests through when the counter store fails (the Console spend cap still applies)", async () => {
    const broken: CounterStore = { increment: async () => Promise.reject(new Error("store down")) };
    const limiter = createRateLimiter(broken, { now: at("2026-12-06T10:00:00Z") });

    expect(await limiter.consume(INSTALL_ID)).toEqual({ allowed: true, used: null });
  });
});
