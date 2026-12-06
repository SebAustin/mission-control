import { describe, expect, it } from "vitest";
import { hasSourcingDisclaimer, SOURCING_RULES } from "../src/model.js";

describe("sourcing disclaimers", () => {
  it.each([
    "These details are general background that was not checked against a source.",
    "Some details here, such as the sample weight, were not checked against the listed sources.",
    "This could not be verified from the research notes.",
    "This is unverified.",
    "The sources do not confirm this figure.",
    "Note: this comes from general knowledge rather than the sources.",
  ])("flags %j", (text) => {
    expect(hasSourcingDisclaimer(text)).toBe(true);
  });

  it.each([
    "Mars looks red because its dust contains iron oxide.",
    "The burn is timed so speed reaches zero at touchdown.",
    "A 2025 study verified the result in the lab.",
    "Scientists checked the dust against lab samples.",
  ])("leaves ordinary text alone: %j", (text) => {
    expect(hasSourcingDisclaimer(text)).toBe(false);
  });

  it("tells the model to stay within the notes and never to write about sourcing", () => {
    expect(SOURCING_RULES).toMatch(/supported by the research notes/);
    expect(SOURCING_RULES).toMatch(/leave that Panel out/i);
    expect(SOURCING_RULES).toMatch(/never .*(sourcing|verification)/i);
  });
});
