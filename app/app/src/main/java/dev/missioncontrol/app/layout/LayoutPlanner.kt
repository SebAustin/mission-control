package dev.missioncontrol.app.layout

import dev.missioncontrol.app.briefing.Panel as BriefingPanel
import dev.missioncontrol.app.briefing.Slot

/** What a new Panel window is placed next to. */
sealed interface Anchor {
    data object QuestionBar : Anchor
    data class PanelIn(val slot: Slot) : Anchor
    /** A specific Panel's window (its tag is the Panel id). */
    data class Panel(val id: String) : Anchor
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

    /** Inner Slots open before the far Slots that chain off them. */
    private val OPENING_ORDER = listOf(Slot.CENTER, Slot.LEFT, Slot.RIGHT, Slot.BELOW, Slot.FAR_LEFT, Slot.FAR_RIGHT)

    /**
     * Placements for a Briefing's top-level Slots, in the order their windows must open: a far Panel's anchor
     * (the inner Panel) has to exist before the far Panel is placed. Each Slot appears once.
     */
    fun plan(slots: Collection<Slot>): List<Pair<Slot, PlacementSpec>> {
        val wanted = slots.toSet()
        val occupied = mutableSetOf<Slot>()
        return OPENING_ORDER.filter { it in wanted }.map { slot ->
            (slot to place(slot, occupied.toSet())).also { occupied += slot }
        }
    }

    /**
     * Placements for every visible Panel of a Briefing, grouped into waves: a window can only be placed next to
     * one that already exists, so each wave opens after the previous one. Top-level Panels go in their Slots;
     * all descendants of a top-level Panel stack in one column beneath it, in the order they were added
     * (the first under the Panel, each next under the previous); the center Panel's column grows upward, since
     * the Question Bar is beneath it. Closed Panels, and anything under them, are left out.
     */
    fun planBriefing(panels: List<BriefingPanel>): List<List<Pair<String, PlacementSpec>>> {
        val byId = panels.associateBy { it.id }
        fun rootOf(panel: BriefingPanel): BriefingPanel? {
            var current = panel
            while (true) {
                if (current.closed) return null
                val parentId = current.parentId ?: return current
                current = byId[parentId] ?: return null
            }
        }

        val topLevel = panels.filter { it.depth == 0 && !it.closed }.associateBy { it.slot }
        val placed = mutableListOf<Triple<Int, String, PlacementSpec>>()
        val waveOf = mutableMapOf<String, Int>()

        plan(topLevel.keys).forEach { (slot, spec) ->
            val panel = topLevel.getValue(slot)
            val anchor = spec.anchor
            val resolved = if (anchor is Anchor.PanelIn) spec.copy(anchor = Anchor.Panel(topLevel.getValue(anchor.slot).id)) else spec
            val wave = if (resolved.anchor is Anchor.QuestionBar) 0 else 1
            waveOf[panel.id] = wave
            placed += Triple(wave, panel.id, resolved)
        }
        plan(topLevel.keys).forEach { (slot, _) ->
            val top = topLevel.getValue(slot)
            val column = panels.filter { it.depth > 0 && rootOf(it)?.id == top.id }
            // The center Panel sits on top of the Question Bar, so its column grows upward instead.
            val side = if (top.slot == Slot.CENTER) Side.TOP else Side.BOTTOM
            var previous = top.id
            column.forEachIndexed { index, child ->
                placed += Triple(waveOf.getValue(top.id) + index + 1, child.id, PlacementSpec(Anchor.Panel(previous), side))
                previous = child.id
            }
        }
        return placed.groupBy { it.first }.toSortedMap().values.map { wave -> wave.map { it.second to it.third } }
    }

    private fun chained(inner: Slot, side: Side, occupied: Set<Slot>): PlacementSpec =
        if (inner in occupied) PlacementSpec(Anchor.PanelIn(inner), side) else place(inner, occupied)
}
