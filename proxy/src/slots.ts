import type { Slot } from "./contract.js";

/** Order in which free Slots are handed out: inner positions first, then the far ones chained off them. */
export const SLOT_PREFERENCE: readonly Slot[] = ["center", "left", "right", "below", "farLeft", "farRight"];

/**
 * Makes the model's Slot choices valid: every top-level Panel gets its own Slot, and the center Slot is used.
 * Later duplicates move to the first free Slot in [SLOT_PREFERENCE]; choices are otherwise kept.
 */
export function assignSlots(requested: readonly Slot[]): Slot[] {
  if (requested.length > SLOT_PREFERENCE.length) {
    throw new Error(`Cannot place ${requested.length} Panels in ${SLOT_PREFERENCE.length} Slots`);
  }
  const wanted = requested.includes("center") ? [...requested] : ["center" as Slot, ...requested.slice(1)];
  const taken = new Set<Slot>();
  return wanted.map((slot) => {
    const chosen = taken.has(slot) ? SLOT_PREFERENCE.find((s) => !taken.has(s) && !wanted.includes(s)) ?? firstFree(taken) : slot;
    taken.add(chosen);
    return chosen;
  });
}

const firstFree = (taken: Set<Slot>): Slot => {
  const free = SLOT_PREFERENCE.find((s) => !taken.has(s));
  if (!free) throw new Error("No free Slot left");
  return free;
};
