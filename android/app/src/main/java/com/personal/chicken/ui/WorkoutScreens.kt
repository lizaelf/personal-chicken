package com.personal.chicken.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.chicken.R
import com.personal.chicken.data.AppPrefs
import com.personal.chicken.workout.WorkoutCue
import com.personal.chicken.workout.WorkoutSession
import kotlinx.coroutines.delay


/** The paper behind the countdown, the workout and the finish: rice paper whose flecks come and go. */
@Composable
fun BoilingPaperBackground() {
    Box(Modifier.fillMaxSize().background(ChickenColors.canvas)) {
        PaperGrain(Modifier.fillMaxSize())
        GrainFlecks(Modifier.fillMaxSize())
    }
}

/**
 * The opening screen: the chicken pops in, says "Coco" and the next screen fades in after two seconds. On the first
 * launch ([beforeOnboarding]) the chicken already stands where the welcome screen puts it, so the splash fades into
 * onboarding without the chicken moving.
 */
@Composable
fun SplashScreen(prefs: AppPrefs, cue: WorkoutCue, beforeOnboarding: Boolean, onDone: () -> Unit) {
    var popped by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (popped) 1f else 0.86f, spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessLow), label = "pop")
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(Unit) {
        popped = true
        delay(350)
        haptics.performHapticFeedback(HapticFeedbackType.Confirm)
        delay(930)
        if (prefs.soundsEnabled) cue.speakCoco()
        delay(720)
        haptics.performHapticFeedback(HapticFeedbackType.GestureEnd)
        onDone()
    }
    Box(Modifier.fillMaxSize().semantics { contentDescription = "Fit Coco" }, contentAlignment = if (beforeOnboarding) Alignment.TopCenter else Alignment.Center) {
        PaperBackground()
        if (beforeOnboarding) {
            Box(Modifier.widthIn(max = 480.dp).statusBarsPadding().padding(top = WELCOME_TOP_INSET).padding(horizontal = ChickenSpace.gutter)) {
                WelcomeChicken(scale = scale)
            }
        } else {
            ChickenFrames(
                name = "SequenceAbs",
                fps = 10f,
                loopPause = 0.5f,
                placeholder = R.drawable.chicken_abs,
                modifier = Modifier.size(288.dp, 336.dp).offset((-34).dp, 0.dp).graphicsLayer { scaleX = scale; scaleY = scale },
            )
        }
    }
}

/** 3, 2, 1 before a workout, each number said aloud, then the workout begins. */
@Composable
fun CountdownScreen(session: WorkoutSession, prefs: AppPrefs, cue: WorkoutCue) {
    var count by remember { mutableIntStateOf(3) }
    LaunchedEffect(Unit) {
        for (n in listOf(3, 2, 1)) {
            count = n
            if (prefs.soundsEnabled) cue.speakSet(n)
            delay(1000)
        }
        session.startWorkout()
    }
    Box(Modifier.fillMaxSize().semantics { contentDescription = "Countdown $count" }, contentAlignment = Alignment.Center) {
        AnimatedContent(
            targetState = count,
            transitionSpec = {
                (scaleIn(frameByFrame(spring(0.7f, 380f)), initialScale = 0.55f) + fadeIn(frameByFrame(tween(200))))
                    .togetherWith(scaleOut(frameByFrame(tween(250)), targetScale = 1.18f) + fadeOut(frameByFrame(tween(200))))
            },
            label = "count",
        ) { n ->
            HeadingLabel("$n", ChickenSize.countdown, ChickenColors.fgPrimary)
        }
    }
}

/** The workout: move counter and progress, the sets left, the move's name, the chicken, and the controls. */
@Composable
fun WorkoutScreen(session: WorkoutSession, prefs: AppPrefs) {
    val haptics = LocalHapticFeedback.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Sizes follow the iOS layout, drawn for a 402-wide phone, scaled to this one (and not past 1.3 on tablets).
        val scale = (maxWidth.value / 402f).coerceIn(0.8f, 1.3f)
        fun s(v: Float): Dp = (v * scale).dp
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = s(16f)).padding(top = s(8f)),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(s(16f)),
            ) {
                ChickenCloseButton(s(40f), s(13f)) { session.restart() }
                if (session.moves.size > 1) {
                    Column(Modifier.weight(1f).padding(bottom = s(16f)), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(s(8f))) {
                        BodyLabel("${session.currentIndex + 1}/${session.moves.size}", (ChickenSize.callout.value * scale).sp, ChickenColors.fgPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(s(8f))) {
                            repeat(session.moves.size) { index ->
                                val shape = RoundedCornerShape(50)
                                Box(
                                    Modifier
                                        .weight(1f)
                                        .height(s(8f))
                                        .background(if (index < session.completedPipCount) ChickenColors.coral else Color.Transparent, shape)
                                        .border(1.dp, ChickenColors.coral, shape)
                                        .plainClickable { session.goTo(index) },
                                )
                            }
                        }
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                IconButtonBox(s(40f), if (prefs.soundsEnabled) "Mute sounds" else "Unmute sounds", { prefs.setSounds(!prefs.soundsEnabled) }) {
                    SpeakerGlyph(s(18f), on = prefs.soundsEnabled)
                }
            }

            Column(Modifier.fillMaxWidth().padding(top = s(49f)), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(s(8f))) {
                AnimatedContent(targetState = session.currentSet, transitionSpec = { fadeIn(tween(150)).togetherWith(fadeOut(tween(150))) }, label = "set") { set ->
                    HeadingLabel("$set", (ChickenSize.display.value * scale).sp, ChickenColors.fgPrimary, Modifier.semantics { contentDescription = "Sets remaining $set" })
                }
                AnimatedContent(
                    targetState = session.currentMove,
                    transitionSpec = { (slideInHorizontally { it } + fadeIn()).togetherWith(slideOutHorizontally { -it } + fadeOut()) },
                    label = "name",
                ) { move ->
                    HeadingLabel(move.name, (ChickenSize.title3.value * scale).sp, ChickenColors.fgSecondary, Modifier.fillMaxWidth().padding(horizontal = s(24f)), align = TextAlign.Center)
                }
            }

            AnimatedContent(
                targetState = session.currentMove,
                transitionSpec = { (slideInHorizontally { it } + fadeIn()).togetherWith(slideOutHorizontally { -it } + fadeOut()) },
                modifier = Modifier.weight(1f).fillMaxWidth().padding(vertical = s(8f)),
                contentAlignment = Alignment.Center,
                label = "chicken",
            ) { move ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ChickenFrames(
                        name = move.frames,
                        fps = move.fps,
                        playing = session.isAnnouncing || !session.isPaused,
                        modifier = Modifier.fillMaxSize(0.8f).offset(move.nudgeX.dp, 0.dp).graphicsLayer { scaleX = move.scale; scaleY = move.scale },
                    )
                }
            }

            WorkoutControls(
                scale = scale,
                isPaused = session.isPaused,
                canGoBack = session.currentIndex > 0,
                onPrevious = { haptics.performHapticFeedback(HapticFeedbackType.ContextClick); session.skipToPrevious() },
                onTogglePause = { haptics.performHapticFeedback(HapticFeedbackType.ContextClick); session.togglePause() },
                onNext = { haptics.performHapticFeedback(HapticFeedbackType.ContextClick); session.skipToNext() },
                modifier = Modifier.padding(horizontal = s(16f)).padding(bottom = s(32f)),
            )
        }
        // "One more!" fills the bottom corner on the last set.
        AnimatedVisibility(session.isLastSet, Modifier.align(Alignment.BottomEnd), enter = fadeIn(tween(250)), exit = fadeOut(tween(250))) {
            Image(painterResource(R.drawable.one_more), null, contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun WorkoutControls(
    scale: Float,
    isPaused: Boolean,
    canGoBack: Boolean,
    onPrevious: () -> Unit,
    onTogglePause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier,
) {
    val side = (76 * scale).dp
    val pause = (100 * scale).dp
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy((40 * scale).dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
        val small = RoundedCornerShape((16 * scale).dp)
        Box(
            Modifier.size(side).chickenShadow(small).background(if (canGoBack) ChickenColors.surface else ChickenColors.bgMuted, small)
                .then(if (canGoBack) Modifier.plainClickable(onClick = onPrevious) else Modifier)
                .semantics { contentDescription = "Previous" },
            contentAlignment = Alignment.Center,
        ) { ArrowGlyph((26 * scale).dp, pointsRight = false, color = if (canGoBack) ChickenColors.fgPrimary else ChickenColors.fgRest) }
        val big = RoundedCornerShape((20 * scale).dp)
        Box(
            Modifier.size(pause).chickenShadow(big).background(ChickenColors.surface, big).plainClickable(onClick = onTogglePause)
                .semantics { contentDescription = if (isPaused) "Resume" else "Pause" },
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(if (isPaused) R.drawable.icon_play else R.drawable.icon_pause), null, modifier = Modifier.size((40 * scale).dp))
        }
        Box(
            Modifier.size(side).chickenShadow(small).background(ChickenColors.surface, small).plainClickable(onClick = onNext)
                .semantics { contentDescription = "Next" },
            contentAlignment = Alignment.Center,
        ) { ArrowGlyph((26 * scale).dp, pointsRight = true, color = ChickenColors.fgPrimary) }
    }
}

/** The finish: the chicken charms you, and the app returns home after four seconds or a tap. */
@Composable
fun CompletionScreen(onRestart: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(Unit) {
        delay(4000)
        onRestart()
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().plainClickable(onClick = onRestart).semantics { contentDescription = "I’ll charm you into coming back! Tap to start again." },
    ) {
        val scale = (maxWidth.value / 402f).coerceIn(0.8f, 1.3f)
        ChickenFrames(
            name = "SequenceCharm",
            fps = 10f,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = (132 * scale).dp)
                .size((348 * scale).dp, (432 * scale).dp)
                .graphicsLayer { scaleX = 1.5f; scaleY = 1.5f },
        )
        Text(
            headingText("I’ll charm you\ninto coming back!"),
            color = ChickenColors.fgPrimary,
            fontSize = (32 * scale).sp,
            lineHeight = (32 * scale * 1.2f).sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 16.dp).padding(bottom = (116 * scale).dp),
        )
        // Level with the workout screen's close button, so the X doesn't jump down when the workout ends.
        Box(Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = (8 * scale).dp, end = (16 * scale).dp)) {
            ChickenCloseButton((56 * scale).dp, (16 * scale).dp) { haptics.performHapticFeedback(HapticFeedbackType.Confirm); onRestart() }
        }
    }
}

@Composable
private fun IconButtonBox(size: Dp, label: String, onClick: () -> Unit, content: @Composable () -> Unit) {
    Box(Modifier.size(size).plainClickable(onClick = onClick).semantics { contentDescription = label }, contentAlignment = Alignment.Center) { content() }
}

/** A drawn ✕, as SF Symbols' xmark. */
@Composable
fun CloseGlyph(size: Dp, color: Color = ChickenColors.fgPrimary) {
    Canvas(Modifier.size(size)) {
        val w = 2.dp.toPx()
        drawLine(color, Offset(0f, 0f), Offset(this.size.width, this.size.height), w, StrokeCap.Round)
        drawLine(color, Offset(this.size.width, 0f), Offset(0f, this.size.height), w, StrokeCap.Round)
    }
}

/** A drawn arrow, as SF Symbols' arrow.left / arrow.right. */
@Composable
private fun ArrowGlyph(size: Dp, pointsRight: Boolean, color: Color) {
    Canvas(Modifier.size(size).graphicsLayer { scaleX = if (pointsRight) 1f else -1f }) {
        val w = 2.6.dp.toPx()
        val h = this.size.height
        val x = this.size.width
        drawLine(color, Offset(x * 0.08f, h / 2), Offset(x * 0.92f, h / 2), w, StrokeCap.Round)
        val head = Path().apply {
            moveTo(x * 0.55f, h * 0.15f)
            lineTo(x * 0.92f, h / 2)
            lineTo(x * 0.55f, h * 0.85f)
        }
        drawPath(head, color, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

/** A drawn speaker, with sound waves when on and a slash when muted. */
@Composable
private fun SpeakerGlyph(size: Dp, on: Boolean) {
    val color = ChickenColors.fgPrimary
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val body = Path().apply {
            moveTo(w * 0.05f, h * 0.35f)
            lineTo(w * 0.25f, h * 0.35f)
            lineTo(w * 0.5f, h * 0.12f)
            lineTo(w * 0.5f, h * 0.88f)
            lineTo(w * 0.25f, h * 0.65f)
            lineTo(w * 0.05f, h * 0.65f)
            close()
        }
        drawPath(body, color)
        val stroke = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round)
        if (on) {
            drawArc(color, -45f, 90f, false, Offset(w * 0.38f, h * 0.3f), androidx.compose.ui.geometry.Size(w * 0.3f, h * 0.4f), style = stroke)
            drawArc(color, -50f, 100f, false, Offset(w * 0.32f, h * 0.12f), androidx.compose.ui.geometry.Size(w * 0.6f, h * 0.76f), style = stroke)
        } else {
            drawLine(color, Offset(w * 0.0f, h * 0.0f), Offset(w, h), 1.8.dp.toPx(), StrokeCap.Round)
        }
    }
}
