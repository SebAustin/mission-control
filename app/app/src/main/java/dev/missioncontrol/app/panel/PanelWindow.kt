package dev.missioncontrol.app.panel

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.Text
import dev.missioncontrol.app.R
import dev.missioncontrol.app.briefing.Panel
import dev.missioncontrol.app.briefing.PanelContent
import dev.missioncontrol.app.briefing.SourceItem
import dev.missioncontrol.app.question.BriefingSession
import dev.missioncontrol.app.spatial.PanelWindows

/** Content of one Panel window. [panelId] comes from the window's open() bundle. */
@Composable
fun PanelWindow(panelId: String?) {
    if (panelId == PanelWindows.SYSTEM_PANEL_TAG) {
        SystemPanelWindow()
        return
    }
    val briefing by PanelWindows.briefing.collectAsState()
    val panel = briefing?.panels?.firstOrNull { it.id == panelId }
    if (panel == null) {
        Text(text = stringResource(R.string.panel_unavailable), modifier = Modifier.padding(32.dp))
        return
    }
    PanelBody(panel)
}

@Composable
private fun PanelBody(panel: Panel) {
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(text = panel.title, fontSize = 28.sp)
        when (val content = panel.content) {
            is PanelContent.Summary -> Text(text = content.text, fontSize = 20.sp, lineHeight = 30.sp)
            is PanelContent.Sources -> SourcesList(content.items)
            is PanelContent.Chart -> ChartView(content)
            is PanelContent.Timeline -> TimelineView(content)
        }
    }
}

@Composable
private fun SystemPanelWindow() {
    val panel by PanelWindows.systemPanel.collectAsState()
    val shown = panel ?: run {
        Text(text = stringResource(R.string.panel_unavailable), modifier = Modifier.padding(32.dp))
        return
    }
    val session by BriefingSession.active.collectAsState()
    val isRetrying = session?.state?.collectAsState()?.value?.isAsking == true
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(text = stringResource(shown.title), fontSize = 28.sp)
        Text(text = stringResource(shown.body), fontSize = 20.sp, lineHeight = 30.sp)
        if (shown.canRetry) {
            Button(onClick = { session?.retry() }, enabled = session != null && !isRetrying) {
                Text(text = stringResource(if (isRetrying) R.string.error_retrying else R.string.error_retry))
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
                Text(text = "${index + 1}. ${item.title}", fontSize = 18.sp, lineHeight = 24.sp)
                Text(text = item.publisher ?: item.url, fontSize = 14.sp, lineHeight = 18.sp)
            }
        }
    }
}
