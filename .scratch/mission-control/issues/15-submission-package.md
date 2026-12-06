# 15: Submission package

**What to build:** After the feature freeze (2027-01-20), the repo is ready for judges: someone with no context can install the APK in the official PICO emulator and use the app by following the README alone.

**Blocked by:** 04, 08, 11, 13, 14

**Status:** in progress: publish the signed release after the 2027-01-20 freeze (decided 2026-12-06)

- [x] The README covers: what Mission Control is, build/run steps for the app and the proxy, emulator testing instructions (APK install, what to try, Sample Briefings), the AI tools and models used (Claude Code + PICO CLI for building, Claude Opus 5.5 at runtime), and a disclosure that Questions are sent to Anthropic
- [ ] A signed release APK is attached as a GitHub release and is not changed after submission
- [x] The MIT license shows in the repo's About section
- [ ] A clean install of the release APK in a fresh emulator passes the manual checklist: Welcome, a live Briefing, Expand, close, History, Samples offline, Error Panel
- [x] No secrets in the repo (scanned)

**Progress (2026-12-06):**

- README rewritten for judges: what it is, emulator install from the GitHub release, a "what to try" table (Welcome, live Briefing, Expand, close, History, Samples, offline Error Panel), the daily limit, a privacy disclosure (Questions and Expands go to Anthropic via the proxy; a random install id is the only other thing sent), how it works, AI tools and models (Claude Code + PICO CLI to build, Claude Opus 5.5 at runtime), build steps for the app and the proxy, sound licence. `proxy/README.md` points to it.
- MIT licence: GitHub already detects it and shows it in the repo's About section.
- Secrets: gitleaks found nothing in all 16 commits. Its only hit on disk is `.env.local` (Vercel's token file), git-ignored and never committed. Re-run `gitleaks git .` right before the release.
- Release signing: `app/build.gradle.kts` reads the key from `app/keystore.properties` (git-ignored, template in `app/keystore.properties.example`). Without it, `assembleRelease` builds an unsigned APK. No key exists yet.
- Clean-install checklist, run on the release build (signed for the test with the standard Android debug key), after uninstalling the app, pressing real buttons through `pico-cli interact` (accessibility), not debug shortcuts: Welcome ✓, live Briefing from a Welcome example ✓, Expand (child opened above its parent) ✓, close (closing the parent also closed its 3 Expand children; close sound fired) ✓, History ✓, Mars Sample offline (5 Panels) ✓, Error Panel offline with Retry ✓. The × close was simulated by removing the window's task, as in ticket 11, because the × is system chrome outside the app's accessibility tree. The app was reinstalled, not a freshly created emulator.
- Found while testing: tapping a Welcome example asks it straight away; the first README draft said to tap it and then Ask, which sends the Question twice. Fixed in the README.

Left: create the release key, build the signed APK, re-run the checklist on it, and publish it as a GitHub release (after the 2027-01-20 freeze, per the spec).
