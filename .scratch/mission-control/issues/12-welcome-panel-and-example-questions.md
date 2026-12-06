# 12: Welcome Panel & example Questions

**What to build:** On first launch, a Welcome System Panel greets the user, explains the idea in one line, shows a hint on moving and closing Panels, and offers three tappable example Questions that start a Briefing without typing.

**Blocked by:** 03

**Status:** resolved

- [x] The Welcome Panel appears on first launch only (remembered after it is dismissed or an example is tapped)
- [x] It has three example Questions, chosen to show off the Panel Types (one numeric, one historical, one general)
- [x] Tapping an example fills the Question Bar and starts the Briefing
- [x] The hint text explains moving and closing Panels in the emulator's input terms (gaze/pinch)

**Done (2026-12-06):** `SystemPanel.Welcome` shows above the Question Bar at startup unless `WelcomeMemory` (SharedPreferences `welcome_seen`) says it was seen. It has a one-line pitch, a gaze-and-pinch hint for moving and closing Panels, three examples and "Got it". The examples were each confirmed with live Briefings: the five largest cities (Chart), the Apollo milestones (Timeline), and reusable rocket landings (general). The Welcome counts as seen after "Got it", after tapping an example, or after its window is closed with the system close button, detected like Panel closes. Tapping an example puts the Question in the Question Bar and asks it.

Verified in the emulator: on first launch (preferences cleared) the Welcome Panel showed. Closing its window recorded `welcome_seen`, and a relaunch showed nothing. `:example 2`, which goes through the same `askExample` path as a tap, put the Apollo Question in the bar and produced a Timeline Briefing. Debug builds accept `:example N`. Tests: 101 Kotlin.
