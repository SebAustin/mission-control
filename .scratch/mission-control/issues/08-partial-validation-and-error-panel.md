# 08: Partial validation + Error Panel with Retry

**What to build:** One bad Panel never ruins a Briefing. Invalid Panels are dropped and the valid ones still appear. If nothing valid survives, or the network or proxy fails, the user sees a single Error Panel (a System Panel) with a Retry action instead of a half-broken scene.

**Blocked by:** 05

**Status:** ready-for-agent

- [ ] The validator returns the surviving Panels when some are invalid, and a "nothing survived" result when none are (fixture tests: all valid, partly valid, all invalid)
- [ ] An Error System Panel appears for: nothing survived, network failure, `upstream_error`, and timeout
- [ ] Retry re-sends the same Question and replaces the Error Panel with the result
- [ ] In the emulator with networking turned off, Ask shows the Error Panel and never crashes
