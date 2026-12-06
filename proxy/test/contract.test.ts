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

describe("bundled Sample Briefings", () => {
  const samplesDir = path.join(path.dirname(fileURLToPath(import.meta.url)), "../../app/app/src/main/assets/samples");
  for (const name of readdirSync(samplesDir).filter((f) => f.endsWith(".json"))) {
    it(`${name} passes the Briefing contract and is marked as a Sample`, () => {
      const parsed = BriefingSchema.safeParse(JSON.parse(readFileSync(path.join(samplesDir, name), "utf8")));
      expect(parsed.error?.issues ?? []).toEqual([]);
      expect(parsed.data?.isSample).toBe(true);
    });
  }
});

describe("Briefing contract rules", () => {
  const valid = load("valid-summary-and-sources-briefing.json") as { panels: Record<string, unknown>[] };
  const issues = (name: string) =>
    BriefingSchema.safeParse(load(name)).error?.issues.map((i) => i.message).join(" | ") ?? "";

  it("rejects each invalid fixture for its own reason", () => {
    expect(issues("invalid-duplicate-slot.json")).toContain("share a Slot");
    expect(issues("invalid-single-top-level-panel.json")).toContain("top-level Panels");
    expect(issues("invalid-sources-bad-url.json")).toMatch(/url|URL/);
    expect(issues("invalid-sources-empty.json")).toMatch(/>=1|at least|too small|Too small/i);
    expect(issues("invalid-chart-one-point.json")).toMatch(/>=2|too small|Too small/i);
    expect(issues("invalid-chart-string-value.json")).toMatch(/number/i);
    expect(issues("invalid-chart-unknown-kind.json")).toMatch(/bar|line|option/i);
    expect(issues("invalid-timeline-one-entry.json")).toMatch(/>=2|too small|Too small/i);
    expect(issues("invalid-timeline-out-of-order.json")).toContain("chronological order");
    expect(issues("invalid-timeline-bad-date.json")).toContain("YYYY-MM-DD");
    expect(issues("invalid-child-too-deep.json")).toMatch(/<=2|too big|Too big/i);
    expect(issues("invalid-child-orphan.json")).toContain("parent");
    expect(issues("invalid-child-wrong-depth.json")).toContain("one level deeper");
    expect(issues("invalid-thirteen-panels.json")).toMatch(/<=12|too big|Too big/i);
  });

  it("allows at most 6 top-level Panels", () => {
    const slots = ["center", "left", "right", "farLeft", "farRight", "below", "center"];
    const panels = slots.map((slot, i) => ({ ...valid.panels[0], id: `p${i}`, slot }));
    expect(BriefingSchema.safeParse({ ...valid, panels: panels.slice(0, 6) }).success).toBe(true);
    expect(BriefingSchema.safeParse({ ...valid, panels }).success).toBe(false);
  });
});
