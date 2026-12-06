# 09: History: save, reopen in Slots, delete

**What to build:** Every Briefing is saved automatically. From the Question Bar, the user opens History, sees past Briefings by Question and date, reopens one with its Panels back in their Slots (no network needed), and can delete Briefings.

**Blocked by:** 05

**Status:** resolved

- [x] The Briefing store saves the Question, Panels, Slots and creation date for each Briefing
- [x] A History button on the Question Bar opens a list of saved Briefings, newest first
- [x] Reopening a Briefing closes the current Panels and opens the saved ones in their Slots, offline
- [x] Deleting a Briefing removes it from the list and from the store
- [x] Store tests cover save, reopen and delete

**Done (2026-12-06):** `FileBriefingStore` keeps one JSON file per Briefing in `files/briefings/`, in the contract's shape (`BriefingJson` encodes it, `BriefingValidator` reads it back). File names are the id in URL-safe Base64, so no id can escape the folder. Writes are atomic (temporary file, then rename), and damaged files are skipped. `BriefingSession` saves every ready Briefing; if a save fails, the Briefing is still shown. The session lists History newest first, reopens a Briefing from disk without the network (closed Panels stay closed), and deletes. History is a System Panel opened by a History button on the Question Bar. It shows each Question with a local date and time, plus Open and Delete.

Verified in the emulator: after two questions, History listed both, newest first. With Wi-Fi off, the newest Briefing reopened with all its Panels, Chart included, in their saved Slots. Debug builds accept `:history` and `:open-latest` in `files/debug-ask.txt`. Tapping Delete wasn't driven (spatial input can't be automated); store and session tests cover it. Tests: 70 Kotlin; the proxy is unchanged.
