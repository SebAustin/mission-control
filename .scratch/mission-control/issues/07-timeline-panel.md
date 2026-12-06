# 07: Timeline Panel

**What to build:** When a topic has a sequence of events, the Briefing can include a Timeline Panel showing dated events in order.

**Blocked by:** 05

**Status:** resolved

- [x] The Timeline Panel Type is in the contract (TypeScript + Kotlin): a list of date and label entries
- [x] The validator rejects timelines with fewer than 2 entries, and timelines whose entries are out of chronological order (fixture tests)
- [x] The Timeline renderer shows the events in order, readable at the default Panel size
- [x] The proxy prompt tells the model when to use a Timeline
- [x] In the emulator: a historical Question produces a Timeline Panel

**Done (2026-12-06):** Timeline content is `{entries: [{date, label}]}` with 2–12 entries. `date` is `YYYY`, `YYYY-MM` or `YYYY-MM-DD` (a leading `-` for BCE) and must be a real calendar date. Entries must be in non-decreasing chronological order; a bare year sorts before the months of that year. The rule is mirrored in `parseTimelineDate`/`compareTimelineDates` (TS) and `TimelineDate` (Kotlin), and both are tested. The proxy's layout step may add one Timeline, using only dated events stated in the notes. The proxy drops malformed entries and sorts the rest, and if fewer than 2 remain it leaves the Timeline out. Each Chart or Timeline replaces one Summary, and `keepVisualsInView` keeps both in inner Slots. The app shows events on a rail, with readable dates such as "20 Jul 1969" or "240 BCE".

Live checks: "What were the key milestones of the Apollo program?" produced an 11-event Timeline (1960 to Dec 1972) in the left Slot, and "Why is the sky blue?" correctly produced none. The emulator screenshot was taken with `pico-cli capture screenshot --text "turn left 30 degrees"`, since the left Slot is partly outside the default view. Tests: 86 proxy, 47 Kotlin.
