# Mission Control proxy

The single HTTPS function that sits between the app and Claude (see `docs/adr/0002-claude-only-through-own-proxy.md`).
It holds the Anthropic API key, rate-limits per install, and returns Briefings in the shared contract.

Build, test and deploy steps are in the [main README](../README.md#proxy).
