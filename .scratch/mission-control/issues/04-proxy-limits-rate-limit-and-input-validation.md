# 04: Proxy limits: rate limit + input validation

**What to build:** Public judging can't run up the bill. Each install gets at most 20 Briefings per day (Expand counts as one), and the proxy rejects malformed or oversized requests. When the daily limit is hit, the user sees a clear Error Panel explaining it and suggesting History and Sample Briefings.

**Blocked by:** 03

**Status:** ready-for-agent

- [ ] The app generates a stable install ID and sends it with every proxy request
- [ ] The proxy counts requests per install ID per day and returns a typed `rate_limited` error after 20
- [ ] The proxy validates request shape and Question length, returning `invalid_request` for anything else
- [ ] The app maps `rate_limited` to an Error Panel with a clear explanation (no Retry)
- [ ] Proxy tests cover the 20th and 21st requests, the daily reset, and invalid input
