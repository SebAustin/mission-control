import { readFileSync, readdirSync } from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { describe, expect, it } from "vitest";
import { BriefingSchema } from "../src/contract.js";

const fixturesDir = path.join(path.dirname(fileURLToPath(import.meta.url)), "../../contract/fixtures");
const load = (name: string): unknown => JSON.parse(readFileSync(path.join(fixturesDir, name), "utf8"));

describe("Briefing contract (shared fixtures)", () => {
  const fixtures = readdirSync(fixturesDir).filter((f) => f.endsWith(".json"));

  it("has at least one valid and one invalid fixture", () => {
    expect(fixtures.some((f) => f.startsWith("valid-"))).toBe(true);
    expect(fixtures.some((f) => f.startsWith("invalid-"))).toBe(true);
  });

  for (const name of fixtures) {
    const shouldPass = name.startsWith("valid-");
    it(`${shouldPass ? "accepts" : "rejects"} ${name}`, () => {
      expect(BriefingSchema.safeParse(load(name)).success).toBe(shouldPass);
    });
  }
});
