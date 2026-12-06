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
import dev.missioncontrol.app.debug.DebugAutoAsk
import dev.missioncontrol.app.install.InstallId
import dev.missioncontrol.app.network.HttpBriefingSource
import dev.missioncontrol.app.panel.SystemPanel
import dev.missioncontrol.app.spatial.PanelWindows

private const val LOG_TAG = "MissionControl"

/** The Question Bar wired to a [BriefingSession]: Ask → "Preparing…" → Panels, or an Error Panel. */
@Composable
fun MissionControlBar() {
    val context = LocalContext.current
    val navigator = LocalSpatialNavigator.current
    val scope = rememberCoroutineScope()
    val session = remember {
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
        }
        BriefingSession(source, display, scope)
    }
    DisposableEffect(session) {
        BriefingSession.active.value = session
        onDispose { if (BriefingSession.active.value === session) BriefingSession.active.value = null }
    }
    val state by session.state.collectAsState()

    // Debug builds only (see DebugAutoAsk): ask a Question dropped in by adb, once, at startup.
    LaunchedEffect(Unit) {
        DebugAutoAsk.consume(context.applicationContext)
            ?.let(QuestionRules::normalize)
            ?.takeIf(QuestionRules::canAsk)
            ?.let(session::ask)
    }

    QuestionBar(
        isAsking = state.isAsking,
        status = if (state.isAsking) stringResource(R.string.status_preparing) else null,
        onAsk = session::ask,
    )
}
