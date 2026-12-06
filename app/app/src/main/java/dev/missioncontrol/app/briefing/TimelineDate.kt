package dev.missioncontrol.app.briefing

/**
 * A Timeline date as the contract writes it: `YYYY`, `YYYY-MM` or `YYYY-MM-DD`, with a leading `-` for years BCE.
 * [month] and [day] are 0 when absent, so a bare year sorts before the months of that year. Mirrors the proxy's
 * `parseTimelineDate` / `compareTimelineDates`.
 */
data class TimelineDate(val year: Int, val month: Int, val day: Int) : Comparable<TimelineDate> {

    override fun compareTo(other: TimelineDate): Int =
        compareValuesBy(this, other, TimelineDate::year, TimelineDate::month, TimelineDate::day)

    /** "20 Jul 1969", "Dec 1968", "1972", "240 BCE". */
    fun display(): String {
        val yearText = if (year < 0) "${-year} BCE" else "$year"
        return listOfNotNull(day.takeIf { it > 0 }?.toString(), MONTHS.getOrNull(month - 1), yearText).joinToString(" ")
    }

    companion object {
        private val FORMAT = Regex("""^(-?\d{1,6})(?:-(\d{2})(?:-(\d{2}))?)?$""")
        private val MONTHS = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

        fun parse(text: String): TimelineDate? {
            val match = FORMAT.matchEntire(text) ?: return null
            val (yearText, monthText, dayText) = match.destructured
            val year = yearText.toIntOrNull() ?: return null
            val month = monthText.toIntOrNull() ?: 0
            val day = dayText.toIntOrNull() ?: 0
            if (monthText.isNotEmpty() && month !in 1..12) return null
            if (dayText.isNotEmpty() && day !in 1..daysIn(year, month)) return null
            return TimelineDate(year, month, day)
        }

        private fun daysIn(year: Int, month: Int): Int = when (month) {
            2 -> if (year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)) 29 else 28
            4, 6, 9, 11 -> 30
            else -> 31
        }
    }
}
