package com.personal.chicken.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate

/** The person's choices from Settings, kept on the phone, as the iOS app keeps them in UserDefaults. */
class AppPrefs(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var soundsEnabled by mutableStateOf(prefs.getBoolean("soundsEnabled", true))
        private set
    var scrollHapticsEnabled by mutableStateOf(prefs.getBoolean("scrollHapticsEnabled", true))
        private set
    var weightUnit by mutableStateOf(prefs.getString("weightUnit", "kg") ?: "kg")
        private set
    private var savedTrainingDays by mutableStateOf(prefs.getString("trainingDays", "").orEmpty())

    /** Kilograms; 0 until a goal is set. */
    var goalWeightKg by mutableStateOf(prefs.getFloat("goalWeightKg", 0f).toDouble())
        private set

    /** Onboarding shows once, on the first launch, after the splash. */
    var onboardingDone by mutableStateOf(prefs.getBoolean("onboardingDone", false))
        private set

    /** Settings → "Test data": made-up weights, workouts and calories to look at the design. Off by default. */
    var showSampleData by mutableStateOf(prefs.getBoolean("showSampleData", false))
        private set

    val today: String get() = FitnessStats.weekdayId(LocalDate.now())

    /** The chosen workout days, every other day from today until someone picks. */
    val trainingDays: Set<String>
        get() {
            val saved = savedTrainingDays.split(",").filter { it.isNotEmpty() }.toSet()
            return if (saved.isEmpty()) FitnessStats.everyOtherTrainingDays(today) else saved
        }

    val hasGoal: Boolean get() = goalWeightKg > 0

    fun setGoal(kg: Double) {
        goalWeightKg = Math.round(kg * 10) / 10.0
        prefs.edit().putFloat("goalWeightKg", goalWeightKg.toFloat()).apply()
    }

    fun finishOnboarding() {
        onboardingDone = true
        prefs.edit().putBoolean("onboardingDone", true).apply()
    }

    fun setSampleData(on: Boolean) {
        showSampleData = on
        prefs.edit().putBoolean("showSampleData", on).apply()
    }

    /** Onboarding: any day can be switched off, today included, as long as one workout day is left. */
    fun toggleOnboardingDay(id: String) {
        val days = trainingDays.toMutableSet()
        if (id in days) {
            if (days.size <= 1) return
            days.remove(id)
        } else days.add(id)
        saveTrainingDays(days)
    }

    /** Keeps the shown days, including the defaults when nothing was changed. */
    fun saveTrainingDays(days: Set<String> = trainingDays) {
        savedTrainingDays = FitnessStats.weekOrder.filter { it in days }.joinToString(",")
        prefs.edit().putString("trainingDays", savedTrainingDays).apply()
    }

    fun setSounds(on: Boolean) {
        soundsEnabled = on
        prefs.edit().putBoolean("soundsEnabled", on).apply()
    }

    fun setScrollHaptics(on: Boolean) {
        scrollHapticsEnabled = on
        prefs.edit().putBoolean("scrollHapticsEnabled", on).apply()
    }

    fun setUnit(unit: String) {
        weightUnit = unit
        prefs.edit().putString("weightUnit", unit).apply()
    }

    /** Today cannot be switched off: it is the day the home card offers a workout. */
    fun toggleTrainingDay(id: String) {
        if (id == today) return
        val days = trainingDays.toMutableSet()
        if (!days.add(id)) days.remove(id)
        saveTrainingDays(days)
    }

    /** A weight in the chosen unit. */
    fun display(kg: Double): Double = if (weightUnit == "lb") kg * KG_TO_LB else kg

    /** "62.4 kg". */
    fun formatted(kg: Double): String = String.format(java.util.Locale.US, "%.1f %s", display(kg), weightUnit)

    companion object {
        const val KG_TO_LB = 2.2046226218
    }
}
