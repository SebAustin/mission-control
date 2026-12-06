# 04: Proxy limits: rate limit + input validation

**What to build:** Public judging can't run up the bill. Each install gets at most 20 Briefings per day (Expand counts as one), and the proxy rejects malformed or oversized requests. When the daily limit is hit, the user sees a clear Error Panel explaining it and suggesting History and Sample Briefings.

**Blocked by:** 03

**Status:** resolved

- [x] The app generates a stable install ID and sends it with every proxy request
- [x] The proxy counts requests per install ID per day and returns a typed `rate_limited` error after 20
- [x] The proxy validates request shape and Question length, returning `invalid_request` for anything else
- [x] The app maps `rate_limited` to an Error Panel with a clear explanation (no Retry)
- [x] Proxy tests cover the 20th and 21st requests, the daily reset, and invalid input

**Done (2026-12-06):** The counter lives in Upstash Redis, added through the Vercel Marketplace. Each count is keyed `briefings:<installId>:<UTC date>`, and INCR and EXPIRE run in one MULTI. If the store can't be reached, requests are allowed and the failure is logged; the $25 Console cap still applies. Live check: requests 1–20 returned 200 and request 21 returned 429 `rate_limited`, before Claude was called. A body over 8 KB returns 413 and invalid input returns 400; neither uses quota. In the emulator, the user confirmed the "Daily limit reached" System Panel appears and has no Retry. Other failures still show the one-line status until ticket 08. Tests: 31 proxy (vitest), 29 Kotlin (JUnit).
