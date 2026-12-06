# 10: Expand: child Panels stacked beneath the parent

**What to build:** Every Panel has an Expand action. Expand sends a follow-up scoped to that Panel, and the resulting child Panels stack in a column directly beneath their parent. Children can't go deeper than 2 levels, and a Briefing can't exceed 12 Panels. When a limit is reached, Expand is disabled with a short explanation. Children are saved in History with their parent links.

**Blocked by:** 05, 09

**Status:** ready-for-agent

- [ ] The proxy's Expand operation takes the Briefing context and the parent Panel, and returns child Panels that match the contract (counts as one request toward the rate limit)
- [ ] The layout planner places the first child at the bottom of the parent and each next child at the bottom of the previous child (unit tested)
- [ ] Depth-2 and 12-Panel caps are enforced: Expand is disabled with an explanation, and the planner/validator rejects payloads that would exceed the caps (fixture tests)
- [ ] Children are saved with `parentId` and `depth`, and reopen from History in the same column
- [ ] In the emulator: Expanding a Summary opens 2–3 children beside it
