import { describe, expect, it } from "vitest";
import { assignSlots, SLOT_PREFERENCE } from "../src/slots.js";

describe("assignSlots", () => {
  it("keeps the model's Slots when they are all different", () => {
    expect(assignSlots(["center", "farRight", "left"])).toEqual(["center", "farRight", "left"]);
  });

  it("moves a repeated Slot to the first free one, in preference order", () => {
    expect(assignSlots(["center", "center", "left", "left"])).toEqual(["center", "right", "left", "below"]);
  });

  it("gives the first Panel the center Slot when nobody chose it", () => {
    // A Briefing should always have something directly above the Question Bar.
    expect(assignSlots(["left", "right"])).toEqual(["center", "right"]);
  });

  it("prefers the inner Slots before the far ones", () => {
    expect(SLOT_PREFERENCE).toEqual(["center", "left", "right", "below", "farLeft", "farRight"]);
  });

  it("fails loudly with more Panels than Slots", () => {
    expect(() => assignSlots(["center", "left", "right", "below", "farLeft", "farRight", "center"])).toThrow();
  });
});
