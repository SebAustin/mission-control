# Mission Control proxy

The single HTTPS function that sits between the app and Claude (see `docs/adr/0002-claude-only-through-own-proxy.md`).
It holds the Anthropic API key, rate-limits per install, and returns Briefings in the shared contract.

Built in ticket 03 (`.scratch/mission-control/issues/03-tracer-bullet-question-to-summary-panel.md`).
