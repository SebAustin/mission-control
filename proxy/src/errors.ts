/** A failure talking to (or getting usable output from) the model. Its message is logged, never returned to clients. */
export class UpstreamError extends Error {
  constructor(
    readonly reason: "refusal" | "truncated" | "unparseable" | "unsourced" | "api_error",
    message: string,
  ) {
    super(message);
    this.name = "UpstreamError";
  }
}
