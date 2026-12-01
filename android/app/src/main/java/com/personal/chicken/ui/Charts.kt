package com.personal.chicken.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max

/** Where a label sits against the point it is drawn at, as SwiftUI's `UnitPoint`: 0 left/top, 1 right/bottom. */
private data class Anchor(val x: Float, val y: Float)

/**
 * The trend chart of Statistics and the progress sheet (`WeightTrendChart` on iOS): graph paper, the line with a soft
 * fill, a small dot on every earlier reading and a full-size one on the newest. With [goalAsPoint] it ends in a dashed
 * run to a goal ring at the right edge. With [pointLabels], tapping shows the nearest reading.
 */
@Composable
fun WeightTrendChart(
    values: List<Double?>,
    line: Color,
    modifier: Modifier = Modifier,
    goal: Double? = null,
    goalLabel: String? = null,
    currentLabel: String? = null,
    quietGrid: Boolean = false,
    goalAsPoint: Boolean = false,
    domain: ClosedFloatingPointRange<Double>? = null,
    positions: List<Double>? = null,
    pointLabels: List<String>? = null,
    reservesGoalSpace: Boolean = false,
) {
    var selected by remember(values, positions) { mutableStateOf<Int?>(null) }
    val measurer = rememberTextMeasurer()
    val known = values.filterNotNull()
    val goalPoint = goalAsPoint && goal != null
    val goalLayout = goalPoint || reservesGoalSpace
    val tap = if (!pointLabels.isNullOrEmpty()) Modifier.pointerInput(known, positions, goalLayout) {
        detectTapGestures { location ->
            val nearest = known.indices.minByOrNull { abs(chartX(it, known.size, size.width.toFloat(), positions, goalLayout, density) - location.x) }
            selected = if (nearest == selected) null else nearest
        }
    } else Modifier

    Canvas(modifier.then(tap)) {
        drawGrid(quietGrid)
        val ranged = known + listOfNotNull(goal)
        val rawMin = ranged.minOrNull() ?: 0.0
        val rawMax = ranged.maxOrNull() ?: 1.0
        // With a weight written beside today's point, leave a label's height of room above and below the line.
        val pad = max((rawMax - rawMin) * (if (currentLabel != null) 0.3 else 0.08), 0.2)
        val minV = domain?.start ?: (rawMin - pad)
        val maxV = domain?.endInclusive ?: (rawMax + pad)
        val span = max(maxV - minV, 0.1)
        val inset = (if (goalLayout) 6 else 4).dp.toPx()
        val plotW = size.width - 2 * inset
        val plotH = size.height - 2 * inset
        fun y(v: Double) = inset + plotH * (1 - ((v - minV) / span).toFloat())

        val points = known.mapIndexed { i, v -> Offset(chartX(i, known.size, size.width, positions, goalLayout, density), y(v)) }
        if (points.isEmpty()) return@Canvas
        val first = points.first()
        val last = points.last()

        val fill = Path().apply {
            moveTo(first.x, size.height)
            lineTo(first.x, first.y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
            lineTo(last.x, size.height)
            close()
        }
        drawPath(fill, line.copy(alpha = 0.16f))
        val stroke = Path().apply {
            moveTo(first.x, first.y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(stroke, line, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

        var goalY: Float? = null
        if (goalPoint && goal != null) {
            val target = Offset(inset + plotW, y(goal))
            goalY = target.y
            drawLine(
                line, last, target, 2.dp.toPx(), StrokeCap.Round,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 9.dp.toPx())),
            )
            drawCircle(ChickenColors.surface, 4.5.dp.toPx(), target)
            drawCircle(line, 4.5.dp.toPx(), target, style = Stroke(2.dp.toPx()))
            if (goalLabel != null) {
                // Left of the point, level with it, clear of the dashed line rising from the left.
                drawLabel(measurer, goalLabel, ChickenSize.callout, ChickenColors.fgSecondary, Offset(target.x - 10.dp.toPx(), max(target.y, 10.dp.toPx())), Anchor(1f, 0.5f))
            }
        }

        // Every earlier reading is a small dot on the line; the newest keeps the full-size one.
        points.dropLast(1).forEach { drawCircle(line, 2.5.dp.toPx(), it) }
        drawCircle(line, 4.5.dp.toPx(), last)

        if (currentLabel != null) {
            // On the side of the point away from the dashed line to the goal: above it when the line falls, below
            // when it rises. Right of the point when it stands at the left edge (a first weigh-in), else left of it.
            val above = goalY?.let { it >= last.y } ?: (last.y > 24.dp.toPx())
            val nearLeft = last.x < size.width / 2
            drawLabel(
                measurer, currentLabel, ChickenSize.row, ChickenColors.fgPrimary,
                Offset(if (nearLeft) last.x + 8.dp.toPx() else last.x - 4.dp.toPx(), if (above) last.y - 8.dp.toPx() else last.y + 8.dp.toPx()),
                Anchor(if (nearLeft) 0f else 1f, if (above) 1f else 0f),
            )
        }

        // The tapped point: a ring around it and its date and value above it.
        val chosen = selected
        if (chosen != null && pointLabels != null && chosen < points.size && chosen < pointLabels.size) {
            val point = points[chosen]
            drawCircle(line, 7.dp.toPx(), point, style = Stroke(2.dp.toPx()))
            val above = point.y > 28.dp.toPx()
            drawLabel(
                measurer, pointLabels[chosen], ChickenSize.callout, ChickenColors.fgPrimary,
                Offset(point.x, if (above) point.y - 12.dp.toPx() else point.y + 12.dp.toPx()),
                Anchor(0.5f, if (above) 1f else 0f),
            )
        }
    }
}

/** With the goal drawn at the right edge, the dated points use this share of the width. */
const val GOAL_RESERVE = 0.75f

/** Where the point at [index] of [count] known values sits across a chart [width] px wide. */
fun chartX(index: Int, count: Int, width: Float, positions: List<Double>?, goalPoint: Boolean, density: Float): Float {
    // The goal ring needs a little more room than a dot at the plot's edge.
    val inset = (if (goalPoint) 6 else 4) * density
    val plotW = width - 2 * inset
    if (positions != null && index < positions.size) {
        // With the goal at the right edge, dated points keep clear of it so the dash to the goal never stands upright
        // on today's point.
        return inset + plotW * positions[index].toFloat() * (if (goalPoint) GOAL_RESERVE else 1f)
    }
    // The newest reading is always today, on the right edge, so a single reading sits there too.
    if (count == 1 && !goalPoint) return inset + plotW
    // One more slot on the right for the goal point.
    val slots = max(count - (if (goalPoint) 0 else 1), 1)
    return inset + plotW * index / slots
}

/** 8 dp graph paper; every fourth line stronger, or only those, faint, for a [quiet] grid. */
private fun DrawScope.drawGrid(quiet: Boolean) {
    val cell = 8.dp.toPx()
    var i = 0
    var x = 0f
    while (x <= size.width) {
        if (!quiet || i % 4 == 0) {
            val major = !quiet && i % 4 == 0
            drawLine(if (major) ChickenColors.gridStrong else ChickenColors.gridWeak, Offset(x, 0f), Offset(x, size.height), (if (major) 2 else 1).dp.toPx())
        }
        x += cell; i++
    }
    i = 0
    var y = 0f
    while (y <= size.height) {
        if (!quiet || i % 4 == 0) {
            val major = !quiet && i % 4 == 0
            drawLine(if (major) ChickenColors.gridStrong else ChickenColors.gridWeak, Offset(0f, y), Offset(size.width, y), (if (major) 2 else 1).dp.toPx())
        }
        y += cell; i++
    }
}

/**
 * A value label on a small patch of the card colour, so grid and trend lines stop at its edge instead of running
 * through the numbers. Kept inside the canvas, so a label by a point at the edge is never cut off.
 */
private fun DrawScope.drawLabel(measurer: TextMeasurer, text: String, size: TextUnit, color: Color, at: Offset, anchor: Anchor) {
    val layout = measurer.measure(bodyText(text), TextStyle(fontSize = size, color = color, lineHeight = lineHeightFor(size)))
    val w = layout.size.width.toFloat()
    val h = layout.size.height.toFloat()
    val pad = 4.dp.toPx()
    val x = (at.x - anchor.x * w).coerceIn(pad, max(pad, this.size.width - w - pad))
    val y = (at.y - anchor.y * h).coerceIn(1f, max(1f, this.size.height - h - 1f))
    drawRoundRect(ChickenColors.surface, Offset(x - pad, y - 1.dp.toPx()), Size(w + 2 * pad, h + 2.dp.toPx()), CornerRadius(pad))
    drawText(layout, topLeft = Offset(x, y))
}

/**
 * Home's small weight line (`WeightSparkline`): the recent weigh-ins by date, small dots on the earlier ones, and with
 * a [goal] a dashed run to a goal ring at the right edge.
 */
@Composable
fun WeightSparkline(values: List<Double>, color: Color, modifier: Modifier, positions: List<Double>? = null, goal: Double? = null) {
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val all = values + listOfNotNull(goal)
        val minV = all.min()
        val maxV = all.max()
        val mid = (maxV + minV) / 2
        val span = max(maxV - minV, 0.5)
        fun point(v: Double, x: Float) = Offset(x, size.height / 2 - size.height * 0.5f * ((v - mid) / span).toFloat())
        val inset = 6.dp.toPx()
        // Room on the right for the goal ring when there is one.
        val plotW = (size.width - 2 * inset) * (if (goal != null) GOAL_RESERVE else 1f)
        val points = values.mapIndexed { i, v ->
            val share = positions?.getOrNull(i)?.toFloat() ?: (i.toFloat() / (values.size - 1))
            point(v, inset + plotW * share)
        }
        val path = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(path, color, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        if (goal != null) {
            val target = point(goal, size.width - 6.dp.toPx())
            drawLine(color, points.last(), target, 1.5.dp.toPx(), StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 6.dp.toPx())))
            drawCircle(ChickenColors.surface, 4.dp.toPx(), target)
            drawCircle(color, 4.dp.toPx(), target, style = Stroke(1.5.dp.toPx()))
        }
        // Earlier weigh-ins as small dots, the newest as the full-size one.
        points.dropLast(1).forEach { drawCircle(color, 2.dp.toPx(), it) }
        drawCircle(color, 4.dp.toPx(), points.last())
    }
}

/** Before there is a trend: today's weight (a dot on the left) and the goal (a ring on the right), dashed between. */
@Composable
fun WeightGoalSparkline(currentKg: Double, goalKg: Double, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        val inset = 6.dp.toPx()
        val plotH = size.height * 0.5f
        val up = goalKg > currentKg
        val start = Offset(inset, size.height / 2 + if (up) plotH / 2 else -plotH / 2)
        val end = Offset(size.width - inset, size.height / 2 + if (up) -plotH / 2 else plotH / 2)
        drawLine(color, start, end, 1.5.dp.toPx(), StrokeCap.Round, PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 6.dp.toPx())))
        drawCircle(ChickenColors.surface, 4.dp.toPx(), end)
        drawCircle(color, 4.dp.toPx(), end, style = Stroke(1.5.dp.toPx()))
        drawCircle(color, 4.dp.toPx(), start)
    }
}
