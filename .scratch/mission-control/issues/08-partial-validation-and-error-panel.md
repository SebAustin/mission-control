# 08: Partial validation + Error Panel with Retry

**What to build:** One bad Panel never ruins a Briefing. Invalid Panels are dropped and the valid ones still appear. If nothing valid survives, or the network or proxy fails, the user sees a single Error Panel (a System Panel) with a Retry action instead of a half-broken scene.

**Blocked by:** 05

**Status:** resolved

- [x] The validator returns the surviving Panels when some are invalid, and a "nothing survived" result when none are (fixture tests: all valid, partly valid, all invalid)
- [x] An Error System Panel appears for: nothing survived, network failure, `upstream_error`, and timeout
- [x] Retry re-sends the same Question and replaces the Error Panel with the result
- [x] In the emulator with networking turned off, Ask shows the Error Panel and never crashes

**Done (2026-12-06):** Every `FailureReason` opens an Error System Panel with its own title and explanation. A new `TIMEOUT` reason comes from `SocketTimeoutException`. Retry is offered only where it can help (network, timeout, upstream, nothing valid); there is none for the daily limit, a rejected Question, or a build with no proxy URL. The ask loop moved out of the Question Bar composable into `BriefingSession`, which is testable. It handles one request at a time and remembers the last Question for Retry. The Error Panel's Retry calls `BriefingSession.retry()`, shows "Retrying…" while it runs, and the result replaces the Error Panel. The validator tests now cover all-valid, partly valid and all-invalid Briefings.

Verified in the emulator with Wi-Fi off: Ask showed the "Can't reach Mission Control" Error Panel with Retry, and there was no crash (an `UnknownHostException` was logged). Tapping Retry was not driven in the emulator, since spatial input can't be automated; `BriefingSessionTest` covers that Retry re-sends the same Question and replaces the Error Panel. Two Error Panel texts mention History and Sample Briefings, which arrive in tickets 09 and 13. Tests: 55 Kotlin; the proxy is unchanged.
