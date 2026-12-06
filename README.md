# Mission Control

A spatial AI workspace for the PICO Platform. Ask a Question and an AI model answers by arranging a room of Panels around you — summary, sources, charts and timelines you can move, close and Expand.

Entry for the **PICO Space Program — Build with AI** competition: Android track (Kotlin + PICO Spatial SDK), also entered in Best Use of Frontier Models and Best Use of Agentic Workflow.

> Status: early development. The Question Bar runs in the PICO Emulator; answering Questions arrives in ticket 03.

## Repository layout

| Path | What |
|---|---|
| `app/` | Android app (Kotlin, PICO Spatial SDK 6.3.4, Compose + SpatialUI) |
| `proxy/` | HTTPS function between the app and Claude (not built yet) |
| `GLOSSARY.md` | Domain vocabulary (Question, Briefing, Panel, Slot, …) |
| `docs/adr/` | Architecture decisions |
| `.scratch/mission-control/` | Spec and tickets |

## Build and run the app

Requirements: macOS on Apple silicon (M1 Pro or better, 16 GB RAM), JDK 17+ (21 tested), Android SDK Platform 35, and the PICO Emulator 6.3 (installed by the [official PICO setup](https://picospaceprogram.com/setup/native-kotlin.md) or `pico-cli emulator install`).

```bash
cd app
./gradlew testDebugUnitTest assembleDebug
```

Install into a running PICO Emulator:

```bash
pico-cli app install app/build/outputs/apk/debug/app-debug.apk
pico-cli app launch dev.missioncontrol.app
```

`app/local.properties` (git-ignored) must point `sdk.dir` at your Android SDK; the PICO project template generates it.

## Look and sound

Each Panel Type has its own accent colour (Summary teal, Sources violet, Chart blue, Timeline amber; alerts red), shown as an edge down the Panel and in its monospaced tag. Chart values and Timeline dates use tabular monospaced digits. The tokens live in `app/app/src/main/java/dev/missioncontrol/app/theme/MissionTheme.kt`. Screenshots: [`docs/screenshots/`](docs/screenshots).

The two sound cues (`app/app/src/main/res/raw/cue_spawn.wav`, `cue_close.wav`) are self-made: generated from sine tones by [`tools/sound/make_cues.py`](tools/sound/make_cues.py) and released under CC0 (public domain). No third-party audio is used.

## How it is built

Developed with Claude Code and the PICO CLI. AI tools and models used will be listed here in full before submission.

## License

MIT — see [LICENSE](LICENSE).
