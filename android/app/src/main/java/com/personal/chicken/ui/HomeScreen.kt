package com.personal.chicken.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.heightIn
import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.personal.chicken.R
import com.personal.chicken.data.FitnessLog
import com.personal.chicken.data.FitnessStats
import com.personal.chicken.data.HomeDay
import com.personal.chicken.data.AppPrefs
import com.personal.chicken.workout.Move
import com.personal.chicken.workout.WorkoutCatalog
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

/** What the home pages share without passing it down every call: the settings and the ways out of home. */
class HomeEnv(val prefs: AppPrefs, val openSettings: () -> Unit, val addWeight: (LocalDate) -> Unit, val editGoal: () -> Unit)

val LocalHomeEnv = staticCompositionLocalOf<HomeEnv> { error("HomeEnv not provided") }

@Composable
fun HomeScreen(log: FitnessLog, prefs: AppPrefs, onStartWorkout: (Move?) -> Unit, onOpenSettings: () -> Unit, onAddWeight: (LocalDate) -> Unit, onEditGoal: () -> Unit) {
    CompositionLocalProvider(LocalHomeEnv provides remember(prefs) { HomeEnv(prefs, onOpenSettings, onAddWeight, onEditGoal) }) {
        HomePages(log, prefs, onStartWorkout)
    }
}

@Composable
private fun HomePages(log: FitnessLog, prefs: AppPrefs, onStartWorkout: (Move?) -> Unit) {
    val env = LocalHomeEnv.current
    var tab by rememberSaveable { mutableStateOf(HomeTab.Home) }
    // Bumped by the streak button, so Statistics scrolls to the streak picture.
    var jumpToStreak by remember { mutableStateOf(0) }
    val today = remember { LocalDate.now() }
    var selectedDay by rememberSaveable { mutableStateOf(today.toString()) }
    val trainingDays = prefs.trainingDays
    val streak = FitnessStats.streak(trainingDays, log, prefs.showSampleData)
    val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val tabBarHeight = ChickenSpace.tabTop + ChickenSpace.tabHeight + 2.dp + navBar

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        PaperBackground()
        // On tablets and in landscape the phone layout keeps its width, centred, instead of stretching edge to edge.
        val landscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
        val contentWidth = if (landscape) MAX_LANDSCAPE_WIDTH else MAX_CONTENT_WIDTH
        Column(Modifier.fillMaxHeight().widthIn(max = contentWidth).fillMaxWidth().padding(bottom = tabBarHeight)) {
            Column(Modifier.weight(1f).statusBarsPadding().padding(top = 4.dp)) {
                when (tab) {
                    HomeTab.Home -> HomeTabContent(
                        log = log,
                        trainingDays = trainingDays,
                        streak = streak,
                        selectedDay = LocalDate.parse(selectedDay),
                        onSelectDay = { selectedDay = it.toString() },
                        onStreak = { tab = HomeTab.Statistics; jumpToStreak++ },
                        onStartWorkout = { onStartWorkout(null) },
                    )
                    HomeTab.Workouts -> WorkoutsTab(streak, onStreak = { tab = HomeTab.Statistics; jumpToStreak++ }, onOpenWorkout = { onStartWorkout(it) })
                    HomeTab.Statistics -> StatisticsTab(
                        log, prefs, streak, jumpToStreak,
                        onStreak = { jumpToStreak++ },
                        onAddWeight = { env.addWeight(LocalDate.now()) },
                        onEditGoal = { env.editGoal() },
                    )
                }
            }
        }
        // The tab bar's plain strip spans the whole screen; only its tabs keep the capped width.
        Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(ChickenColors.canvas), contentAlignment = Alignment.Center) {
            Box(Modifier.widthIn(max = MAX_CONTENT_WIDTH)) {
                ChickenTabBar(selected = tab, onSelect = { tab = it })
            }
        }
    }
}

/** The widest the home layout grows, so cards and the chicken keep phone proportions on tablets. */
private val MAX_CONTENT_WIDTH = 480.dp

/** In landscape the page sets its two columns side by side, up to this width. */
private val MAX_LANDSCAPE_WIDTH = 960.dp

/** Below this height the day card would squeeze the chicken, so the page scrolls instead. */
private val SHORT_SCREEN = 600.dp

@Composable
internal fun PageHeader(title: String, streak: Int, onStreak: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = ChickenSpace.gutter),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(ChickenSpace.sm),
    ) {
        HeadingLabel(title, ChickenSize.title2)
        Spacer(Modifier.weight(1f))
        StreakButton(streak, onStreak)
        ChickenAvatarButton(LocalHomeEnv.current.openSettings)
    }
}

@Composable
private fun StreakButton(count: Int, onClick: () -> Unit) {
    val shape = RoundedCornerShape(ChickenRadius.sm)
    Row(
        Modifier
            .height(40.dp)
            .chickenShadow(shape)
            .background(ChickenColors.surface, shape)
            .plainClickable(onClick = onClick)
            .padding(start = ChickenSpace.md, end = ChickenSpace.lg),
        horizontalArrangement = Arrangement.spacedBy(ChickenSpace.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(R.drawable.icon_fire), contentDescription = null, modifier = Modifier.size(ChickenSize.iconMd))
        HeadingLabel("$count", ChickenSize.headline)
    }
}

@Composable
private fun HomeTabContent(
    log: FitnessLog,
    trainingDays: Set<String>,
    streak: Int,
    selectedDay: LocalDate,
    onSelectDay: (LocalDate) -> Unit,
    onStreak: () -> Unit,
    onStartWorkout: () -> Unit,
) {
    val days = remember { FitnessStats.homeDays() }
    val selected = days.firstOrNull { it.date == selectedDay } ?: days.first { it.isToday }
    val swipe: (Int) -> Unit = { step -> days.getOrNull(days.indexOf(selected) + step)?.let { onSelectDay(it.date) } }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight && maxWidth >= 560.dp) {
            // Landscape: the day's details on the left, the workout card filling the height on the right.
            Row(Modifier.fillMaxSize().padding(bottom = 16.dp), horizontalArrangement = Arrangement.spacedBy(ChickenSpace.cardGap)) {
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    PageHeader(homeTitle(selected), streak, onStreak)
                    Spacer(Modifier.height(16.dp))
                    DayStrip(days, selected, trainingDays, onSelectDay)
                    Spacer(Modifier.weight(1f).height(16.dp))
                    WeightCard(log, selected, Modifier.padding(start = ChickenSpace.gutter))
                }
                DayCard(
                    day = selected,
                    trainingDays = trainingDays,
                    onStartWorkout = onStartWorkout,
                    onSwipe = swipe,
                    modifier = Modifier.weight(1f).fillMaxHeight().padding(end = ChickenSpace.gutter, top = 4.dp),
                )
            }
            return@BoxWithConstraints
        }
        val short = maxHeight < SHORT_SCREEN
        // A short screen scrolls, and the card keeps a height where the chicken still reads; otherwise the card
        // takes whatever height is left, as on iOS.
        Column(
            Modifier
                .fillMaxSize()
                .then(if (short) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                .padding(bottom = 16.dp),
        ) {
            PageHeader(homeTitle(selected), streak, onStreak)
            Spacer(Modifier.height(16.dp))
            DayStrip(days, selected, trainingDays, onSelectDay)
            Spacer(Modifier.height(16.dp))
            val cardSize = if (short) Modifier.height(420.dp) else Modifier.weight(1f)
            DayCard(
                day = selected,
                trainingDays = trainingDays,
                onStartWorkout = onStartWorkout,
                onSwipe = swipe,
                modifier = cardSize.padding(horizontal = ChickenSpace.gutter),
            )
            Spacer(Modifier.height(ChickenSpace.cardGap))
            WeightCard(log, selected, Modifier.padding(horizontal = ChickenSpace.gutter))
        }
    }
}

private val shortMonths = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")
private val weekdayNames = mapOf(
    "Mo" to "Monday", "Tu" to "Tuesday", "We" to "Wednesday", "Th" to "Thursday",
    "Fr" to "Friday", "Sa" to "Saturday", "Su" to "Sunday",
)

private fun homeTitle(day: HomeDay): String {
    if (day.isToday) return "Today"
    return when (ChronoUnit.DAYS.between(LocalDate.now(), day.date)) {
        -1L -> "Yesterday"
        1L -> "Tomorrow"
        else -> "${weekdayNames[day.label]} ${shortMonths[day.date.monthValue - 1]} ${day.dayNumber}"
    }
}

private fun dayCopy(day: HomeDay, trainingDays: Set<String>): String = when {
    day.isToday -> "Let’s worko-ko!"
    day.isPast && day.label in trainingDays -> "Already done"
    !day.isPast && day.label in trainingDays -> "Future trainings"
    else -> "Free day"
}

private fun isTraining(day: HomeDay, trainingDays: Set<String>) = day.isToday || day.label in trainingDays

/** The scrolling row of days; the selected one opens into a chip with its line of copy. */
@Composable
private fun DayStrip(days: List<HomeDay>, selected: HomeDay, trainingDays: Set<String>, onSelect: (LocalDate) -> Unit) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = days.indexOf(selected).coerceAtLeast(0))
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(selected) {
        listState.animateScrollToItem(days.indexOf(selected).coerceAtLeast(0))
    }
    LazyRow(
        state = listState,
        // The selected day settles at the page margin, not against the screen edge.
        contentPadding = PaddingValues(start = ChickenSpace.gutter, end = 400.dp),
        horizontalArrangement = Arrangement.spacedBy(ChickenSpace.sm),
        modifier = Modifier.fillMaxWidth().height(56.dp),
    ) {
        itemsIndexed(days, key = { _, day -> day.date.toString() }) { _, day ->
            val modifier = Modifier.plainClickable {
                if (day != selected) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
                onSelect(day.date)
            }
            if (day == selected) {
                DayChip(day, dayCopy(day, trainingDays), !isTraining(day, trainingDays), modifier)
            } else {
                val color = when {
                    day.isToday -> ChickenColors.coral
                    day.label in trainingDays -> ChickenColors.fgSecondary
                    else -> ChickenColors.fgRest
                }
                Column(modifier.width(36.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically)) {
                    BodyLabel(day.label, ChickenSize.body, color)
                    BodyLabel(day.dayNumber, ChickenSize.body, color)
                }
            }
        }
    }
}

@Composable
private fun DayChip(day: HomeDay, copy: String, isFree: Boolean, modifier: Modifier) {
    val shape = RoundedCornerShape(ChickenRadius.lg)
    Row(
        modifier
            .height(47.dp)
            .background(ChickenColors.surface, shape)
            .border(1.dp, if (day.isToday) ChickenColors.borderAccent else ChickenColors.strokeFreeChip, shape)
            .padding(start = ChickenSpace.xs, end = ChickenSpace.lg),
        horizontalArrangement = Arrangement.spacedBy(ChickenSpace.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(36.dp, 37.dp)
                .clip(CircleShape)
                .background(if (day.isToday) ChickenColors.coral else if (isFree) ChickenColors.bgSoft else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            BodyLabel(day.label, ChickenSize.chip, if (day.isToday) ChickenColors.surface else ChickenColors.fgSecondary)
        }
        BodyLabel(copy, ChickenSize.body, ChickenColors.fgPrimary)
    }
}

/** The big card for the selected day: today's workout, a past or future one, or a free day. Swipes move a day. */
@Composable
private fun DayCard(day: HomeDay, trainingDays: Set<String>, onStartWorkout: () -> Unit, onSwipe: (Int) -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(ChickenRadius.xl)
    var drag by remember { mutableStateOf(0f) }
    val density = LocalDensity.current
    Box(
        modifier
            .fillMaxWidth()
            .pointerInput(day) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val threshold = with(density) { 60.dp.toPx() }
                        if (abs(drag) > threshold) onSwipe(if (drag < 0) 1 else -1)
                        drag = 0f
                    },
                    onDragCancel = { drag = 0f },
                ) { _, amount -> drag += amount }
            }
            .graphicsLayer { translationX = drag * 0.4f }
            .chickenShadow(shape)
            .clip(shape),
    ) {
        if (isTraining(day, trainingDays)) {
            DuneCardBackground()
            WorkoutCardContent(day, onStartWorkout)
        } else {
            DuneCardBackground(showDune = false)
            ChickenFrames(
                name = "SequenceFreeDay",
                fps = 6f,
                modifier = Modifier.fillMaxSize().graphicsLayer { scaleX = 2f; scaleY = 2f; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f) },
                alignment = Alignment.BottomCenter,
            )
            HeadingLabel("Free day", ChickenSize.title, modifier = Modifier.padding(24.dp))
        }
    }
}

@Composable
private fun WorkoutCardContent(day: HomeDay, onStartWorkout: () -> Unit) {
    val wing = !day.isToday && day.label == "Fr" && LocalHomeEnv.current.prefs.showSampleData
    val title = if (wing) "Wing press" else WorkoutCatalog.TITLE
    val chips: @Composable () -> Unit = {
        // On a narrow card the chips wrap onto a second line rather than run off the edge.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(ChickenSpace.sm), verticalArrangement = Arrangement.spacedBy(ChickenSpace.sm)) {
            ChickenChip(if (wing) "18 min" else WorkoutCatalog.durationLabel, R.drawable.icon_time)
            ChickenChip("Dumbbells", R.drawable.icon_dumbbells)
            if (!wing) ChickenChip("Mat", R.drawable.icon_yoga_mat)
        }
    }
    val button: @Composable () -> Unit = {
        ChickenPrimaryButton(
            title = if (day.isToday) "Start" else "Open workout",
            icon = if (day.isToday) R.drawable.icon_start_arrow else null,
            onClick = onStartWorkout,
        )
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        if (maxWidth > maxHeight * 1.2f) {
            // A wide, low card (a phone in landscape): the chicken stands beside the words and the button, so it keeps
            // its height instead of shrinking between them.
            Row(Modifier.fillMaxSize().padding(24.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(ChickenSpace.md)) {
                    HeadingLabel(title, ChickenSize.title)
                    chips()
                    Spacer(Modifier.weight(1f))
                    button()
                }
                ChickenFrames(name = "SequenceAbs", fps = 10f, loopPause = 0.5f, modifier = Modifier.weight(0.8f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.padding(top = 24.dp, start = 24.dp, end = 24.dp), verticalArrangement = Arrangement.spacedBy(ChickenSpace.md)) {
                    HeadingLabel(title, ChickenSize.title)
                    chips()
                }
                Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 4.dp)) {
                    ChickenFrames(name = "SequenceAbs", fps = 10f, loopPause = 0.5f, modifier = Modifier.fillMaxSize().offset((-40).dp, 20.dp))
                }
                Box(Modifier.padding(24.dp)) { button() }
            }
        }
    }
}

@Composable
private fun WeightCard(log: FitnessLog, day: HomeDay, modifier: Modifier) {
    val env = LocalHomeEnv.current
    val prefs = env.prefs
    val w = WeightModel(log, prefs)
    val shape = RoundedCornerShape(ChickenRadius.xl)
    val pastKg = if (day.isPast) log.weights.lastOrNull { it.day == day.date }?.kg else null
    BoxWithConstraints(modifier.fillMaxWidth()) {
        // On a narrow card the line would shrink to a stub, so the numbers keep the room instead.
        val roomForTrend = maxWidth >= 340.dp
        Row(
            Modifier
                .fillMaxWidth()
                .chickenShadow(shape)
                .background(ChickenColors.surface, shape)
                .padding(ChickenSpace.xl)
                .heightIn(min = 55.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(ChickenSpace.lg),
        ) {
            when {
                day.isToday && !w.hasWeight -> WeightEmpty(day, Modifier.weight(1f))
                day.isToday -> WeightFilled(w, w.currentKg, showsTrend = roomForTrend, Modifier.weight(1f))
                pastKg != null -> WeightFilled(w, pastKg, showsTrend = false, Modifier.weight(1f))
                else -> WeightEmpty(day, Modifier.weight(1f))
            }
            if (day.isToday || day.isPast) ChickenPlusButton { env.addWeight(day.date) }
        }
    }
}

@Composable
private fun WeightEmpty(day: HomeDay, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(ChickenSpace.xs)) {
        HeadingLabel("My weight", ChickenSize.headline)
        BodyLabel(
            when {
                day.isPast -> "No weigh-in that day."
                day.isToday -> "Add your first weigh-in."
                else -> "We’ll see… in the future."
            },
            ChickenSize.title2, ChickenColors.fgSecondary, maxLines = 2,
        )
    }
}

/** "My weight" in Gaegu headline, the number in stat size with its unit in grey, the change, and the line. */
@Composable
private fun WeightFilled(w: WeightModel, kg: Double, showsTrend: Boolean, modifier: Modifier) {
    val prefs = w.prefs
    Row(modifier, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(ChickenSpace.md)) {
        Column(verticalArrangement = Arrangement.spacedBy(ChickenSpace.xs)) {
            HeadingLabel("My weight", ChickenSize.headline)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(ChickenSpace.xs)) {
                HeadingLabel(String.format(Locale.US, "%.1f", prefs.display(kg)), ChickenSize.stat)
                BodyLabel(prefs.weightUnit, ChickenSize.body, ChickenColors.fgSecondary, Modifier.padding(bottom = 6.dp))
            }
        }
        val delta = w.homeDelta
        if (showsTrend && delta != null) {
            // A change since the last weigh-in is judged by the goal; the distance still to go is neutral.
            val tint = if (delta.toGoal) ChickenColors.fgSecondary else w.changeColor(delta.kg)
            Column(Modifier.padding(bottom = 6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(ChickenSpace.xs)) {
                    BodyLabel(if (delta.toGoal) w.formattedDistance(delta.kg) else w.formattedChange(delta.kg), ChickenSize.callout, tint)
                    if (w.displayChange(delta.kg) != 0.0) Image(
                        painterResource(R.drawable.icon_delta_down),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(tint),
                        modifier = Modifier.size(ChickenSize.iconInline).graphicsLayer { rotationZ = if (delta.kg > 0) 180f else 0f },
                    )
                }
                BodyLabel(delta.caption, ChickenSize.callout, ChickenColors.fgSecondary)
            }
        }
        val spark = w.sparklineValues
        if (showsTrend && spark.isNotEmpty()) {
            // By date, ending in the goal like the Statistics chart.
            WeightSparkline(
                spark,
                w.changeColor(w.shownChange ?: 0.0),
                Modifier.weight(1f).height(44.dp),
                positions = if (prefs.showSampleData) null else FitnessStats.datePositions(w.log.weights.takeLast(6).map { it.day }),
                goal = if (prefs.hasGoal) prefs.goalWeightKg else null,
            )
        } else if (showsTrend && prefs.hasGoal && abs(prefs.display(kg) - prefs.display(prefs.goalWeightKg)) >= 0.05) {
            // Before there is a trend, the way ahead: from today's weight to the goal, as on the progress sheet.
            WeightGoalSparkline(kg, prefs.goalWeightKg, ChickenColors.coral, Modifier.weight(1f).height(44.dp))
        }
    }
}

/** The weight numbers Home and Statistics share: the current weight, the change, and its colour against the goal. */
class WeightModel(val log: FitnessLog, val prefs: AppPrefs) {
    data class Delta(val kg: Double, val caption: String, val toGoal: Boolean)

    private val sample = prefs.showSampleData

    /** A real weigh-in exists (or test data stands in for one). */
    val hasWeight: Boolean get() = sample || log.latestWeight != null
    val currentKg: Double get() = if (sample) FitnessStats.BASELINE_WEIGHT_KG else log.latestWeight?.kg ?: 0.0

    /** Since the previous weigh-in (test data: since last week). */
    val shownChange: Double?
        get() {
            if (sample) return currentKg - FitnessStats.BASELINE_LAST_WEEK_KG
            val recent = log.weights.takeLast(2)
            return if (recent.size == 2) recent[1].kg - recent[0].kg else null
        }

    /**
     * The block after the weight on Home: the change since the previous weigh-in, or with only one weigh-in, how far
     * the goal still is (signed, so the arrow points the way to go).
     */
    val homeDelta: Delta?
        get() {
            if (sample) return shownChange?.let { Delta(it, "vs last week", false) }
            val recent = log.weights.takeLast(2)
            if (recent.size == 2) return Delta(recent[1].kg - recent[0].kg, "vs last weigh-in", false)
            val only = log.weights.lastOrNull() ?: return null
            if (!prefs.hasGoal || abs(prefs.display(prefs.goalWeightKg) - prefs.display(only.kg)) < 0.05) return null
            return Delta(prefs.goalWeightKg - only.kg, "to goal", true)
        }

    val sparklineValues: List<Double>
        get() = if (!sample) (if (log.weights.size >= 2) log.weights.takeLast(6).map { it.kg } else emptyList())
        else (FitnessStats.baselineTrend.dropLast(1) + currentKg).takeLast(6)

    fun displayChange(kg: Double): Double = Math.round(prefs.display(kg) * 10) / 10.0

    fun formattedChange(kg: Double): String {
        val change = displayChange(kg)
        val sign = if (change > 0) "+" else if (change < 0) "−" else ""
        return sign + String.format(Locale.US, "%.1f %s", abs(change), prefs.weightUnit)
    }

    /** A distance without a sign: "3.0 kg". */
    fun formattedDistance(kg: Double): String = String.format(Locale.US, "%.1f %s", abs(displayChange(kg)), prefs.weightUnit)

    /**
     * Green when the change brings the weight closer to the goal, coral when it moves away, so gaining reads as good
     * for someone who wants to gain. No change, or no goal to judge by, stays neutral.
     */
    fun changeColor(kg: Double): Color {
        if (displayChange(kg) == 0.0 || !prefs.hasGoal) return ChickenColors.fgSecondary
        val goal = prefs.goalWeightKg
        val now = abs(currentKg - goal)
        val before = abs(currentKg - kg - goal)
        return when {
            now < before -> ChickenColors.fgPositive
            now > before -> ChickenColors.coral
            else -> ChickenColors.fgSecondary
        }
    }
}
