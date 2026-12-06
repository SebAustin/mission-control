package dev.missioncontrol.app.spatial

import android.os.Bundle
import dev.missioncontrol.app.briefing.Briefing
import dev.missioncontrol.app.briefing.Panel
import dev.missioncontrol.app.briefing.Slot
import dev.missioncontrol.app.layout.Anchor
import dev.missioncontrol.app.layout.LayoutPlanner
import dev.missioncontrol.app.layout.PlacementSpec
import dev.missioncontrol.app.layout.Side
import dev.missioncontrol.app.panel.SystemPanel
import com.pico.spatial.ui.foundation.dsl.ContainerProxy
import com.pico.spatial.ui.foundation.dsl.Placement
import com.pico.spatial.ui.foundation.dsl.PlacementContext
import com.pico.spatial.ui.platform.containers.SpatialNavigator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Bridges Briefings to PICO WindowContainers (ADR-0001: one WindowContainer per Panel).
 *
 * The SDK evaluates a container's `placement` lambda when the window is created and doesn't pass it the
 * open() bundle, so each open() enqueues its [PlacementSpec] and [placementFor] dequeues it in order.
 */
object PanelWindows {

    const val QUESTION_BAR_ID = "QuestionBar"
    const val PANEL_ID = "Panel"
    const val ARG_PANEL_ID = "panelId"

    /** Window tag (and bundle panelId) used for the single System Panel slot. */
    const val SYSTEM_PANEL_TAG = "system"

    private val current = MutableStateFlow<Briefing?>(null)
    val briefing: StateFlow<Briefing?> = current.asStateFlow()

    private val currentSystem = MutableStateFlow<SystemPanel?>(null)
    val systemPanel: StateFlow<SystemPanel?> = currentSystem.asStateFlow()

    private val pending = ArrayDeque<PlacementSpec>()
    private val lock = Any()

    fun panel(id: String?): Panel? = current.value?.panels?.firstOrNull { it.id == id }

    /** Replaces whatever Briefing is showing with [briefing], opening one window per open Panel. */
    fun show(briefing: Briefing, navigator: SpatialNavigator) {
        closeAll(navigator)
        current.value = briefing
        val open = briefing.panels.filter { !it.closed && it.depth == 0 }.associateBy { it.slot }
        LayoutPlanner.plan(open.keys).forEach { (slot, spec) ->
            val panel = open.getValue(slot)
            synchronized(lock) { pending.addLast(spec) }
            navigator.openWindowContainer(PANEL_ID, panel.id, Bundle().apply { putString(ARG_PANEL_ID, panel.id) })
        }
    }

    /** Replaces whatever is showing with one System Panel in the center Slot (on top of the Question Bar). */
    fun showSystem(panel: SystemPanel, navigator: SpatialNavigator) {
        closeAll(navigator)
        currentSystem.value = panel
        synchronized(lock) { pending.addLast(LayoutPlanner.place(Slot.CENTER, emptySet())) }
        navigator.openWindowContainer(PANEL_ID, SYSTEM_PANEL_TAG, Bundle().apply { putString(ARG_PANEL_ID, SYSTEM_PANEL_TAG) })
    }

    fun closeAll(navigator: SpatialNavigator) {
        navigator.closeWindowContainer(PANEL_ID, null)
        synchronized(lock) { pending.clear() }
        current.value = null
        currentSystem.value = null
    }

    /** The `placement` lambda for the Panel container. */
    fun placementFor(context: PlacementContext): Placement {
        val spec = synchronized(lock) { pending.removeFirstOrNull() } ?: return Placement.none()
        // If a far Panel's inner anchor isn't registered yet, place it beside the Question Bar instead.
        val anchor = resolve(spec.anchor, context.containers)
            ?: resolve(Anchor.QuestionBar, context.containers)
            ?: return Placement.none()
        return when (spec.side) {
            Side.TOP -> Placement.top(anchor)
            Side.BOTTOM -> Placement.bottom(anchor)
            Side.LEFT -> Placement.left(anchor)
            Side.RIGHT -> Placement.right(anchor)
        }
    }

    private fun resolve(anchor: Anchor, containers: List<ContainerProxy>): ContainerProxy? = when (anchor) {
        Anchor.QuestionBar -> containers.firstOrNull { it.id == QUESTION_BAR_ID }
        is Anchor.PanelIn -> {
            val tag = current.value?.panels?.firstOrNull { it.slot == anchor.slot && !it.closed }?.id
            containers.firstOrNull { it.id == PANEL_ID && it.tag == tag }
        }
    }
}
