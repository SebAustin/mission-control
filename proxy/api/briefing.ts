import Anthropic from "@anthropic-ai/sdk";
import { Redis } from "@upstash/redis";
import { randomUUID } from "node:crypto";
import { createBriefingGenerator } from "../src/claude.js";
import { readConfig } from "../src/config.js";
import { handleBriefingRequest } from "../src/handler.js";
import { createRateLimiter } from "../src/rateLimit.js";
import { createUpstashCounterStore } from "../src/upstashStore.js";

/**
 * Vercel Function: POST /api/briefing. Fails fast at cold start if the Anthropic key or config is missing.
 * The rate-limit store reads KV_REST_API_URL / KV_REST_API_TOKEN (set by the Upstash Marketplace integration).
 */
const now = () => new Date();
const generateBriefing = createBriefingGenerator(new Anthropic(), readConfig());
const rateLimiter = createRateLimiter(createUpstashCounterStore(Redis.fromEnv()), { now });

export async function POST(request: Request): Promise<Response> {
  return handleBriefingRequest(request, { generateBriefing, newId: randomUUID, now, rateLimiter });
}
