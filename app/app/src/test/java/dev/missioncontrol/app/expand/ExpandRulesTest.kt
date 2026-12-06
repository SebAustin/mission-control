package dev.missioncontrol.app.expand

import dev.missioncontrol.app.briefing.Briefing
import dev.missioncontrol.app.briefing.ChartKind
import dev.missioncontrol.app.briefing.ChartPoint
import dev.missioncontrol.app.briefing.Panel
import dev.missioncontrol.app.briefing.PanelContent
import dev.missioncontrol.app.briefing.Slot
import dev.missioncontrol.app.briefing.SourceItem
import dev.missioncontrol.app.briefing.TimelineDate
import dev.missioncontrol.app.briefing.TimelineEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpandRulesTest {

    private fun panel(id: String, depth: Int = 0, parentId: String? = null, closed: Boolean = false, content: PanelContent = PanelContent.Summary("Text of $id")) =
        Panel(id, "Title $id", Slot.CENTER, parentId, depth, closed, content)

    private fun briefing(vararg panels: Panel) = Briefing("b", "How do rockets land?", "2026-12-06T00:00:00Z", false, panels.toList())

    @Test
    fun `a top-level or first-level Panel can be expanded while there is room`() {
        val b = briefing(panel("a"), panel("b"), panel("c1", 1, "a"))
        assertNull(ExpandRules.blocker(b, b.panels[0]))
        assertNull(ExpandRules.blocker(b, b.panels[2]))
    }

    @Test
    fun `a Panel two levels deep can't be expanded`() {
        val b = briefing(panel("a"), panel("c", 1, "a"), panel("g", 2, "c"))
        assertEquals(ExpandBlocker.TOO_DEEP, ExpandRules.blocker(b, b.panels[2]))
    }

    @Test
    fun `a Briefing without room for 2 more Panels can't grow`() {
        val eleven = briefing(*Array(11) { panel("p$it") })
        assertEquals(ExpandBlocker.FULL, ExpandRules.blocker(eleven, eleven.panels[0]))
        val ten = briefing(*Array(10) { panel("p$it") })
        assertNull(ExpandRules.blocker(ten, ten.panels[0]))
    }

    @Test
    fun `the request carries the Question, the parent as text, and the other open Panels' titles`() {
        val b = briefing(panel("a"), panel("b"), panel("c", closed = true))
        val request = ExpandRules.request(b, b.panels[0])

        assertEquals("How do rockets land?", request.question)
        assertEquals(ExpandParent("a", "summary", "center", 0, "Title a", "Text of a"), request.parent)
        assertEquals(listOf("Title b"), request.context)
        assertEquals(3, request.panelCount)
    }

    @Test
    fun `every Panel Type is rendered as readable text for the request`() {
        val sources = PanelContent.Sources(listOf(SourceItem("NASA page", "https://nasa.gov", "nasa.gov")))
        val chart = PanelContent.Chart(ChartKind.BAR, "Year", "Landings", listOf(ChartPoint("2022", 60.0), ChartPoint("2023", 91.5)))
        val timeline = PanelContent.Timeline(listOf(TimelineEntry("1969-07-20", TimelineDate(1969, 7, 20), "Apollo 11 lands")))

        assertEquals("1. NASA page (nasa.gov)", ExpandRules.textOf(sources))
        assertEquals("Landings by Year: 2022 = 60, 2023 = 91.5", ExpandRules.textOf(chart))
        assertEquals("20 Jul 1969: Apollo 11 lands", ExpandRules.textOf(timeline))
        assertTrue(ExpandRules.textOf(PanelContent.Summary("x".repeat(5000))).length <= 4000)
    }
}
