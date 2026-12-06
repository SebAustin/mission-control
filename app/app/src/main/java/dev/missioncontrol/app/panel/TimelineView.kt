package dev.missioncontrol.app.panel

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import dev.missioncontrol.app.briefing.PanelContent
import dev.missioncontrol.app.briefing.TimelineEntry

/** Accent for the Timeline Panel Type (spec: one accent color per Panel Type; final palette in ticket 14). */
private val TIMELINE_ACCENT = Color(0xFFD9822B)
private const val DOT_RADIUS = 7f
private const val RAIL_WIDTH = 3f

/** Events top to bottom in chronological order, on a rail with one dot per event. */
@Composable
fun TimelineView(timeline: PanelContent.Timeline) {
    Column {
        timeline.entries.forEachIndexed { index, entry ->
            TimelineRow(entry, isFirst = index == 0, isLast = index == timeline.entries.lastIndex)
        }
    }
}

@Composable
private fun TimelineRow(entry: TimelineEntry, isFirst: Boolean, isLast: Boolean) {
    Row(modifier = Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        Canvas(modifier = Modifier.width(20.dp).fillMaxHeight()) {
            val x = size.width / 2
            val dotY = 18.dp.toPx()
            drawLine(TIMELINE_ACCENT, Offset(x, if (isFirst) dotY else 0f), Offset(x, if (isLast) dotY else size.height), RAIL_WIDTH)
            drawCircle(TIMELINE_ACCENT, DOT_RADIUS, Offset(x, dotY))
        }
        Column(modifier = Modifier.padding(bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(text = entry.`when`.display(), fontSize = 16.sp)
            Text(text = entry.label, fontSize = 19.sp, lineHeight = 25.sp)
        }
    }
}
