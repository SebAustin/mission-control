import { describe, expect, it } from "vitest";
import { MAX_EXPAND_SEARCHES, createExpander, type ExpandDraft } from "../src/expand.js";
import { handleExpandRequest, type ExpandDeps } from "../src/expandHandler.js";
import { PanelSchema } from "../src/contract.js";
import type { BriefingClient } from "../src/model.js";
import { UpstreamError } from "../src/errors.js";
import { SOURCING_RULES } from "../src/model.js";

const INSTALL_ID = "3f6c1a52-9a0e-4c1e-8f3c-2b8f9c1d7e41";
type Params = Record<string, any>;

const scripted = (creates: Array<{ stop_reason: string; content: unknown[] }>, parse: { stop_reason: string; parsed_output: unknown }) => {
  const createCalls: Params[] = [];
  const parseCalls: Params[] = [];
  const client = {
    beta: {
      messages: {
        create: async (p: Params) => (createCalls.push(p), creates.shift()!),
        parse: async (p: Params) => (parseCalls.push(p), parse),
      },
    },
  } as unknown as BriefingClient;
  return { client, createCalls, parseCalls };
};

const cite = (url: string, title: string) => ({ type: "web_search_result_location", url, title, cited_text: "…", encrypted_index: "x" });
const researched = {
  stop_reason: "end_turn",
  content: [{ type: "text", text: "Boostback notes.", citations: [cite("https://example.org/boostback", "Boostback explained")] }],
};
const layout = (changes: Record<string, unknown> = {}) => ({
  stop_reason: "end_turn",
  parsed_output: {
    summaries: [{ title: "Turning around", text: "The booster flips and burns back." }],
    chart: null,
    timeline: null,
    sourcesTitle: "Sources on the boostback",
    ...changes,
  },
});
const PARENT = { id: "p-summary", type: "summary", slot: "center", depth: 0, title: "Landing on the engines", text: "Boosters relight their engines." } as const;
const config = { model: "claude-opus-5-5", effort: "low" as const };

describe("Expander", () => {
  it("researches the parent Panel's topic with a capped web search, given the Question and the other Panels", async () => {
    const { client, createCalls } = scripted([researched], layout());
    await createExpander(client, config)({ question: "How do rockets land?", parent: PARENT, context: ["Why it matters"] });

    expect(createCalls[0]).toMatchObject({ fallbacks: "default", tools: [{ type: "web_search_20260209", max_uses: MAX_EXPAND_SEARCHES }] });
    const prompt = JSON.stringify(createCalls[0]!.messages);
    expect(prompt).toContain("How do rockets land?");
    expect(prompt).toContain("Landing on the engines");
    expect(prompt).toContain("Boosters relight their engines.");
    expect(prompt).toContain("Why it matters");
  });

  it("returns 1-2 content children and a Sources child built from the citations", async () => {
    const { client } = scripted([researched], layout());
    const draft = await createExpander(client, config)({ question: "Q?", parent: PARENT, context: [] });

    expect(draft.children).toEqual([
      { title: "Turning around", content: { type: "summary", text: "The booster flips and burns back." } },
      {
        title: "Sources on the boostback",
        content: { type: "sources", items: [{ title: "Boostback explained", url: "https://example.org/boostback", publisher: "example.org" }] },
      },
    ]);
  });

  it("puts a Chart or Timeline first and keeps at most 2 content children", async () => {
    const chart = { title: "Burn altitudes", kind: "bar", xLabel: "Burn", yLabel: "Altitude (km)", points: [{ label: "Entry", value: 70 }, { label: "Landing", value: 8 }] };
    const summaries = [
      { title: "A", text: "a" },
      { title: "B", text: "b" },
    ];
    const { client } = scripted([researched], layout({ summaries, chart }));
    const draft = await createExpander(client, config)({ question: "Q?", parent: PARENT, context: [] });

    expect(draft.children.map((c) => c.content.type)).toEqual(["chart", "summary", "sources"]);
  });

  it("drops an Expand Summary that admits it isn't sourced", async () => {
    const summaries = [
      { title: "Good", text: "The booster flips and burns back." },
      { title: "Bad", text: "Some of this was not checked against the listed sources." },
    ];
    const { client, parseCalls } = scripted([researched], layout({ summaries }));
    const draft = await createExpander(client, config)({ question: "Q?", parent: PARENT, context: [] });
    expect(draft.children.map((c) => c.title)).toEqual(["Good", "Sources on the boostback"]);
    expect(String(parseCalls[0]!.system)).toContain(SOURCING_RULES);
  });

  it("fails as unparseable when no content child is usable", async () => {
    const { client } = scripted([researched], layout({ summaries: [] }));
    await expect(createExpander(client, config)({ question: "Q?", parent: PARENT, context: [] })).rejects.toMatchObject({ reason: "unparseable" });
  });
});

describe("POST /api/expand", () => {
  const draft: ExpandDraft = {
    children: [
      { title: "Turning around", content: { type: "summary", text: "Flip and burn back." } },
      { title: "Sources", content: { type: "sources", items: [{ title: "S", url: "https://example.org/s", publisher: "example.org" }] } },
    ],
  };
  let consumed = 0;
  const deps = (overrides: Partial<ExpandDeps> = {}): ExpandDeps => ({
    expand: async () => draft,
    newId: (() => {
      let n = 0;
      return () => `c-${++n}`;
    })(),
    rateLimiter: { consume: async () => (consumed++, { allowed: true, used: consumed }) },
    ...overrides,
  });
  const body = (changes: Record<string, unknown> = {}) => ({ installId: INSTALL_ID, question: "How do rockets land?", parent: PARENT, context: [], panelCount: 3, ...changes });
  const post = (b: unknown) => new Request("https://proxy.test/api/expand", { method: "POST", headers: { "content-type": "application/json" }, body: JSON.stringify(b) });
  const read = async (r: Response) => (await r.json()) as Record<string, any>;

  it("returns children linked to the parent, one level deeper, in the parent's Slot", async () => {
    const res = await handleExpandRequest(post(body()), deps());
    expect(res.status).toBe(200);
    const panels = (await read(res)).data.panels;

    expect(panels.map((p: any) => [p.id, p.parentId, p.depth, p.slot, p.type])).toEqual([
      ["c-1", "p-summary", 1, "center", "summary"],
      ["c-2", "p-summary", 1, "center", "sources"],
    ]);
    panels.forEach((p: unknown) => expect(PanelSchema.safeParse(p).success).toBe(true));
  });

  it("counts as one request toward the daily limit, and refuses when it is used up", async () => {
    const before = consumed;
    await handleExpandRequest(post(body()), deps());
    expect(consumed).toBe(before + 1);

    const limited = await handleExpandRequest(post(body()), deps({ rateLimiter: { consume: async () => ({ allowed: false, used: 21 }) } }));
    expect(limited.status).toBe(429);
    expect((await read(limited)).error.code).toBe("rate_limited");
  });

  it.each([
    ["a parent already two levels deep", { parent: { ...PARENT, depth: 2 } }],
    ["a Briefing with no room for 2 more Panels", { panelCount: 11 }],
    ["a missing parent", { parent: undefined }],
    ["a blank Question", { question: " " }],
    ["unknown fields", { admin: true }],
  ])("rejects %s with invalid_request", async (_label, changes) => {
    const res = await handleExpandRequest(post(body(changes)), deps());
    expect(res.status).toBe(400);
    expect((await read(res)).error.code).toBe("invalid_request");
  });

  it("maps a generator failure to upstream_error", async () => {
    const res = await handleExpandRequest(post(body()), deps({ expand: async () => { throw new UpstreamError("refusal", "no"); } }));
    expect(res.status).toBe(502);
  });
});
