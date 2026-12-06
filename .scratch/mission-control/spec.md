# Spec: Mission Control

Status: ready-for-agent

Entry for the PICO Space Program "Build with AI" competition (submission deadline 2027-02-01 12:00 PT). Android track (Kotlin + PICO Spatial SDK), also entered in **Best Use of Frontier Models** and **Best Use of Agentic Workflow**. Solo entrant. Vocabulary follows `GLOSSARY.md`; architecture follows `docs/adr/0001` and `docs/adr/0002`.

## Problem Statement

Researching a topic on a flat screen means juggling tabs: a summary in one, sources in another, a chart somewhere else, a timeline you assemble in your head. Spatial headsets have room for all of it at once, but today's AI assistants still answer as one long column of text, so that room goes unused. The user wants to ask a question and *see* the answer laid out around them, with each part placed where it is easy to compare, dig into, or dismiss.

## Solution

Mission Control is a spatial AI workspace for the PICO Platform. The user types a **Question** into the **Question Bar** (or taps an example). An AI model researches it on the web and answers with a **Briefing**: 2–6 **Panels** of four **Panel Types** (Summary, Sources, Chart, Timeline). The model chooses each Panel's **Slot**, and the Panels appear around the Question Bar. The user moves and closes Panels with hand or controller input, and can **Expand** any Panel into child Panels that fan out beside it. Briefings are saved to **History** and reopen with Panels back in their Slots. A first-run Welcome Panel and bundled **Sample Briefings** make the app understandable and usable even without a network connection.

## User Stories

### Asking
1. As a first-time user, I want a Welcome Panel with three tappable example Questions, so that I can try the app without typing.
2. As a first-time user, I want a one-line hint on how to move and close Panels, so that I understand the spatial interactions immediately.
3. As a user, I want to type a Question into the Question Bar, so that I can ask about anything.
4. As a user, I want clear feedback that a Briefing is being prepared, so that I know the app is working during the wait.
5. As a user, I want to be stopped from sending an empty Question, so that I don't waste a request.
6. As a user, I want the Question Bar to stay open during a Briefing, so that I can ask a new Question or open History at any time.

### Receiving a Briefing
7. As a user, I want my answer split into 2–6 Panels, so that I can take in different aspects side by side.
8. As a user, I want a Summary Panel, so that I get the short answer first.
9. As a user, I want a Sources Panel listing the web pages the Briefing used, so that I can judge how credible it is.
10. As a user, I want a Chart Panel when the topic has numbers worth comparing, so that I see trends rather than read them.
11. As a user, I want a Timeline Panel when the topic has dated events, so that I understand the sequence.
12. As a user, I want the AI to choose where each Panel goes, so that related content is arranged sensibly around me.
13. As a user, I want each Panel Type to have its own accent color, so that I can tell them apart at a glance.
14. As a user, I want a subtle sound when Panels appear and close, so that changes in my space feel tangible.
15. As a user, I want Panels to appear over my passthrough surroundings, so that I stay aware of my room.

### Working with Panels
16. As a user, I want to move any Panel, so that I can arrange my space the way I think.
17. As a user, I want to close a Panel I don't need, so that my space stays uncluttered.
18. As a user, I want closing a Panel to also close the Panels Expanded from it, so that no orphaned children are left floating.
19. As a user, I want to Expand a Panel, so that I can dig deeper into exactly that part of the answer.
20. As a user, I want Expanded child Panels to stack in a column directly beneath their parent, so that I can see where they came from.
21. As a user, I want Expand to be unavailable on Panels that are already two levels deep, so that the Briefing stays manageable.
22. As a user, I want to be told when a Briefing has reached its 12-Panel limit, so that I understand why Expand is disabled.

### History & samples
23. As a user, I want each Briefing saved automatically, so that I don't lose research.
24. As a user, I want to open History from the Question Bar and see past Briefings by Question and date, so that I can find one again.
25. As a user, I want a reopened Briefing to show its Panels in their Slots, so that the layout I remember comes back.
26. As a user, I want Panels I closed to stay gone when I reopen a Briefing, so that History reflects my edits.
27. As a user, I want to delete a Briefing from History, so that I can tidy up.
28. As a user or judge, I want 2–3 Sample Briefings that open with no network, so that I can experience the app even offline.
29. As a user, I want Sample Briefings clearly labelled "Sample", so that I never mistake them for live answers.

### Failure handling
30. As a user, I want Panels with malformed content to be left out while the valid ones still appear, so that one bad Panel doesn't ruin the Briefing.
31. As a user, I want a single Error Panel with Retry when nothing could be produced or the network fails, so that I'm never left with a broken scene.
32. As a user, I want a clear message when I've hit the daily Briefing limit, so that I know to come back tomorrow or use Samples.
33. As a user, I want the app to keep working (History, Samples) when offline, so that a bad connection doesn't make it useless.

### Judge & operator
34. As a judge, I want to install the APK in the official PICO emulator with written testing instructions, so that I can evaluate the app myself.
35. As a judge, I want to know which AI tools and models built and power the app, so that I can score the AI categories.
36. As the operator, I want the Anthropic API key to live only on the proxy, so that it can't be extracted from the APK.
37. As the operator, I want a per-device daily limit and a monthly spend cap, so that public judging can't run up my bill.
38. As the operator, I want the model to be configurable on the proxy, so that I can switch model or provider without rebuilding the APK.
39. As the operator, I want Briefings to follow PICO content guidelines (no ads, no third-party branding, no identifiable people), so that the entry isn't disqualified.

## Implementation Decisions

### Modules
- **Proxy** (TypeScript, single function on Vercel Hobby, official Anthropic SDK). Owns the API key, rate limiting, model choice, the system prompt, and Briefing generation. Exposes two operations: *create Briefing* (Question) and *Expand* (Briefing context + parent Panel). Returns a Briefing payload or a typed error (`rate_limited`, `upstream_error`, `invalid_request`).
- **Briefing contract**: the JSON shape shared by the proxy and the app, mirrored in a TypeScript schema and in Kotlin types. This is the most important interface in the system: the model produces data, the app renders it.
- **Briefing validator** (Kotlin, pure). Parses a payload, validates each Panel against its Panel Type's rules, drops invalid Panels, and returns either a valid Briefing or a "nothing survived" result.
- **Layout planner** (Kotlin, pure). Maps Slots and Expand columns to `Placement`s (anchor window + top/bottom/left/right + offset); enforces the depth-2 / 12-Panel caps.
- **Briefing store** (Kotlin). Local persistence for History: Questions, Panels, Slots, parent/child links, close state, and the Sample flag. Sample Briefings ship as bundled assets that are seeded into History.
- **Spatial shell** (Kotlin, Compose + PICO SpatialUI / `PicoTheme`, no Material). The Question Bar as the default window, one WindowContainer per Panel (ADR-0001), System Panels (Welcome, Error), Panel renderers per Panel Type, and sound cues.

### Briefing contract (shape, not final field names)
- Briefing: `id`, `question`, `createdAt`, `isSample`, `panels[]`.
- Panel: `id`, `type` ∈ {summary, sources, chart, timeline}, `title`, `slot` ∈ {center, left, right, farLeft, farRight, below}, `parentId?`, `depth` (0–2), `closed`, plus type-specific content:
  - summary: short markdown-free text.
  - sources: list of {title, url, publisher?}, at least one.
  - chart: kind ∈ {bar, line}, axis labels, series of {label, value}, with at least 2 points.
  - timeline: list of {date, label}, at least 2 entries, in chronological order.
- The model decides only the *Slot* for top-level Panels. Expand children are placed by the layout planner (a column beneath the parent), not by the model.
- Slot → `Placement` mapping (decided after ticket 02):
  - **center**: top of the Question Bar (eye level; where the Summary normally goes)
  - **left** / **right**: left / right of the Question Bar
  - **farLeft** / **farRight**: left of the left Panel / right of the right Panel; if that inner Panel isn't present, they take the inner position instead
  - **below**: bottom of the Question Bar
- Expand children: the first child is placed at the bottom of its parent, and each next child at the bottom of the previous child.
- Each Briefing has 2–6 top-level Panels and at most 12 Panels in total. Children may be at most depth 2.

### Model & generation
- Default model **Claude Opus 5.5** at `low`/`medium` effort, set by one proxy config value; adaptive thinking (the default).
- Web search uses the server-side `web_search_20260209` tool with a capped `max_uses`.
- Citations and structured outputs can't share a request, so generation is two-step: (1) research and draft with web search; (2) shape the result into the Briefing contract using structured output / a strict tool. Latency for both steps is budgeted together.
- Handle `stop_reason: "refusal"` as an upstream error, and enable the server-side fallback.
- The system prompt enforces PICO content standards: no advertising, no third-party branding, no depictions of identifiable people, suitable for a public audience, English only.

### Limits & security
- The Anthropic key exists only as a Vercel environment variable (ADR-0002). It never appears in the repo or the APK.
- 20 Briefings (Expand counts as one) per device per day, keyed by an app-generated install ID. Exceeding it returns `rate_limited`.
- $25/month hard spend limit set in the Anthropic Console.
- The proxy validates input length and shape, and rejects anything else.
- The README discloses that Questions are sent to Anthropic for processing.

### Spatial behaviour
- Panels are WindowContainers in the Shared Space, so passthrough stays visible. The system provides move and close; the app listens for close to update the Briefing.
- Closing a Panel marks it and its descendants `closed` in the store.
- Reopening restores Panels to their Slots. Restoring dragged poses is not possible with the public API (ticket 02).
- Manifest includes `pico.spatial.use_experimental_api=1` (SpatialUI crashes on SDK 6.3.4 without it).
- Visual direction "mission-ops": dark translucent Panels, tabular monospaced numerals, one accent color per Panel Type, quiet spawn/close sound cues.

### Repo & delivery
- Public GitHub monorepo under MIT, with `/app` (Android) and `/proxy`. README includes build/run, emulator testing instructions, AI tools/models used, and the data disclosure.
- Project starts from the official PICO template; the SpatialUI sample is reference only.
- Milestones: W1 setup + spikes (window spawning, proxy hello-world, microphone, reading poses) → W2–3 core Question→Briefing→Panels loop → W4 Expand, close, History → W5–6 onboarding, Sample Briefings, visuals, sound → **2027-01-20 feature freeze** → W7 video, README, APK release → **submit 2027-01-30**.
- Keep Claude Code prompt logs and session history throughout; they may be requested, and they feed the video's "how it was built" section.

## Testing Decisions

- Good tests exercise **external behaviour through the highest seam**: given an input payload or user action, assert what ends up rendered or stored, not internal calls.
- **Primary seam: the Briefing contract.** A suite of fixture payloads (valid, partially invalid, fully invalid, over the cap, too deep) runs through validator → layout planner and asserts which Panels survive and where they're placed. These are pure Kotlin JVM unit tests: fast, with no emulator needed. The same fixtures validate the proxy's TypeScript schema so both sides agree.
- **Proxy:** tests with the Anthropic client mocked, covering rate limiting, input validation, error mapping (`rate_limited`, `upstream_error`, refusal), and that output always passes the shared schema.
- **Briefing store:** tests for save, reopen, cascade close, delete, and Sample seeding.
- **Spatial shell:** manual emulator checklist per milestone (spawn, move, close, Expand, History, offline Samples, Error Panel). `adb input tap` does not reliably drive spatial input, so UI automation is not attempted.
- No prior art yet; this is a greenfield repo.

## Out of Scope

- Voice input. The W1 spike (ticket 02) found no speech recognition service in the PICO Emulator 6.3, so `SpeechRecognizer` can't work there.
- Restoring user-dragged Panel positions. The W1 spike (ticket 02) found the public `Placement` API can't position a window at an arbitrary pose, so a dragged position can't be restored even if read.
- Pinning Panels.
- Panel Types beyond the four (images, 3D models, maps, video).
- A full-space Stage / immersive mode.
- Accounts, sync across devices, sharing Briefings.
- Passthrough camera access or scene understanding (not available to apps).
- Ports (mobile/XR) and the University Cup.
- Languages other than English.

## Further Notes

- **Environment:** no PICO tooling is installed yet on the development Mac (no PICO CLI, Android Studio, Android SDK or Java). Node 26 is present. Run the official setup prompt from `https://picospaceprogram.com/setup/native-kotlin.md` first. The hardware (M1 Max, 64 GB) exceeds the emulator requirements.
- **SDK facts** (checked 2026-12-05): Spatial SDK 6.3.4. Windows are opened at runtime with `spatialNavigator.openWindowContainer` and positioned relative to an anchor window. Planar windows are 320×180 to 2700×1800 dp. The emulator maps mouse to gaze/pinch, simulates passthrough, and has built-in MP4 recording for the demo.
- **Program AI credits** arrive in December via app.picospaceprogram.com. Register there by 2027-02-01 (also required for finale eligibility). Because the proxy keeps the provider swappable, credits for another vendor can be used without touching the APK.
- **Judging alignment:** Innovation (model-arranged rooms of Panels), Spatial Design (Welcome Panel, Slots, Expand columns), Technical (proxy, validation, offline Samples), Polish (mission-ops identity, sound, demo video recorded only in the emulator, never AI-generated footage).
- **Demo video script (≤3:00):** 0:00 one live Question fills the room → 0:20 Expand, move, close → 1:20 History + Sample → 1:50 how it was built with Claude Code + PICO CLI (required for both AI categories) → 2:40 what's next.
- **Prize cap:** at most 2 prizes per entrant, and at most 1 per track or category.

## Spike results (ticket 02, 2026-12-05)

- **Microphone / voice: no.** On PICO Emulator 6.3.0, `cmd package query-services -a android.speech.RecognitionService` returns no services, `settings secure voice_recognition_service` is null, and no activity handles `RECOGNIZE_SPEECH`. A "Built-In Mic" input device exists, so raw audio capture might work, but speech-to-text would need a separate cloud service. Voice stays out of scope.
- **Reading/restoring dragged window poses: no.** New windows can only be positioned with `Placement`: one of top, bottom, left or right of an anchor container, plus a single `Dp` offset (`com.pico.spatial.ui.foundation.dsl.Placement`). No public API sets an arbitrary position or rotation, so a dragged pose can't be restored even if it could be read. Reading was not built for that reason. (Entities inside containers *can* convert positions across containers via `convertPositionTo`, but that doesn't help position the window itself.)
- **Consequence for the design (resolved 2026-12-05):** "center" and Expand's "arc in front of the parent" weren't expressible with `Placement`. The Slots were remapped onto anchor + orientation + offset, with anchors allowed to be other Panels, and Expand children now stack beneath their parent. See "Model & generation" → Slot → `Placement` mapping.
