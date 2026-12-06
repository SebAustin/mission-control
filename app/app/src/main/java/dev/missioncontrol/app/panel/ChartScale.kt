package dev.missioncontrol.app.panel

import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Maps chart values onto 0..1 of the plot height. The range always includes zero, so bars grow from a real
 * baseline and negative values hang below it.
 */
data class ChartScale(val lower: Double, val upper: Double) {

    /** Where [value] sits, from 0 (bottom of the plot) to 1 (top). */
    fun fraction(value: Double): Float = ((value - lower) / (upper - lower)).toFloat()

    /** Where zero sits. */
    val baseline: Float get() = fraction(0.0)

    companion object {
        fun of(values: List<Double>): ChartScale {
            val lower = min(0.0, values.minOrNull() ?: 0.0)
            val upper = max(0.0, values.maxOrNull() ?: 0.0)
            return if (upper > lower) ChartScale(lower, upper) else ChartScale(lower, lower + 1.0)
        }

        private val SUFFIXES = listOf(1e9 to "B", 1e6 to "M", 1e3 to "k")

        /** Short label for a value: 1500 -> "1.5k", 8335897 -> "8.3M", 129.5 -> "129.5". */
        fun format(value: Double): String {
            val magnitude = abs(value)
            SUFFIXES.firstOrNull { (size, _) -> magnitude >= size }?.let { (size, suffix) ->
                return trim(String.format(Locale.US, "%.1f", value / size)) + suffix
            }
            return trim(String.format(Locale.US, "%.2f", value))
        }

        private fun trim(number: String): String = number.trimEnd('0').trimEnd('.')
    }
}
