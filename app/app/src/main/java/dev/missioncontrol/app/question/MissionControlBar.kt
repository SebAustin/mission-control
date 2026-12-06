package dev.missioncontrol.app.question

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import dev.missioncontrol.app.BuildConfig
import dev.missioncontrol.app.R
import dev.missioncontrol.app.briefing.Briefing
import dev.missioncontrol.app.briefing.FailureReason
import dev.missioncontrol.app.debug.DebugAutoAsk
import dev.missioncontrol.app.history.FileBriefingStore
import dev.missioncontrol.app.history.PrefsSeedMemory
import dev.missioncontrol.app.history.SampleSeeder
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import dev.missioncontrol.app.install.InstallId
import dev.missioncontrol.app.network.HttpBriefingSource
import dev.missioncontrol.app.panel.SystemPanel
import dev.missioncontrol.app.spatial.PanelWindows
import dev.missioncontrol.app.theme.SoundCues

private const val LOG_TAG = "MissionControl"
private const val CLOSE_SETTLE_MS = 400L

/** The Question Bar wired to a [BriefingSession]: Ask → "Preparing…" → Panels, or an Error Panel. */
@Composable
fun MissionControlBar() {
    val context = LocalContext.current
    val navigator = LocalSpatialNavigator.current
    val scope = rememberCoroutineScope()
    val session = remember {
        SoundCues.init(context)
        val source = HttpBriefingSource(
            baseUrl = BuildConfig.PROXY_URL,
            installId = { InstallId.get(context.applicationContext) },
            onTransportError = { Log.w(LOG_TAG, "Proxy request failed: ${it.javaClass.simpleName}: ${it.message}") },
        )
        val display = object : BriefingDisplay {
            override suspend fun showBriefing(briefing: Briefing) {
                Log.i(LOG_TAG, "Briefing ready: " + briefing.panels.joinToString { "${it.slot.wireName}=${it.content::class.simpleName}" })
                PanelWindows.show(briefing, navigator)
            }

            override fun showSystem(panel: SystemPanel) = PanelWindows.showSystem(panel, navigator)

            override fun closeWindows(panelIds: List<String>) = PanelWindows.closeWindows(panelIds, navigator)

            override fun closeSystem() = PanelWindows.closeSystem(navigator)

            override suspend fun showMore(briefing: Briefing, newPanelIds: List<String>) {
                Log.i(LOG_TAG, "Expanded with ${newPanelIds.size} children")
                PanelWindows.showMore(briefing, newPanelIds, navigator)
            }
        }
        val store = FileBriefingStore(File(context.applicationContext.filesDir, "briefings"))
        BriefingSession(source, source, display, store, PrefsWelcomeMemory(context.applicationContext), scope)
    }
    DisposableEffect(session) {
        BriefingSession.active.value = session
        onDispose { if (BriefingSession.active.value === session) BriefingSession.active.value = null }
    }
    val state by session.state.collectAsState()

    // A Panel window closed by the user cascades to its descendants. The short pause lets an app shutdown
    // (which closes every window, this one included) cancel this coroutine before anything is marked closed.
    LaunchedEffect(session) {
        PanelWindows.userClosedSystemPanel.collect { session.systemPanelClosed() }
    }
    LaunchedEffect(session) {
        PanelWindows.userClosedPanels.collect { panelId ->
            delay(CLOSE_SETTLE_MS)
            Log.i(LOG_TAG, "Panel closed by the user: $panelId")
            session.panelClosed(panelId)
        }
    }

    // First launch greets the user; then, in debug builds only, run a command dropped in by adb (see DebugAutoAsk).
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) {
            val app = context.applicationContext
            try {
                SampleSeeder.seedOnce(FileBriefingStore(File(app.filesDir, "briefings")), SampleSeeder.bundled(app), PrefsSeedMemory(app))
            } catch (e: IOException) {
                Log.w(LOG_TAG, "Couldn't seed the Sample Briefings", e)
            }
        }
        session.showWelcomeIfFirstLaunch()
        when (val command = DebugAutoAsk.consume(context.applicationContext)) {
            null -> Unit
            ":history" -> session.showHistory()
            in Regex(":open (\\S+)") -> session.openSaved(command.removePrefix(":open ").trim())
            ":example 1", ":example 2", ":example 3" -> {
                val examples = context.resources.getStringArray(R.array.welcome_examples)
                session.askExample(examples[command.last().digitToInt() - 1])
            }
            ":expand-latest" -> {
                session.showHistory()
                session.state.map { it.history }.first { it.isNotEmpty() }.firstOrNull()?.let { session.openSaved(it.id) }
                val shown = session.state.map { it.current }.first { it != null }
                shown?.panels?.firstOrNull { it.depth == 0 }?.let { session.expand(it.id) }
            }
            ":open-latest" -> {
                session.showHistory()
                session.state.map { it.history }.first { it.isNotEmpty() }.firstOrNull()?.let { session.openSaved(it.id) }
            }
            else -> QuestionRules.normalize(command).takeIf(QuestionRules::canAsk)?.let(session::ask)
        }
    }

    QuestionBar(
        isAsking = state.isBusy,
        status = when {
            state.isAsking -> stringResource(R.string.status_preparing)
            state.expandingPanelId != null -> stringResource(R.string.status_expanding)
            else -> state.notice?.let { stringResource(expandNoticeFor(it)) }
        },
        onAsk = session::ask,
        prefill = state.prefill,
        onHistory = session::showHistory,
    )
}

/** One line on the Question Bar when an Expand fails; the Briefing stays on screen. */
private fun expandNoticeFor(reason: FailureReason): Int = when (reason) {
    FailureReason.RATE_LIMITED -> R.string.expand_failed_rate_limited
    FailureReason.NETWORK, FailureReason.TIMEOUT -> R.string.expand_failed_network
    else -> R.string.expand_failed
}

private operator fun Regex.contains(text: String?): Boolean = text != null && matches(text)
