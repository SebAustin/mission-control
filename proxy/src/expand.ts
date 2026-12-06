import { betaZodOutputFormat } from "@anthropic-ai/sdk/helpers/beta/zod";
import { z } from "zod";
import { MAX_EXPAND_CHILDREN, type ExpandRequest } from "./contract.js";
import { UpstreamError } from "./errors.js";
import type { PanelDraft } from "./handler.js";
import {
  CONTENT_RULES,
  SOURCING_RULES,
  fallback,
  hasSourcingDisclaimer,
  numberedSources,
  research,
  type BriefingClient,
  type GeneratorConfig,
} from "./model.js";
import { CHART_FIELDS, TIMELINE_FIELDS, VISUAL_RULES, toChartContent, toTimelineContent } from "./visuals.js";

/** Web searches allowed while digging into one Panel (fewer than a Briefing: the scope is narrower). */
export const MAX_EXPAND_SEARCHES = 3;
/** Content children per Expand; a Sources child is added after them. */
const MAX_CONTENT_CHILDREN = MAX_EXPAND_CHILDREN - 1;

/** A child Panel as the expander proposes it; ids, parent link, depth and Slot are decided by the handler. */
export type ChildDraft = Omit<PanelDraft, "slot">;

export interface ExpandDraft {
  children: ChildDraft[];
}

export type ExpandInput = Pick<ExpandRequest, "question" | "parent" | "context">;

const RESEARCH_PROMPT = [
  "You are the research desk of Mission Control, a spatial research assistant.",
  "The user already has a Briefing for their Question and wants to dig deeper into one of its Panels.",
  `Research that Panel's topic with web search (between 1 and ${MAX_EXPAND_SEARCHES} searches), preferring reputable primary sources,`,
  "and write factual research notes of about 120-250 words that go beyond what the Panel already says.",
  "Don't repeat what the other Panels cover.",
  CONTENT_RULES,
].join(" ");

const SHAPE_PROMPT = [
  "You write the child Panels that open beneath a Panel the user chose to Expand in a Mission Control Briefing.",
  `From the research notes, write up to ${MAX_CONTENT_CHILDREN} Summary Panels with new detail, each on a distinct point.`,
  VISUAL_RULES,
  `A Chart or Timeline counts as one of the ${MAX_CONTENT_CHILDREN} children and is shown first.`,
  "Also give a short title for the Sources Panel, which will list the numbered sources.",
  "Titles: at most 8 words. Text: 2-4 plain sentences, no markdown, no lists, no citation markers.",
  SOURCING_RULES,
  CONTENT_RULES,
].join(" ");

const ExpandShapeSchema = z.object({
  summaries: z
    .array(z.object({ title: z.string().describe("Headline, at most 8 words."), text: z.string().describe("2-4 plain sentences.") }))
    .describe(`0 to ${MAX_CONTENT_CHILDREN} Summary Panels with new detail.`),
  chart: z.object(CHART_FIELDS).nullable().describe("A Chart Panel, or null."),
  timeline: z.object(TIMELINE_FIELDS).nullable().describe("A Timeline Panel, or null."),
  sourcesTitle: z.string().describe("Short title for the list of sources, at most 6 words."),
});

const researchPrompt = ({ question, parent, context }: ExpandInput): string =>
  [
    `Question: ${question}`,
    `Panel to expand (${parent.type}): ${parent.title}`,
    parent.text,
    context.length > 0 ? `Other Panels in the Briefing: ${context.join("; ")}` : "",
  ]
    .filter(Boolean)
    .join("\n\n");

/**
 * Expand (spec: "two operations"): research the chosen Panel's topic, then shape 1-2 content children and a
 * Sources child built from the citations. Same two-step pattern as a Briefing.
 */
export function createExpander(client: BriefingClient, config: GeneratorConfig) {
  return async (input: ExpandInput): Promise<ExpandDraft> => {
    const found = await research(client, config, {
      system: RESEARCH_PROMPT,
      prompt: researchPrompt(input),
      maxSearches: MAX_EXPAND_SEARCHES,
    });

    const response = await client.beta.messages.parse({
      model: config.model,
      max_tokens: 8000,
      ...fallback(),
      output_config: { effort: config.effort, format: betaZodOutputFormat(ExpandShapeSchema) },
      system: SHAPE_PROMPT,
      messages: [
        {
          role: "user",
          content: `${researchPrompt(input)}\n\nResearch notes:\n${found.notes}\n\nSources:\n${numberedSources(found)}`,
        },
      ],
    });
    if (response.stop_reason === "refusal") throw new UpstreamError("refusal", "The model and its fallback declined to Expand.");
    if (response.stop_reason === "max_tokens") throw new UpstreamError("truncated", "Expand shaping hit max_tokens.");
    const layout = response.parsed_output;
    if (!layout) throw new UpstreamError("unparseable", "The Expand layout didn't match its schema.");

    const chart = layout.chart ? toChartContent(layout.chart) : null;
    const timeline = layout.timeline ? toTimelineContent(layout.timeline) : null;
    const content: ChildDraft[] = [
      ...(chart && layout.chart ? [{ title: layout.chart.title.trim(), content: { type: "chart" as const, ...chart } }] : []),
      ...(timeline && layout.timeline ? [{ title: layout.timeline.title.trim(), content: { type: "timeline" as const, ...timeline } }] : []),
      ...layout.summaries
        .filter((s) => s.title.trim() && s.text.trim() && !hasSourcingDisclaimer(s.text))
        .map((s) => ({ title: s.title.trim(), content: { type: "summary" as const, text: s.text.trim() } })),
    ].slice(0, MAX_CONTENT_CHILDREN);
    if (content.length === 0) throw new UpstreamError("unparseable", "Expand produced no usable child Panel.");

    return {
      children: [...content, { title: layout.sourcesTitle.trim() || "Sources", content: { type: "sources", items: found.sources } }],
    };
  };
}
