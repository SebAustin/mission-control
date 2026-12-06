import { BriefingRequestSchema, BriefingSchema, type Briefing, type ErrorCode } from "./contract.js";
import { UpstreamError } from "./errors.js";

export interface SummaryDraft {
  title: string;
  text: string;
}

export interface HandlerDeps {
  generateSummary: (question: string) => Promise<SummaryDraft>;
  newId: () => string;
  now: () => Date;
}

const json = (status: number, body: unknown): Response =>
  new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" },
  });

const fail = (status: number, code: ErrorCode, message: string): Response =>
  json(status, { ok: false, error: { code, message } });

const readBody = async (request: Request): Promise<unknown> => {
  try {
    return await request.json();
  } catch {
    return undefined;
  }
};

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

  const parsed = BriefingRequestSchema.safeParse(await readBody(request));
  if (!parsed.success) {
    return fail(400, "invalid_request", "Send a JSON body with a 1–500 character question and a UUID installId.");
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
