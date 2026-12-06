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
}
