# 10: Expand: child Panels stacked beneath the parent

**What to build:** Every Panel has an Expand action. Expand sends a follow-up scoped to that Panel, and the resulting child Panels stack in a column directly beneath their parent. Children can't go deeper than 2 levels, and a Briefing can't exceed 12 Panels. When a limit is reached, Expand is disabled with a short explanation. Children are saved in History with their parent links.

**Blocked by:** 05, 09

**Status:** resolved

- [x] The proxy's Expand operation takes the Briefing context and the parent Panel, and returns child Panels that match the contract (counts as one request toward the rate limit)
- [x] The layout planner places the first child at the bottom of the parent and each next child at the bottom of the previous child (unit tested)
- [x] Depth-2 and 12-Panel caps are enforced: Expand is disabled with an explanation, and the planner/validator rejects payloads that would exceed the caps (fixture tests)
- [x] Children are saved with `parentId` and `depth`, and reopen from History in the same column
- [x] In the emulator: Expanding a Summary opens 2–3 children beside it

**Done (2026-12-06):** The proxy has a new endpoint, `POST /api/expand`. It takes the Question, the parent Panel as plain text (id, type, Slot, depth 0–1), the other Panels' titles and a `panelCount` that leaves room for 2 more. It researches with web search (`max_uses` 3) and returns 1–2 content children (Summary, Chart or Timeline), plus a Sources child built from the citations. The proxy sets `parentId`, `depth` and the parent's Slot, and each Expand counts as one request toward the daily limit. The contract now requires children to point at a Panel in the Briefing exactly one level deeper; both sides enforce this, and the Kotlin validator also drops descendants of a dropped Panel. The proxy's shared code moved into `model.ts` (research, sources), `visuals.ts` (Chart and Timeline) and `http.ts`.

In the app, every Panel has Expand. It shows "Deepest level" at depth 2 or "Briefing full (12 Panels)" once a Briefing has more than 10 Panels, and it is disabled while another request runs. A failed Expand keeps the scene and leaves a one-line notice on the Question Bar. Expanded Briefings are saved with their parent links.

Layout decision: each top-level Panel has one column holding all its descendants, in the order they were added. The first opens next to the Panel and each next one next to the previous, so a grandchild never collides with a sibling (windows can't be moved after they open). The center Panel's column grows upward, because the Question Bar sits beneath it; I caught this in the emulator. Windows open in waves 700 ms apart, each after its anchor.

Verified: a live Expand of the rockets Summary returned 3 children in 24 s. In the emulator, Expand opened them, and reopening from History rebuilt the same column above the center Panel. Tests: 103 proxy, 90 Kotlin.
