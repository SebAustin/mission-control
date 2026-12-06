package dev.missioncontrol.app.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.Text
import dev.missioncontrol.app.R
import dev.missioncontrol.app.briefing.Panel
import dev.missioncontrol.app.briefing.PanelContent
import dev.missioncontrol.app.briefing.SourceItem
import dev.missioncontrol.app.expand.ExpandBlocker
import dev.missioncontrol.app.expand.ExpandRules
import dev.missioncontrol.app.history.HistoryFormat
import dev.missioncontrol.app.question.BriefingSession
import dev.missioncontrol.app.spatial.PanelWindows
import dev.missioncontrol.app.theme.MissionTheme

/** Content of one Panel window. [panelId] comes from the window's open() bundle. */
@Composable
fun PanelWindow(panelId: String?) {
    val context = LocalContext.current
    DisposableEffect(panelId) {
        onDispose { panelId?.let { PanelWindows.onPanelWindowDisposed(it, context.findActivity()?.isFinishing == true) } }
    }
    if (PanelWindows.isSystemTag(panelId)) {
        SystemPanelWindow()
        return
    }
    val briefing by PanelWindows.briefing.collectAsState()
    val panel = briefing?.panels?.firstOrNull { it.id == panelId }
    if (panel == null) {
        Text(text = stringResource(R.string.panel_unavailable), modifier = Modifier.padding(32.dp))
        return
    }
    PanelBody(panel, isSample = briefing?.isSample == true)
}

@Composable
private fun PanelBody(panel: Panel, isSample: Boolean) {
    PanelFrame(style = MissionTheme.styleFor(panel.content), title = panel.title, trailing = { ExpandControl(panel) }) {
        if (isSample) Text(text = stringResource(R.string.sample_label), style = MissionTheme.Type.caption)
        when (val content = panel.content) {
            is PanelContent.Summary -> Text(text = content.text, style = MissionTheme.Type.body)
            is PanelContent.Sources -> SourcesList(content.items)
            is PanelContent.Chart -> ChartView(content)
            is PanelContent.Timeline -> TimelineView(content)
        }
    }
}

/** Expand, or why it isn't available (too deep, Briefing full). Disabled while another request is running. */
@Composable
private fun ExpandControl(panel: Panel) {
    val session by BriefingSession.active.collectAsState()
    val state = session?.state?.collectAsState()?.value ?: return
    val briefing = state.current ?: return
    val blocker = ExpandRules.blocker(briefing, briefing.panels.firstOrNull { it.id == panel.id } ?: panel)
    if (blocker != null) {
        Text(
            text = stringResource(if (blocker == ExpandBlocker.TOO_DEEP) R.string.expand_blocked_depth else R.string.expand_blocked_full),
            style = MissionTheme.Type.caption,
        )
        return
    }
    val isExpanding = state.expandingPanelId == panel.id
    Button(onClick = { session?.expand(panel.id) }, enabled = !state.isBusy) {
        Text(text = stringResource(if (isExpanding) R.string.expand_running else R.string.expand_action))
    }
}

@Composable
private fun SystemPanelWindow() {
    val panel by PanelWindows.systemPanel.collectAsState()
    when (val shown = panel) {
        is SystemPanel.Error -> ErrorPanel(shown)
        SystemPanel.History -> HistoryPanel()
        SystemPanel.Welcome -> WelcomePanel()
        null -> Text(text = stringResource(R.string.panel_unavailable), modifier = Modifier.padding(32.dp))
    }
}

@Composable
private fun ErrorPanel(shown: SystemPanel.Error) {
    val session by BriefingSession.active.collectAsState()
    val isRetrying = session?.state?.collectAsState()?.value?.isAsking == true
    PanelFrame(style = MissionTheme.styleFor(shown), title = stringResource(shown.title)) {
        Text(text = stringResource(shown.body), style = MissionTheme.Type.body)
        if (shown.canRetry) {
            Button(onClick = { session?.retry() }, enabled = session != null && !isRetrying) {
                Text(text = stringResource(if (isRetrying) R.string.error_retrying else R.string.error_retry))
            }
        }
    }
}

/** First launch: what Mission Control does, how to handle Panels, and three Questions to try without typing. */
@Composable
private fun WelcomePanel() {
    val session by BriefingSession.active.collectAsState()
    // "Got it" sits in the title row so it stays in view above the examples.
    PanelFrame(
        style = MissionTheme.styleFor(SystemPanel.Welcome),
        title = stringResource(R.string.welcome_title),
        trailing = {
            Button(onClick = { session?.dismissWelcome() }, enabled = session != null) {
                Text(text = stringResource(R.string.welcome_dismiss))
            }
        },
    ) {
        Text(text = stringResource(R.string.welcome_pitch), style = MissionTheme.Type.body)
        Text(text = stringResource(R.string.welcome_hint), style = MissionTheme.Type.caption)
        Text(text = stringResource(R.string.welcome_try), style = MissionTheme.Type.caption)
        stringArrayResource(R.array.welcome_examples).forEach { example ->
            Button(onClick = { session?.askExample(example) }, enabled = session != null) { Text(text = example) }
        }
    }
}

/** Saved Briefings, newest first: Question and date, with Open and Delete. */
@Composable
private fun HistoryPanel() {
    val session by BriefingSession.active.collectAsState()
    val history = session?.state?.collectAsState()?.value?.history.orEmpty()
    PanelFrame(style = MissionTheme.styleFor(SystemPanel.History), title = stringResource(R.string.history_title)) {
        if (history.isEmpty()) {
            Text(text = stringResource(R.string.history_empty), style = MissionTheme.Type.body)
        }
        history.forEach { item ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(MissionTheme.Size.gap),
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(text = item.question, style = MissionTheme.Type.item)
                    val date = HistoryFormat.date(item.createdAt)
                    Text(
                        text = if (item.isSample) stringResource(R.string.history_sample, date) else date,
                        style = MissionTheme.Type.caption.merge(MissionTheme.Type.numeric),
                    )
                }
                Button(onClick = { session?.openSaved(item.id) }) { Text(text = stringResource(R.string.history_open)) }
                Button(onClick = { session?.deleteSaved(item.id) }) { Text(text = stringResource(R.string.history_delete)) }
            }
        }
    }
}

/** Numbered list of the pages the Briefing drew on: title, then the site it came from. Not clickable (no browser in the scene). */
@Composable
private fun SourcesList(items: List<SourceItem>) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        items.forEachIndexed { index, item ->
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(text = "%02d".format(index + 1), style = MissionTheme.Type.item.merge(MissionTheme.Type.numeric).copy(color = MissionTheme.Palette.SOURCES))
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(text = item.title, style = MissionTheme.Type.item)
                        Text(text = item.publisher ?: item.url, style = MissionTheme.Type.caption)
                    }
                }
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
