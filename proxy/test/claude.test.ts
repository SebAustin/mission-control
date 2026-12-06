import { describe, expect, it } from "vitest";
import { createBriefingGenerator, MAX_SEARCHES, type BriefingClient } from "../src/claude.js";
import { UpstreamError } from "../src/errors.js";
import { SOURCING_RULES } from "../src/model.js";

type Params = Record<string, any>;
type CreateReply = { stop_reason: string; content: unknown[] };
type ParseReply = { stop_reason: string; parsed_output: unknown };

/** A fake client that replays scripted replies and records every request. */
const scripted = (creates: CreateReply[], parse: ParseReply) => {
  const createCalls: Params[] = [];
  const parseCalls: Params[] = [];
  const client = {
    beta: {
      messages: {
        create: async (params: Params) => {
          createCalls.push(structuredClone(params));
          const next = creates.shift();
          if (!next) throw new Error("unexpected extra create() call");
          return next;
        },
        parse: async (params: Params) => (parseCalls.push(params), parse),
      },
    },
  } as unknown as BriefingClient;
  return { client, createCalls, parseCalls };
};

const cite = (url: string, title: string) => ({ type: "web_search_result_location", url, title, cited_text: "…", encrypted_index: "x" });
const text = (t: string, citations: unknown[] | null = null) => ({ type: "text", text: t, citations });
const searchResults = (...results: Array<[string, string]>) => ({
  type: "web_search_tool_result",
  tool_use_id: "s1",
  content: results.map(([url, title]) => ({ type: "web_search_result", url, title, page_age: null, encrypted_content: "x" })),
});

const researched: CreateReply = {
  stop_reason: "end_turn",
  content: [
    { type: "server_tool_use", id: "s1", name: "web_search", input: { query: "reusable rocket landing" } },
    searchResults(["https://www.nasa.gov/a", "NASA A"], ["https://example.org/b", "Example B"]),
    text("Boosters relight their engines. ", [cite("https://www.nasa.gov/a", "NASA A")]),
    text("They land on legs.", [cite("https://example.org/b", "Example B"), cite("https://www.nasa.gov/a", "NASA A")]),
  ],
};

const shaped: ParseReply = {
  stop_reason: "end_turn",
  parsed_output: {
    summaries: [
      { slot: "center", title: "Landing on the engines", text: "Boosters relight their engines and land on legs." },
      { slot: "left", title: "Why it matters", text: "Reuse cuts launch costs." },
    ],
    sources: { slot: "right", title: "Where this comes from" },
    chart: null,
    timeline: null,
  },
};

const CHART = {
  slot: "below",
  title: "Landings per year",
  kind: "bar",
  xLabel: "Year",
  yLabel: "Landings",
  points: [
    { label: "2022", value: 60 },
    { label: "2023", value: 91 },
  ],
};

const withLayout = (changes: Record<string, unknown>): ParseReply => ({
  ...shaped,
  parsed_output: { ...(shaped.parsed_output as object), ...changes },
});

const config = { model: "claude-opus-5-5", effort: "low" as const };

describe("Briefing generator: step 1, research with web search", () => {
  it("searches the web with a capped tool and the server-side fallback", async () => {
    const { client, createCalls } = scripted([researched], shaped);
    await createBriefingGenerator(client, config)("How do rockets land?");

    expect(createCalls).toHaveLength(1);
    expect(createCalls[0]!).toMatchObject({
      model: "claude-opus-5-5",
      betas: ["server-side-fallback-2026-07-01"],
      fallbacks: "default",
      output_config: { effort: "low" },
      tools: [{ type: "web_search_20260209", name: "web_search", max_uses: MAX_SEARCHES }],
    });
    expect(createCalls[0]!.output_config.format).toBeUndefined(); // citations and structured output can't share a request
    expect(JSON.stringify(createCalls[0]!.messages)).toContain("How do rockets land?");
  });

  it("resumes a paused turn by sending the assistant content back", async () => {
    const paused: CreateReply = { stop_reason: "pause_turn", content: [{ type: "server_tool_use", id: "s1", name: "web_search", input: {} }] };
    const { client, createCalls } = scripted([paused, researched], shaped);
    await createBriefingGenerator(client, config)("Q?");

    expect(createCalls).toHaveLength(2);
    expect(createCalls[1]!.messages).toEqual([
      createCalls[0]!.messages[0],
      { role: "assistant", content: paused.content },
    ]);
  });

  it("gives up as truncated when the turn keeps pausing", async () => {
    const paused: CreateReply = { stop_reason: "pause_turn", content: [] };
    const { client } = scripted(Array.from({ length: 10 }, () => paused), shaped);
    await expect(createBriefingGenerator(client, config)("Q?")).rejects.toMatchObject({ reason: "truncated" });
  });

  it.each([
    ["refusal", "refusal"],
    ["max_tokens", "truncated"],
  ])("maps a research stop_reason of %s to UpstreamError(%s)", async (stop, reason) => {
    const { client } = scripted([{ stop_reason: stop, content: [] }], shaped);
    const failure = createBriefingGenerator(client, config)("Q?");
    await expect(failure).rejects.toBeInstanceOf(UpstreamError);
    await expect(failure).rejects.toMatchObject({ reason });
  });
});

describe("Briefing generator: step 2, shape into Panels", () => {
  it("passes the research notes and numbered source titles to a structured-output request", async () => {
    const { client, parseCalls } = scripted([researched], shaped);
    await createBriefingGenerator(client, config)("How do rockets land?");

    const prompt = JSON.stringify(parseCalls[0]!.messages);
    expect(prompt).toContain("Boosters relight their engines. They land on legs.");
    expect(prompt).toContain("[1] NASA A");
    expect(prompt).toContain("[2] Example B");
    expect(parseCalls[0]!).toMatchObject({ fallbacks: "default", output_config: { effort: "low" } });
    expect(parseCalls[0]!.output_config.format).toBeDefined();
    expect(parseCalls[0]!.tools).toBeUndefined();
  });

  it("returns Summary Panels plus a Sources Panel built from the citations, never from model-written URLs", async () => {
    const { client } = scripted([researched], shaped);
    const draft = await createBriefingGenerator(client, config)("Q?");

    expect(draft.panels).toEqual([
      { slot: "center", title: "Landing on the engines", content: { type: "summary", text: "Boosters relight their engines and land on legs." } },
      { slot: "left", title: "Why it matters", content: { type: "summary", text: "Reuse cuts launch costs." } },
      {
        slot: "right",
        title: "Where this comes from",
        content: {
          type: "sources",
          items: [
            { title: "NASA A", url: "https://www.nasa.gov/a", publisher: "nasa.gov" },
            { title: "Example B", url: "https://example.org/b", publisher: "example.org" },
          ],
        },
      },
    ]);
  });

  it("falls back to the search results when the notes carry no citations", async () => {
    const uncited: CreateReply = { stop_reason: "end_turn", content: [searchResults(["https://example.org/b", "Example B"]), text("Notes.")] };
    const { client } = scripted([uncited], shaped);
    const draft = await createBriefingGenerator(client, config)("Q?");

    expect(draft.panels.at(-1)?.content).toEqual({
      type: "sources",
      items: [{ title: "Example B", url: "https://example.org/b", publisher: "example.org" }],
    });
  });

  it("fails as unsourced when the research found nothing to cite", async () => {
    const { client } = scripted([{ stop_reason: "end_turn", content: [text("Notes.")] }], shaped);
    await expect(createBriefingGenerator(client, config)("Q?")).rejects.toMatchObject({ reason: "unsourced" });
  });

  it("ignores a web search error result instead of crashing", async () => {
    const errored: CreateReply = {
      stop_reason: "end_turn",
      content: [
        { type: "web_search_tool_result", tool_use_id: "s1", content: { type: "web_search_tool_result_error", error_code: "max_uses_exceeded" } },
        text("Notes.", [cite("https://example.org/b", "Example B")]),
      ],
    };
    const { client } = scripted([errored], shaped);
    await expect(createBriefingGenerator(client, config)("Q?")).resolves.toBeDefined();
  });

  it("keeps at most 5 Summary Panels so the Briefing has at most 6 top-level Panels", async () => {
    const many = { ...shaped, parsed_output: { ...(shaped.parsed_output as object), summaries: Array.from({ length: 7 }, (_, i) => ({ slot: "center", title: `T${i}`, text: "x" })) } };
    const { client } = scripted([researched], many);
    const draft = await createBriefingGenerator(client, config)("Q?");
    expect(draft.panels).toHaveLength(6);
  });

  it.each([
    ["refusal", { stop_reason: "refusal", parsed_output: null }],
    ["truncated", { stop_reason: "max_tokens", parsed_output: null }],
    ["unparseable", { stop_reason: "end_turn", parsed_output: null }],
  ])("maps a failed shaping step to UpstreamError(%s)", async (reason, reply) => {
    const { client } = scripted([researched], reply);
    await expect(createBriefingGenerator(client, config)("Q?")).rejects.toMatchObject({ name: "UpstreamError", reason });
  });

  describe("Chart Panel", () => {
    it("adds a Chart Panel between the Summaries and the Sources when the model proposes one", async () => {
      const { client } = scripted([researched], withLayout({ chart: CHART }));
      const draft = await createBriefingGenerator(client, config)("Q?");

      expect(draft.panels.map((p) => p.content.type)).toEqual(["summary", "summary", "chart", "sources"]);
      expect(draft.panels[2]).toEqual({
        slot: "below",
        title: "Landings per year",
        content: { type: "chart", kind: "bar", xLabel: "Year", yLabel: "Landings", points: CHART.points },
      });
    });

    it("leaves the Chart out when the model returns null", async () => {
      const { client } = scripted([researched], shaped);
      const draft = await createBriefingGenerator(client, config)("Q?");
      expect(draft.panels.some((p) => p.content.type === "chart")).toBe(false);
    });

    it("drops a Chart with fewer than 2 usable points instead of failing the Briefing", async () => {
      const thin = { ...CHART, points: [{ label: "2023", value: 91 }, { label: "2024", value: Number.NaN }] };
      const { client } = scripted([researched], withLayout({ chart: thin }));
      const draft = await createBriefingGenerator(client, config)("Q?");
      expect(draft.panels.some((p) => p.content.type === "chart")).toBe(false);
    });

    it("makes room for the Chart by keeping at most 4 Summaries", async () => {
      const summaries = Array.from({ length: 5 }, (_, i) => ({ slot: "center", title: `T${i}`, text: "x" }));
      const { client } = scripted([researched], withLayout({ summaries, chart: CHART }));
      const draft = await createBriefingGenerator(client, config)("Q?");

      expect(draft.panels).toHaveLength(6);
      expect(draft.panels.map((p) => p.content.type)).toEqual(["summary", "summary", "summary", "summary", "chart", "sources"]);
    });

    it("tells the model to chart only numbers from the research notes", async () => {
      const { client, parseCalls } = scripted([researched], shaped);
      await createBriefingGenerator(client, config)("Q?");
      expect(String(parseCalls[0]!.system)).toMatch(/Chart/);
      expect(String(parseCalls[0]!.system)).toMatch(/only numbers (stated|that appear) in the research notes/i);
    });
    it("keeps a Chart in view: from a far Slot it swaps with a secondary Summary in an inner Slot", async () => {
      const summaries = [
        { slot: "center", title: "Main", text: "x" },
        { slot: "left", title: "Aspect", text: "y" },
        { slot: "right", title: "Other", text: "z" },
        { slot: "below", title: "More", text: "w" },
      ];
      const { client } = scripted([researched], withLayout({ summaries, chart: { ...CHART, slot: "farLeft" }, sources: { slot: "farRight", title: "S" } }));
      const draft = await createBriefingGenerator(client, config)("Q?");
      const slotOf = (type: string) => draft.panels.find((p) => p.content.type === type)?.slot;

      expect(slotOf("chart")).toBe("left");
      expect(draft.panels.find((p) => p.title === "Aspect")?.slot).toBe("farLeft");
    });

    it("moves a far Chart to a free inner Slot when there is one", async () => {
      const { client } = scripted([researched], withLayout({ chart: { ...CHART, slot: "farRight" } }));
      const draft = await createBriefingGenerator(client, config)("Q?");
      // Summaries use center + left, Sources right: below is free.
      expect(draft.panels.find((p) => p.content.type === "chart")?.slot).toBe("below");
    });
  });
  describe("Timeline Panel", () => {
    const TIMELINE = {
      slot: "right",
      title: "Road to the Moon",
      entries: [
        { date: "1969-07-20", label: "Apollo 11 lands" },
        { date: "1961-05-25", label: "Kennedy's speech" },
        { date: "July 1972", label: "Malformed date" },
        { date: "1968-12", label: "Apollo 8 orbits the Moon" },
      ],
    };

    it("adds a Timeline with its entries sorted and malformed dates dropped", async () => {
      const { client } = scripted([researched], withLayout({ timeline: TIMELINE, sources: { slot: "farRight", title: "S" } }));
      const draft = await createBriefingGenerator(client, config)("Q?");
      const timeline = draft.panels.find((p) => p.content.type === "timeline");

      expect(timeline).toEqual({
        slot: "right",
        title: "Road to the Moon",
        content: {
          type: "timeline",
          entries: [
            { date: "1961-05-25", label: "Kennedy's speech" },
            { date: "1968-12", label: "Apollo 8 orbits the Moon" },
            { date: "1969-07-20", label: "Apollo 11 lands" },
          ],
        },
      });
    });

    it("leaves the Timeline out when fewer than 2 entries are usable", async () => {
      const thin = { ...TIMELINE, entries: [{ date: "1969", label: "One" }, { date: "someday", label: "Two" }] };
      const { client } = scripted([researched], withLayout({ timeline: thin }));
      const draft = await createBriefingGenerator(client, config)("Q?");
      expect(draft.panels.some((p) => p.content.type === "timeline")).toBe(false);
    });

    it("with a Chart and a Timeline keeps at most 3 Summaries, and puts both visuals in inner Slots", async () => {
      const summaries = Array.from({ length: 5 }, (_, i) => ({ slot: ["center", "left", "right", "below", "farLeft"][i], title: `T${i}`, text: "x" }));
      const { client } = scripted(
        [researched],
        withLayout({ summaries, chart: { ...CHART, slot: "farLeft" }, timeline: { ...TIMELINE, slot: "farRight" }, sources: { slot: "below", title: "S" } }),
      );
      const draft = await createBriefingGenerator(client, config)("Q?");

      expect(draft.panels.map((p) => p.content.type)).toEqual(["summary", "summary", "summary", "chart", "timeline", "sources"]);
      const slotOf = (type: string) => draft.panels.find((p) => p.content.type === type)?.slot;
      expect(["left", "right", "below"]).toContain(slotOf("chart"));
      expect(["left", "right", "below"]).toContain(slotOf("timeline"));
    });

    it("tells the model when to use a Timeline", async () => {
      const { client, parseCalls } = scripted([researched], shaped);
      await createBriefingGenerator(client, config)("Q?");
      expect(String(parseCalls[0]!.system)).toMatch(/Timeline/);
      expect(String(parseCalls[0]!.system)).toMatch(/YYYY-MM-DD/);
    });
  });
  describe("sourcing", () => {
    it("drops a Summary that admits it isn't sourced, and keeps the rest", async () => {
      const summaries = [
        { slot: "center", title: "Main", text: "Boosters relight their engines." },
        { slot: "left", title: "Background", text: "Other rockets land too. These details were not checked against a source." },
      ];
      const { client } = scripted([researched], withLayout({ summaries }));
      const draft = await createBriefingGenerator(client, config)("Q?");
      expect(draft.panels.map((p) => p.title)).toEqual(["Main", "Where this comes from"]);
    });

    it("fails as unparseable when every Summary admits it isn't sourced", async () => {
      const summaries = [{ slot: "center", title: "Main", text: "This is unverified." }];
      const { client } = scripted([researched], withLayout({ summaries }));
      await expect(createBriefingGenerator(client, config)("Q?")).rejects.toMatchObject({ reason: "unparseable" });
    });

    it("puts the sourcing rules in the layout prompt", async () => {
      const { client, parseCalls } = scripted([researched], shaped);
      await createBriefingGenerator(client, config)("Q?");
      expect(String(parseCalls[0]!.system)).toContain(SOURCING_RULES);
    });
  });
});
