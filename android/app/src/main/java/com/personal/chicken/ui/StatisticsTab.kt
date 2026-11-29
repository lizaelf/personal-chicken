package com.personal.chicken.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.personal.chicken.R
import com.personal.chicken.data.FitnessLog
import com.personal.chicken.data.FitnessStats
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

/** Calories, weight, the last two months of workouts, and the streak picture at the bottom. */
@Composable
fun StatisticsTab(log: FitnessLog, prefs: com.personal.chicken.data.AppPrefs, streak: Int, jumpToStreak: Int, onStreak: () -> Unit) {
    val scroll = rememberScrollState()
    LaunchedEffect(jumpToStreak) {
        if (jumpToStreak > 0) scroll.animateScrollTo(scroll.maxValue)
    }
    val current = log.latestWeight?.kg ?: FitnessStats.BASELINE_WEIGHT_KG
    val sample = log.weights.size < 2
    val change = if (sample) current - FitnessStats.START_WEIGHT_KG else (log.weeklyWeightChange ?: 0.0)
    val changeColor = if (change > 0.05) ChickenColors.fgAccent else ChickenColors.fgPositive
    val weightValues: List<Double?> = (if (sample) FitnessStats.weightTrend(current) else log.weights.map { it.kg }).map { it?.let(prefs::display) }
    val unit = prefs.weightUnit
    val weightStart = if (sample) "Jul 12" else FitnessStats.shortDate(log.weights.first().day)

    Column(Modifier.fillMaxSize()) {
        PageHeader("Statistics", streak, onStreak)
        Spacer(Modifier.height(16.dp))
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.padding(horizontal = ChickenSpace.gutter), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TrendCard("Calories burned", "12,480", "kcal", "+1840 kcal", ChickenColors.fgPositive, ChickenColors.fgAccent, FitnessStats.calorieTrend, "Jul 12")
                TrendCard(
                    "Weight",
                    String.format(Locale.US, "%.1f", prefs.display(current)),
                    unit,
                    (if (change > 0) "+" else if (change < 0) "−" else "") + String.format(Locale.US, "%.1f %s", abs(prefs.display(change)), unit),
                    changeColor,
                    changeColor,
                    weightValues,
                    weightStart,
                )
                CalendarCard(log)
            }
            // The streak picture runs edge to edge, as on iOS.
            Image(
                painterResource(R.drawable.stats_progress),
                contentDescription = "Progress looks good on you!",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(ChickenRadius.xl)),
            )
        }
    }
}

@Composable
private fun TrendCard(
    title: String,
    value: String,
    unit: String,
    delta: String,
    deltaColor: Color,
    chartColor: Color,
    values: List<Double?>,
    startLabel: String,
) {
    val shape = RoundedCornerShape(ChickenRadius.xl)
    Column(
        Modifier.fillMaxWidth().background(ChickenColors.surface, shape).padding(start = 24.dp, end = 24.dp, top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                HeadingLabel(title, ChickenSize.headline)
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    HeadingLabel(value, ChickenSize.stat)
                    BodyLabel(unit, ChickenSize.body, ChickenColors.fgSecondary, Modifier.padding(bottom = 4.dp))
                }
            }
            Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(bottom = 4.dp)) {
                BodyLabel(delta, ChickenSize.body, deltaColor)
                BodyLabel("this week", ChickenSize.body, ChickenColors.fgSecondary)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TrendChart(values, chartColor, Modifier.fillMaxWidth().height(128.dp))
                Row {
                    BodyLabel(startLabel, ChickenSize.caption, ChickenColors.fgSecondary)
                    Spacer(Modifier.weight(1f))
                    BodyLabel(FitnessStats.shortDate(LocalDate.now()), ChickenSize.caption, ChickenColors.fgSecondary)
                }
            }
            Column(Modifier.height(128.dp), verticalArrangement = Arrangement.SpaceBetween, horizontalAlignment = Alignment.End) {
                FitnessStats.axisLabels(values).forEach { BodyLabel(it, ChickenSize.caption, ChickenColors.fgSecondary) }
            }
        }
    }
}

/** Graph paper with the trend line, a soft fill under it and a dot on the newest value. */
@Composable
private fun TrendChart(values: List<Double?>, line: Color, modifier: Modifier) {
    val weak = ChickenColors.fgPrimary.copy(alpha = 0.06f)
    val strong = ChickenColors.fgPrimary.copy(alpha = 0.12f)
    Canvas(modifier) {
        val cell = 8.dp.toPx()
        var x = 0f
        var column = 0
        while (x <= size.width) {
            val major = column % 4 == 0
            drawLine(if (major) strong else weak, Offset(x, 0f), Offset(x, size.height), strokeWidth = (if (major) 2 else 1).dp.toPx())
            x += cell; column++
        }
        var y = 0f
        var row = 0
        while (y <= size.height) {
            val major = row % 4 == 0
            drawLine(if (major) strong else weak, Offset(0f, y), Offset(size.width, y), strokeWidth = (if (major) 2 else 1).dp.toPx())
            y += cell; row++
        }

        val known = values.filterNotNull()
        if (known.isEmpty()) return@Canvas
        val pad = maxOf((known.max() - known.min()) * 0.08, 0.2)
        val minV = known.min() - pad
        val span = maxOf(known.max() + pad - minV, 0.1)
        // The line spans as many slots as the series has, so planned weeks ahead leave room on the right.
        val slots = maxOf(values.size - 1, 1)
        val inset = 4.dp.toPx()
        val points = known.mapIndexed { i, v ->
            Offset(inset + (size.width - 2 * inset) * i / slots, inset + (size.height - 2 * inset) * (1 - ((v - minV) / span).toFloat()))
        }
        val fill = Path().apply {
            moveTo(points.first().x, size.height)
            points.forEach { lineTo(it.x, it.y) }
            lineTo(points.last().x, size.height)
            close()
        }
        drawPath(fill, line.copy(alpha = 0.16f))
        val stroke = Path().apply {
            moveTo(points.first().x, points.first().y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        drawPath(stroke, line, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(line, radius = 4.5.dp.toPx(), center = points.last())
    }
}

@Composable
private fun CalendarCard(log: FitnessLog) {
    val shape = RoundedCornerShape(ChickenRadius.xl)
    Column(Modifier.fillMaxWidth().background(ChickenColors.surface, shape).padding(24.dp), verticalArrangement = Arrangement.spacedBy(24.dp)) {
        FitnessStats.recentMonths(2, log).forEach { month ->
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { BodyLabel(month.name, ChickenSize.row) }
                Row(Modifier.fillMaxWidth()) {
                    FitnessStats.weekdayLetters.forEach { letter ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { BodyLabel(letter, ChickenSize.caption, ChickenColors.fgSecondary) }
                    }
                }
                month.cells.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        week.forEach { cell -> DayCell(cell, Modifier.weight(1f)) }
                        repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** A calendar day: the chicken when a workout was done, otherwise the date on a soft dot; today is ringed. */
@Composable
private fun DayCell(cell: FitnessStats.MonthCell, modifier: Modifier) {
    Box(modifier.height(ChickenSpace.tabHeight), contentAlignment = Alignment.Center) {
        val day = cell.day ?: return@Box
        Box(
            Modifier
                .aspectRatio(1f)
                .clip(CircleShape)
                .background(if (cell.workedOut) Color(0xFFFBE2E1) else ChickenColors.bgSoft)
                .then(if (cell.isToday && !cell.workedOut) Modifier.border(1.5.dp, ChickenColors.fgPrimary.copy(alpha = 0.35f), CircleShape) else Modifier)
                .semantics { contentDescription = if (cell.workedOut) "Day $day, workout done" else "Day $day" },
            contentAlignment = Alignment.Center,
        ) {
            if (cell.workedOut) {
                Image(painterResource(R.drawable.calendar_chicken), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                BodyLabel("$day", ChickenSize.caption, ChickenColors.fgSecondary)
            }
        }
    }
}
