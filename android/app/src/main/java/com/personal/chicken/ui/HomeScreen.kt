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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs

/** What the home pages share without passing it down every call: the settings and the ways out of home. */
class HomeEnv(val prefs: AppPrefs, val openSettings: () -> Unit, val addWeight: () -> Unit)

val LocalHomeEnv = staticCompositionLocalOf<HomeEnv> { error("HomeEnv not provided") }

@Composable
fun HomeScreen(log: FitnessLog, prefs: AppPrefs, onStartWorkout: (Move?) -> Unit, onOpenSettings: () -> Unit, onAddWeight: () -> Unit) {
    CompositionLocalProvider(LocalHomeEnv provides remember(prefs) { HomeEnv(prefs, onOpenSettings, onAddWeight) }) {
        HomePages(log, prefs, onStartWorkout)
    }
}

@Composable
private fun HomePages(log: FitnessLog, prefs: AppPrefs, onStartWorkout: (Move?) -> Unit) {
    var tab by rememberSaveable { mutableStateOf(HomeTab.Home) }
    // Bumped by the streak button, so Statistics scrolls to the streak picture.
    var jumpToStreak by remember { mutableStateOf(0) }
    val today = remember { LocalDate.now() }
    var selectedDay by rememberSaveable { mutableStateOf(today.toString()) }
    val trainingDays = prefs.trainingDays
    val streak = FitnessStats.streak(trainingDays, log)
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
                    HomeTab.Statistics -> StatisticsTab(log, prefs, streak, jumpToStreak, onStreak = { jumpToStreak++ })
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
        horizontalArrangement = Arrangement.spacedBy(12.dp),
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
            .padding(start = 12.dp, end = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(R.drawable.icon_fire), contentDescription = null, modifier = Modifier.size(18.dp))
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
        horizontalArrangement = Arrangement.spacedBy(9.dp),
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
                    day.isToday -> ChickenColors.fgAccent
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
            .padding(start = 4.dp, end = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(36.dp, 37.dp)
                .clip(CircleShape)
                .background(if (day.isToday) ChickenColors.fgAccent else if (isFree) ChickenColors.bgSoft else Color.Transparent),
            contentAlignment = Alignment.Center,
        ) {
            BodyLabel(day.label, ChickenSize.chip, if (day.isToday) Color.White else ChickenColors.fgSecondary)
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
    val wing = !day.isToday && day.label == "Fr"
    val title = if (wing) "Wing press" else "Abs & Glutes"
    val chips: @Composable () -> Unit = {
        // On a narrow card the chips wrap onto a second line rather than run off the edge.
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ChickenChip(if (wing) "18 min" else "20 min", R.drawable.icon_time)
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
                Column(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    HeadingLabel(title, ChickenSize.title)
                    chips()
                    Spacer(Modifier.weight(1f))
                    button()
                }
                ChickenFrames(name = "SequenceAbs", fps = 10f, loopPause = 0.5f, modifier = Modifier.weight(0.8f).fillMaxHeight())
            }
        } else {
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.padding(top = 24.dp, start = 24.dp, end = 24.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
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
    val unit = prefs.weightUnit
    val shape = RoundedCornerShape(ChickenRadius.xl)
    val current = log.latestWeight?.kg ?: com.personal.chicken.data.FitnessStats.BASELINE_WEIGHT_KG
    val change = log.weeklyWeightChange ?: (current - com.personal.chicken.data.FitnessStats.BASELINE_LAST_WEEK_KG)
    val changeColor = if (change > 0.05) ChickenColors.fgAccent else ChickenColors.fgPositive
    val values = if (log.weights.size >= 2) log.weights.takeLast(9).map { it.kg } else com.personal.chicken.data.FitnessStats.baselineTrend.dropLast(1) + current
    BoxWithConstraints(modifier.fillMaxWidth()) {
    // On a narrow card the sparkline would shrink to a stub, so the numbers keep the room instead.
    val roomForSparkline = maxWidth >= 360.dp
    Row(
        Modifier
            .fillMaxWidth()
            .chickenShadow(shape)
            .background(ChickenColors.weightSurface, shape)
            .padding(24.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        val pastKg = if (day.isPast) log.weights.lastOrNull { it.day == day.date }?.kg else null
        if (!day.isToday && pastKg == null) {
            // A day with no weigh-in: nothing logged in the past, or a day still to come.
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BodyLabel("My weight", ChickenSize.callout, ChickenColors.fgSecondary)
                BodyLabel(if (day.isPast) "No weigh-in that day." else "We’ll see… in the future.", ChickenSize.title2, ChickenColors.fgSecondary, maxLines = 2)
            }
        } else
        Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                BodyLabel("My weight", ChickenSize.callout, ChickenColors.fgSecondary)
                HeadingLabel(String.format(Locale.US, "%.1f %s", prefs.display(pastKg ?: current), unit), ChickenSize.title2)
            }
            if (day.isToday) Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    BodyLabel(String.format(Locale.US, "%+.1f %s", prefs.display(change), unit), ChickenSize.callout, changeColor)
                    Image(
                        painterResource(R.drawable.icon_delta_down),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(changeColor),
                        modifier = Modifier.size(6.dp, 6.4.dp).graphicsLayer { rotationZ = if (change > 0) 180f else 0f },
                    )
                }
                BodyLabel("vs last week", ChickenSize.callout, ChickenColors.fgSecondary)
            }
            if (roomForSparkline && day.isToday) Sparkline(values, changeColor, Modifier.weight(1f).height(44.dp))
        }
        val plusShape = RoundedCornerShape(ChickenRadius.lg)
        if (day.isToday) Box(
            Modifier.size(56.dp).chickenShadow(plusShape).background(Color.White, plusShape).plainClickable(onClick = env.addWeight),
            contentAlignment = Alignment.Center,
        ) {
            Image(painterResource(R.drawable.icon_plus), contentDescription = "Log weight", modifier = Modifier.size(18.dp))
        }
    }
    }
}

/** A thin line through the recent weights, its newest point marked with a dot. */
@Composable
private fun Sparkline(values: List<Double>, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val min = values.min()
        val max = values.max()
        val span = (max - min).takeIf { it > 0 } ?: 1.0
        val pad = 4.dp.toPx()
        fun point(i: Int) = Offset(
            pad + (size.width - 2 * pad) * i / (values.size - 1),
            pad + (size.height - 2 * pad) * (1 - ((values[i] - min) / span).toFloat()),
        )
        val path = Path().apply {
            moveTo(point(0).x, point(0).y)
            for (i in 1 until values.size) lineTo(point(i).x, point(i).y)
        }
        drawPath(path, color, style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        drawCircle(color, radius = 4.dp.toPx(), center = point(values.size - 1))
    }
}
