import { describe, expect, it } from "vitest";
import { handleBriefingRequest, type HandlerDeps } from "../src/handler.js";
import { BriefingSchema } from "../src/contract.js";
import { UpstreamError } from "../src/errors.js";
import { createRateLimiter } from "../src/rateLimit.js";
import { memoryStore } from "./support/memoryStore.js";

const INSTALL_ID = "3f6c1a52-9a0e-4c1e-8f3c-2b8f9c1d7e41";

const fakeDeps = (overrides: Partial<HandlerDeps> = {}): HandlerDeps => ({
  generateSummary: async (question) => ({ title: `About: ${question.slice(0, 20)}`, text: "A short answer." }),
  newId: (() => {
    let n = 0;
    return () => `id-${++n}`;
  })(),
  now: () => new Date("2026-12-05T20:00:00Z"),
  rateLimiter: { consume: async () => ({ allowed: true, used: 1 }) },
  ...overrides,
});

const post = (body: unknown): Request =>
  new Request("https://proxy.test/api/briefing", {
    method: "POST",
    headers: { "content-type": "application/json" },
    body: typeof body === "string" ? body : JSON.stringify(body),
  });

const readJson = async (res: Response) => (await res.json()) as Record<string, any>;

describe("POST /api/briefing", () => {
  it("returns a valid Briefing with one Summary Panel in the center Slot", async () => {
    const res = await handleBriefingRequest(post({ question: "  How do rockets land?  ", installId: INSTALL_ID }), fakeDeps());
    expect(res.status).toBe(200);
    const body = await readJson(res);
    expect(body.ok).toBe(true);
    const briefing = BriefingSchema.parse(body.data.briefing);
    expect(briefing.question).toBe("How do rockets land?");
    expect(briefing.isSample).toBe(false);
    expect(briefing.createdAt).toBe("2026-12-05T20:00:00.000Z");
    expect(briefing.panels).toHaveLength(1);
    expect(briefing.panels[0]).toMatchObject({ type: "summary", slot: "center", depth: 0, parentId: null, closed: false });
    expect(briefing.panels[0]?.content).toEqual({ text: "A short answer." });
  });

  it.each([
    ["missing question", { installId: INSTALL_ID }],
    ["blank question", { question: "   ", installId: INSTALL_ID }],
    ["question over 500 chars", { question: "a".repeat(501), installId: INSTALL_ID }],
    ["missing installId", { question: "Hi?" }],
    ["malformed installId", { question: "Hi?", installId: "not-a-uuid" }],
  ])("rejects %s with invalid_request", async (_label, body) => {
    const res = await handleBriefingRequest(post(body), fakeDeps());
    expect(res.status).toBe(400);
    expect(await readJson(res)).toMatchObject({ ok: false, error: { code: "invalid_request" } });
  });

  it("rejects a body that is not JSON", async () => {
    const res = await handleBriefingRequest(post("{nope"), fakeDeps());
    expect(res.status).toBe(400);
    expect((await readJson(res)).error.code).toBe("invalid_request");
  });

  it("rejects non-POST methods", async () => {
    const res = await handleBriefingRequest(new Request("https://proxy.test/api/briefing", { method: "GET" }), fakeDeps());
    expect(res.status).toBe(405);
  });

  it("maps generator failures to upstream_error without leaking details", async () => {
    const deps = fakeDeps({
      generateSummary: async () => {
        throw new UpstreamError("refusal", "model declined: secret internal detail");
      },
    });
    const res = await handleBriefingRequest(post({ question: "Hi?", installId: INSTALL_ID }), deps);
    expect(res.status).toBe(502);
    const body = await readJson(res);
    expect(body).toMatchObject({ ok: false, error: { code: "upstream_error" } });
    expect(JSON.stringify(body)).not.toContain("secret internal detail");
  });

  it("maps unexpected exceptions to upstream_error", async () => {
    const deps = fakeDeps({ generateSummary: async () => Promise.reject(new Error("boom")) });
    const res = await handleBriefingRequest(post({ question: "Hi?", installId: INSTALL_ID }), deps);
    expect(res.status).toBe(502);
    expect((await readJson(res)).error.code).toBe("upstream_error");
  });

  describe("limits", () => {
    const ask = () => post({ question: "Hi?", installId: INSTALL_ID });
    const limitedDeps = () => {
      let calls = 0;
      const now = () => new Date("2026-12-05T20:00:00Z");
      const deps = fakeDeps({
        now,
        rateLimiter: createRateLimiter(memoryStore().store, { now }),
        generateSummary: async () => {
          calls++;
          return { title: "T", text: "A short answer." };
        },
      });
      return { deps, calls: () => calls };
    };

    it("answers the 20th request and refuses the 21st with rate_limited, without calling Claude", async () => {
      const { deps, calls } = limitedDeps();
      for (let i = 1; i <= 19; i++) await handleBriefingRequest(ask(), deps);

      expect((await handleBriefingRequest(ask(), deps)).status).toBe(200);
      const refused = await handleBriefingRequest(ask(), deps);
      expect(refused.status).toBe(429);
      expect(await readJson(refused)).toMatchObject({ ok: false, error: { code: "rate_limited" } });
      expect(calls()).toBe(20);
    });

    it("does not count invalid requests against the limit", async () => {
      const { deps } = limitedDeps();
      for (let i = 1; i <= 25; i++) await handleBriefingRequest(post({ question: " ", installId: INSTALL_ID }), deps);

      expect((await handleBriefingRequest(ask(), deps)).status).toBe(200);
    });

    it("rejects bodies over 8 KB with invalid_request before parsing", async () => {
      const { deps, calls } = limitedDeps();
      const res = await handleBriefingRequest(post({ question: "Hi?", installId: INSTALL_ID, pad: "x".repeat(9000) }), deps);
      expect(res.status).toBe(413);
      expect((await readJson(res)).error.code).toBe("invalid_request");
      expect(calls()).toBe(0);
    });

    it("rejects unknown fields with invalid_request", async () => {
      const res = await handleBriefingRequest(post({ question: "Hi?", installId: INSTALL_ID, admin: true }), fakeDeps());
      expect(res.status).toBe(400);
    });
  });
});
