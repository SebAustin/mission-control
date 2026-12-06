package dev.missioncontrol.app.panel

import org.junit.Assert.assertEquals
import org.junit.Test

class ChartScaleTest {

    @Test
    fun `positive values are scaled from a zero baseline`() {
        val scale = ChartScale.of(listOf(50.0, 100.0))
        assertEquals(0.0, scale.lower, 0.0)
        assertEquals(100.0, scale.upper, 0.0)
        assertEquals(0.5f, scale.fraction(50.0), 0f)
        assertEquals(0f, scale.baseline, 0f)
    }

    @Test
    fun `negative values put the baseline inside the range`() {
        val scale = ChartScale.of(listOf(-25.0, 75.0))
        assertEquals(0.25f, scale.baseline, 0f)
        assertEquals(0f, scale.fraction(-25.0), 0f)
        assertEquals(1f, scale.fraction(75.0), 0f)
    }

    @Test
    fun `all-zero values still give a usable range`() {
        val scale = ChartScale.of(listOf(0.0, 0.0))
        assertEquals(0f, scale.fraction(0.0), 0f)
    }

    @Test
    fun `values are written compactly`() {
        assertEquals("31", ChartScale.format(31.0))
        assertEquals("129.5", ChartScale.format(129.5))
        assertEquals("1.5k", ChartScale.format(1_500.0))
        assertEquals("8.3M", ChartScale.format(8_335_897.0))
        assertEquals("1.4B", ChartScale.format(1_425_000_000.0))
        assertEquals("-2.1k", ChartScale.format(-2_100.0))
        assertEquals("0.25", ChartScale.format(0.25))
    }
}
