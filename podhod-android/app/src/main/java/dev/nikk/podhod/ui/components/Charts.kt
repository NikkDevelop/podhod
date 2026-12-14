package dev.nikk.podhod.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nikk.podhod.data.Stats
import dev.nikk.podhod.ui.theme.C
import dev.nikk.podhod.ui.theme.MonoFont
import dev.nikk.podhod.ui.theme.T
import dev.nikk.podhod.util.dayMonth

data class ChartPoint(val date: String, val value: Double)

/** Линейный график на Canvas: сетка, линия, точки, пунктир цели. */
@Composable
fun LineChart(
    points: List<ChartPoint>,
    modifier: Modifier = Modifier,
    goal: Double? = null,
    tooltip: String? = null,
    height: Dp = 132.dp
) {
    if (points.isEmpty()) return

    val values = points.map { it.value }
    var minValue = values.minOrNull() ?: 0.0
    var maxValue = values.maxOrNull() ?: 0.0
    if (goal != null) {
        minValue = minOf(minValue, goal)
        maxValue = maxOf(maxValue, goal)
    }
    if (maxValue - minValue < 1.0) {
        val middle = (maxValue + minValue) / 2.0
        minValue = middle - 0.5
        maxValue = middle + 0.5
    }
    val span = (maxValue - minValue).takeIf { it > 0.0001 } ?: 1.0

    Column(modifier.fillMaxWidth()) {
        if (tooltip != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(C.Surface2)
                        .border(1.dp, C.Line, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(tooltip, style = T.Mono.copy(fontSize = 11.sp, color = C.Text))
                }
            }
            Spacer(Modifier.height(6.dp))
        }

        Canvas(Modifier.fillMaxWidth().height(height)) {
            val padX = 10.dp.toPx()
            val padTop = 10.dp.toPx()
            val padBottom = 10.dp.toPx()
            val usableWidth = size.width - padX * 2
            val usableHeight = size.height - padTop - padBottom

            drawLine(
                color = C.Line,
                start = Offset(0f, padTop),
                end = Offset(size.width, padTop),
                strokeWidth = 1.dp.toPx()
            )
            drawLine(
                color = C.Line,
                start = Offset(0f, size.height - padBottom),
                end = Offset(size.width, size.height - padBottom),
                strokeWidth = 1.dp.toPx()
            )

            fun xFor(index: Int): Float =
                if (points.size == 1) padX + usableWidth / 2f
                else padX + usableWidth * index / (points.size - 1)

            fun yFor(value: Double): Float =
                padTop + usableHeight * (1.0 - ((value - minValue) / span)).toFloat()

            if (goal != null) {
                val goalY = yFor(goal)
                drawLine(
                    color = C.Text3,
                    start = Offset(0f, goalY),
                    end = Offset(size.width, goalY),
                    strokeWidth = 1.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(
                        floatArrayOf(6.dp.toPx(), 5.dp.toPx()),
                        0f
                    )
                )
            }

            if (points.size > 1) {
                val path = Path()
                points.indices.forEach { index ->
                    val x = xFor(index)
                    val y = yFor(points[index].value)
                    if (index == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = C.Accent,
                    style = Stroke(
                        width = 2.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }

            points.forEachIndexed { index, point ->
                val center = Offset(xFor(index), yFor(point.value))
                if (index == points.size - 1) {
                    drawCircle(C.Accent, radius = 4.5.dp.toPx(), center = center)
                } else {
                    drawCircle(C.Surface, radius = 3.5.dp.toPx(), center = center)
                    drawCircle(
                        C.Accent,
                        radius = 3.5.dp.toPx(),
                        center = center,
                        style = Stroke(width = 2.dp.toPx())
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        val labelIndices = labelIndexes(points.size)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            labelIndices.forEach { index ->
                Text(
                    dayMonth(points[index].date),
                    style = T.Mono.copy(fontSize = 10.sp, color = C.Text3),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

private fun labelIndexes(count: Int): List<Int> {
    if (count <= 1) return listOf(0)
    val raw = listOf(0, count / 3, 2 * count / 3, count - 1)
    return raw.distinct().filter { it in 0 until count }
}

/** Полоска недели с высотой столбиков по тоннажу. */
@Composable
fun WeekStrip(days: List<Stats.WeekDay>, modifier: Modifier = Modifier) {
    val maxVolume = (days.maxOfOrNull { it.volume } ?: 0.0).coerceAtLeast(1.0)
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        days.forEach { day ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.height(74.dp).fillMaxWidth(),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    val barHeight = if (day.volume > 0) {
                        (22 + 50 * (day.volume / maxVolume)).dp
                    } else {
                        6.dp
                    }
                    Box(
                        Modifier
                            .width(18.dp)
                            .height(barHeight)
                            .clip(RoundedCornerShape(4.dp))
                            .background(if (day.volume > 0) C.Accent else C.Surface3)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    day.label,
                    style = T.Tiny.copy(
                        fontFamily = MonoFont,
                        fontSize = 10.sp,
                        color = if (day.isToday) C.Text else C.Text3,
                        fontWeight = if (day.isToday) FontWeight.Medium else FontWeight.Normal
                    )
                )
            }
        }
    }
}

/** Строка объёма по группе мышц. */
@Composable
fun GroupVolumeRow(
    group: String,
    volumeText: String,
    fraction: Float,
    leader: Boolean,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            GroupDot(group)
            Spacer(Modifier.width(6.dp))
            Text(group, style = T.Body)
            Spacer(Modifier.weight(1f))
            Text(volumeText, style = T.Mono.copy(color = C.Text, fontSize = 12.sp))
        }
        Spacer(Modifier.height(6.dp))
        Box(
            Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(C.Surface3)
        ) {
            Box(
                Modifier
                    .fillMaxWidth(fraction.coerceIn(0.04f, 1f))
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(if (leader) C.Accent else C.Text3.copy(alpha = 0.55f))
            )
        }
    }
}
