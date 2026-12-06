package dev.missioncontrol.app.panel

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.ui.design.Text
import dev.missioncontrol.app.briefing.ChartKind
import dev.missioncontrol.app.briefing.PanelContent
import dev.missioncontrol.app.theme.MissionTheme

private val CHART_ACCENT = MissionTheme.Palette.CHART
private val AXIS_COLOR = MissionTheme.Palette.MUTED
private val LABEL_STYLE = TextStyle(fontSize = 14.sp, color = Color(0xFF374151))

/** Values print in tabular monospaced digits so they read like instrument figures. */
private val VALUE_STYLE = MissionTheme.Type.numeric.merge(TextStyle(fontSize = 14.sp, color = Color(0xFF111827)))
private const val LABEL_BAND = 28f
private const val BAR_FILL = 0.6f
private const val POINT_RADIUS = 6f

/** Bar or line chart sized for the default Panel: y-axis label on top, x labels under each point. */
@Composable
fun ChartView(chart: PanelContent.Chart) {
    val measurer = rememberTextMeasurer()
    val scale = ChartScale.of(chart.points.map { it.value })
    val description = "${chart.yLabel} by ${chart.xLabel}: " +
        chart.points.joinToString { "${it.label} ${ChartScale.format(it.value)}" }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = chart.yLabel, style = MissionTheme.Type.caption)
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(MissionTheme.Size.chartPlotHeight)
                .semantics { contentDescription = description },
        ) {
            // Reserve a band at the top for value labels and one at the bottom for x labels.
            val plot = Size(size.width, size.height - 2 * LABEL_BAND)
            val step = plot.width / chart.points.size
            val yFor = { value: Double -> LABEL_BAND + plot.height * (1f - scale.fraction(value)) }
            val baselineY = yFor(0.0)

            drawLine(AXIS_COLOR, Offset(0f, baselineY), Offset(size.width, baselineY), strokeWidth = 2f)
            when (chart.kind) {
                ChartKind.BAR -> chart.points.forEachIndexed { i, p ->
                    val top = minOf(yFor(p.value), baselineY)
                    val barWidth = step * BAR_FILL
                    drawRect(
                        CHART_ACCENT,
                        topLeft = Offset(step * i + (step - barWidth) / 2, top),
                        size = Size(barWidth, kotlin.math.abs(yFor(p.value) - baselineY)),
                    )
                }
                ChartKind.LINE -> {
                    val centers = chart.points.mapIndexed { i, p -> Offset(step * i + step / 2, yFor(p.value)) }
                    val path = Path().apply {
                        centers.forEachIndexed { i, c -> if (i == 0) moveTo(c.x, c.y) else lineTo(c.x, c.y) }
                    }
                    drawPath(path, CHART_ACCENT, style = Stroke(width = 4f))
                    centers.forEach { drawCircle(CHART_ACCENT, POINT_RADIUS, it) }
                }
            }
            chart.points.forEachIndexed { i, p ->
                val centerX = step * i + step / 2
                val valueY = minOf(yFor(p.value), baselineY) - LABEL_BAND
                drawCentered(measurer, ChartScale.format(p.value), VALUE_STYLE, centerX, valueY, step)
                drawCentered(measurer, p.label, LABEL_STYLE, centerX, size.height - LABEL_BAND + 4f, step)
            }
        }
        Text(text = chart.xLabel, style = MissionTheme.Type.caption, modifier = Modifier.fillMaxWidth())
    }
}

/** Draws [text] centered on [centerX], at most [maxWidth] wide (ellipsized), with its top at [top]. */
private fun DrawScope.drawCentered(measurer: TextMeasurer, text: String, style: TextStyle, centerX: Float, top: Float, maxWidth: Float) {
    val layout = measurer.measure(
        text,
        style,
        overflow = TextOverflow.Ellipsis,
        maxLines = 1,
        constraints = androidx.compose.ui.unit.Constraints(maxWidth = maxWidth.toInt().coerceAtLeast(1)),
    )
    drawText(layout, topLeft = Offset(centerX - layout.size.width / 2f, top.coerceAtLeast(0f)))
}
