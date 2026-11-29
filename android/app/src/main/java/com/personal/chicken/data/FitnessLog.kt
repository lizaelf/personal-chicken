package com.personal.chicken.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.DayOfWeek
import java.time.LocalDate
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

/** The sample numbers and calendar rules the iOS home and statistics share (`FitnessStats` in HomeView.swift). */
object FitnessStats {
    const val BASELINE_WEIGHT_KG = 62.4
    const val BASELINE_LAST_WEEK_KG = 63.2
    val baselineTrend = listOf(65.6, 65.4, 65.1, 64.8, 64.5, 64.1, 63.8, 63.3, 62.4)
    const val START_WEIGHT_KG = 65.6
    val calorieTrend = listOf(980.0, 1120.0, 1340.0, 1510.0, 1680.0, 1840.0, 2040.0, 2200.0)
    val weekdayLetters = listOf("M", "T", "W", "T", "F", "S", "S")
    private val monthNames = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December",
    )

    /** The sample weight line, ending at today's weight, with room left for the weeks ahead. */
    fun weightTrend(current: Double): List<Double?> = listOf(65.6, 65.4, 65.1, 64.8, 64.5, 64.1, 63.8, 63.3, current, null, null, null)

    /** A month of the statistics calendar: blanks before the 1st (weeks start on Monday), then every day. */
    data class MonthCell(val day: Int?, val workedOut: Boolean, val isToday: Boolean)
    data class Month(val key: Int, val name: String, val cells: List<MonthCell>)

    fun recentMonths(count: Int, log: FitnessLog): List<Month> {
        val today = LocalDate.now()
        return (0 until count).map { offset ->
            val first = today.withDayOfMonth(1).minusMonths(offset.toLong())
            val leading = first.dayOfWeek.value - 1
            val cells = List(leading) { MonthCell(null, false, false) } + (1..first.lengthOfMonth()).map { day ->
                val date = first.withDayOfMonth(day)
                MonthCell(day, markedWorkout(date, log), date == today)
            }
            Month(first.year * 100 + first.monthValue, monthNames[first.monthValue - 1], cells)
        }
    }

    /** "Jul 12" style dates for chart ends. */
    fun shortDate(date: LocalDate): String =
        date.format(java.time.format.DateTimeFormatter.ofPattern("MMM d", java.util.Locale.US))

    /** Three labels down the chart's right edge, top to bottom, as on iOS. */
    fun axisLabels(values: List<Double?>): List<String> {
        val known = values.filterNotNull()
        if (known.isEmpty()) return emptyList()
        val maxV = known.max()
        val minV = known.min()
        if (maxV > 100) {
            val top = kotlin.math.ceil(maxV / 200) * 200
            return listOf(top, top - 600, top - 1200).map { "%,.0f".format(java.util.Locale.US, it).replace(",", "") }
        }
        val top = kotlin.math.ceil(maxV)
        val bottom = kotlin.math.floor(minV)
        return listOf(top, (top + bottom) / 2, bottom).map { "%.1f".format(java.util.Locale.US, it) }
    }

    /** Days of every month that already show a finished workout. */
    private val sampleWorkoutDays = setOf(1, 3, 5, 8, 10, 12, 15, 17, 19, 22, 24, 26, 28, 29, 30)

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

    /** Same marks the statistics calendar draws: today, the sample days, and logged workouts. */
    private fun markedWorkout(day: LocalDate, log: FitnessLog): Boolean {
        val today = LocalDate.now()
        if (day.isAfter(today)) return false
        return day == today || day.dayOfMonth in sampleWorkoutDays || day in log.workoutDays
    }

    /** Consecutive calendar marks, walking back from today. A missed training day ends it. */
    fun streak(trainingDays: Set<String>, log: FitnessLog): Int {
        var count = 0
        var day = LocalDate.now()
        var isToday = true
        repeat(800) {
            if (markedWorkout(day, log)) count++
            else if (!isToday && weekdayId(day) in trainingDays) return count
            day = day.minusDays(1)
            isToday = false
        }
        return count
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
