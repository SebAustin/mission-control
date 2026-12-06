package dev.missioncontrol.app.briefing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class CloseCascadeTest {

    private fun panel(id: String, parentId: String? = null, depth: Int = 0, closed: Boolean = false) =
        Panel(id, id, Slot.CENTER, parentId, depth, closed, PanelContent.Summary("x"))

    private val briefing = Briefing(
        "b", "Q?", "2026-12-06T00:00:00Z", false,
        listOf(
            panel("top"), panel("side"),
            panel("c1", "top", 1), panel("c2", "top", 1),
            panel("g1", "c1", 2), panel("g2", "c1", 2),
            panel("s1", "side", 1),
        ),
    )

    @Test
    fun `closing a parent closes its children and grandchildren, nothing else`() {
        val (closed, newlyClosed) = CloseCascade.close(briefing, "top")

        assertEquals(listOf("top", "c1", "c2", "g1", "g2"), newlyClosed)
        assertEquals(setOf("top", "c1", "c2", "g1", "g2"), closed.panels.filter { it.closed }.map { it.id }.toSet())
        assertEquals(false, closed.panels.single { it.id == "s1" }.closed)
    }

    @Test
    fun `closing a child leaves its parent and siblings open`() {
        val (closed, newlyClosed) = CloseCascade.close(briefing, "c1")
        assertEquals(listOf("c1", "g1", "g2"), newlyClosed)
        assertEquals(setOf("c1", "g1", "g2"), closed.panels.filter { it.closed }.map { it.id }.toSet())
    }

    @Test
    fun `Panels already closed are not reported again`() {
        val (once, _) = CloseCascade.close(briefing, "c1")
        assertEquals(listOf("top", "c2"), CloseCascade.close(once, "top").second)
    }

    @Test
    fun `an unknown or already closed Panel changes nothing`() {
        assertSame(briefing, CloseCascade.close(briefing, "nope").first)
        val (once, _) = CloseCascade.close(briefing, "c2")
        assertSame(once, CloseCascade.close(once, "c2").first)
    }
}
