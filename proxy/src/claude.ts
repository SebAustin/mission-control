import type Anthropic from "@anthropic-ai/sdk";
import { betaZodOutputFormat } from "@anthropic-ai/sdk/helpers/beta/zod";
import { z } from "zod";
import { UpstreamError } from "./errors.js";
import type { SummaryDraft } from "./handler.js";

/** Only the slice of the SDK client this module uses, so tests can pass a fake. */
export interface ParseClient {
  beta: { messages: { parse: Anthropic["beta"]["messages"]["parse"] } };
}

export interface GeneratorConfig {
  model: string;
  effort: "low" | "medium" | "high";
}

const SummaryDraftSchema = z.object({
  title: z.string().describe("A short headline for the answer, at most 8 words."),
  text: z.string().describe("The answer in 2-4 plain sentences. No markdown, no lists."),
});

const SYSTEM_PROMPT = [
  "You are Mission Control, a spatial research assistant that answers a user's Question as a short briefing.",
  "Write in clear, neutral English for a general audience.",
  "Never include advertising, promotional language, or brand endorsements.",
  "Never describe or depict identifiable private individuals.",
  "If the Question is unsafe or inappropriate for a public audience, give a brief, polite answer that declines to go into detail.",
].join(" ");

export function createSummaryGenerator(client: ParseClient, config: GeneratorConfig) {
  return async (question: string): Promise<SummaryDraft> => {
    const response = await client.beta.messages.parse({
      model: config.model,
      max_tokens: 4000,
      betas: ["server-side-fallback-2026-07-01"],
      fallbacks: "default",
      output_config: { effort: config.effort, format: betaZodOutputFormat(SummaryDraftSchema) },
      system: SYSTEM_PROMPT,
      messages: [{ role: "user", content: `Question: ${question}` }],
    });

    if (response.stop_reason === "refusal") {
      throw new UpstreamError("refusal", "The model and its fallback declined the Question.");
    }
    if (response.stop_reason === "max_tokens") {
      throw new UpstreamError("truncated", "The model hit max_tokens before finishing.");
    }
    const draft = response.parsed_output;
    if (!draft) {
      throw new UpstreamError("unparseable", "The model's output didn't match the Summary schema.");
    }
    return { title: draft.title.trim(), text: draft.text.trim() };
  };
}
