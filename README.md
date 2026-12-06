# Mission Control

A spatial AI workspace for the PICO Platform. Ask a Question, and Claude researches it on the web and answers by arranging a room of Panels around you: a summary, its sources, charts and timelines you can move, close and Expand.

Entry for the **PICO Space Program — Build with AI** competition: Android track (Kotlin + PICO Spatial SDK), also entered in Best Use of Frontier Models and Best Use of Agentic Workflow.

![Briefing Panels around the Question Bar](docs/screenshots/summary-sources.jpg)

## Try it in the PICO Emulator

You need the official PICO Emulator 6.3, installed by the [PICO setup](https://picospaceprogram.com/setup/native-kotlin.md) or `pico-cli emulator install`.

1. Download `mission-control.apk` from the [latest release](https://github.com/SebAustin/mission-control/releases/latest).
2. Start the emulator, then install and launch:

   ```bash
   pico-cli app install mission-control.apk
   pico-cli app launch dev.missioncontrol.app
   ```

3. The **Question Bar** opens in front of you, with the **Welcome Panel** above it.

### What to try

| Try | What you should see |
|---|---|
| Tap one of the three example Questions on the Welcome Panel (or type your own and tap **Ask**) | "Preparing your Briefing…", then after 30–60 s a room of Panels opens around the Question Bar: the answer in the center, other Panels to the sides and below. |
| Look around | Each Panel Type has its own colour and tag: Summary (teal), Sources (violet, a numbered list of the pages used), Chart (blue), Timeline (amber). |
| **Expand** on a Panel | Claude researches that Panel further; up to two child Panels and their Sources open in a column next to it. |
| Close a Panel with the × under it | The Panel closes, and so does anything Expanded from it. |
| **History** on the Question Bar | Every Briefing is saved on the headset. **Open** brings it back instantly, offline; **Delete** removes it. |
| Sample Briefings | History starts with three Samples (reusable rockets, Apollo, Mars). They open with no network and together show every Panel Type and an Expand. |
| Turn off the emulator's Wi-Fi and Ask | An Error Panel explains the problem and offers **Retry**. Samples and History still work. |

Each install can make 20 requests per day (Questions and Expands). After that an Error Panel says so; the limit resets at midnight UTC.

### Privacy

Questions you type, and the Panels you Expand, are sent to the Mission Control proxy and from there to Anthropic's Claude API, which researches them with web search. Nothing else leaves the headset: no account, no location, no audio. Each install sends a random id, used only for the daily limit. Briefings are stored on the headset only.

## How it works

```
PICO headset (Kotlin app) ──HTTPS──▶ Mission Control proxy (Vercel) ──▶ Claude API (claude-opus-5-5 + web search)
        ▲                                     │
        └──────── Briefing JSON (validated) ◀─┘
```

- **App** (`app/`): Kotlin, PICO Spatial SDK 6.3.4, SpatialUI. Each Panel is its own window ([ADR-0001](docs/adr/0001-one-window-container-per-panel.md)), placed in Slots around the Question Bar. The app validates every Briefing against the shared contract before showing it.
- **Proxy** (`proxy/`): one TypeScript function on Vercel that holds the Anthropic key ([ADR-0002](docs/adr/0002-claude-only-through-own-proxy.md)), so it can't be extracted from the APK. Claude researches with web search, then a second call shapes the notes into Panels with structured output. The proxy builds the Sources Panel from the search citations, so the model never writes a URL. It also enforces the daily limit per install.
- **Contract** (`contract/fixtures/`): valid and invalid Briefings, checked by both the app's and the proxy's tests.

## AI tools and models

- **At runtime:** Claude Opus 5.5 (`claude-opus-5-5`) through the Anthropic Messages API, with the web search tool and structured outputs. The model is set on the proxy (`MISSION_CONTROL_MODEL`), so it can change without a new APK.
- **Building it:** Claude Code (Claude Opus 5.5) wrote the code with test-driven development, ticket by ticket, and verified each ticket in the PICO Emulator through the PICO CLI (`pico-cli`: install, launch, spatial screenshots, camera control). The spec and tickets it worked from are in `.scratch/mission-control/`.

## Look and sound

Each Panel Type has its own accent colour (Summary teal, Sources violet, Chart blue, Timeline amber; alerts red), shown as an edge down the Panel and in its monospaced tag. Chart values and Timeline dates use tabular monospaced digits. The tokens live in `app/app/src/main/java/dev/missioncontrol/app/theme/MissionTheme.kt`. Screenshots: [`docs/screenshots/`](docs/screenshots).

The two sound cues (`app/app/src/main/res/raw/cue_spawn.wav`, `cue_close.wav`) are self-made: generated from sine tones by [`tools/sound/make_cues.py`](tools/sound/make_cues.py) and released under CC0 (public domain). No third-party audio is used.

## Build from source

### App

Requirements: macOS on Apple silicon (M1 Pro or better, 16 GB RAM), JDK 17+ (21 tested), Android SDK Platform 35, and the PICO Emulator 6.3.

```bash
cd app
./gradlew testDebugUnitTest assembleDebug
pico-cli app install app/build/outputs/apk/debug/app-debug.apk
pico-cli app launch dev.missioncontrol.app
```

`app/local.properties` (git-ignored) must point `sdk.dir` at your Android SDK; the PICO project template generates it. The app talks to the proxy set in `app/gradle.properties` (`missionControl.proxyUrl`); override it with `-PmissionControl.proxyUrl=https://…`.

A signed release build reads its signing key from `app/keystore.properties` (git-ignored; see `app/keystore.properties.example`):

```bash
./gradlew assembleRelease
```

### Proxy

Requirements: Node.js 22+, a Vercel account, an Anthropic API key.

```bash
cd proxy
npm install
npm test
vercel link
vercel env add ANTHROPIC_API_KEY production
vercel deploy --prod
```

Add an Upstash Redis store to the Vercel project from the Vercel Marketplace; it provides `KV_REST_API_URL` and `KV_REST_API_TOKEN` for the daily limit. Optional: `MISSION_CONTROL_MODEL` and `MISSION_CONTROL_EFFORT` (see `proxy/.env.example`). Set a monthly spend limit in the Anthropic Console as a backstop.

## Repository layout

| Path | What |
|---|---|
| `app/` | Android app (Kotlin, PICO Spatial SDK 6.3.4, SpatialUI) |
| `proxy/` | HTTPS function between the app and Claude (TypeScript, Vercel) |
| `contract/` | Briefing contract fixtures shared by both test suites |
| `tools/sound/` | Generator for the sound cues |
| `GLOSSARY.md` | Domain vocabulary (Question, Briefing, Panel, Slot, …) |
| `docs/adr/` | Architecture decisions |
| `docs/screenshots/` | Emulator screenshots |
| `.scratch/mission-control/` | Spec and tickets |

## License

MIT — see [LICENSE](LICENSE).
