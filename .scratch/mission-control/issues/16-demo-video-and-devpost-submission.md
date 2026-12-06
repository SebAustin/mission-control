# 16: Demo video & Devpost submission

**What to build:** The entry is submitted by 2027-01-30, two days before the deadline: a demo video under 3 minutes recorded in the emulator, and a complete Devpost form.

**Blocked by:** 15

**Status:** ready-for-human

- [ ] The video is recorded with the emulator's built-in recorder, with no AI-generated footage, following the script: 0:00 one live Question fills the room → 0:20 Expand, move, close → 1:20 History + Sample → 1:50 how it was built with Claude Code + PICO CLI → 2:40 what's next
- [ ] The video is under 3:00, publicly visible on YouTube, and contains no third-party trademarks or unlicensed music
- [ ] The Devpost form is complete: inspiration, how it was built (AI tools and models, and how), Android track, Best Use of Frontier Models, Best Use of Agentic Workflow, future plans, repo URL, APK link, video link
- [ ] Registered on app.picospaceprogram.com by 2027-02-01 (for program benefits and finale eligibility) and joined the PICO Discord
- [ ] Claude Code prompt logs and session history are kept, in case they're requested

**Prepared (2026-12-06):** The recording, upload, Devpost submission, registration and Discord are yours; these drafts are ready for them:

- `docs/submission/video-script.md`: shot list and narration timed to the spec's script (0:00 Question fills the room → 0:20 Expand, move, close → 1:20 History + Sample offline + Error Panel → 1:50 how it was built → 2:40 what's next), about 400 words of narration. It uses the cities and Apollo Questions and the Mars Sample because live Briefings quote brand names (the rockets Briefing names SpaceX and Falcon 9); check every frame for brands before uploading.
- `docs/submission/devpost.md`: every Devpost section (tagline, inspiration, what it does, how it was built with the model and the agentic workflow, challenges, accomplishments, learnings, what's next, built-with), plus the three tracks and the repo, APK and video links (APK and video to fill in).
- Session logs: `tools/logs/backup_sessions.sh` copies this project's Claude Code logs to `~/Documents/mission-control-session-logs`, outside the repo, with Anthropic keys redacted (the log contains the key pasted early in the project; the script refuses to keep a copy if any key survives). Run it again before submitting, since the log keeps growing.
