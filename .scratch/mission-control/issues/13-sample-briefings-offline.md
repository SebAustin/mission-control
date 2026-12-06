# 13: Sample Briefings (offline)

**What to build:** The app ships with 2–3 ready-made Sample Briefings in History, clearly labelled "Sample". They open with no network and together show every Panel Type and at least one Expand, so judges can experience the app even if the proxy or credits are unavailable.

**Blocked by:** 06, 07, 09, 10

**Status:** resolved

- [x] 2–3 Sample Briefings are bundled as app assets and seeded into History on first launch
- [x] Together they include Summary, Sources, Chart and Timeline Panels, plus at least one Expanded child
- [x] Each is visibly labelled "Sample" in History and on its Panels
- [x] Each passes the Briefing validator (a fixture test loads every bundled Sample)
- [x] With networking turned off in the emulator, every Sample opens fully

**Done (2026-12-06):** Three Samples are bundled in `app/src/main/assets/samples/`: `rockets.json` (Summaries, a Chart, Sources and 3 Expand children), `apollo.json` (a Timeline) and `mars.json`. Each was made from a real, web-researched Briefing the app produced, with stable ids, `isSample: true` and every Panel open. Two Panels in which the model had flagged its own text as unsourced ("…not checked against a source") were left out rather than edited, so every Sample fact comes from its listed Sources. `SampleSeeder.seedOnce` saves them into History on first launch; a preference (`samples_seeded_v1`) keeps a deleted Sample deleted. History marks them "Sample · <date>" and their Panels say "Sample Briefing · works offline". The Samples are checked by both test suites: the TS contract and the Kotlin validator, plus a Kotlin check that together they cover all four Panel Types and an Expand.

Bug found and fixed while verifying: replacing one System Panel with another (Welcome → History, Error → History) opened nothing. Every System Panel window used the same tag, `system`, and the SDK rejects opening a tag whose previous window is still closing. Each System Panel now gets a fresh tag (`system-1`, `system-2`…).

Verified in the emulator with Wi-Fi off: on first launch the Samples were seeded and History listed them labelled "Sample". Mars, Apollo and rockets opened with 5, 4 and 8 windows respectively, Chart, Timeline and Expand children included. Debug builds accept `:open <id>`. Tests: 105 Kotlin, 106 proxy.
