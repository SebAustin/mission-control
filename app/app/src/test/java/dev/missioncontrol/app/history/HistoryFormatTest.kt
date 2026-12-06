package dev.missioncontrol.app.history

import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryFormatTest {

    @Test
    fun `dates are shown in the headset's time zone`() {
        assertEquals("6 Dec 2026, 15:46", HistoryFormat.date("2026-12-06T15:46:05.463Z", ZoneId.of("UTC")))
        assertEquals("6 Dec 2026, 09:46", HistoryFormat.date("2026-12-06T15:46:05Z", ZoneId.of("America/Chicago")))
    }

    @Test
    fun `an unreadable date is shown as-is`() {
        assertEquals("yesterday", HistoryFormat.date("yesterday", ZoneId.of("UTC")))
    }
}
