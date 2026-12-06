package dev.missioncontrol.app.briefing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BriefingValidatorTest {

    private fun fixture(name: String): String =
        requireNotNull(javaClass.classLoader?.getResource(name)) { "Missing fixture $name" }.readText()

    private fun valid(name: String): Briefing {
        val result = BriefingValidator.validate(fixture(name))
        assertTrue("$name should validate", result is BriefingValidation.Valid)
        return (result as BriefingValidation.Valid).briefing
    }

    @Test
    fun `valid fixture produces a Summary in the center Slot and a Sources list on the right`() {
        val briefing = valid("valid-summary-and-sources-briefing.json")

        assertEquals("How do reusable rockets land?", briefing.question)
        assertEquals(listOf(Slot.CENTER, Slot.RIGHT), briefing.panels.map { it.slot })
        assertEquals("Landing on the engines", briefing.panels[0].title)
        assertTrue(briefing.panels[0].content is PanelContent.Summary)
        val sources = briefing.panels[1].content as PanelContent.Sources
        assertEquals(
            listOf(
                SourceItem("Falcon 9 first-stage landing tests", "https://en.wikipedia.org/wiki/Falcon_9_first-stage_landing_tests", "en.wikipedia.org"),
                SourceItem("How reusable rockets work", "https://www.nasa.gov/reusable-rockets", null),
            ),
            sources.items,
        )
    }

    @Test
    fun `a Sources Panel with no items is dropped and the Summary survives`() {
        assertEquals(listOf(Slot.CENTER), valid("invalid-sources-empty.json").panels.map { it.slot })
    }

    @Test
    fun `a Sources Panel with a non-web URL is dropped and the Summary survives`() {
        assertEquals(listOf("p-summary"), valid("invalid-sources-bad-url.json").panels.map { it.id })
    }

    @Test
    fun `a second top-level Panel in an occupied Slot is dropped`() {
        assertEquals(listOf("p-summary"), valid("invalid-duplicate-slot.json").panels.map { it.id })
    }

    @Test
    fun `a blank Summary is dropped and the Sources survive`() {
        assertEquals(listOf("p-sources"), valid("invalid-summary-blank-text.json").panels.map { it.id })
    }

    @Test
    fun `a Panel in an unknown Slot is dropped and the Sources survive`() {
        assertEquals(listOf("p-sources"), valid("invalid-unknown-slot.json").panels.map { it.id })
    }

    @Test
    fun `no panels leaves nothing valid`() {
        assertTrue(BriefingValidator.validate(fixture("invalid-no-panels.json")) is BriefingValidation.NothingSurvived)
    }

    @Test
    fun `malformed json leaves nothing valid`() {
        assertTrue(BriefingValidator.validate("{not json") is BriefingValidation.NothingSurvived)
    }

    @Test
    fun `invalid panels are dropped while valid ones survive`() {
        val mixed = fixture("valid-summary-and-sources-briefing.json").replace(
            "\"panels\": [",
            """"panels": [{"id":"bad","type":"summary","title":"","slot":"left","parentId":null,"depth":0,"closed":false,"content":{"text":"x"}},""",
        )
        val result = BriefingValidator.validate(mixed)

        assertTrue(result is BriefingValidation.Valid)
        assertEquals(listOf("p-summary", "p-sources"), (result as BriefingValidation.Valid).briefing.panels.map { it.id })
    }

    @Test
    fun `chart fixture produces a bar Chart with its axis labels and points`() {
        val chart = valid("valid-chart-briefing.json").panels.single { it.id == "p-chart" }

        assertEquals(Slot.LEFT, chart.slot)
        assertEquals(
            PanelContent.Chart(
                kind = ChartKind.BAR,
                xLabel = "Year",
                yLabel = "Successful landings",
                points = listOf(ChartPoint("2021", 31.0), ChartPoint("2022", 60.0), ChartPoint("2023", 91.0), ChartPoint("2024", 129.5)),
            ),
            chart.content,
        )
    }

    @Test
    fun `charts with one point, a text value or an unknown kind are dropped and the rest survive`() {
        listOf("invalid-chart-one-point.json", "invalid-chart-string-value.json", "invalid-chart-unknown-kind.json").forEach { name ->
            assertEquals(name, listOf("p-summary", "p-sources"), valid(name).panels.map { it.id })
        }
    }

    @Test
    fun `timeline fixture produces its entries in order, BCE dates included`() {
        val timeline = valid("valid-timeline-briefing.json").panels.single { it.id == "p-timeline" }.content as PanelContent.Timeline

        assertEquals(listOf("-0240", "1961-05-25", "1968-12", "1969-07-20", "1969-07-20", "1972"), timeline.entries.map { it.date })
        assertEquals("Apollo 11 lands on the Moon", timeline.entries[3].label)
    }

    @Test
    fun `timelines with one entry, entries out of order or a malformed date are dropped and the rest survive`() {
        listOf("invalid-timeline-one-entry.json", "invalid-timeline-out-of-order.json", "invalid-timeline-bad-date.json").forEach { name ->
            assertEquals(name, listOf("p-summary", "p-sources"), valid(name).panels.map { it.id })
        }
    }

    @Test
    fun `a Briefing whose Panels are all invalid leaves nothing valid`() {
        val allBroken = fixture("valid-summary-and-sources-briefing.json")
            .replace("\"slot\": \"center\"", "\"slot\": \"behind\"")
            .replace("\"slot\": \"right\"", "\"slot\": \"above\"")
        assertTrue(BriefingValidator.validate(allBroken) is BriefingValidation.NothingSurvived)
    }

    @Test
    fun `an expanded fixture keeps children and grandchildren with their parent links`() {
        val panels = valid("valid-expanded-briefing.json").panels
        assertEquals(listOf("p-summary", "p-sources", "p-c1", "p-c2", "p-g1"), panels.map { it.id })
        assertEquals(listOf(null, null, "p-summary", "p-summary", "p-c1"), panels.map { it.parentId })
        assertEquals(listOf(0, 0, 1, 1, 2), panels.map { it.depth })
    }

    @Test
    fun `children that are orphaned, too deep or at the wrong depth are dropped and the rest survive`() {
        listOf("invalid-child-orphan.json", "invalid-child-wrong-depth.json", "invalid-child-too-deep.json").forEach { name ->
            assertEquals(name, listOf("p-summary", "p-sources", "p-c1", "p-c2", "p-g1"), valid(name).panels.map { it.id })
        }
    }

    @Test
    fun `a Briefing is cut to its first 12 Panels`() {
        assertEquals(12, valid("invalid-thirteen-panels.json").panels.size)
    }
}
