import { ExpandRequestSchema, PanelSchema, type Panel } from "./contract.js";
import type { ExpandDraft, ExpandInput } from "./expand.js";
import { UpstreamError } from "./errors.js";
import { RATE_LIMITED_MESSAGE, fail, json, readBody } from "./http.js";
import type { RateLimiter } from "./rateLimit.js";

/** An Expand request carries the parent Panel's text (up to 4,000 characters) and context titles. */
export const MAX_EXPAND_BODY_BYTES = 24 * 1024;

export interface ExpandDeps {
  expand: (input: ExpandInput) => Promise<ExpandDraft>;
  newId: () => string;
  rateLimiter: RateLimiter;
}

const INVALID_MESSAGE =
  "Send the Question, the parent Panel (depth 0 or 1, as text) and a panelCount leaving room for 2 more Panels.";

/** POST /api/expand → { ok, data: { panels } }: the children, linked to the parent one level deeper. */
export async function handleExpandRequest(request: Request, deps: ExpandDeps): Promise<Response> {
  if (request.method !== "POST") return fail(405, "invalid_request", "Use POST.");

  const body = await readBody(request, MAX_EXPAND_BODY_BYTES);
  if (body.kind === "too_large") return fail(413, "invalid_request", "The request is too large.");
  const parsed = body.kind === "ok" ? ExpandRequestSchema.safeParse(body.value) : undefined;
  if (!parsed?.success) return fail(400, "invalid_request", INVALID_MESSAGE);
  const { installId, panelCount, ...input } = parsed.data;

  // An Expand counts as one Briefing toward the daily limit (spec: "Limits & security").
  const rate = await deps.rateLimiter.consume(installId);
  if (!rate.allowed) return fail(429, "rate_limited", RATE_LIMITED_MESSAGE);

  try {
    const draft = await deps.expand(input);
    const panels: Panel[] = draft.children.map(({ title, content: { type, ...content } }) =>
      PanelSchema.parse({
        id: deps.newId(),
        type,
        title,
        slot: input.parent.slot,
        parentId: input.parent.id,
        depth: input.parent.depth + 1,
        closed: false,
        content,
      }),
    );
    return json(200, { ok: true, data: { panels } });
  } catch (error) {
    const reason = error instanceof UpstreamError ? error.reason : "unexpected";
    console.error(`[expand] upstream failure (${reason})`, error);
    return fail(502, "upstream_error", "The Panel couldn't be expanded. Please try again.");
  }
}
