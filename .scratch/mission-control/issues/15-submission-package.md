# 15: Submission package

**What to build:** After the feature freeze (2027-01-20), the repo is ready for judges: someone with no context can install the APK in the official PICO emulator and use the app by following the README alone.

**Blocked by:** 04, 08, 11, 13, 14

**Status:** ready-for-agent

- [ ] The README covers: what Mission Control is, build/run steps for the app and the proxy, emulator testing instructions (APK install, what to try, Sample Briefings), the AI tools and models used (Claude Code + PICO CLI for building, Claude Opus 5.5 at runtime), and a disclosure that Questions are sent to Anthropic
- [ ] A signed release APK is attached as a GitHub release and is not changed after submission
- [ ] The MIT license shows in the repo's About section
- [ ] A clean install of the release APK in a fresh emulator passes the manual checklist: Welcome, a live Briefing, Expand, close, History, Samples offline, Error Panel
- [ ] No secrets in the repo (scanned)
