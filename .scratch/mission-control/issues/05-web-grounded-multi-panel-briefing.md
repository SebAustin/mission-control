# 05: Web-grounded multi-Panel Briefing (Sources + Slots)

**What to build:** A Question now produces a real Briefing: Claude researches it on the web, then answers with 2–6 Panels (Summary plus a Sources Panel listing the pages used), each placed in the Slot the model chose around the Question Bar. Briefings follow PICO content guidelines, and a refusal from the model shows up as a failure rather than a broken scene.

**Blocked by:** 03

**Status:** resolved

- [x] The proxy generates in two steps: (1) research and draft with the `web_search_20260209` server tool (capped `max_uses`); (2) shape the result into the Briefing contract with structured output / a strict tool (citations and structured output can't share a request)
- [x] The system prompt enforces the content rules: no advertising, no third-party branding, no identifiable people, suitable for a public audience, English only
- [x] `stop_reason: "refusal"` maps to `upstream_error`, with the server-side fallback enabled
- [x] The Sources Panel Type exists in the contract and the validator (at least one source with title and URL) and renders as a list
- [x] The model chooses a Slot (center, left, right, farLeft, farRight, below) for each top-level Panel; the contract enforces 2–6 top-level Panels
- [x] The layout planner maps all six Slots to `Placement`s per the spec's Slot mapping (far Slots chained off the inner Panels, falling back to the inner position when it's empty), with no two Panels in the same Slot (unit tested with fixtures)
- [x] In the emulator: a real Question opens 2–6 Panels in their Slots, including Sources

**Done (2026-12-06):** The proxy researches each Question with `web_search_20260209` (`max_uses` 4, `pause_turn` resumed up to 3 times), then shapes the notes with structured output into 1–5 Summary Panels plus a Slot and title for the Sources Panel. The proxy builds the Sources list from the research step's citations, falling back to the search results, so the model never writes a URL. If nothing can be cited, the request fails as `upstream_error`. `assignSlots` gives each top-level Panel its own Slot, and the center Slot is always filled. In the app, `LayoutPlanner.plan` opens inner Slots before the far ones; if a far Panel's anchor isn't ready, it falls back to the Question Bar. The validator drops invalid Sources and duplicate-Slot Panels.

Live checks: about 18–23 s per Briefing. In the emulator, "How do reusable rockets land?" opened Panels above, left, below and right (Sources) of the Question Bar. Debug builds can ask from the command line: `adb shell "run-as dev.missioncontrol.app sh -c 'echo <question> > files/debug-ask.txt'"`, then relaunch. Release builds have a no-op instead.

Observed: Panels at 900×520 dp crowd the view, and the far Panels sit outside the default field of view. Sizing belongs to ticket 14 (look). If the emulator loses DNS after the Mac's network changes, restart it. Tests: 54 proxy, 35 Kotlin.
