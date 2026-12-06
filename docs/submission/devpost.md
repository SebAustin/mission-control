# Devpost draft

Copy each section into the matching Devpost field. Fill the three links once they exist.

- **Tracks / categories:** Android track (Kotlin + PICO Spatial SDK) · Best Use of Frontier Models · Best Use of Agentic Workflow
- **Repo:** https://github.com/SebAustin/mission-control
- **APK:** https://github.com/SebAustin/mission-control/releases/latest *(publish after the 2027-01-20 freeze; ticket 15)*
- **Video:** *(YouTube link, public)*

## Tagline

Ask one Question and get a room of answers: a spatial research workspace for PICO, powered by Claude.

## Inspiration

Researching on a flat screen means juggling tabs: a summary here, sources there, a chart somewhere else, and a timeline you assemble in your head. A headset has room for all of it at once, yet AI assistants still answer as one long column of text. I wanted to ask a question and *see* the answer laid out around me, each part where it's easy to compare, dig into or dismiss.

## What it does

You type a Question into the Question Bar, or tap one of three examples on the Welcome Panel. Claude researches it on the web and answers with a **Briefing**: two to six Panels of four types (Summary, Sources, Chart, Timeline) that it places in Slots around you, the main answer in front and the rest to the sides and below.

- **Expand** any Panel: Claude researches just that part and opens child Panels in a column beside it.
- **Move** Panels anywhere; **close** one and everything Expanded from it closes too.
- **History** saves every Briefing on the headset and reopens it instantly, offline.
- **Sample Briefings** ship with the app, so it's useful with no network at all.
- **Mission-ops look:** one accent colour per Panel Type, monospaced figures, and quiet spawn and close sounds.
- **Clear failures:** if the network, the limit or the model fails, an Error Panel says what happened and offers Retry when it can help.

## How we built it

**At runtime: Claude Opus 5.5 (frontier model).** The app talks to a small TypeScript proxy on Vercel, which holds the Anthropic key so it never ships in the APK. Each Question runs in two steps:

1. **Research:** Claude Opus 5.5 with the web search tool gathers cited notes (up to four searches, resuming the server-side tool loop when it pauses).
2. **Shape:** a second call turns the notes into Panels with **structured output** (a zod schema): which Panels, in which Slots, with chart points and timeline dates taken only from the notes.

The proxy builds the Sources Panel itself from the search citations, so the model never writes a URL. Rules in the prompt keep every sentence supported by the research, and a backstop drops any Panel that admits it isn't sourced. Expand runs the same two steps scoped to one Panel. Every Briefing is checked against a shared contract (valid and invalid fixtures tested by both the proxy and the app) before a single window opens. Refusals fall back server-side to another model, and the model is a proxy setting, so it can change without a new APK. An Upstash Redis counter limits each install to 20 requests a day.

**The app:** Kotlin with the PICO Spatial SDK 6.3.4 and SpatialUI. Every Panel is its own window, anchored to the Question Bar or to its parent, opened in waves so each anchor exists before its neighbours. Briefings are saved as JSON files on the headset.

**Agentic workflow: Claude Code + PICO CLI.** I wrote a spec and sixteen tickets, then Claude Code built the app ticket by ticket:

- **Test-driven:** a failing test first, then the code. The app has 114 Kotlin tests and the proxy over 100 TypeScript tests.
- **Verified in the emulator, by the agent itself:** Claude Code used the PICO CLI to install and launch every build, capture spatial screenshots, turn the camera to see Panels in the far Slots, and toggle the network for offline checks before each ticket was marked done. For the final release checklist it also pressed the app's buttons through accessibility, like a user.
- **It found real bugs that way:** far Panels landing on top of inner ones (fixed by opening windows in waves), Expand children covering the Question Bar, System Panels failing to replace each other, and model text that admitted it wasn't sourced.
- **I stayed in charge of decisions:** spending, accepting terms, secrets, commits and releases. The agent asked before each.

## Challenges we ran into

- **Placing windows in space:** SpatialUI positions a window relative to another one, but only once that anchor exists. Panels anchored on Panels opened in the same burst landed on top of each other until windows opened in waves.
- **Keeping the model honest:** early Briefings mixed researched facts with general knowledge and sometimes said so in the text. Splitting research from shaping, building Sources from citations, and dropping self-declared unsourced Panels fixed it.
- **Emulator limits:** there's no speech service in the emulator, so voice Questions were cut, and a window can't be placed at an arbitrary pose, so moved Panels can't be restored.

## Accomplishments that we're proud of

- A Briefing reads like a room, not a page: the model decides what goes where.
- Every claim on screen traces to a listed source.
- It works offline: History and Samples need no network.

## What we learned

Agentic development works best with a spec, small tickets and a way for the agent to see the result. The PICO CLI's spatial screenshots and accessibility controls let Claude Code check its own work in the headset view instead of guessing.

## What's next for Mission Control

More Panel Types (maps, images), Panels that remember where you put them, voice Questions on headsets with speech recognition, and sharing a Briefing with someone else.

## Built with

kotlin · pico-spatial-sdk · spatialui · android · claude · claude-opus-5-5 · anthropic-api · claude-code · pico-cli · typescript · vercel · upstash · zod
