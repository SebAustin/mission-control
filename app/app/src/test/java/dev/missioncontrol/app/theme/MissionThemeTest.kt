package dev.missioncontrol.app.theme

import dev.missioncontrol.app.briefing.PanelContent
import dev.missioncontrol.app.briefing.ChartKind
import dev.missioncontrol.app.panel.SystemPanel
import dev.missioncontrol.app.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class MissionThemeTest {

    private val contents = listOf(
        PanelContent.Summary("text"),
        PanelContent.Sources(emptyList()),
        PanelContent.Chart(ChartKind.BAR, "x", "y", emptyList()),
        PanelContent.Timeline(emptyList()),
    )

    @Test
    fun `every Panel Type has its own accent`() {
        val accents = contents.map { MissionTheme.styleFor(it).accent }

        assertEquals(contents.size, accents.toSet().size)
    }

    @Test
    fun `every Panel Type has its own tag`() {
        val tags = contents.map { MissionTheme.styleFor(it).tag }

        assertEquals(listOf("SUMMARY", "SOURCES", "CHART", "TIMELINE"), tags)
    }

    @Test
    fun `an Error Panel uses the alert accent, unlike any Panel Type`() {
        val error = MissionTheme.styleFor(SystemPanel.Error(R.string.error_network_title, R.string.error_network_body, true))

        assertEquals(MissionTheme.Palette.ALERT, error.accent)
        contents.forEach { assertNotEquals(error.accent, MissionTheme.styleFor(it).accent) }
    }

    @Test
    fun `History and Welcome share the neutral system accent with their own tags`() {
        val history = MissionTheme.styleFor(SystemPanel.History)
        val welcome = MissionTheme.styleFor(SystemPanel.Welcome)

        assertEquals(MissionTheme.Palette.SYSTEM, history.accent)
        assertEquals(MissionTheme.Palette.SYSTEM, welcome.accent)
        assertEquals("HISTORY", history.tag)
        assertEquals("MISSION CONTROL", welcome.tag)
    }

    @Test
    fun `numbers use tabular monospaced digits`() {
        assertEquals("tnum", MissionTheme.Type.numeric.fontFeatureSettings)
        assertEquals(androidx.compose.ui.text.font.FontFamily.Monospace, MissionTheme.Type.numeric.fontFamily)
    }
}
