package dev.missioncontrol.app.question

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.pico.spatial.ui.platform.containers.LocalSpatialNavigator
import dev.missioncontrol.app.BuildConfig
import dev.missioncontrol.app.R
import dev.missioncontrol.app.briefing.BriefingOutcome
import dev.missioncontrol.app.briefing.FailureReason
import dev.missioncontrol.app.install.InstallId
import dev.missioncontrol.app.network.HttpBriefingSource
import dev.missioncontrol.app.panel.SystemPanels
import dev.missioncontrol.app.spatial.PanelWindows
import kotlinx.coroutines.launch

/** The Question Bar wired to the proxy: Ask → loading → Panels open, or a one-line failure message. */
@Composable
fun MissionControlBar() {
    val context = LocalContext.current
    val navigator = LocalSpatialNavigator.current
    val scope = rememberCoroutineScope()
    val source = remember {
        HttpBriefingSource(baseUrl = BuildConfig.PROXY_URL, installId = { InstallId.get(context.applicationContext) })
    }
    var isAsking by remember { mutableStateOf(false) }
    @StringRes var statusRes by remember { mutableStateOf<Int?>(null) }

    QuestionBar(
        isAsking = isAsking,
        status = statusRes?.let { stringResource(it) },
        onAsk = { question ->
            isAsking = true
            statusRes = R.string.status_preparing
            scope.launch {
                when (val outcome = source.ask(question)) {
                    is BriefingOutcome.Ready -> {
                        PanelWindows.show(outcome.briefing, navigator)
                        statusRes = null
                    }
                    is BriefingOutcome.Failed -> {
                        val systemPanel = SystemPanels.forFailure(outcome.reason)
                        if (systemPanel != null) PanelWindows.showSystem(systemPanel, navigator)
                        statusRes = messageFor(outcome.reason)
                    }
                }
                isAsking = false
            }
        },
    )
}

@StringRes
private fun messageFor(reason: FailureReason): Int = when (reason) {
    FailureReason.RATE_LIMITED -> R.string.status_rate_limited
    FailureReason.NETWORK -> R.string.status_network
    FailureReason.NOT_CONFIGURED -> R.string.status_not_configured
    FailureReason.INVALID_REQUEST,
    FailureReason.UPSTREAM,
    FailureReason.NOTHING_VALID,
    -> R.string.status_upstream
}
