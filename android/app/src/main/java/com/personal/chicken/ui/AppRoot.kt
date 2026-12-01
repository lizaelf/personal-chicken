package com.personal.chicken.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import java.time.LocalDate
import com.personal.chicken.data.AppPrefs
import com.personal.chicken.data.FitnessLog
import com.personal.chicken.data.FitnessStats
import com.personal.chicken.workout.Phase
import com.personal.chicken.workout.WorkoutCue
import com.personal.chicken.workout.WorkoutSession

private enum class Overlay { None, Settings, Notifications }

/** What the weight sheet is doing: logging a weigh-in, or setting the goal (from Settings or Statistics). */
private enum class WeightSheetMode { None, Log, Goal }

/** The whole app: the splash, onboarding, home with its settings and sheets, and the countdown, workout and finish. */
@Composable
fun AppRoot() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val log = remember { FitnessLog(context) }
    val prefs = remember { AppPrefs(context) }
    val cue = remember { WorkoutCue(context) }
    val session = remember { WorkoutSession(prefs, cue, scope) }
    val haptics = LocalHapticFeedback.current
    var showSplash by rememberSaveable { mutableStateOf(true) }
    // Read once: on the first launch the splash chicken stands where the welcome screen's does.
    val splashBeforeOnboarding = remember { !prefs.onboardingDone }
    var overlay by rememberSaveable { mutableStateOf(Overlay.None) }
    var sheet by rememberSaveable { mutableStateOf(WeightSheetMode.None) }
    var sheetDay by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var progressSheet by rememberSaveable { mutableStateOf(false) }

    // The screen stays on while counting down and training.
    val view = LocalView.current
    val awake = session.phase == Phase.Countdown || session.phase == Phase.Workout
    DisposableEffect(awake) {
        view.keepScreenOn = awake
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(session.phase) {
        if (session.phase == Phase.Complete) log.recordWorkout()
    }

    BackHandler(enabled = progressSheet || sheet != WeightSheetMode.None || overlay != Overlay.None || session.phase != Phase.Home) {
        when {
            progressSheet -> progressSheet = false
            sheet != WeightSheetMode.None -> sheet = WeightSheetMode.None
            overlay == Overlay.Notifications -> overlay = Overlay.Settings
            overlay == Overlay.Settings -> overlay = Overlay.None
            else -> session.restart()
        }
    }

    val starting = if (log.latestWeight != null) log.latestWeight!!.kg else kotlin.math.floor(FitnessStats.BASELINE_WEIGHT_KG)

    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = session.phase,
            transitionSpec = {
                val spring = tween<IntOffset>(450)
                when (targetState) {
                    // Home slides in from the left. The Done screen fades out in place: sliding it left too made both
                    // screens travel the same way, so home looked like it was pushing the chicken off.
                    Phase.Home -> (slideInHorizontally(spring) { -it } + fadeIn(tween(450))).togetherWith(
                        if (initialState == Phase.Workout) slideOutHorizontally(spring) { -it } + fadeOut(tween(450)) else fadeOut(tween(450)),
                    )
                    Phase.Countdown -> EnterTransition.None.togetherWith(ExitTransition.None)
                    else -> (slideInHorizontally(spring) { it } + fadeIn(tween(450))).togetherWith(
                        if (initialState == Phase.Countdown) fadeOut(tween(300)) else slideOutHorizontally(spring) { -it } + fadeOut(tween(450)),
                    )
                }
            },
            label = "phase",
        ) { phase ->
            when (phase) {
                Phase.Home -> AnimatedContent(
                    targetState = prefs.onboardingDone,
                    transitionSpec = { fadeIn(tween(350)).togetherWith(fadeOut(tween(350))) },
                    label = "onboarding",
                ) { done ->
                    if (!done) Box(Modifier.fillMaxSize()) {
                        PaperBackground()
                        OnboardingScreen(log, prefs, onFinish = { prefs.finishOnboarding() })
                    } else Box(Modifier.fillMaxSize()) {
                        AnimatedContent(
                            targetState = overlay,
                            transitionSpec = { fadeIn(frameByFrame(tween(250))).togetherWith(fadeOut(frameByFrame(tween(250)))) },
                            label = "overlay",
                        ) { shown ->
                            when (shown) {
                                Overlay.None -> HomeScreen(
                                    log = log,
                                    prefs = prefs,
                                    onStartWorkout = { session.beginCountdown(it) },
                                    onOpenSettings = { overlay = Overlay.Settings },
                                    onAddWeight = { sheetDay = it.toString(); sheet = WeightSheetMode.Log },
                                    onEditGoal = { sheet = WeightSheetMode.Goal },
                                )
                                Overlay.Settings -> Box(Modifier.fillMaxSize()) {
                                    PaperBackground()
                                    SettingsScreen(
                                        prefs, noteCount = 0,
                                        onBack = { overlay = Overlay.None },
                                        onNotifications = { overlay = Overlay.Notifications },
                                        onEditGoal = { sheet = WeightSheetMode.Goal },
                                    )
                                }
                                Overlay.Notifications -> Box(Modifier.fillMaxSize()) {
                                    PaperBackground()
                                    NotificationsScreen(onBack = { overlay = Overlay.Settings })
                                }
                            }
                        }
                        val sheetEnter = fadeIn(frameByFrame(tween(300))) + slideInVertically(frameByFrame(tween(300))) { it / 2 }
                        val sheetExit = fadeOut(frameByFrame(tween(250))) + slideOutVertically(frameByFrame(tween(250))) { it / 2 }
                        AnimatedVisibility(sheet != WeightSheetMode.None, enter = sheetEnter, exit = sheetExit) {
                            // Kept while the sheet animates away, so it does not switch titles on its way out.
                            val mode = remember { sheet }
                            val day = LocalDate.parse(sheetDay)
                            val isPast = day.isBefore(LocalDate.now())
                            val editingGoal = mode == WeightSheetMode.Goal
                            WeightSheet(
                                prefs = prefs,
                                initialKg = if (editingGoal) (if (prefs.hasGoal) prefs.goalWeightKg else starting)
                                else (if (isPast) log.weights.lastOrNull { it.day == day }?.kg else null) ?: starting,
                                title = if (editingGoal) "Your goal weight" else "Your current weight",
                                actionTitle = if (editingGoal) "Save goal" else "Log weight",
                                onLog = { kg ->
                                    if (editingGoal) prefs.setGoal(kg)
                                    else {
                                        log.logWeight(kg, if (isPast) day else LocalDate.now())
                                        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                        if (prefs.hasGoal) progressSheet = true
                                    }
                                },
                                onClose = { sheet = WeightSheetMode.None },
                            )
                        }
                        AnimatedVisibility(progressSheet, enter = sheetEnter, exit = sheetExit) {
                            val recent = log.recentWeights()
                            WeightProgressSheet(
                                values = recent.map { it.kg }.ifEmpty { listOf(log.latestWeight?.kg ?: starting) },
                                positions = if (recent.isEmpty()) null else FitnessStats.datePositions(recent.map { it.day }),
                                currentKg = log.latestWeight?.kg ?: starting,
                                goalKg = prefs.goalWeightKg,
                                prefs = prefs,
                                startLabel = recent.firstOrNull()?.let { FitnessStats.shortDate(it.day) } ?: FitnessStats.chartEndLabel,
                                onClose = { progressSheet = false },
                            )
                        }
                    }
                }
                Phase.Countdown -> Box(Modifier.fillMaxSize()) {
                    BoilingPaperBackground()
                    CountdownScreen(session, prefs, cue)
                }
                Phase.Workout -> Box(Modifier.fillMaxSize()) {
                    BoilingPaperBackground()
                    WorkoutScreen(session, prefs)
                }
                Phase.Complete -> Box(Modifier.fillMaxSize()) {
                    BoilingPaperBackground()
                    CompletionScreen(onRestart = { session.restart() })
                }
            }
        }
        AnimatedVisibility(showSplash, enter = fadeIn(), exit = fadeOut(tween(450))) {
            SplashScreen(prefs, cue, beforeOnboarding = splashBeforeOnboarding, onDone = { showSplash = false })
        }
    }
}
