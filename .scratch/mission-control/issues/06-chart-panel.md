# 06: Chart Panel

**What to build:** When a topic has numbers worth comparing, the Briefing can include a Chart Panel showing a bar or line chart drawn from data the model returned, with labelled axes.

**Blocked by:** 05

**Status:** resolved

- [x] The Chart Panel Type is in the contract (TypeScript + Kotlin): kind (bar, line), axis labels, and a series of label/value points
- [x] The validator rejects charts with fewer than 2 points or non-numeric values (fixture tests)
- [x] The Chart renderer draws bar and line charts legibly at the default Panel size
- [x] The proxy prompt tells the model when to use a Chart
- [x] In the emulator: a numeric Question (for example, comparing populations) produces a Chart Panel

**Done (2026-12-06):** Chart content is `{kind: bar|line, xLabel, yLabel, points: [{label, value}]}` with 2–12 points, and each value must be a finite JSON number. The proxy's layout step may add one Chart, using only numbers stated in the research notes; with a Chart, at most 4 Summaries are kept. The proxy also drops unusable points, and drops the Chart entirely if fewer than 2 points remain. `keepChartInView` moves a far Chart into an inner Slot (left, right or below). The app draws Charts on a Canvas, scaled from a zero baseline by `ChartScale`, with values like 8.3M or 1.5k and a content description for accessibility.

Live checks: "How do the populations of the five largest cities in the world compare?" produced a bar Chart (Jakarta 41.9 … Shanghai 29.6, in millions). "Why is the sky blue?" correctly produced no Chart. In the emulator, the Chart appears to the left of the Question Bar.

Fixed along the way (bug from ticket 05): far Panels opened in the same burst as their inner anchor found no anchor and landed on top of it. `PanelWindows.show` now opens the inner Slots, waits 700 ms, then opens the far Slots; an anchor fallback is logged. Tests: 65 proxy, 41 Kotlin.
