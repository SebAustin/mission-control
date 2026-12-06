# 01: PICO setup + Question Bar skeleton

**What to build:** The development environment works end to end. The app, created from the official PICO template, launches in the PICO emulator and shows the Question Bar: a text field and an Ask button. Ask does nothing yet. The repo exists with the agreed layout and license, so every later ticket has a place to land.

**Blocked by:** None (can start immediately)

**Status:** resolved

Human steps: create the PICO developer account, join the PICO Discord, and paste the official setup prompt (https://picospaceprogram.com/setup/native-kotlin.md) into the coding agent.

- [x] PICO CLI, PICO Emulator, Android Studio, the Android SDK (Platform 35) and a JDK are installed, and the emulator boots
- [x] The app is created from the official PICO template, with the manifest meta-data `pico.spatial.use_experimental_api=1`
- [x] The app installs and launches in the emulator, showing the Question Bar as its default window (PicoTheme / SpatialUI, no Material)
- [x] An empty Question can't be submitted (Ask is disabled)
- [x] A public GitHub repo with `/app` and `/proxy`, an MIT license visible in the About section, and a README stub with build/run steps
- [x] The JVM unit test task runs green (even if there's only a placeholder test), so later tickets have a test harness

## Comments

- 2026-12-05: Toolchain installed under ~/SpaceProgram (see ~/SpaceProgram/SETUP-RESUME.md). App generated from the planar template 6.3 (SDK 6.3.4), package `dev.missioncontrol.app`. Question Bar runs in PICO Emulator 6.3.0 with Ask disabled while empty (rule unit-tested: 7 tests in QuestionRulesTest). Repo files (README, MIT LICENSE, /proxy stub) exist locally; `git init` done, nothing committed or pushed yet. Remaining: commit + create the public GitHub repo (needs owner approval).
- 2026-12-05: Published at https://github.com/SebAustin/mission-control (public, MIT detected by GitHub). Ticket resolved.
