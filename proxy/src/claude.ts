import type Anthropic from "@anthropic-ai/sdk";
import { betaZodOutputFormat } from "@anthropic-ai/sdk/helpers/beta/zod";
import { z } from "zod";
import {
  ChartKindSchema,
  MAX_AXIS_LABEL,
  MAX_CHART_POINTS,
  MAX_POINT_LABEL,
  MAX_SOURCES,
  MAX_TOP_LEVEL_PANELS,
  MAX_TIMELINE_ENTRIES,
  MAX_TIMELINE_LABEL,
  MIN_CHART_POINTS,
  MIN_TIMELINE_ENTRIES,
  SlotSchema,
  compareTimelineDates,
  parseTimelineDate,
  type ChartContent,
  type TimelineContent,
  type SourceItem,
} from "./contract.js";
import { UpstreamError } from "./errors.js";
import type { BriefingDraft, PanelDraft } from "./handler.js";

type BetaMessages = Anthropic["beta"]["messages"];
type ContentBlock = Anthropic.Beta.Messages.BetaContentBlock;
type MessageParam = Anthropic.Beta.Messages.BetaMessageParam;

/** Only the slice of the SDK client this module uses, so tests can pass a fake. */
export interface BriefingClient {
  beta: { messages: { create: BetaMessages["create"]; parse: BetaMessages["parse"] } };
}

export interface GeneratorConfig {
  model: string;
  effort: "low" | "medium" | "high";
}

/** Web searches allowed while researching one Question. */
export const MAX_SEARCHES = 4;
/** How many times a paused research turn is resumed before giving up. */
const MAX_CONTINUATIONS = 3;
/** Summary Panels per Briefing; the Sources Panel (and a Chart, if any) take the remaining top-level Slots. */
const MAX_SUMMARIES = MAX_TOP_LEVEL_PANELS - 1;

type ProposedChart = NonNullable<z.infer<typeof ShapeSchema>["chart"]>;

/**
 * Turns the model's proposed chart into contract-valid content, or null when too little of it is usable:
 * non-finite values and blank labels are dropped, labels are shortened, and at most MAX_CHART_POINTS are kept.
 */
const toChartContent = (chart: ProposedChart): ChartContent | null => {
  const points = chart.points
    .filter((p) => Number.isFinite(p.value) && p.label.trim().length > 0)
    .slice(0, MAX_CHART_POINTS)
    .map((p) => ({ label: p.label.trim().slice(0, MAX_POINT_LABEL), value: p.value }));
  const xLabel = chart.xLabel.trim().slice(0, MAX_AXIS_LABEL);
  const yLabel = chart.yLabel.trim().slice(0, MAX_AXIS_LABEL);
  if (points.length < MIN_CHART_POINTS || !xLabel || !yLabel || !chart.title.trim()) return null;
  return { kind: chart.kind, xLabel, yLabel, points };
};

/** Refusals on either step are retried server-side on a fallback model before surfacing as stop_reason "refusal". */
const fallback = (): { betas: Anthropic.Beta.AnthropicBeta[]; fallbacks: "default" } => ({
  betas: ["server-side-fallback-2026-07-01"],
  fallbacks: "default",
});

const CONTENT_RULES = [
  "Write in clear, neutral English for a general public audience, whatever language the Question is in.",
  "No advertising, promotional language, product recommendations or brand endorsements.",
  "Do not name, describe or depict identifiable private individuals; public figures only when essential to the facts.",
  "If the Question is unsafe or inappropriate for a public audience, decline briefly and politely instead of answering.",
].join(" ");

const RESEARCH_PROMPT = [
  "You are the research desk of Mission Control, a spatial research assistant.",
  `Research the user's Question with web search (between 1 and ${MAX_SEARCHES} searches), preferring reputable primary sources.`,
  "Then write factual research notes of about 150-300 words that answer the Question and cover its main aspects.",
  CONTENT_RULES,
].join(" ");

const SHAPE_PROMPT = [
  "You lay out Mission Control Briefings: answers shown as Panels arranged around the user's Question Bar in a headset.",
  "Slots: center (above the Question Bar, for the main answer), left, right, below, farLeft (beyond left), farRight (beyond right).",
  `From the research notes, write 1 to ${MAX_SUMMARIES} Summary Panels: the first answers the Question directly and goes in center;`,
  "add more only for genuinely distinct aspects worth comparing side by side, each in its own Slot.",
  "Also choose a Slot and a short title for the Sources Panel, which will list the numbered sources.",
  `If the notes contain at least ${MIN_CHART_POINTS} comparable numbers in the same unit (amounts over time, sizes of things),`,
  `add one Chart Panel: a bar chart to compare categories or a line chart for a trend over time, ${MIN_CHART_POINTS}-${MAX_CHART_POINTS} points,`,
  "short point labels, axis labels that name the unit (for example \"Population (millions)\").",
  "Use only numbers stated in the research notes; never estimate or invent values. Otherwise set chart to null.",
  `If the notes describe at least ${MIN_TIMELINE_ENTRIES} dated events in a sequence (a history, a mission, a series of releases),`,
  `add one Timeline Panel of ${MIN_TIMELINE_ENTRIES}-${MAX_TIMELINE_ENTRIES} events in chronological order, each with a short label and a date`,
  "written as YYYY, YYYY-MM or YYYY-MM-DD (a leading minus sign for years BCE, for example -0500).",
  "Use only events and dates stated in the research notes. Otherwise set timeline to null.",
  "Each Chart or Timeline replaces one Summary Panel. Put Charts and Timelines in inner Slots (left, right or below)",
  "so they are in view; the far Slots suit the Sources and secondary aspects.",
  "Use each Slot at most once. Titles: at most 8 words. Text: 2-4 plain sentences, no markdown, no lists, no citation markers.",
  "Use only facts from the research notes.",
  CONTENT_RULES,
].join(" ");

const ShapeSchema = z.object({
  summaries: z
    .array(
      z.object({
        slot: SlotSchema.describe("Where this Panel goes; the first Summary goes in center."),
        title: z.string().describe("Headline, at most 8 words."),
        text: z.string().describe("2-4 plain sentences."),
      }),
    )
    .describe(`1 to ${MAX_SUMMARIES} Summary Panels, the main answer first.`),
  sources: z.object({
    slot: SlotSchema.describe("Where the Sources Panel goes."),
    title: z.string().describe("Short title for the list of sources, at most 6 words."),
  }),
  chart: z
    .object({
      slot: SlotSchema.describe("Where the Chart Panel goes."),
      title: z.string().describe("What the chart shows, at most 8 words."),
      kind: ChartKindSchema.describe("bar to compare categories, line for a trend over time."),
      xLabel: z.string().describe("Horizontal axis label."),
      yLabel: z.string().describe("Vertical axis label, including the unit."),
      points: z.array(z.object({ label: z.string(), value: z.number() })).describe("In display order."),
    })
    .nullable()
    .describe("A Chart Panel, or null when the notes have no comparable numbers."),
  timeline: z
    .object({
      slot: SlotSchema.describe("Where the Timeline Panel goes."),
      title: z.string().describe("What the timeline covers, at most 8 words."),
      entries: z
        .array(
          z.object({
            date: z.string().describe("YYYY, YYYY-MM or YYYY-MM-DD; leading minus for BCE."),
            label: z.string().describe("What happened, at most 15 words."),
          }),
        )
        .describe("In chronological order."),
    })
    .nullable()
    .describe("A Timeline Panel, or null when the notes have no dated sequence of events."),
});

/** Slots in the default field of view beside the Question Bar (center is kept for the main answer). */
const INNER_SLOTS = ["left", "right", "below"] as const;

const isInner = (slot: string): boolean => (INNER_SLOTS as readonly string[]).includes(slot);
const isVisual = (p: PanelDraft): boolean => p.content.type === "chart" || p.content.type === "timeline";

/**
 * Charts and Timelines are the most visual Panels, so they must open in view. Each one the model put elsewhere
 * moves to a free inner Slot, or swaps with the first secondary Summary in one. Returns new Panel objects.
 */
const keepVisualsInView = (panels: PanelDraft[]): PanelDraft[] =>
  panels.reduce((acc, panel, index) => {
    if (!isVisual(panel) || isInner(acc[index]!.slot)) return acc;
    const current = acc[index]!;
    const used = new Set(acc.map((p) => p.slot));
    const free = INNER_SLOTS.find((s) => !used.has(s));
    if (free) return acc.map((p, i) => (i === index ? { ...p, slot: free } : p));

    const swapAt = acc.findIndex((p, i) => i > 0 && p.content.type === "summary" && isInner(p.slot));
    if (swapAt < 0) return acc;
    const target = acc[swapAt]!.slot;
    return acc.map((p, i) => (i === index ? { ...p, slot: target } : i === swapAt ? { ...p, slot: current.slot } : p));
  }, panels);

type ProposedTimeline = NonNullable<z.infer<typeof ShapeSchema>["timeline"]>;

/**
 * Turns the model's proposed timeline into contract-valid content, or null when fewer than 2 entries are usable:
 * entries with malformed dates or blank labels are dropped, the rest sorted chronologically (stable) and capped.
 */
const toTimelineContent = (timeline: ProposedTimeline): TimelineContent | null => {
  const entries = timeline.entries
    .map((e) => ({ date: e.date.trim(), label: e.label.trim().slice(0, MAX_TIMELINE_LABEL) }))
    .filter((e) => parseTimelineDate(e.date) !== null && e.label.length > 0)
    .sort((a, b) => compareTimelineDates(a.date, b.date))
    .slice(0, MAX_TIMELINE_ENTRIES);
  if (entries.length < MIN_TIMELINE_ENTRIES || !timeline.title.trim()) return null;
  return { entries };
};

interface Research {
  notes: string;
  sources: SourceItem[];
}

const publisherOf = (url: string): string | null => {
  try {
    return new URL(url).hostname.replace(/^www\./, "") || null;
  } catch {
    return null;
  }
};

const addSource = (into: Map<string, SourceItem>, url: string, title: string | null) => {
  if (into.has(url) || !/^https?:\/\//.test(url)) return;
  into.set(url, { title: (title ?? "").trim() || (publisherOf(url) ?? url), url, publisher: publisherOf(url) });
};

/** Sources the notes actually cite, in order; if nothing was cited, the pages the search returned. */
const collectSources = (blocks: ContentBlock[]): SourceItem[] => {
  const cited = new Map<string, SourceItem>();
  const searched = new Map<string, SourceItem>();
  for (const block of blocks) {
    if (block.type === "text") {
      for (const c of block.citations ?? []) {
        if (c.type === "web_search_result_location") addSource(cited, c.url, c.title);
      }
    } else if (block.type === "web_search_tool_result" && Array.isArray(block.content)) {
      // A failed search returns an error object instead of a list; it simply contributes nothing.
      for (const r of block.content) addSource(searched, r.url, r.title);
    }
  }
  return [...(cited.size > 0 ? cited : searched).values()].slice(0, MAX_SOURCES);
};

async function research(client: BriefingClient, config: GeneratorConfig, question: string): Promise<Research> {
  const messages: MessageParam[] = [{ role: "user", content: `Question: ${question}` }];
  const blocks: ContentBlock[] = [];

  for (let attempt = 0; attempt <= MAX_CONTINUATIONS; attempt++) {
    const response = await client.beta.messages.create({
      model: config.model,
      max_tokens: 16000,
      ...fallback(),
      output_config: { effort: config.effort },
      tools: [{ type: "web_search_20260209", name: "web_search", max_uses: MAX_SEARCHES }],
      system: RESEARCH_PROMPT,
      messages,
    });
    blocks.push(...response.content);

    switch (response.stop_reason) {
      case "refusal":
        throw new UpstreamError("refusal", "The model and its fallback declined to research the Question.");
      case "max_tokens":
        throw new UpstreamError("truncated", "Research hit max_tokens.");
      case "pause_turn":
        // The server-side search loop paused; send its turn back unchanged and the server resumes it.
        messages.splice(1, messages.length - 1, { role: "assistant", content: response.content });
        continue;
      default: {
        const notes = blocks.flatMap((b) => (b.type === "text" ? [b.text] : [])).join("").trim();
        return { notes, sources: collectSources(blocks) };
      }
    }
  }
  throw new UpstreamError("truncated", `Research was still paused after ${MAX_CONTINUATIONS} continuations.`);
}

async function shape(client: BriefingClient, config: GeneratorConfig, question: string, found: Research) {
  const sourceList = found.sources.map((s, i) => `[${i + 1}] ${s.title}`).join("\n");
  const response = await client.beta.messages.parse({
    model: config.model,
    max_tokens: 8000,
    ...fallback(),
    output_config: { effort: config.effort, format: betaZodOutputFormat(ShapeSchema) },
    system: SHAPE_PROMPT,
    messages: [
      {
        role: "user",
        content: `Question: ${question}\n\nResearch notes:\n${found.notes}\n\nSources:\n${sourceList}`,
      },
    ],
  });

  if (response.stop_reason === "refusal") {
    throw new UpstreamError("refusal", "The model and its fallback declined to lay out the Briefing.");
  }
  if (response.stop_reason === "max_tokens") {
    throw new UpstreamError("truncated", "Shaping hit max_tokens.");
  }
  const layout = response.parsed_output;
  if (!layout || layout.summaries.length === 0) {
    throw new UpstreamError("unparseable", "The model's layout didn't match the Briefing schema.");
  }
  return layout;
}

/**
 * Two-step generation (spec, "Model & generation"): citations and structured output can't share a request,
 * so step 1 researches with web search and step 2 shapes the notes into Panels. The Sources Panel is built
 * here from the citations; the model only picks its Slot and title, so it can't invent a URL.
 */
export function createBriefingGenerator(client: BriefingClient, config: GeneratorConfig) {
  return async (question: string): Promise<BriefingDraft> => {
    const found = await research(client, config, question);
    if (found.sources.length === 0) {
      throw new UpstreamError("unsourced", "Research produced no web sources to cite.");
    }
    const layout = await shape(client, config, question, found);

    const chart = layout.chart ? toChartContent(layout.chart) : null;
    const timeline = layout.timeline ? toTimelineContent(layout.timeline) : null;
    const summaryLimit = MAX_SUMMARIES - (chart ? 1 : 0) - (timeline ? 1 : 0);
    const summaries: PanelDraft[] = layout.summaries.slice(0, summaryLimit).map((s) => ({
      slot: s.slot,
      title: s.title.trim(),
      content: { type: "summary", text: s.text.trim() },
    }));
    const sources: PanelDraft = {
      slot: layout.sources.slot,
      title: layout.sources.title.trim(),
      content: { type: "sources", items: found.sources },
    };
    const charts: PanelDraft[] =
      chart && layout.chart ? [{ slot: layout.chart.slot, title: layout.chart.title.trim(), content: { type: "chart", ...chart } }] : [];
    const timelines: PanelDraft[] =
      timeline && layout.timeline ? [{ slot: layout.timeline.slot, title: layout.timeline.title.trim(), content: { type: "timeline", ...timeline } }] : [];
    return { panels: keepVisualsInView([...summaries, ...charts, ...timelines, sources]) };
  };
}
