package dev.missioncontrol.app.layout

import dev.missioncontrol.app.briefing.Slot
import org.junit.Assert.assertEquals
import org.junit.Test

class LayoutPlannerTest {

    @Test
    fun `center goes on top of the Question Bar`() {
        assertEquals(PlacementSpec(Anchor.QuestionBar, Side.TOP), LayoutPlanner.place(Slot.CENTER, occupied = emptySet()))
    }

    @Test
    fun `left and right go beside the Question Bar`() {
        assertEquals(PlacementSpec(Anchor.QuestionBar, Side.LEFT), LayoutPlanner.place(Slot.LEFT, emptySet()))
        assertEquals(PlacementSpec(Anchor.QuestionBar, Side.RIGHT), LayoutPlanner.place(Slot.RIGHT, emptySet()))
    }

    @Test
    fun `below goes under the Question Bar`() {
        assertEquals(PlacementSpec(Anchor.QuestionBar, Side.BOTTOM), LayoutPlanner.place(Slot.BELOW, emptySet()))
    }

    @Test
    fun `far slots chain off the inner Panel when it is open`() {
        assertEquals(
            PlacementSpec(Anchor.PanelIn(Slot.LEFT), Side.LEFT),
            LayoutPlanner.place(Slot.FAR_LEFT, occupied = setOf(Slot.LEFT)),
        )
        assertEquals(
            PlacementSpec(Anchor.PanelIn(Slot.RIGHT), Side.RIGHT),
            LayoutPlanner.place(Slot.FAR_RIGHT, occupied = setOf(Slot.RIGHT)),
        )
    }

    @Test
    fun `far slots fall back to the inner position when the inner Panel is missing`() {
        assertEquals(PlacementSpec(Anchor.QuestionBar, Side.LEFT), LayoutPlanner.place(Slot.FAR_LEFT, emptySet()))
        assertEquals(PlacementSpec(Anchor.QuestionBar, Side.RIGHT), LayoutPlanner.place(Slot.FAR_RIGHT, emptySet()))
    }

    @Test
    fun `plan opens inner Panels before the far Panels that chain off them`() {
        val plan = LayoutPlanner.plan(listOf(Slot.FAR_LEFT, Slot.FAR_RIGHT, Slot.CENTER, Slot.LEFT, Slot.BELOW, Slot.RIGHT))

        assertEquals(
            listOf(
                Slot.CENTER to PlacementSpec(Anchor.QuestionBar, Side.TOP),
                Slot.LEFT to PlacementSpec(Anchor.QuestionBar, Side.LEFT),
                Slot.RIGHT to PlacementSpec(Anchor.QuestionBar, Side.RIGHT),
                Slot.BELOW to PlacementSpec(Anchor.QuestionBar, Side.BOTTOM),
                Slot.FAR_LEFT to PlacementSpec(Anchor.PanelIn(Slot.LEFT), Side.LEFT),
                Slot.FAR_RIGHT to PlacementSpec(Anchor.PanelIn(Slot.RIGHT), Side.RIGHT),
            ),
            plan,
        )
    }

    @Test
    fun `plan falls back to the inner position when a far Slot has no inner Panel`() {
        assertEquals(
            listOf(
                Slot.CENTER to PlacementSpec(Anchor.QuestionBar, Side.TOP),
                Slot.FAR_LEFT to PlacementSpec(Anchor.QuestionBar, Side.LEFT),
            ),
            LayoutPlanner.plan(listOf(Slot.FAR_LEFT, Slot.CENTER)),
        )
    }

    @Test
    fun `plan places each Slot once`() {
        assertEquals(listOf(Slot.CENTER), LayoutPlanner.plan(listOf(Slot.CENTER, Slot.CENTER)).map { it.first })
    }

    private fun panel(id: String, slot: Slot = Slot.CENTER, parentId: String? = null, depth: Int = 0, closed: Boolean = false) =
        dev.missioncontrol.app.briefing.Panel(id, id, slot, parentId, depth, closed, dev.missioncontrol.app.briefing.PanelContent.Summary("x"))

    @Test
    fun `descendants stack in one column under their top-level Panel, in the order they were added`() {
        val panels = listOf(
            panel("top"), panel("left", Slot.LEFT),
            panel("c1", parentId = "left", depth = 1), panel("c2", parentId = "left", depth = 1),
            panel("g1", parentId = "c1", depth = 2),
        )
        val placed = LayoutPlanner.planBriefing(panels).flatten().associate { it.first to it.second }

        assertEquals(PlacementSpec(Anchor.Panel("left"), Side.BOTTOM), placed["c1"])
        assertEquals(PlacementSpec(Anchor.Panel("c1"), Side.BOTTOM), placed["c2"])
        assertEquals(PlacementSpec(Anchor.Panel("c2"), Side.BOTTOM), placed["g1"])
    }

    @Test
    fun `the center Panel's column grows upward, because the Question Bar is beneath it`() {
        val panels = listOf(panel("top"), panel("c1", parentId = "top", depth = 1), panel("c2", parentId = "top", depth = 1))
        val placed = LayoutPlanner.planBriefing(panels).flatten().associate { it.first to it.second }

        assertEquals(PlacementSpec(Anchor.Panel("top"), Side.TOP), placed["c1"])
        assertEquals(PlacementSpec(Anchor.Panel("c1"), Side.TOP), placed["c2"])
    }

    @Test
    fun `windows open in waves, each Panel after the one it is anchored to`() {
        val panels = listOf(
            panel("top"), panel("left", Slot.LEFT), panel("far", Slot.FAR_LEFT),
            panel("c1", parentId = "top", depth = 1), panel("c2", parentId = "top", depth = 1),
        )
        assertEquals(
            listOf(listOf("top", "left"), listOf("far", "c1"), listOf("c2")),
            LayoutPlanner.planBriefing(panels).map { wave -> wave.map { it.first } },
        )
    }

    @Test
    fun `closed Panels and anything under a closed Panel are left out`() {
        val panels = listOf(
            panel("top"), panel("c1", parentId = "top", depth = 1, closed = true), panel("g1", parentId = "c1", depth = 2),
            panel("c2", parentId = "top", depth = 1),
        )
        val placed = LayoutPlanner.planBriefing(panels).flatten().associate { it.first to it.second }

        assertEquals(setOf("top", "c2"), placed.keys)
        assertEquals(PlacementSpec(Anchor.Panel("top"), Side.TOP), placed["c2"])
    }
}
