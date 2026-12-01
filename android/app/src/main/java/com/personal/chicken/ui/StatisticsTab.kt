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
import androidx.compose.foundation.layout.size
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
import kotlin.math.roundToInt
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.ColorFilter
import com.personal.chicken.data.AppPrefs
import com.personal.chicken.data.SampleData

/** Calories, weight, the goal, this month and next, and the streak picture at the bottom. */
@Composable
fun StatisticsTab(log: FitnessLog, prefs: AppPrefs, streak: Int, jumpToStreak: Int, onStreak: () -> Unit, onAddWeight: () -> Unit, onEditGoal: () -> Unit) {
    val scroll = rememberScrollState()
    LaunchedEffect(jumpToStreak) {
        if (jumpToStreak > 0) scroll.animateScrollTo(scroll.maxValue)
    }
    val w = WeightModel(log, prefs)
    val sample = prefs.showSampleData
    val start = FitnessStats.statsWindowStart(if (sample) null else log)

    Column(Modifier.fillMaxSize()) {
        PageHeader("Statistics", streak, onStreak)
        Spacer(Modifier.height(16.dp))
        Column(
            Modifier.fillMaxSize().verticalScroll(scroll).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(ChickenSpace.cardGap),
        ) {
            Column(Modifier.padding(horizontal = ChickenSpace.gutter), verticalArrangement = Arrangement.spacedBy(ChickenSpace.cardGap)) {
                CaloriesCard(log, w, start)
                if (w.hasWeight) WeightTrendCard(log, w, start) else NoWeightCard(onAddWeight)
                GoalWeightCard(log, w, onEditGoal)
                CalendarCard(log, prefs)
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

/** Calories burned, estimated from finished workouts, week by week. Always drawn, even at 0. */
@Composable
private fun CaloriesCard(log: FitnessLog, w: WeightModel, start: LocalDate) {
    val prefs = w.prefs
    val weeks = if (prefs.showSampleData) SampleData.weeklyCalories
    else FitnessStats.weeklyCalories(FitnessStats.statsWeekCount(start), log, if (w.hasWeight) w.currentKg else FitnessStats.BASELINE_WEIGHT_KG)
    val thisWeek = weeks.lastOrNull() ?: 0.0
    val lastWeek = weeks.dropLast(1).lastOrNull() ?: 0.0
    val change = (thisWeek - lastWeek).roundToInt()
    val noWorkouts = !prefs.showSampleData && log.workoutDays.isEmpty()
    // More than last week is green, less is coral; with nothing to compare yet the point keeps the accent coral.
    val color = if (change > 0) ChickenColors.fgPositive else ChickenColors.coral
    val thisMonday = LocalDate.now().let { it.minusDays((it.dayOfWeek.value - 1).toLong()) }
    StatsTrendCard(
        title = "Calories burned",
        value = "${thisWeek.roundToInt()}",
        unit = "kcal this week",
        delta = if (noWorkouts) "" else (if (change > 0) "+" else if (change < 0) "−" else "") + "${abs(change)} kcal",
        // No change is not a loss: the number stays grey; the line keeps the accent.
        deltaColor = if (change == 0) ChickenColors.fgSecondary else color,
        chartColor = color,
        values = weeks,
        startLabel = FitnessStats.shortDate(start),
        endLabel = if (weeks.size > 1) FitnessStats.chartEndLabel else "",
        // From the first week on the left to this week on the right; a lone first week sits at the left.
        positions = weeks.indices.map { if (weeks.size > 1) it.toDouble() / (weeks.size - 1) else 0.0 },
        pointLabels = weeks.indices.map { i ->
            val week = thisMonday.minusWeeks((weeks.size - 1 - i).toLong())
            "Week of ${FitnessStats.shortDate(week)} · ${weeks[i].roundToInt()} kcal"
        },
        // This week's point stands right above today's weight point.
        reservesGoalSpace = w.hasWeight && prefs.hasGoal,
        wholeNumberAxis = true,
    )
}

@Composable
private fun WeightTrendCard(log: FitnessLog, w: WeightModel, start: LocalDate) {
    val prefs = w.prefs
    val sample = prefs.showSampleData
    // Weigh-ins inside the window, each with where its day falls across it. The last weigh-in before the window, if
    // any, is carried in at the left edge so the line starts from what was known then.
    val inside = log.weights.filter { !it.day.isBefore(start) }
    val carried = log.weights.lastOrNull { it.day.isBefore(start) }
    val entries = listOfNotNull(carried) + inside
    val positions = listOfNotNull(carried?.let { 0.0 }) + inside.map { FitnessStats.statsPosition(it.day, start) }
    val change = w.shownChange
    val color = w.changeColor(change ?: 0.0)
    StatsTrendCard(
        title = "Weight",
        value = String.format(Locale.US, "%.1f", prefs.display(w.currentKg)),
        unit = prefs.weightUnit,
        delta = change?.let(w::formattedChange) ?: "",
        deltaColor = color,
        chartColor = color,
        values = if (sample) FitnessStats.weightTrend(w.currentKg).map { it?.let(prefs::display) } else entries.map { prefs.display(it.kg) },
        startLabel = FitnessStats.shortDate(start),
        // Today ends the chart; with one weigh-in there is no span to name.
        endLabel = if (entries.size > 1) FitnessStats.chartEndLabel else "",
        deltaCaption = if (sample) "vs last week" else "vs last weigh-in",
        goal = if (prefs.hasGoal) prefs.display(prefs.goalWeightKg) else null,
        positions = if (sample) null else positions,
        pointLabels = if (sample) null else entries.map { "${FitnessStats.shortDate(it.day)} · ${prefs.formatted(it.kg)}" },
    )
}

/** Statistics before the first weigh-in: says so and offers to add one. */
@Composable
private fun NoWeightCard(onAddWeight: () -> Unit) {
    val shape = RoundedCornerShape(ChickenRadius.xl)
    Row(
        Modifier.fillMaxWidth().chickenShadow(shape).background(ChickenColors.surface, shape).plainClickable(onClick = onAddWeight).padding(ChickenSpace.xl),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ChickenSpace.xs)) {
            HeadingLabel("Weight", ChickenSize.headline)
            BodyLabel("No weigh-ins yet", ChickenSize.title2, ChickenColors.fgSecondary)
        }
        Chevron(Modifier.padding(bottom = ChickenSpace.sm))
    }
}

/** The goal on its own card: the target, how far is left, a bar of the way already behind, and a tap to change it. */
@Composable
private fun GoalWeightCard(log: FitnessLog, w: WeightModel, onEditGoal: () -> Unit) {
    val prefs = w.prefs
    val hasGoal = prefs.hasGoal
    val left = prefs.display(w.currentKg) - prefs.display(prefs.goalWeightKg)
    val remaining = when {
        !w.hasWeight -> "Log a weigh-in"
        abs(left) < 0.05 -> "Goal reached!"
        else -> String.format(Locale.US, "%.1f %s to go", abs(left), prefs.weightUnit)
    }
    // How much of the way from the first weigh-in to the goal is already behind.
    val share: Double? = if (!w.hasWeight || !hasGoal) null else {
        val startKg = if (prefs.showSampleData) FitnessStats.START_WEIGHT_KG else (log.weights.firstOrNull()?.kg ?: w.currentKg)
        val whole = startKg - prefs.goalWeightKg
        if (abs(whole) <= 0.05) 1.0 else ((startKg - w.currentKg) / whole).coerceIn(0.0, 1.0)
    }
    val shape = RoundedCornerShape(ChickenRadius.xl)
    Column(Modifier.fillMaxWidth().chickenShadow(shape).background(ChickenColors.surface, shape).plainClickable(onClick = onEditGoal).padding(ChickenSpace.xl)) {
        Box(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ChickenSpace.xs)) {
                    HeadingLabel("Goal weight", ChickenSize.headline)
                    if (hasGoal) Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(ChickenSpace.xs)) {
                        HeadingLabel(String.format(Locale.US, "%.1f", prefs.display(prefs.goalWeightKg)), ChickenSize.stat)
                        BodyLabel(prefs.weightUnit, ChickenSize.body, ChickenColors.fgSecondary, Modifier.padding(bottom = 6.dp))
                    } else HeadingLabel("Not set", ChickenSize.stat, ChickenColors.fgSecondary)
                }
                BodyLabel(if (hasGoal) remaining else "Set a goal", ChickenSize.body, ChickenColors.fgSecondary, Modifier.padding(bottom = 6.dp))
            }
            // Says the card opens the goal picker, level with the title in the top corner.
            Box(Modifier.align(Alignment.TopEnd).height(24.dp), contentAlignment = Alignment.Center) { Chevron() }
        }
        if (share != null) {
            BoxWithConstraints(Modifier.padding(top = ChickenSpace.sm).fillMaxWidth().height(8.dp).clip(CircleShape).background(ChickenColors.bgMuted)) {
                if (share > 0) Box(Modifier.width(maxOf(8.dp, maxWidth * share.toFloat())).height(8.dp).clip(CircleShape).background(ChickenColors.fgPositive))
            }
        }
    }
}

@Composable
private fun Chevron(modifier: Modifier = Modifier) {
    Canvas(modifier.size(width = 7.dp, height = 12.dp)) {
        val w = 2.dp.toPx()
        drawLine(ChickenColors.fgSecondary, Offset(0f, 0f), Offset(size.width, size.height / 2), w, StrokeCap.Round)
        drawLine(ChickenColors.fgSecondary, Offset(size.width, size.height / 2), Offset(0f, size.height), w, StrokeCap.Round)
    }
}

/** A Statistics card: title, the number and unit, the change, and the chart with its axis (`StatsTrendCard`). */
@Composable
private fun StatsTrendCard(
    title: String,
    value: String,
    unit: String,
    delta: String,
    deltaColor: Color,
    chartColor: Color,
    values: List<Double?>,
    startLabel: String,
    endLabel: String = FitnessStats.chartEndLabel,
    deltaCaption: String = "vs last week",
    goal: Double? = null,
    positions: List<Double>? = null,
    pointLabels: List<String>? = null,
    reservesGoalSpace: Boolean = false,
    wholeNumberAxis: Boolean = false,
) {
    val scale = FitnessStats.chartScale(values + goal, wholeNumberAxis)
    // The top label carries the unit, so the axis reads on its own ("20 kcal", "67 kg").
    val ticks = FitnessStats.axisLabels(scale).toMutableList().also { it[0] = "${it[0]} ${unit.substringBefore(" ")}" }
    // With a goal, the chart always ends in it: a dashed line from the last weigh-in to the goal at the right edge.
    val goalAtEnd = goal != null
    val count = values.count { it != null }
    val shape = RoundedCornerShape(ChickenRadius.xl)
    Column(
        Modifier.fillMaxWidth().chickenShadow(shape).background(ChickenColors.surface, shape).padding(ChickenSpace.xl),
        verticalArrangement = Arrangement.spacedBy(ChickenSpace.lg),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ChickenSpace.xs)) {
                HeadingLabel(title, ChickenSize.headline)
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(ChickenSpace.xs)) {
                    HeadingLabel(value, ChickenSize.stat)
                    BodyLabel(unit, ChickenSize.body, ChickenColors.fgSecondary, Modifier.padding(bottom = 6.dp))
                }
            }
            if (delta.isNotEmpty()) Column(horizontalAlignment = Alignment.End, modifier = Modifier.padding(bottom = 4.dp)) {
                BodyLabel(delta, ChickenSize.body, deltaColor)
                BodyLabel(deltaCaption, ChickenSize.body, ChickenColors.fgSecondary)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(ChickenSpace.sm)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ChickenSpace.sm)) {
                WeightTrendChart(
                    // A lone weigh-in and its way to the goal are coral, as on Home; a trend keeps its own colour.
                    values = values,
                    line = if (goalAtEnd && count == 1) ChickenColors.coral else chartColor,
                    goal = goal,
                    goalAsPoint = goalAtEnd,
                    domain = scale,
                    positions = positions,
                    pointLabels = pointLabels,
                    reservesGoalSpace = reservesGoalSpace,
                    modifier = Modifier.fillMaxWidth().height(128.dp),
                )
                if (goalAtEnd || reservesGoalSpace) {
                    // Running to the goal: the first day on the left, today's date under today's point, "Goal" at the edge.
                    BoxWithConstraints(Modifier.fillMaxWidth().height(16.dp)) {
                        val density = androidx.compose.ui.platform.LocalDensity.current
                        val widthPx = with(density) { maxWidth.toPx() }
                        val todayX = with(density) { chartX((count - 1).coerceAtLeast(0), count, widthPx, positions, true, density.density).toDp() }
                        val startIsToday = startLabel == FitnessStats.chartEndLabel
                        BodyLabel(if (count == 1 && startIsToday && goal != null) "Today" else startLabel, ChickenSize.caption, ChickenColors.fgSecondary)
                        if (count > 1) CenteredLabel(endLabel, todayX, maxWidth, ChickenColors.fgSecondary, ChickenSize.caption)
                        if (goal != null) BodyLabel("Goal", ChickenSize.caption, ChickenColors.fgSecondary, Modifier.align(Alignment.TopEnd))
                    }
                } else {
                    Row {
                        // One reading has no span of dates: only today is named under it.
                        if (startLabel.isNotEmpty() && startLabel != endLabel) BodyLabel(startLabel, ChickenSize.caption, ChickenColors.fgSecondary)
                        Spacer(Modifier.weight(1f))
                        BodyLabel(endLabel, ChickenSize.caption, ChickenColors.fgSecondary)
                    }
                }
            }
            AxisLabels(ticks)
        }
    }
}

/**
 * The axis: each label centred on the exact height of its value (the chart's 4 dp inset, its middle, its foot),
 * left-aligned in one 52 dp column on every card, so the charts above one another end on the same line.
 */
@Composable
private fun AxisLabels(ticks: List<String>) {
    Layout(
        content = { ticks.forEach { BodyLabel(it, ChickenSize.caption, ChickenColors.fgSecondary) } },
        modifier = Modifier.width(52.dp).height(128.dp),
    ) { measurables, constraints ->
        val placeables = measurables.map { it.measure(constraints.copy(minWidth = 0, minHeight = 0)) }
        val inset = 4.dp.roundToPx()
        val h = constraints.maxHeight
        layout(constraints.maxWidth, h) {
            placeables.forEachIndexed { i, p ->
                val centre = inset + (h - 2 * inset) * i / maxOf(placeables.size - 1, 1)
                p.place(0, centre - p.height / 2)
            }
        }
    }
}

@Composable
private fun CalendarCard(log: FitnessLog, prefs: AppPrefs) {
    val shape = RoundedCornerShape(ChickenRadius.xl)
    Column(Modifier.fillMaxWidth().chickenShadow(shape).background(ChickenColors.surface, shape).padding(ChickenSpace.xl), verticalArrangement = Arrangement.spacedBy(ChickenSpace.xl)) {
        FitnessStats.upcomingMonths(2, log, prefs.trainingDays, prefs.showSampleData).forEach { month ->
            Column(verticalArrangement = Arrangement.spacedBy(ChickenSpace.md)) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { HeadingLabel(month.name, ChickenSize.headline) }
                Row(Modifier.fillMaxWidth()) {
                    FitnessStats.weekdayLetters.forEach { letter ->
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { BodyLabel(letter, ChickenSize.caption, ChickenColors.fgSecondary) }
                    }
                }
                month.cells.chunked(7).forEach { week ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ChickenSpace.sm)) {
                        week.forEach { cell -> DayCell(cell, month.name, Modifier.weight(1f)) }
                        repeat(7 - week.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}

/** A calendar day: a coral tick when the workout was done, the chicken on a planned one, else the date; today ringed. */
@Composable
private fun DayCell(cell: FitnessStats.MonthCell, monthName: String, modifier: Modifier) {
    Box(modifier.height(ChickenSpace.tabHeight), contentAlignment = Alignment.Center) {
        val day = cell.day ?: return@Box
        Box(
            Modifier
                .aspectRatio(1f)
                .clip(CircleShape)
                .background(if (cell.workedOut || cell.planned) ChickenColors.calToday else ChickenColors.bgSoft)
                .then(if (cell.isToday && !cell.workedOut && !cell.planned) Modifier.border(1.5.dp, ChickenColors.todayRing, CircleShape) else Modifier)
                .semantics {
                    contentDescription = when {
                        cell.workedOut -> "$monthName $day, workout done"
                        cell.planned -> "$monthName $day, workout planned"
                        else -> "$monthName $day"
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            when {
                cell.workedOut -> Canvas(Modifier.size(ChickenSize.iconSm)) {
                    val path = Path().apply {
                        moveTo(size.width * 0.1f, size.height * 0.55f)
                        lineTo(size.width * 0.4f, size.height * 0.82f)
                        lineTo(size.width * 0.92f, size.height * 0.2f)
                    }
                    drawPath(path, ChickenColors.coral, style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                }
                cell.planned -> Image(painterResource(R.drawable.calendar_chicken), null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                else -> BodyLabel("$day", ChickenSize.caption, ChickenColors.fgSecondary)
            }
        }
    }
}
