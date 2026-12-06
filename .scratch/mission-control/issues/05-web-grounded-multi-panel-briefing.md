# 05: Web-grounded multi-Panel Briefing (Sources + Slots)

**What to build:** A Question now produces a real Briefing: Claude researches it on the web, then answers with 2–6 Panels (Summary plus a Sources Panel listing the pages used), each placed in the Slot the model chose around the Question Bar. Briefings follow PICO content guidelines, and a refusal from the model shows up as a failure rather than a broken scene.

**Blocked by:** 03

**Status:** ready-for-agent

- [ ] The proxy generates in two steps: (1) research and draft with the `web_search_20260209` server tool (capped `max_uses`); (2) shape the result into the Briefing contract with structured output / a strict tool (citations and structured output can't share a request)
- [ ] The system prompt enforces the content rules: no advertising, no third-party branding, no identifiable people, suitable for a public audience, English only
- [ ] `stop_reason: "refusal"` maps to `upstream_error`, with the server-side fallback enabled
- [ ] The Sources Panel Type exists in the contract and the validator (at least one source with title and URL) and renders as a list
- [ ] The model chooses a Slot (center, left, right, farLeft, farRight, below) for each top-level Panel; the contract enforces 2–6 top-level Panels
- [ ] The layout planner maps all six Slots to `Placement`s per the spec's Slot mapping (far Slots chained off the inner Panels, falling back to the inner position when it's empty), with no two Panels in the same Slot (unit tested with fixtures)
- [ ] In the emulator: a real Question opens 2–6 Panels in their Slots, including Sources
