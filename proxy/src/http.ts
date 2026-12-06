import type { ErrorCode } from "./contract.js";

/** Response helpers and a size-capped body reader shared by the proxy's endpoints. */

export const json = (status: number, body: unknown): Response =>
  new Response(JSON.stringify(body), {
    status,
    headers: { "content-type": "application/json; charset=utf-8", "cache-control": "no-store" },
  });

export const fail = (status: number, code: ErrorCode, message: string): Response =>
  json(status, { ok: false, error: { code, message } });

export type BodyResult = { kind: "ok"; value: unknown } | { kind: "too_large" } | { kind: "malformed" };

/** Reads at most [maxBytes] (checked on the bytes, not a client-supplied Content-Length), then parses JSON. */
export const readBody = async (request: Request, maxBytes: number): Promise<BodyResult> => {
  let text: string;
  try {
    const bytes = new Uint8Array(await request.arrayBuffer());
    if (bytes.byteLength > maxBytes) return { kind: "too_large" };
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

export const RATE_LIMITED_MESSAGE = "You've used today's Briefings. Come back tomorrow, or open History or a Sample Briefing.";
