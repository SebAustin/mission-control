package dev.missioncontrol.app.history

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

object HistoryFormat {

    private val FORMAT = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH)

    /** "6 Dec 2026, 15:46" in [zone]; the original text if it isn't an ISO instant. */
    fun date(createdAt: String, zone: ZoneId = ZoneId.systemDefault()): String = try {
        FORMAT.format(Instant.parse(createdAt).atZone(zone))
    } catch (e: DateTimeParseException) {
        createdAt
    }
}
