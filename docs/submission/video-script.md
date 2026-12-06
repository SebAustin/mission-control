# Demo video script (under 3:00)

Recorded only with the PICO Emulator's built-in recorder: no AI-generated footage, no music. Narration in your own voice (about 400 words at a relaxed pace), or the same lines as on-screen captions. Do a full dry run first, since a live Briefing takes 30–60 s; trim that wait in the edit rather than speeding up the footage.

**Footage check before upload:** live Briefings quote whatever the web says, including brand and product names. Use the Questions below (they keep company names out of the Panels) and scan every frame of the final cut for logos or brand names. If one appears, re-record that Question.

## 0:00–0:20 · One Question fills the room

**Shot:** Fresh launch. Welcome Panel above the Question Bar. Tap "How do the populations of the five largest cities in the world compare?". Cut the wait to ~3 s showing "Preparing your Briefing…", then the Panels opening in waves, the spawn sound on each wave. Slowly look left, then right.

**Narration:** "This is Mission Control, for PICO. I ask one Question… and Claude researches it on the web, then lays the answer out around me: the main answer in front, a chart of the figures, and the sources it used."

## 0:20–1:20 · Expand, move, close

**Shot 1 (0:20–0:45):** Look at the Chart Panel's blue edge and CHART tag, then the Sources Panel's numbered list. Press **Expand** on a Summary Panel; status line reads "Expanding that Panel…"; child Panels open in a column beside it.

**Narration:** "Every Panel Type has its own colour, so I can tell them apart at a glance. Charts and timelines use monospaced figures, like an instrument panel. When something is worth a closer look, I Expand it: Claude researches just that part and opens the detail right next to it."

**Shot 2 (0:45–1:05):** Pinch and drag a Panel's bar to move it closer. Then close the parent Panel with its ×; its Expanded children close with it (close sound).

**Narration:** "Panels are real windows, so I can move them wherever I want. Closing a Panel also closes everything I Expanded from it, so the room stays tidy."

**Shot 3 (1:05–1:20):** Ask a second Question by typing it: "What were the key milestones of the Apollo program?". Show the Timeline Panel's amber rail and dates.

**Narration:** "Dates become a timeline, so a history reads like a mission log."

## 1:20–1:50 · History and Samples

**Shot:** Tap **History**. Show saved Briefings with their dates. Turn off the emulator's Wi-Fi (show the toggle), then **Open** the Mars Sample: all Panels return instantly. Then type any Question and **Ask**: the red ALERT Panel explains there's no connection, with **Retry**.

**Narration:** "Every Briefing is saved on the headset. History reopens it instantly, even offline, and three Sample Briefings work with no network at all. If something goes wrong, the app says what happened and how to fix it."

## 1:50–2:40 · How it was built

**Shot:** Screen recording is allowed here only if it comes from the emulator or your own screen capture of the tools (no generated footage). Suggested: the repo README's architecture diagram, a ticket file from `.scratch/mission-control/issues/`, and a PICO CLI spatial screenshot command running in the terminal.

**Narration:** "I built Mission Control with Claude Code. I wrote a spec and sixteen tickets, and Claude Code worked through them one at a time: tests first, then the code, then it installed the app in this emulator with the PICO CLI, took spatial screenshots, turned the camera, and pressed the buttons to check each feature before I committed it. At runtime, the app talks to Claude Opus 5.5 through a small proxy, so the API key never ships in the APK. Claude researches with web search, then a second step shapes the notes into Panels with structured output. The proxy builds the Sources list from the real search citations, so the model never writes a link itself, and every Briefing is validated before it's shown."

## 2:40–3:00 · What's next

**Shot:** Back in the room with a Briefing open; slow pull-back.

**Narration:** "Next: more Panel Types like maps and images, Panels that remember where you put them, and voice Questions on headsets that support speech. Mission Control: ask once, and get a room of answers."

## Checklist

- [ ] Recorded with the emulator's built-in recorder only
- [ ] Under 3:00 (aim for 2:50)
- [ ] No music, no third-party logos or brand names in frame
- [ ] Uploaded to YouTube as **Public**; link added to Devpost and the README
