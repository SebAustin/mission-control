package dev.missioncontrol.app.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.missioncontrol.app.briefing.PanelContent
import dev.missioncontrol.app.panel.SystemPanel

/** How a Panel announces what it is: an accent (title-bar edge, rails, marks) and a short tag above the title. */
data class PanelStyle(val accent: Color, val tag: String)

/**
 * Mission Control's design tokens, defined once and used on top of PicoTheme's components (no Material).
 * Mission-ops look: one signal colour per Panel Type, monospaced tags and figures, compact Panels.
 */
object MissionTheme {

    /** Accents double as text colour for tags and figures, so each keeps at least 4.5:1 contrast on the light Panel glass. */
    object Palette {
        val SUMMARY = Color(0xFF0A6E63)
        val SOURCES = Color(0xFF6447C4)
        val CHART = Color(0xFF1F5FC4)
        val TIMELINE = Color(0xFF975008)
        val ALERT = Color(0xFFC2292E)
        val SYSTEM = Color(0xFF535C6E)

        /** Axis lines and secondary marks on the light Panel glass. */
        val MUTED = Color(0xFF6B7280)
    }

    object Type {
        val title = TextStyle(fontSize = 26.sp, lineHeight = 32.sp, fontWeight = FontWeight.SemiBold)
        val body = TextStyle(fontSize = 19.sp, lineHeight = 28.sp)
        val item = TextStyle(fontSize = 18.sp, lineHeight = 24.sp)
        val caption = TextStyle(fontSize = 14.sp, lineHeight = 18.sp)

        /** Panel tag ("CHART", "SOURCES"…): small monospaced capitals, spaced like a console label. */
        val tag = TextStyle(fontSize = 13.sp, fontFamily = FontFamily.Monospace, letterSpacing = 2.sp, fontWeight = FontWeight.Medium)

        /** Figures in Charts and dates in Timelines: tabular monospaced digits, so columns of numbers line up. */
        val numeric = TextStyle(fontFamily = FontFamily.Monospace, fontFeatureSettings = "tnum")
    }

    object Size {
        /** Compact enough that the far Slots stay inside the default field of view. */
        val panelWidth = 780.dp
        val panelHeight = 480.dp
        val panelPadding = 28.dp
        val gap = 14.dp
        val accentEdgeWidth = 6.dp
        val chartPlotHeight = 220.dp
    }

    fun styleFor(content: PanelContent): PanelStyle = when (content) {
        is PanelContent.Summary -> PanelStyle(Palette.SUMMARY, "SUMMARY")
        is PanelContent.Sources -> PanelStyle(Palette.SOURCES, "SOURCES")
        is PanelContent.Chart -> PanelStyle(Palette.CHART, "CHART")
        is PanelContent.Timeline -> PanelStyle(Palette.TIMELINE, "TIMELINE")
    }

    fun styleFor(panel: SystemPanel): PanelStyle = when (panel) {
        is SystemPanel.Error -> PanelStyle(Palette.ALERT, "ALERT")
        SystemPanel.History -> PanelStyle(Palette.SYSTEM, "HISTORY")
        SystemPanel.Welcome -> PanelStyle(Palette.SYSTEM, "MISSION CONTROL")
    }
}
