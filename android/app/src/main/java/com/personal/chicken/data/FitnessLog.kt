package com.personal.chicken.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** A weigh-in on one local calendar day. */
data class WeightEntry(val day: LocalDate, val kg: Double)

/** One day in the home strip. */
data class HomeDay(val date: LocalDate, val label: String, val isToday: Boolean, val isPast: Boolean) {
    val dayNumber: String get() = date.dayOfMonth.toString()
}

/** The weights and workouts the person logged, kept on the phone, as `FitnessLog.swift` does on iOS. */
class FitnessLog(context: Context) {
    private val prefs = context.getSharedPreferences("fitness", Context.MODE_PRIVATE)

    var weights by mutableStateOf(loadWeights())
        private set
    var workoutDays by mutableStateOf(prefs.getStringSet(WORKOUTS_KEY, emptySet()).orEmpty().map(LocalDate::parse).toSet())
        private set

    val latestWeight: WeightEntry? get() = weights.lastOrNull()

    fun logWeight(kg: Double, on: LocalDate = LocalDate.now()) {
        val rounded = (kg * 10).roundToInt() / 10.0
        weights = (weights.filterNot { it.day == on } + WeightEntry(on, rounded)).sortedBy { it.day }
        prefs.edit().putString(WEIGHTS_KEY, weights.joinToString(";") { "${it.day}=${it.kg}" }).apply()
    }

    fun recordWorkout(on: LocalDate = LocalDate.now()) {
        workoutDays = workoutDays + on
        prefs.edit().putStringSet(WORKOUTS_KEY, workoutDays.map(LocalDate::toString).toSet()).apply()
    }

    /** Latest weight minus the last entry logged at least 7 days before it. */
    val weeklyWeightChange: Double?
        get() {
            val latest = weights.lastOrNull() ?: return null
            val cutoff = latest.day.minusDays(7)
            val base = weights.lastOrNull { !it.day.isAfter(cutoff) } ?: return null
            return latest.kg - base.kg
        }

    /** Entries from the last 12 weeks, oldest first. */
    fun recentWeights(weeks: Int = 12, today: LocalDate = LocalDate.now()): List<WeightEntry> {
        val cutoff = today.minusDays(7L * weeks)
        return weights.filter { !it.day.isBefore(cutoff) }
    }

    /**
     * Consecutive workouts counted back from today. Days outside the training schedule and today (still open) never
     * break the streak.
     */
    fun streak(trainingDays: Set<String>, today: LocalDate = LocalDate.now()): Int {
        val first = workoutDays.minOrNull() ?: return 0
        var count = 0
        var day = today
        var isToday = true
        while (!day.isBefore(first)) {
            if (day in workoutDays) count++
            else if (!isToday && FitnessStats.weekdayId(day) in trainingDays) break
            day = day.minusDays(1)
            isToday = false
        }
        return count
    }

    private fun loadWeights(): List<WeightEntry> =
        prefs.getString(WEIGHTS_KEY, null).orEmpty().split(";").filter { it.contains("=") }.mapNotNull { entry ->
            val (day, kg) = entry.split("=")
            runCatching { WeightEntry(LocalDate.parse(day), kg.toDouble()) }.getOrNull()
        }.sortedBy { it.day }

    companion object {
        private const val WEIGHTS_KEY = "fitness.weights"
        private const val WORKOUTS_KEY = "fitness.workoutDays"
    }
}

/** Test data (Settings → "Test data"): made-up numbers to look at the design with. */
object SampleData {
    const val STREAK = 5
    /** Estimated kcal per week, oldest first. */
    val weeklyCalories = listOf(42.0, 56.0, 28.0, 70.0, 56.0, 84.0, 70.0, 98.0)
}

/** The calendar and chart rules the iOS home and statistics share (`FitnessStats` in HomeView.swift). */
object FitnessStats {
    const val BASELINE_WEIGHT_KG = 62.4
    const val BASELINE_LAST_WEEK_KG = 63.2
    const val START_WEIGHT_KG = 65.6
    val baselineTrend = listOf(65.6, 65.4, 65.1, 64.8, 64.5, 64.1, 63.8, 63.3, 62.4)
    val weekdayLetters = listOf("M", "T", "W", "T", "F", "S", "S")
    private val monthNames = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )

    /** The sample weight line, ending at today's weight, with room left for the weeks ahead. */
    fun weightTrend(current: Double): List<Double?> = listOf(65.6, 65.4, 65.1, 64.8, 64.5, 64.1, 63.8, 63.3, current, null, null, null)

    /** A day of the statistics calendar. [planned]: today or a later training day that still has its workout ahead. */
    data class MonthCell(val day: Int?, val workedOut: Boolean, val planned: Boolean, val isToday: Boolean)
    data class Month(val key: Int, val name: String, val cells: List<MonthCell>)

    /** This month first, then the months after it: what is done so far and the workout days still ahead. */
    fun upcomingMonths(count: Int, log: FitnessLog, trainingDays: Set<String>, sample: Boolean): List<Month> {
        val today = LocalDate.now()
        return (0 until count).map { offset ->
            val first = today.withDayOfMonth(1).plusMonths(offset.toLong())
            val leading = first.dayOfWeek.value - 1
            val cells = List(leading) { MonthCell(null, false, false, false) } + (1..first.lengthOfMonth()).map { day ->
                val date = first.withDayOfMonth(day)
                val training = weekdayId(date) in trainingDays
                // Test data: every past workout day counts as done.
                val done = date in log.workoutDays || (sample && date.isBefore(today) && training)
                val planned = !done && !date.isBefore(today) && training
                MonthCell(day, done, planned, date == today)
            }
            Month(first.year * 100 + first.monthValue, monthNames[first.monthValue - 1], cells)
        }
    }

    /** "Jul 12" style dates for chart ends. */
    fun shortDate(date: LocalDate): String =
        date.format(java.time.format.DateTimeFormatter.ofPattern("MMM d", java.util.Locale.US))

    val chartEndLabel: String get() = shortDate(LocalDate.now())

    private fun weekStart(date: LocalDate): LocalDate = date.minusDays((date.dayOfWeek.value - 1).toLong())

    /**
     * Both Statistics charts cover the same stretch: from the first weigh-in or workout up to today, at most the eight
     * weeks up to today (starting on a Monday). With no [log] (sample data) it is always the full eight weeks.
     */
    fun statsWindowStart(log: FitnessLog?): LocalDate {
        val today = LocalDate.now()
        val eightWeeks = weekStart(today.minusWeeks(7))
        if (log == null) return eightWeeks
        val first = listOfNotNull(log.weights.firstOrNull()?.day, log.workoutDays.minOrNull()).minOrNull() ?: today
        return maxOf(eightWeeks, first)
    }

    /** Monday-start weeks the window touches, this week included. */
    fun statsWeekCount(start: LocalDate): Int {
        val weeks = ChronoUnit.WEEKS.between(weekStart(start), weekStart(LocalDate.now())).toInt()
        return (weeks + 1).coerceIn(1, 8)
    }

    /** Where each day falls between the first of them (0) and today (1), so points sit by date, not evenly. */
    fun datePositions(days: List<LocalDate>): List<Double> {
        val first = days.firstOrNull() ?: return emptyList()
        val whole = ChronoUnit.DAYS.between(first, LocalDate.now()).toDouble()
        if (whole <= 0) return days.map { 0.0 }
        return days.map { (ChronoUnit.DAYS.between(first, it) / whole).coerceIn(0.0, 1.0) }
    }

    /** Where a day falls across the Statistics window, 0 at its first day and 1 today. */
    fun statsPosition(date: LocalDate, start: LocalDate): Double {
        val whole = ChronoUnit.DAYS.between(start, LocalDate.now()).toDouble()
        if (whole <= 0) return 0.0
        return (ChronoUnit.DAYS.between(start, date) / whole).coerceIn(0.0, 1.0)
    }

    /**
     * The one scale a stats chart and its axis share, so a label always sits level with the value it names. Counts
     * ([fromZero]) start at 0 and end on a round number; weights hug the data with at least 2 units of room. The span
     * is always even, so the middle label is a whole number too.
     */
    fun chartScale(values: List<Double?>, fromZero: Boolean): ClosedFloatingPointRange<Double> {
        val known = values.filterNotNull()
        if (fromZero) {
            val top = maxOf(20.0, ceil((known.maxOrNull() ?: 0.0) / 20) * 20)
            return 0.0..top
        }
        val minV = known.minOrNull() ?: return 0.0..2.0
        val maxV = known.max()
        var low = floor(minV)
        var high = ceil(maxV)
        if (high - low < 2) {
            val mid = Math.round((low + high) / 2).toDouble()
            low = mid - 1
            high = mid + 1
        }
        if ((high - low).toInt() % 2 != 0) high += 1
        return low..high
    }

    fun axisLabels(scale: ClosedFloatingPointRange<Double>): List<String> =
        listOf(scale.endInclusive, (scale.endInclusive + scale.start) / 2, scale.start).map { "%.0f".format(java.util.Locale.US, it) }

    /** Strength work with light dumbbells, in METs (the Compendium of Physical Activities puts it at 3.5–6). */
    private const val WORKOUT_MET = 5.0

    /** Estimated kcal for one finished workout: MET × 3.5 × kg ÷ 200 per minute, over the full workout's length. */
    fun workoutCalories(weightKg: Double): Double {
        val minutes = com.personal.chicken.workout.WorkoutCatalog.moves.sumOf { it.durationSec.toDouble() } / 60
        return WORKOUT_MET * 3.5 * weightKg / 200 * minutes
    }

    /** Estimated kcal per week (Monday start) for the last [weeks] weeks, oldest first; this week last. */
    fun weeklyCalories(weeks: Int, log: FitnessLog, fallbackKg: Double, today: LocalDate = LocalDate.now()): List<Double> {
        val thisWeek = weekStart(today)
        return (weeks - 1 downTo 0).map { back ->
            val start = thisWeek.minusWeeks(back.toLong())
            val end = start.plusDays(7)
            log.workoutDays.filter { !it.isBefore(start) && it.isBefore(end) }.sumOf { day ->
                // The weight logged on or before that day, else the latest known.
                val kg = log.weights.lastOrNull { !it.day.isAfter(day) }?.kg ?: fallbackKg
                workoutCalories(kg)
            }
        }
    }

    private val weekdayIds = mapOf(
        DayOfWeek.MONDAY to "Mo", DayOfWeek.TUESDAY to "Tu", DayOfWeek.WEDNESDAY to "We", DayOfWeek.THURSDAY to "Th",
        DayOfWeek.FRIDAY to "Fr", DayOfWeek.SATURDAY to "Sa", DayOfWeek.SUNDAY to "Su",
    )
    val weekOrder = listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su")

    fun weekdayId(date: LocalDate): String = weekdayIds.getValue(date.dayOfWeek)

    /** Training every other day, counted from today, the default schedule before anyone picks days. */
    fun everyOtherTrainingDays(today: String): Set<String> {
        val start = weekOrder.indexOf(today)
        return weekOrder.filterIndexed { index, _ -> ((index - start + 7) % 7) % 2 == 0 }.toSet()
    }

    /** Today always counts as a streak day, so the very first launch already shows 1. */
    fun streak(trainingDays: Set<String>, log: FitnessLog, sample: Boolean): Int {
        if (sample) return SampleData.STREAK
        val todayLogged = LocalDate.now() in log.workoutDays
        return log.streak(trainingDays) + if (todayLogged) 0 else 1
    }

    /** Days around today for the home strip: a month back and two months ahead. */
    fun homeDays(): List<HomeDay> {
        val today = LocalDate.now()
        return (-30..60).map { offset ->
            val date = today.plusDays(offset.toLong())
            HomeDay(date, weekdayId(date), isToday = offset == 0, isPast = offset < 0)
        }
    }
}
