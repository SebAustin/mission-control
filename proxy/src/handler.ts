import { BriefingRequestSchema, BriefingSchema, type Briefing, type ErrorCode } from "./contract.js";
import { UpstreamError } from "./errors.js";
import type { RateLimiter } from "./rateLimit.js";

/** Largest request body accepted; a valid request is well under 1 KB. */
export const MAX_BODY_BYTES = 8 * 1024;

export interface SummaryDraft {
  title: string;
  text: string;
}

export interface HandlerDeps {
  generateSummary: (question: string) => Promise<SummaryDraft>;
  newId: () => string;
  now: () => Date;
  rateLimiter: RateLimiter;
}

const json = (status: number, body: unknown): Response =>
  new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" },
  });

const fail = (status: number, code: ErrorCode, message: string): Response =>
  json(status, { ok: false, error: { code, message } });

type BodyResult = { kind: "ok"; value: unknown } | { kind: "too_large" } | { kind: "malformed" };

/** Reads at most MAX_BODY_BYTES (checked on the bytes, not a client-supplied Content-Length), then parses JSON. */
const readBody = async (request: Request): Promise<BodyResult> => {
  let text: string;
  try {
    const bytes = new Uint8Array(await request.arrayBuffer());
    if (bytes.byteLength > MAX_BODY_BYTES) return { kind: "too_large" };
    text = new TextDecoder("utf-8", { fatal: true }).decode(bytes);
  } catch {
    return { kind: "malformed" };
  }
  try {
    return { kind: "ok", value: JSON.parse(text) };
  } catch {
    return { kind: "malformed" };
  }
};

const INVALID_MESSAGE = "Send a JSON body with a 1–500 character question and a UUID installId.";

/** Builds the Briefing around the model's draft; ids, Slot and timestamps are decided here, not by the model. */
const buildBriefing = (question: string, draft: SummaryDraft, deps: HandlerDeps): Briefing =>
  BriefingSchema.parse({
    id: deps.newId(),
    question,
    createdAt: deps.now().toISOString(),
    isSample: false,
    panels: [
      {
        id: deps.newId(),
        type: "summary",
        title: draft.title,
        slot: "center",
        parentId: null,
        depth: 0,
        closed: false,
        content: { text: draft.text },
      },
    ],
  });

export async function handleBriefingRequest(request: Request, deps: HandlerDeps): Promise<Response> {
  if (request.method !== "POST") {
    return fail(405, "invalid_request", "Use POST.");
  }

  const body = await readBody(request);
  if (body.kind === "too_large") {
    return fail(413, "invalid_request", "The request is too large.");
  }
  const parsed = body.kind === "ok" ? BriefingRequestSchema.safeParse(body.value) : undefined;
  if (!parsed?.success) {
    return fail(400, "invalid_request", INVALID_MESSAGE);
  }

  // Counted after validation (bad requests are free) and before Claude is called (refusals cost nothing).
  const rate = await deps.rateLimiter.consume(parsed.data.installId);
  if (!rate.allowed) {
    return fail(429, "rate_limited", "You've used today's Briefings. Come back tomorrow, or open History or a Sample Briefing.");
  }

  try {
    const draft = await deps.generateSummary(parsed.data.question);
    return json(200, { ok: true, data: { briefing: buildBriefing(parsed.data.question, draft, deps) } });
  } catch (error) {
    const reason = error instanceof UpstreamError ? error.reason : "unexpected";
    console.error(`[briefing] upstream failure (${reason})`, error);
    return fail(502, "upstream_error", "The Briefing couldn't be prepared. Please try again.");
  }
}
