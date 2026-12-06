import { betaZodOutputFormat } from "@anthropic-ai/sdk/helpers/beta/zod";
import { z } from "zod";
import { MAX_TOP_LEVEL_PANELS, SlotSchema } from "./contract.js";
import { UpstreamError } from "./errors.js";
import type { BriefingDraft, PanelDraft } from "./handler.js";
import {
  CONTENT_RULES,
  SOURCING_RULES,
  fallback,
  hasSourcingDisclaimer,
  numberedSources,
  research,
  type BriefingClient,
  type GeneratorConfig,
  type Research,
} from "./model.js";
import { CHART_FIELDS, TIMELINE_FIELDS, VISUAL_RULES, toChartContent, toTimelineContent } from "./visuals.js";

export type { BriefingClient, GeneratorConfig } from "./model.js";

/** Web searches allowed while researching one Question. */
export const MAX_SEARCHES = 4;
/** Summary Panels per Briefing; the Sources Panel (and a Chart or Timeline, if any) take the remaining Slots. */
const MAX_SUMMARIES = MAX_TOP_LEVEL_PANELS - 1;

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
  VISUAL_RULES,
  "Each Chart or Timeline replaces one Summary Panel. Put Charts and Timelines in inner Slots (left, right or below)",
  "so they are in view; the far Slots suit the Sources and secondary aspects.",
  "Use each Slot at most once. Titles: at most 8 words. Text: 2-4 plain sentences, no markdown, no lists, no citation markers.",
  SOURCING_RULES,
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
    .object({ slot: SlotSchema.describe("Where the Chart Panel goes."), ...CHART_FIELDS })
    .nullable()
    .describe("A Chart Panel, or null when the notes have no comparable numbers."),
  timeline: z
    .object({ slot: SlotSchema.describe("Where the Timeline Panel goes."), ...TIMELINE_FIELDS })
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

async function shape(client: BriefingClient, config: GeneratorConfig, question: string, found: Research) {
  const response = await client.beta.messages.parse({
    model: config.model,
    max_tokens: 8000,
    ...fallback(),
    output_config: { effort: config.effort, format: betaZodOutputFormat(ShapeSchema) },
    system: SHAPE_PROMPT,
    messages: [
      {
        role: "user",
        content: `Question: ${question}\n\nResearch notes:\n${found.notes}\n\nSources:\n${numberedSources(found)}`,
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
    const found = await research(client, config, {
      system: RESEARCH_PROMPT,
      prompt: `Question: ${question}`,
      maxSearches: MAX_SEARCHES,
    });
    const layout = await shape(client, config, question, found);
    const sourced = layout.summaries.filter((s) => !hasSourcingDisclaimer(s.text));
    if (sourced.length === 0) {
      throw new UpstreamError("unparseable", "Every Summary admitted to being unsourced.");
    }

    const chart = layout.chart ? toChartContent(layout.chart) : null;
    const timeline = layout.timeline ? toTimelineContent(layout.timeline) : null;
    const summaryLimit = MAX_SUMMARIES - (chart ? 1 : 0) - (timeline ? 1 : 0);
    const summaries: PanelDraft[] = sourced.slice(0, summaryLimit).map((s) => ({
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
