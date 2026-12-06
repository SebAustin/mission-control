# 07: Timeline Panel

**What to build:** When a topic has a sequence of events, the Briefing can include a Timeline Panel showing dated events in order.

**Blocked by:** 05

**Status:** ready-for-agent

- [ ] The Timeline Panel Type is in the contract (TypeScript + Kotlin): a list of date and label entries
- [ ] The validator rejects timelines with fewer than 2 entries, and timelines whose entries are out of chronological order (fixture tests)
- [ ] The Timeline renderer shows the events in order, readable at the default Panel size
- [ ] The proxy prompt tells the model when to use a Timeline
- [ ] In the emulator: a historical Question produces a Timeline Panel
