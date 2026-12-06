package dev.missioncontrol.app.panel

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.pico.spatial.ui.design.Text
import dev.missioncontrol.app.theme.MissionTheme
import dev.missioncontrol.app.theme.PanelStyle

/**
 * Every Panel's chrome: an accent edge down the left side, the Panel Type's tag above the title,
 * and an optional control at the end of the title row. The body scrolls inside the compact window.
 */
@Composable
fun PanelFrame(
    style: PanelStyle,
    title: String,
    trailing: @Composable RowScope.() -> Unit = {},
    body: @Composable ColumnScope.() -> Unit,
) {
    Row(modifier = Modifier.fillMaxSize()) {
        Box(modifier = Modifier.width(MissionTheme.Size.accentEdgeWidth).fillMaxHeight().background(style.accent))
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight()
                .padding(MissionTheme.Size.panelPadding)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(MissionTheme.Size.gap),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(MissionTheme.Size.gap)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = style.tag, style = MissionTheme.Type.tag.copy(color = style.accent))
                    Text(text = title, style = MissionTheme.Type.title)
                }
                trailing()
            }
            body()
        }
    }
}
