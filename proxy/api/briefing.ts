import Anthropic from "@anthropic-ai/sdk";
import { randomUUID } from "node:crypto";
import { createSummaryGenerator } from "../src/claude.js";
import { readConfig } from "../src/config.js";
import { handleBriefingRequest } from "../src/handler.js";

/** Vercel Function: POST /api/briefing. Fails fast at cold start if the key or config is missing. */
const generateSummary = createSummaryGenerator(new Anthropic(), readConfig());

export async function POST(request: Request): Promise<Response> {
  return handleBriefingRequest(request, {
    generateSummary,
    newId: randomUUID,
    now: () => new Date(),
  });
}
