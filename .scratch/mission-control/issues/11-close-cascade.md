# 11: Close cascade

**What to build:** Closing a Panel removes it from the Briefing, and it also closes every Panel Expanded from it. Closed Panels stay gone when the Briefing is reopened from History.

**Blocked by:** 10

**Status:** resolved

- [x] The app detects the system close of a Panel window and marks that Panel and all its descendants `closed` in the store
- [x] Open descendant windows are closed immediately
- [x] Reopening the Briefing from History doesn't show closed Panels
- [x] Store tests cover closing a parent with two levels of children

**Done (2026-12-06):** The SDK has no "closed" container state (only focused, sighted and staged). Each Panel window runs in its own `SpatialStubActivity` task, so the window's `DisposableEffect` reports a close when its host activity is finishing. `PanelWindows` ignores the windows the app closes itself (scene replaced, descendants closed). A user's close reaches `BriefingSession.panelClosed` after a 400 ms pause, which runs in the Question Bar's composition, so if the whole app shuts down the pause is cancelled and nothing is marked. `CloseCascade.close` marks the Panel and all its descendants `closed`; the session saves the Briefing and closes the descendants' windows. `LayoutPlanner.planBriefing` already leaves out closed Panels and anything under them.

Verified in the emulator (closing a window with `am stack remove <task>`, the closest scriptable stand-in for the system close button): closing the center Panel closed its 3 Expand children's windows (9 → 5 windows) and saved 4 Panels as closed. Reopening from History opened only the 5 open Panels. Removing the Question Bar's own task marked nothing. Not tested: the real close button, since spatial input can't be automated. Tests: 97 Kotlin. Note: Gradle's incremental Kotlin compile once missed an interface change during this ticket; `--rerun-tasks` caught it.
