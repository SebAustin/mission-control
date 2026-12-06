package dev.missioncontrol.app.briefing

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TimelineDateTest {

    @Test
    fun `parses years, months and days, BCE included`() {
        assertEquals(TimelineDate(1969, 0, 0), TimelineDate.parse("1969"))
        assertEquals(TimelineDate(1969, 7, 0), TimelineDate.parse("1969-07"))
        assertEquals(TimelineDate(1969, 7, 20), TimelineDate.parse("1969-07-20"))
        assertEquals(TimelineDate(-500, 0, 0), TimelineDate.parse("-0500"))
    }

    @Test
    fun `rejects anything that is not a real date in that form`() {
        listOf("July 1969", "1969-13", "1969-02-30", "1969-7-20", "", "19690720", "1969-00").forEach {
            assertNull(it, TimelineDate.parse(it))
        }
        assertEquals(TimelineDate(2024, 2, 29), TimelineDate.parse("2024-02-29"))
        assertNull(TimelineDate.parse("2023-02-29"))
    }

    @Test
    fun `orders by year, then month, then day, a bare year first`() {
        val sorted = listOf("1969-07-20", "-0500", "1969", "1968-12", "1969-07").sortedBy { TimelineDate.parse(it) }
        assertEquals(listOf("-0500", "1968-12", "1969", "1969-07", "1969-07-20"), sorted)
    }

    @Test
    fun `formats dates for reading`() {
        assertEquals("20 Jul 1969", TimelineDate.parse("1969-07-20")?.display())
        assertEquals("Dec 1968", TimelineDate.parse("1968-12")?.display())
        assertEquals("1972", TimelineDate.parse("1972")?.display())
        assertEquals("240 BCE", TimelineDate.parse("-0240")?.display())
        assertEquals("15 Mar 44 BCE", TimelineDate.parse("-44-03-15")?.display())
    }
}
