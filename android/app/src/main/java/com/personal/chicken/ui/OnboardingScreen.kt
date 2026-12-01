package com.personal.chicken.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.ui.draw.scale
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.personal.chicken.R
import com.personal.chicken.data.AppPrefs
import com.personal.chicken.data.FitnessLog
import com.personal.chicken.data.FitnessStats

private const val PAGE_COUNT = 4

/** 4 dp above the 44 dp row of back, progress and skip. */
private val TOP_BAR_HEIGHT = 48.dp
private val WELCOME_TITLE_GAP = ChickenSpace.xl + ChickenSpace.sm
private val BUTTON_GAP = ChickenSpace.lg + ChickenSpace.lg
private val HERO_BOX = 280.dp
private val CHICKEN_HEIGHT = 264.dp

/** The weight-step chicken's share of the steps 2–3 artboard, eased ~12% so the wide dumbbell poses don't loom. */
private const val PAIRED_ART_SHARE = 0.873f / 0.88f

private val spokenDays = mapOf(
    "Mo" to "Monday", "Tu" to "Tuesday", "We" to "Wednesday", "Th" to "Thursday",
    "Fr" to "Friday", "Sa" to "Saturday", "Su" to "Sunday",
)

/**
 * Four screens on first launch: the promise, the current weight, the goal weight, then which days to train.
 * Skippable; every answer can change later, so nothing here is a one-way door.
 */
@Composable
fun OnboardingScreen(log: FitnessLog, prefs: AppPrefs, onFinish: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    var page by rememberSaveable { mutableIntStateOf(0) }
    val unit = prefs.weightUnit
    // A logged weight shows as it is; with none yet, a round starting number (tenths at 0) to scroll from.
    val startParts = remember {
        log.latestWeight?.let { WeightParts.parts(it.kg, unit) } ?: (WeightParts.parts(FitnessStats.BASELINE_WEIGHT_KG, unit).first to 0)
    }
    var weightWhole by rememberSaveable { mutableIntStateOf(startParts.first) }
    var weightTenth by rememberSaveable { mutableIntStateOf(startParts.second) }
    val goalStart = remember { if (prefs.hasGoal) WeightParts.parts(prefs.goalWeightKg, unit) else startParts }
    var goalWhole by rememberSaveable { mutableIntStateOf(goalStart.first) }
    var goalTenth by rememberSaveable { mutableIntStateOf(goalStart.second) }

    fun go(to: Int) {
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        page = to
    }

    /** kg or lb, chosen once here (the third drum) and kept for the whole app; the number keeps the same weight. */
    fun switchUnit(to: String) {
        if (to == prefs.weightUnit) return
        val weightKg = WeightParts.kg(weightWhole, weightTenth, prefs.weightUnit)
        val goalKg = WeightParts.kg(goalWhole, goalTenth, prefs.weightUnit)
        prefs.setUnit(to)
        WeightParts.parts(weightKg, to).let { weightWhole = it.first; weightTenth = it.second }
        WeightParts.parts(goalKg, to).let { goalWhole = it.first; goalTenth = it.second }
    }

    BackHandler(enabled = page > 0) { go(page - 1) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            TopBar(page, onBack = { go(page - 1) }, onSkip = onFinish)
            AnimatedContent(
                targetState = page,
                transitionSpec = {
                    // Pages slide sideways in the direction of travel.
                    val forward = targetState > initialState
                    (slideInHorizontally(frameByFrame(tween(350))) { if (forward) it else -it } + fadeIn(frameByFrame(tween(350))))
                        .togetherWith(slideOutHorizontally(frameByFrame(tween(350))) { if (forward) -it else it } + fadeOut(frameByFrame(tween(350))))
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "onboarding",
            ) { shown ->
                when (shown) {
                    0 -> Welcome()
                    1 -> StepPage(
                        title = { Title(buildAnnotatedString { append(headingText("Your current weight")) }) },
                        hero = { Still(R.drawable.onboarding_weight, PAIRED_ART_SHARE, 0.009f) },
                    ) {
                        WeightWheels(prefs.weightUnit, weightWhole, weightTenth, { weightWhole = it }, { weightTenth = it }, ::switchUnit)
                    }
                    2 -> StepPage(
                        title = {
                            Title(buildAnnotatedString {
                                append(headingText("Your "))
                                withStyle(SpanStyle(color = ChickenColors.coral)) { append(headingText("goal")) }
                                append(headingText(" weight"))
                            })
                        },
                        hero = { Still(R.drawable.onboarding_goal, PAIRED_ART_SHARE, 0.009f) },
                    ) {
                        WeightWheels(prefs.weightUnit, goalWhole, goalTenth, { goalWhole = it }, { goalTenth = it })
                    }
                    else -> StepPage(
                        title = { Title(buildAnnotatedString { append(headingText("When do we train?")) }) },
                        // Same size as the steps before it (~12% under the shared height).
                        hero = { Still(R.drawable.onboarding_days, 0.779f / 0.88f, 0.108f) },
                    ) {
                        Box(Modifier.padding(top = ChickenSpace.sm)) {
                            ChickenDayChipRow(
                                FitnessStats.weekOrder,
                                { it in prefs.trainingDays },
                                { id -> (spokenDays[id] ?: id) + if (id == prefs.today) ", today" else "" },
                                prefs::toggleOnboardingDay,
                            )
                        }
                    }
                }
            }
            Box(Modifier.padding(top = BUTTON_GAP, start = ChickenSpace.gutter, end = ChickenSpace.gutter, bottom = ChickenSpace.lg)) {
                ChickenPrimaryButton(
                    when (page) {
                        0 -> "Let’s start"
                        1, 2 -> "Next"
                        else -> "Let’s worko-ko!"
                    },
                ) {
                    when (page) {
                        0 -> go(1)
                        1 -> {
                            log.logWeight(WeightParts.kg(weightWhole, weightTenth, prefs.weightUnit))
                            // Until a goal is chosen, it starts from the weight just entered.
                            if (!prefs.hasGoal) { goalWhole = weightWhole; goalTenth = weightTenth }
                            go(2)
                        }
                        2 -> {
                            prefs.setGoal(WeightParts.kg(goalWhole, goalTenth, prefs.weightUnit))
                            go(3)
                        }
                        else -> {
                            haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                            prefs.saveTrainingDays()
                            onFinish()
                        }
                    }
                }
            }
        }
    }
}

/** Back (from the second screen), the progress pips, and Skip (first screen). */
@Composable
private fun TopBar(page: Int, onBack: () -> Unit, onSkip: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = ChickenSpace.gutter).padding(top = ChickenSpace.xs).height(44.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ChickenSpace.md),
    ) {
        Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) { if (page > 0) ChickenBackButton(onBack) }
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
            ProgressPips(PAGE_COUNT, page + 1, Modifier.width(168.dp).semantics { contentDescription = "Step ${page + 1} of $PAGE_COUNT" })
        }
        Box(Modifier.width(56.dp).height(44.dp), contentAlignment = Alignment.CenterEnd) {
            if (page == 0) ChickenTextButton("Skip", onClick = onSkip)
        }
    }
}

/** The one step indicator: coral capsules, filled for done steps. */
@Composable
fun ProgressPips(total: Int, filled: Int, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(ChickenSpace.sm)) {
        repeat(total) { index ->
            Box(
                Modifier.weight(1f).padding(vertical = ChickenSpace.md).height(8.dp)
                    .background(if (index < filled) ChickenColors.coral else androidx.compose.ui.graphics.Color.Transparent, CircleShape)
                    .border(1.dp, ChickenColors.coral, CircleShape),
            )
        }
    }
}

/** The chicken stands where it does on every step; the greeting sits low, just above the button. */
@Composable
private fun Welcome() {
    Column(
        Modifier.fillMaxSize().padding(horizontal = ChickenSpace.gutter).padding(top = WELCOME_TOP_INSET - TOP_BAR_HEIGHT),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        WelcomeChicken()
        Spacer(Modifier.weight(1f).height(ChickenSpace.lg))
        Column(
            Modifier.fillMaxWidth().padding(bottom = WELCOME_TITLE_GAP).semantics { heading() },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(ChickenSpace.sm),
        ) {
            HeadingLabel("Hi, I’m Coco!", ChickenSize.title3, ChickenColors.coral)
            // The two lines sit closer than Gaegu's own leading, and a size above the other steps' titles.
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy((-4).dp)) {
                HeadingLabel("Short workouts", ChickenSize.hero)
                HeadingLabel("at home", ChickenSize.hero)
            }
        }
    }
}

/** From the top of the safe area to the top of the welcome chicken's frame: the top bar plus the screen's own gap. */
val WELCOME_TOP_INSET: Dp = TOP_BAR_HEIGHT + ChickenSpace.lg + 48.dp
private val WELCOME_CHICKEN_HEIGHT = 336.dp

/** The chicken of the first onboarding screen; the first-launch splash stands it in exactly the same spot. */
@Composable
fun WelcomeChicken(modifier: Modifier = Modifier, scale: Float = 1f) {
    // The animation's chicken fills 96% of its frame's height and sits right of centre (64% across).
    val height = WELCOME_CHICKEN_HEIGHT / 0.96f
    val width = height * (935f / 1071f)
    Box(modifier.fillMaxWidth().height(WELCOME_CHICKEN_HEIGHT + 16.dp), contentAlignment = Alignment.BottomCenter) {
        ChickenFrames(
            name = "SequenceAbs",
            fps = 10f,
            loopPause = 0.5f,
            placeholder = R.drawable.chicken_abs,
            modifier = Modifier
                .offset(x = -width * 0.14f, y = height * 0.019f)
                .requiredSize(width, height)
                .scale(scale),
        )
    }
}

/** Steps 2–4: the chicken on the shared line, the title, then the control. */
@Composable
private fun StepPage(title: @Composable () -> Unit, hero: @Composable () -> Unit, control: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = ChickenSpace.gutter).padding(top = ChickenSpace.xs, bottom = ChickenSpace.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().height(HERO_BOX), contentAlignment = Alignment.BottomCenter) { hero() }
        Box(Modifier.padding(top = ChickenSpace.md)) { title() }
        Box(Modifier.fillMaxWidth().padding(top = ChickenSpace.lg), contentAlignment = Alignment.Center) { control() }
    }
}

@Composable
private fun Title(text: androidx.compose.ui.text.AnnotatedString) {
    Text(
        text,
        color = ChickenColors.fgPrimary,
        fontSize = ChickenSize.picker,
        lineHeight = lineHeightFor(ChickenSize.picker),
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().semantics { heading() },
    )
}

/**
 * A still chicken, the same visible height on every step and standing on the same line: [share] is the chicken's share
 * of the image height, [belowFeet] the empty share under its feet, pushed below the line.
 */
@Composable
private fun Still(res: Int, share: Float, belowFeet: Float) {
    val height = CHICKEN_HEIGHT / share
    Image(
        painterResource(res),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier.wrapContentSize(Alignment.BottomCenter, unbounded = true).requiredHeight(height).offset(y = height * belowFeet),
    )
}
