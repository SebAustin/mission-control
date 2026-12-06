# 14: Mission-ops look & sound cues

**What to build:** The app has a deliberate "mission-ops" identity: dark translucent Panels, tabular monospaced numbers, one accent color per Panel Type so they're distinguishable at a glance, and quiet sound cues when Panels appear and close. Applied consistently across the Question Bar, every Panel Type and the System Panels.

**Blocked by:** 06, 07, 12

**Status:** resolved

- [x] Design tokens (colors, type, spacing) are defined once in PicoTheme / SpatialUI terms (no Material)
- [x] Each Panel Type has its own accent color, used consistently (title bar or edge)
- [x] Numbers in Chart and Timeline Panels use tabular monospaced digits
- [x] Short, quiet sound cues play when Panels spawn and close; any sound assets are royalty-free or self-made, and their licenses are noted in the README
- [x] Emulator screenshots of each Panel Type and of both System Panels look cohesive

**Done (2026-12-06):** Design tokens are defined once in `theme/MissionTheme.kt` (palette, type, sizes) and used on top of PICO's own components; no Material. `PanelFrame` gives every Panel and System Panel the same chrome: an accent edge down the left, the Panel Type's monospaced tag (SUMMARY, SOURCES, CHART, TIMELINE; ALERT, HISTORY, MISSION CONTROL) above the title, and an optional control in the title row. Accents double as text colour, so each was deepened to at least 4.5:1 contrast on the Panel glass (the first palette measured 2–3:1). Chart values, Timeline dates, Source numbers (`01`, `02`…) and History dates use tabular monospaced digits. The Question Bar carries the same tag style.

Panels are more compact (780×480 dp, was 900×520), so the far Slots sit closer to the default view; ticket 05 left this sizing here. The Chart plot shrank to match, and Welcome's "Got it" moved into the title row so it stays in view.

Sound: two quiet cues, a rising blip when Panels open and a falling one when the user closes a Panel, self-made by `tools/sound/make_cues.py` (CC0, noted in the README). They play through `SoundPool`, which PICO's performance notes recommend for short, non-spatial effects. `CueThrottle` keeps a wave of windows opening together to one sound. Closes the app makes itself (replacing a Briefing) are silent.

Deviation: the ticket asks for *dark* translucent Panels. Window glass is drawn by the PICO system and SpatialUI exposes no way to restyle it, so Panels keep PICO's light glass and the identity comes from the accents, tags and monospaced figures instead.

Verified in the emulator: Summary, Sources, Chart, Timeline, History, Error (offline) and Welcome all render with their accent and tag (`docs/screenshots/`). `dumpsys audio` shows the app's SoundPool player with sonification attributes and a `started` event when the Welcome Panel opened; the cues themselves can't be heard through my tools. Tests: 114 Kotlin (9 new: accents, tags, monospaced figures, cue throttle), proxy unchanged.
