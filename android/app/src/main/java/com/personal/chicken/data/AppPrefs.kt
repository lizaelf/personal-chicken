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

    val today: String get() = FitnessStats.weekdayId(LocalDate.now())

    /** The chosen workout days, every other day from today until someone picks; today always trains. */
    val trainingDays: Set<String>
        get() {
            val saved = savedTrainingDays.split(",").filter { it.isNotEmpty() }.toSet()
            return (if (saved.isEmpty()) FitnessStats.everyOtherTrainingDays(today) else saved) + today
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
        savedTrainingDays = FitnessStats.weekOrder.filter { it in days }.joinToString(",")
        prefs.edit().putString("trainingDays", savedTrainingDays).apply()
    }

    /** A weight in the chosen unit. */
    fun display(kg: Double): Double = if (weightUnit == "lb") kg * KG_TO_LB else kg

    companion object {
        const val KG_TO_LB = 2.2046226218
    }
}
