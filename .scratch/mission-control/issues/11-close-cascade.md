# 11: Close cascade

**What to build:** Closing a Panel removes it from the Briefing, and it also closes every Panel Expanded from it. Closed Panels stay gone when the Briefing is reopened from History.

**Blocked by:** 10

**Status:** ready-for-agent

- [ ] The app detects the system close of a Panel window and marks that Panel and all its descendants `closed` in the store
- [ ] Open descendant windows are closed immediately
- [ ] Reopening the Briefing from History doesn't show closed Panels
- [ ] Store tests cover closing a parent with two levels of children
