package dev.missioncontrol.app.spatial

import android.os.Bundle
import android.util.Log
import dev.missioncontrol.app.briefing.Briefing
import dev.missioncontrol.app.briefing.Panel
import dev.missioncontrol.app.briefing.Slot
import dev.missioncontrol.app.layout.Anchor
import dev.missioncontrol.app.layout.LayoutPlanner
import dev.missioncontrol.app.layout.PlacementSpec
import dev.missioncontrol.app.layout.Side
import dev.missioncontrol.app.panel.SystemPanel
import dev.missioncontrol.app.theme.Cue
import dev.missioncontrol.app.theme.SoundCues
import com.pico.spatial.ui.foundation.dsl.ContainerProxy
import com.pico.spatial.ui.foundation.dsl.Placement
import com.pico.spatial.ui.foundation.dsl.PlacementContext
import com.pico.spatial.ui.platform.containers.SpatialNavigator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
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

    /**
     * Prefix of System Panel window tags. Each System Panel gets a fresh tag ("system-1", "system-2"…): closing a
     * window is asynchronous, and the SDK rejects opening a tag whose previous window is still closing.
     */
    const val SYSTEM_TAG_PREFIX = "system-"

    fun isSystemTag(panelId: String?): Boolean = panelId?.startsWith(SYSTEM_TAG_PREFIX) == true

    private var systemSequence = 0
    private var systemTag: String? = null

    private val current = MutableStateFlow<Briefing?>(null)
    val briefing: StateFlow<Briefing?> = current.asStateFlow()

    private val currentSystem = MutableStateFlow<SystemPanel?>(null)
    val systemPanel: StateFlow<SystemPanel?> = currentSystem.asStateFlow()

    private val pending = ArrayDeque<PlacementSpec>()
    private val lock = Any()

    /** Windows the app itself is closing; their disposal is not a user's close. */
    private val expectedCloses = mutableSetOf<String>()

    private val closedByUser = MutableSharedFlow<String>(extraBufferCapacity = 16)

    /** Panel ids whose windows the user closed (system close button), as opposed to the app replacing the scene. */
    val userClosedPanels: SharedFlow<String> = closedByUser.asSharedFlow()

    private val systemClosedByUser = MutableSharedFlow<Unit>(extraBufferCapacity = 4)

    /** The System Panel window was closed by the user. */
    val userClosedSystemPanel: SharedFlow<Unit> = systemClosedByUser.asSharedFlow()

    fun panel(id: String?): Panel? = current.value?.panels?.firstOrNull { it.id == id }

    /**
     * Pause between waves of windows: opening a window is asynchronous, so a Panel anchored on another one
     * opened in the same burst would find no anchor and land on top of something else.
     */
    private const val WAVE_DELAY_MS = 700L

    /** Replaces whatever Briefing is showing with [briefing]: every visible Panel, in its Slot or column. */
    suspend fun show(briefing: Briefing, navigator: SpatialNavigator) {
        closeAll(navigator)
        current.value = briefing
        openWaves(briefing, LayoutPlanner.planBriefing(briefing.panels), navigator)
    }

    /** Updates the showing Briefing to [briefing] and opens only [newPanelIds] (Expand children). */
    suspend fun showMore(briefing: Briefing, newPanelIds: List<String>, navigator: SpatialNavigator) {
        current.value = briefing
        val waves = LayoutPlanner.planBriefing(briefing.panels)
            .map { wave -> wave.filter { (id, _) -> id in newPanelIds } }
            .filter { it.isNotEmpty() }
        openWaves(briefing, waves, navigator)
    }

    private suspend fun openWaves(briefing: Briefing, waves: List<List<Pair<String, PlacementSpec>>>, navigator: SpatialNavigator) {
        val byId = briefing.panels.associateBy { it.id }
        waves.forEachIndexed { index, wave ->
            if (index > 0) {
                delay(WAVE_DELAY_MS)
                if (current.value?.id != briefing.id) return // replaced or closed meanwhile
            }
            wave.forEach { (id, spec) -> byId[id]?.let { open(it, spec, navigator) } }
        }
    }

    private fun open(panel: Panel, spec: PlacementSpec, navigator: SpatialNavigator) {
        synchronized(lock) { pending.addLast(spec) }
        navigator.openWindowContainer(PANEL_ID, panel.id, Bundle().apply { putString(ARG_PANEL_ID, panel.id) })
        SoundCues.play(Cue.SPAWN)
    }

    /** Replaces whatever is showing with one System Panel in the center Slot (on top of the Question Bar). */
    fun showSystem(panel: SystemPanel, navigator: SpatialNavigator) {
        closeAll(navigator)
        currentSystem.value = panel
        synchronized(lock) { pending.addLast(LayoutPlanner.place(Slot.CENTER, emptySet())) }
        val tag = "$SYSTEM_TAG_PREFIX${++systemSequence}"
        systemTag = tag
        navigator.openWindowContainer(PANEL_ID, tag, Bundle().apply { putString(ARG_PANEL_ID, tag) })
        SoundCues.play(Cue.SPAWN)
    }

    /** Closes these Panels' windows (the app's own close, so it isn't reported as a user's). */
    fun closeWindows(panelIds: List<String>, navigator: SpatialNavigator) {
        synchronized(lock) { expectedCloses += panelIds }
        panelIds.forEach { navigator.closeWindowContainer(PANEL_ID, it) }
    }

    /**
     * Called when a Panel window's content goes away. [finishing] is whether its host activity is finishing, i.e.
     * the window itself closed rather than being recreated. Reports a user's close unless the app closed it.
     */
    fun onPanelWindowDisposed(panelId: String, finishing: Boolean) {
        if (!finishing) return
        val expected = synchronized(lock) { expectedCloses.remove(panelId) }
        if (expected) return
        SoundCues.play(Cue.CLOSE)
        if (isSystemTag(panelId)) systemClosedByUser.tryEmit(Unit) else closedByUser.tryEmit(panelId)
    }

    /** Closes the System Panel's window, if one is showing. */
    fun closeSystem(navigator: SpatialNavigator) {
        if (currentSystem.value == null) return
        val tag = systemTag ?: return
        synchronized(lock) { expectedCloses += tag }
        navigator.closeWindowContainer(PANEL_ID, tag)
        systemTag = null
        currentSystem.value = null
    }

    fun closeAll(navigator: SpatialNavigator) {
        val open = current.value?.panels.orEmpty().filterNot { it.closed }.map { it.id } +
            listOfNotNull(systemTag.takeIf { currentSystem.value != null })
        synchronized(lock) { expectedCloses += open }
        navigator.closeWindowContainer(PANEL_ID, null)
        synchronized(lock) { pending.clear() }
        current.value = null
        currentSystem.value = null
        systemTag = null
    }

    /** The `placement` lambda for the Panel container. */
    fun placementFor(context: PlacementContext): Placement {
        val spec = synchronized(lock) { pending.removeFirstOrNull() } ?: return Placement.none()
        // If an anchor Panel isn't registered yet, place the window beside the Question Bar instead.
        val anchor = resolve(spec.anchor, context.containers)
            ?: resolve(Anchor.QuestionBar, context.containers).also {
                Log.w("MissionControl", "Anchor ${spec.anchor} not open yet; placing beside the Question Bar")
            }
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
            val tag = current.value?.panels?.firstOrNull { it.slot == anchor.slot && it.depth == 0 && !it.closed }?.id
            containers.firstOrNull { it.id == PANEL_ID && it.tag == tag }
        }
        is Anchor.Panel -> containers.firstOrNull { it.id == PANEL_ID && it.tag == anchor.id }
    }
}
