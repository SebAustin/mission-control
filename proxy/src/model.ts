import type Anthropic from "@anthropic-ai/sdk";
import { MAX_SOURCES, type SourceItem } from "./contract.js";
import { UpstreamError } from "./errors.js";

/** Shared by Briefing generation and Expand: the SDK slice we use, config, content rules and the research step. */

type BetaMessages = Anthropic["beta"]["messages"];
type ContentBlock = Anthropic.Beta.Messages.BetaContentBlock;
type MessageParam = Anthropic.Beta.Messages.BetaMessageParam;

/** Only the slice of the SDK client these modules use, so tests can pass a fake. */
export interface BriefingClient {
  beta: { messages: { create: BetaMessages["create"]; parse: BetaMessages["parse"] } };
}

export interface GeneratorConfig {
  model: string;
  effort: "low" | "medium" | "high";
}

/** How many times a paused research turn is resumed before giving up. */
const MAX_CONTINUATIONS = 3;

/** Refusals are retried server-side on a fallback model before surfacing as stop_reason "refusal". */
export const fallback = (): { betas: Anthropic.Beta.AnthropicBeta[]; fallbacks: "default" } => ({
  betas: ["server-side-fallback-2026-07-01"],
  fallbacks: "default",
});

export const CONTENT_RULES = [
  "Write in clear, neutral English for a general public audience, whatever language the Question is in.",
  "No advertising, promotional language, product recommendations or brand endorsements.",
  "Do not name, describe or depict identifiable private individuals; public figures only when essential to the facts.",
  "If the Question is unsafe or inappropriate for a public audience, decline briefly and politely instead of answering.",
].join(" ");

/** Layout-step rules: Panels say only what the cited research supports, and never talk about their sourcing. */
export const SOURCING_RULES = [
  "Every sentence must be supported by the research notes; the Sources Panel lists exactly what they cite.",
  "Do not add facts from general knowledge. If the notes don't cover an aspect, leave that Panel out instead of filling it in.",
  "Never write remarks about sourcing or verification in Panel text (such as what was or wasn't checked or confirmed).",
].join(" ");

const DISCLAIMERS = [
  /\bnot (?:been )?(?:checked|verified|confirmed)\b/i,
  /\bunverified\b/i,
  /\bcould ?n(?:o|')t (?:be )?(?:checked|verified|confirmed)\b/i,
  /\b(?:sources|notes|research) (?:do not|don't|did not|didn't) (?:confirm|cover|mention|support)\b/i,
  /\bgeneral (?:background|knowledge)\b/i,
  /\bnot (?:in|from|covered by) the (?:listed |research )?(?:sources|notes)\b/i,
];

/** Whether Panel text admits to being unsourced; such Panels are dropped rather than shown. */
export const hasSourcingDisclaimer = (text: string): boolean => DISCLAIMERS.some((pattern) => pattern.test(text));

export interface Research {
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

/** Step 1 of generation: research with web search and return cited notes. Throws UpstreamError on failure. */
export async function research(
  client: BriefingClient,
  config: GeneratorConfig,
  request: { system: string; prompt: string; maxSearches: number },
): Promise<Research> {
  const messages: MessageParam[] = [{ role: "user", content: request.prompt }];
  const blocks: ContentBlock[] = [];

  for (let attempt = 0; attempt <= MAX_CONTINUATIONS; attempt++) {
    const response = await client.beta.messages.create({
      model: config.model,
      max_tokens: 16000,
      ...fallback(),
      output_config: { effort: config.effort },
      tools: [{ type: "web_search_20260209", name: "web_search", max_uses: request.maxSearches }],
      system: request.system,
      messages,
    });
    blocks.push(...response.content);

    switch (response.stop_reason) {
      case "refusal":
        throw new UpstreamError("refusal", "The model and its fallback declined the research request.");
      case "max_tokens":
        throw new UpstreamError("truncated", "Research hit max_tokens.");
      case "pause_turn":
        // The server-side search loop paused; send its turn back unchanged and the server resumes it.
        messages.splice(1, messages.length - 1, { role: "assistant", content: response.content });
        continue;
      default: {
        const notes = blocks.flatMap((b) => (b.type === "text" ? [b.text] : [])).join("").trim();
        const found = { notes, sources: collectSources(blocks) };
        if (found.sources.length === 0) {
          throw new UpstreamError("unsourced", "Research produced no web sources to cite.");
        }
        return found;
      }
    }
  }
  throw new UpstreamError("truncated", `Research was still paused after ${MAX_CONTINUATIONS} continuations.`);
}

/** The numbered source list both shaping steps show the model (titles only; URLs never pass through it). */
export const numberedSources = (found: Research): string =>
  found.sources.map((s, i) => `[${i + 1}] ${s.title}`).join("\n");
