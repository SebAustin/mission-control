# 02: Spikes: microphone & reading window poses

**What to build:** Two time-boxed experiments in the emulator answer yes/no questions that decide the stretch goals: (a) can the app capture a spoken Question with Android `SpeechRecognizer`; (b) after the user drags a Panel window, can the app read its pose so History could restore it exactly? No production code is kept; only the findings.

**Blocked by:** 01

**Status:** resolved

- [x] Microphone spike: a throwaway button tries `SpeechRecognizer` in the emulator; the result (works / fails / how) is recorded
- [x] Pose spike: open a second window, drag it, and try to read its pose through the SDK; the result is recorded
- [x] Both findings are added under "Further Notes" in `.scratch/mission-control/spec.md`, and the spec's Out of Scope section is updated if a stretch goal becomes possible
- [x] Each spike is time-boxed to about 2 hours; if a spike is inconclusive, record it as "no"

## Comments

- 2026-12-05: Both spikes answered "no"; details are in spec.md under "Spike results". Microphone: no RecognitionService in the emulator. Poses: `Placement` only supports top/bottom/left/right of an anchor plus a Dp offset, so dragged poses can't be restored; the reader was not built because nothing could consume it. Raised a design conflict: the "center" Slot and Expand's "arc in front of the parent" need re-mapping onto anchor + orientation + offset.
