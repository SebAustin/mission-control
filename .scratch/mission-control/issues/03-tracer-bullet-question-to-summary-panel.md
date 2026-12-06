# 03: Tracer bullet: Question → one Summary Panel

**What to build:** The user types a Question in the Question Bar, taps Ask, sees a loading state, and a Summary Panel opens in the center Slot with a short answer written by Claude. This is the thinnest complete path through every layer: the deployed proxy holding the key, the first version of the Briefing contract, validation, and a Panel as its own WindowContainer (ADR-0001, ADR-0002). No web search yet.

**Blocked by:** 01

**Status:** ready-for-agent

Human steps: create an Anthropic API key, set the $25 monthly hard spend limit in the Anthropic Console, and connect the Vercel project.

- [ ] The proxy is a single TypeScript function on Vercel using the official Anthropic SDK. The model comes from one config value (default Claude Opus 5.5, low/medium effort), and the key exists only as a Vercel environment variable, never in the repo or APK
- [ ] The proxy's "create Briefing" operation returns a Briefing payload with one Summary Panel in the center Slot, matching the shared schema
- [ ] The Briefing contract exists as a TypeScript schema and as Kotlin types (fields as in the spec), with shared JSON fixtures
- [ ] The Kotlin Briefing validator accepts a valid Summary Panel and rejects a malformed one (unit tests run against the shared fixtures)
- [ ] The layout planner maps the center Slot to a placement relative to the Question Bar (unit tested)
- [ ] In the emulator: Ask shows a loading state, then opens the Summary Panel as a WindowContainer that the user can move and close
- [ ] Proxy tests run with the Anthropic client mocked
