package dev.missioncontrol.app.layout

import dev.missioncontrol.app.briefing.Slot

/** What a new Panel window is placed next to. */
sealed interface Anchor {
    data object QuestionBar : Anchor
    data class PanelIn(val slot: Slot) : Anchor
}

/** Mirrors the four `Placement` orientations the PICO Spatial SDK supports. */
enum class Side { TOP, BOTTOM, LEFT, RIGHT }

data class PlacementSpec(val anchor: Anchor, val side: Side)

/**
 * Maps a Slot to an SDK-expressible placement (spec: "Slot → Placement mapping").
 * Pure: [occupied] is the set of Slots whose Panels are already open.
 */
object LayoutPlanner {

    fun place(slot: Slot, occupied: Set<Slot>): PlacementSpec = when (slot) {
        Slot.CENTER -> PlacementSpec(Anchor.QuestionBar, Side.TOP)
        Slot.LEFT -> PlacementSpec(Anchor.QuestionBar, Side.LEFT)
        Slot.RIGHT -> PlacementSpec(Anchor.QuestionBar, Side.RIGHT)
        Slot.BELOW -> PlacementSpec(Anchor.QuestionBar, Side.BOTTOM)
        Slot.FAR_LEFT -> chained(inner = Slot.LEFT, side = Side.LEFT, occupied = occupied)
        Slot.FAR_RIGHT -> chained(inner = Slot.RIGHT, side = Side.RIGHT, occupied = occupied)
    }

    private fun chained(inner: Slot, side: Side, occupied: Set<Slot>): PlacementSpec =
        if (inner in occupied) PlacementSpec(Anchor.PanelIn(inner), side) else place(inner, occupied)
}
