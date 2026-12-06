import Anthropic from "@anthropic-ai/sdk";
import { Redis } from "@upstash/redis";
import { randomUUID } from "node:crypto";
import { readConfig } from "../src/config.js";
import { createExpander } from "../src/expand.js";
import { handleExpandRequest } from "../src/expandHandler.js";
import { createRateLimiter } from "../src/rateLimit.js";
import { createUpstashCounterStore } from "../src/upstashStore.js";

/** Vercel Function: POST /api/expand. Shares the daily limit with /api/briefing (same counter key). */
const expand = createExpander(new Anthropic(), readConfig());
const rateLimiter = createRateLimiter(createUpstashCounterStore(Redis.fromEnv()), { now: () => new Date() });

export async function POST(request: Request): Promise<Response> {
  return handleExpandRequest(request, { expand, newId: randomUUID, rateLimiter });
}
