# 02: Spikes: microphone & reading window poses

**What to build:** Two time-boxed experiments in the emulator answer yes/no questions that decide the stretch goals: (a) can the app capture a spoken Question with Android `SpeechRecognizer`; (b) after the user drags a Panel window, can the app read its pose so History could restore it exactly? No production code is kept; only the findings.

**Blocked by:** 01

**Status:** ready-for-agent

- [ ] Microphone spike: a throwaway button tries `SpeechRecognizer` in the emulator; the result (works / fails / how) is recorded
- [ ] Pose spike: open a second window, drag it, and try to read its pose through the SDK; the result is recorded
- [ ] Both findings are added under "Further Notes" in `.scratch/mission-control/spec.md`, and the spec's Out of Scope section is updated if a stretch goal becomes possible
- [ ] Each spike is time-boxed to about 2 hours; if a spike is inconclusive, record it as "no"
