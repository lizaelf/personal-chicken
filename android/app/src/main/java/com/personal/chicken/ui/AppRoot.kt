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
import com.personal.chicken.data.AppPrefs
import com.personal.chicken.data.FitnessLog
import com.personal.chicken.data.FitnessStats
import com.personal.chicken.workout.Phase
import com.personal.chicken.workout.WorkoutCue
import com.personal.chicken.workout.WorkoutSession

private enum class Overlay { None, Settings, Notifications }

/** The whole app: the splash, home with its settings and weight sheet, and the countdown, workout and finish. */
@Composable
fun AppRoot() {
    val context = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    val log = remember { FitnessLog(context) }
    val prefs = remember { AppPrefs(context) }
    val cue = remember { WorkoutCue(context) }
    val session = remember { WorkoutSession(prefs, cue, scope) }
    var showSplash by rememberSaveable { mutableStateOf(true) }
    var overlay by rememberSaveable { mutableStateOf(Overlay.None) }
    var weightSheet by rememberSaveable { mutableStateOf(false) }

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

    BackHandler(enabled = weightSheet || overlay != Overlay.None || session.phase != Phase.Home) {
        when {
            weightSheet -> weightSheet = false
            overlay == Overlay.Notifications -> overlay = Overlay.Settings
            overlay == Overlay.Settings -> overlay = Overlay.None
            else -> session.restart()
        }
    }

    Box(Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = session.phase,
            transitionSpec = {
                if (targetState == Phase.Home) fadeIn(tween(300)).togetherWith(fadeOut(tween(300)))
                else (slideInHorizontally { it / 3 } + fadeIn(tween(300))).togetherWith(slideOutHorizontally { -it / 3 } + fadeOut(tween(300)))
            },
            label = "phase",
        ) { phase ->
            when (phase) {
                Phase.Home -> Box(Modifier.fillMaxSize()) {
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
                                onAddWeight = { weightSheet = true },
                            )
                            Overlay.Settings -> Box(Modifier.fillMaxSize()) {
                                PaperBackground()
                                SettingsScreen(prefs, noteCount = 0, onBack = { overlay = Overlay.None }, onNotifications = { overlay = Overlay.Notifications })
                            }
                            Overlay.Notifications -> Box(Modifier.fillMaxSize()) {
                                PaperBackground()
                                NotificationsScreen(onBack = { overlay = Overlay.Settings })
                            }
                        }
                    }
                    AnimatedVisibility(
                        weightSheet,
                        enter = fadeIn(frameByFrame(tween(300))) + slideInVertically(frameByFrame(tween(300))) { it / 2 },
                        exit = fadeOut(frameByFrame(tween(250))) + slideOutVertically(frameByFrame(tween(250))) { it / 2 },
                    ) {
                        WeightSheet(
                            prefs = prefs,
                            initialKg = log.latestWeight?.kg ?: FitnessStats.BASELINE_WEIGHT_KG,
                            onLog = { log.logWeight(it) },
                            onClose = { weightSheet = false },
                        )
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
            SplashScreen(prefs, cue, onDone = { showSplash = false })
        }
    }
}
