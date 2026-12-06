import { describe, expect, it } from "vitest";
import { compareTimelineDates, parseTimelineDate } from "../src/contract.js";

describe("timeline dates", () => {
  it.each([
    ["1969", [1969, 0, 0]],
    ["1969-07", [1969, 7, 0]],
    ["1969-07-20", [1969, 7, 20]],
    ["-0500", [-500, 0, 0]],
    ["-44-03-15", [-44, 3, 15]],
  ])("parses %s", (text, parts) => {
    expect(parseTimelineDate(text)).toEqual(parts);
  });

  it.each(["July 1969", "1969-13", "1969-02-30", "1969-7-20", "", "19690720", "1969-00"])("rejects %j", (text) => {
    expect(parseTimelineDate(text)).toBeNull();
  });

  it("orders by year, then month, then day, with a bare year first in its year", () => {
    const sorted = ["1969-07-20", "-0500", "1969", "1968-12", "1969-07"].sort(compareTimelineDates);
    expect(sorted).toEqual(["-0500", "1968-12", "1969", "1969-07", "1969-07-20"]);
  });
});
