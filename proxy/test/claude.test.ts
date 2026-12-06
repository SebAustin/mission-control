import { describe, expect, it } from "vitest";
import { createSummaryGenerator, type ParseClient } from "../src/claude.js";
import { UpstreamError } from "../src/errors.js";

type Reply = { stop_reason: string; parsed_output: unknown };

const fakeClient = (reply: Reply, seen: { params?: Record<string, unknown> } = {}): ParseClient => ({
  beta: {
    messages: {
      parse: (async (params: Record<string, unknown>) => {
        seen.params = params;
        return reply;
      }) as unknown as ParseClient["beta"]["messages"]["parse"],
    },
  },
});

describe("Claude Summary generator", () => {
  it("returns the parsed title and text", async () => {
    const seen: { params?: Record<string, unknown> } = {};
    const generate = createSummaryGenerator(
      fakeClient({ stop_reason: "end_turn", parsed_output: { title: "Landing", text: "They relight engines." } }, seen),
      { model: "claude-opus-5-5", effort: "low" },
    );
    await expect(generate("How do rockets land?")).resolves.toEqual({ title: "Landing", text: "They relight engines." });
    expect(seen.params).toMatchObject({
      model: "claude-opus-5-5",
      fallbacks: "default",
      betas: ["server-side-fallback-2026-07-01"],
      output_config: { effort: "low" },
    });
    expect(JSON.stringify(seen.params?.messages)).toContain("How do rockets land?");
  });

  it.each([
    ["refusal", { stop_reason: "refusal", parsed_output: null }],
    ["truncated", { stop_reason: "max_tokens", parsed_output: null }],
    ["unparseable", { stop_reason: "end_turn", parsed_output: null }],
  ])("throws UpstreamError(%s)", async (reason, reply) => {
    const generate = createSummaryGenerator(fakeClient(reply), { model: "m", effort: "low" });
    await expect(generate("Q?")).rejects.toMatchObject({ name: "UpstreamError", reason });
    await expect(generate("Q?")).rejects.toBeInstanceOf(UpstreamError);
  });
});
