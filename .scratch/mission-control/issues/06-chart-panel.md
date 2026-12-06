# 06: Chart Panel

**What to build:** When a topic has numbers worth comparing, the Briefing can include a Chart Panel showing a bar or line chart drawn from data the model returned, with labelled axes.

**Blocked by:** 05

**Status:** ready-for-agent

- [ ] The Chart Panel Type is in the contract (TypeScript + Kotlin): kind (bar, line), axis labels, and a series of label/value points
- [ ] The validator rejects charts with fewer than 2 points or non-numeric values (fixture tests)
- [ ] The Chart renderer draws bar and line charts legibly at the default Panel size
- [ ] The proxy prompt tells the model when to use a Chart
- [ ] In the emulator: a numeric Question (for example, comparing populations) produces a Chart Panel
