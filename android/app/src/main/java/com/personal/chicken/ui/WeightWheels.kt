package com.personal.chicken.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.chicken.data.AppPrefs
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlin.math.roundToInt

/** The weight drums' arithmetic (`WeightWheels` statics on iOS). */
object WeightParts {
    /** Whole numbers the drum offers: about 30–200 kg, in either unit. */
    fun range(unit: String): IntRange = if (unit == "lb") 66..441 else 30..200

    /** Splits kilograms into the drums' whole and tenth, in the shown unit. */
    fun parts(kg: Double, unit: String): Pair<Int, Int> {
        val display = if (unit == "lb") kg * AppPrefs.KG_TO_LB else kg
        val rounded = (display * 10).roundToInt() / 10.0
        val whole = kotlin.math.floor(rounded).toInt().coerceIn(range(unit))
        return whole to ((rounded * 10).roundToInt() % 10)
    }

    /** The drums' reading back in kilograms. */
    fun kg(whole: Int, tenth: Int, unit: String): Double {
        val display = whole + tenth / 10.0
        return if (unit == "lb") display / AppPrefs.KG_TO_LB else display
    }
}

private val ROW_HEIGHT = 40.dp

/** Seven whole rows: the chosen value with three full numbers above and below, the outer ones faded. */
private val DRUM_HEIGHT = ROW_HEIGHT * 7

/**
 * The weight drums: whole number, tenth, and the unit, which is a third drum (kg / lb) when [onUnitChange] is given.
 * The outer rows fade into the page, so the drum has no hard edge.
 */
@Composable
fun WeightWheels(unit: String, whole: Int, tenth: Int, onWhole: (Int) -> Unit, onTenth: (Int) -> Unit, onUnitChange: ((String) -> Unit)? = null) {
    val unitWidth = if (onUnitChange == null) 32.dp else 52.dp
    Row(
        Modifier
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                drawContent()
                drawRect(
                    Brush.verticalGradient(0f to Color.Transparent, 0.3f to Color.Black, 0.7f to Color.Black, 1f to Color.Transparent),
                    blendMode = BlendMode.DstIn,
                )
            }
            .semantics { contentDescription = "Weight $whole.$tenth ${if (unit == "lb") "pounds" else "kilograms"}" },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        // Balances the unit on the right so the number itself sits on the centre line.
        Spacer(Modifier.width(unitWidth))
        // A new unit starts the drums over at the converted number.
        key(unit) {
            val values = remember(unit) { WeightParts.range(unit).toList() }
            Drum(values.map { "$it" }, values.indexOf(whole).coerceAtLeast(0), Modifier.width(96.dp)) { onWhole(values[it]) }
            HeadingLabel(".", ChickenSize.pickerMark)
            Drum((0..9).map { "$it" }, tenth, Modifier.width(56.dp)) { onTenth(it) }
        }
        if (onUnitChange != null) {
            Drum(listOf("kg", "lb"), if (unit == "lb") 1 else 0, Modifier.width(unitWidth).padding(start = 4.dp), fontSize = 26f, reportsAtRest = true) {
                onUnitChange(if (it == 1) "lb" else "kg")
            }
        } else {
            HeadingLabel(unit, ChickenSize.title2, modifier = Modifier.width(unitWidth).padding(start = 4.dp))
        }
    }
}

/** A snapping drum; the centre row is the choice, drawn in the primary ink, and each step ticks. */
@Composable
private fun Drum(titles: List<String>, start: Int, modifier: Modifier, fontSize: Float = 34f, reportsAtRest: Boolean = false, onSelect: (Int) -> Unit) {
    val state = rememberLazyListState(initialFirstVisibleItemIndex = start)
    val haptics = LocalHapticFeedback.current
    val rowPx = with(LocalDensity.current) { ROW_HEIGHT.toPx() }
    val select by rememberUpdatedState(onSelect)
    val centred by remember {
        derivedStateOf { (state.firstVisibleItemIndex + (state.firstVisibleItemScrollOffset / rowPx).roundToInt()).coerceIn(0, titles.size - 1) }
    }
    LaunchedEffect(state) {
        if (reportsAtRest) {
            // Choices that convert other values report only once the drum comes to rest.
            snapshotFlow { state.isScrollInProgress }.distinctUntilChanged().filter { !it }.drop(1).collect { select(centred) }
        } else {
            snapshotFlow { centred }.distinctUntilChanged().drop(1).collect { select(it) }
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { centred }.distinctUntilChanged().drop(1).collect { haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) }
    }
    LazyColumn(
        state = state,
        flingBehavior = rememberSnapFlingBehavior(state),
        contentPadding = PaddingValues(vertical = ROW_HEIGHT * 3),
        modifier = modifier.height(DRUM_HEIGHT),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(titles.size) { index ->
            Box(Modifier.height(ROW_HEIGHT).fillMaxWidth(), contentAlignment = Alignment.Center) {
                HeadingLabel(titles[index], fontSize.sp, if (index == centred) ChickenColors.fgPrimary else ChickenColors.fgSecondary)
            }
        }
    }
}

/**
 * The one bottom sheet in the app (`ChickenSheet`): the title centred with a close ✕ on its right, the content, the
 * card radius on top, and a drag down on the title to close. Includes its own scrim.
 */
@Composable
fun ChickenSheet(title: String, onClose: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    var drag by remember { mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(ChickenColors.scrim).plainClickable(onClick = onClose))
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer { translationY = drag }
                .background(ChickenColors.surface, RoundedCornerShape(topStart = ChickenRadius.xl, topEnd = ChickenRadius.xl))
                .plainClickable { }
                .navigationBarsPadding()
                .padding(horizontal = ChickenSpace.xl)
                .padding(bottom = ChickenSpace.md),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(vertical = ChickenSpace.xl)
                    .heightIn(min = 40.dp)
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onDragEnd = { if (drag > with(density) { 100.dp.toPx() }) onClose() else drag = 0f },
                        ) { _, amount -> drag = (drag + amount).coerceAtLeast(0f) }
                    },
                contentAlignment = Alignment.Center,
            ) {
                HeadingLabel(title, ChickenSize.title2, modifier = Modifier.padding(horizontal = 44.dp))
                Box(Modifier.align(Alignment.CenterEnd).offset(x = ChickenSpace.sm)) { ChickenCloseButton(onClick = onClose) }
            }
            content()
        }
    }
}

/** "Your current weight" (or the goal): the drums in the chosen unit and one button. */
@Composable
fun WeightSheet(prefs: AppPrefs, initialKg: Double, title: String, actionTitle: String, onLog: (Double) -> Unit, onClose: () -> Unit) {
    val unit = prefs.weightUnit
    val start = remember { WeightParts.parts(initialKg, unit) }
    var whole by remember { mutableIntStateOf(start.first) }
    var tenth by remember { mutableIntStateOf(start.second) }
    ChickenSheet(title, onClose) {
        Box(Modifier.fillMaxWidth().padding(vertical = ChickenSpace.lg), contentAlignment = Alignment.Center) {
            WeightWheels(unit, whole, tenth, { whole = it }, { tenth = it })
        }
        ChickenPrimaryButton(actionTitle) {
            onLog(WeightParts.kg(whole, tenth, unit))
            onClose()
        }
    }
}

/**
 * Shown right after a weigh-in when a goal is set: the recent weights drawn to the goal point, today's weight written
 * by its point, and "Today … Goal" under it.
 */
@Composable
fun WeightProgressSheet(values: List<Double>, positions: List<Double>?, currentKg: Double, goalKg: Double, prefs: AppPrefs, startLabel: String, onClose: () -> Unit) {
    val count = values.size
    ChickenSheet("Your progress", onClose) {
        Column(Modifier.fillMaxWidth().padding(top = ChickenSpace.sm), verticalArrangement = Arrangement.spacedBy(ChickenSpace.sm)) {
            WeightTrendChart(
                values = values.map { prefs.display(it) },
                line = ChickenColors.coral,
                goal = prefs.display(goalKg),
                // "Goal" is written under the point, so the label on it is just the weight.
                goalLabel = prefs.formatted(goalKg),
                currentLabel = prefs.formatted(currentKg),
                quietGrid = true,
                goalAsPoint = true,
                positions = positions,
                modifier = Modifier.fillMaxWidth().height(140.dp),
            )
            BoxWithConstraints(Modifier.fillMaxWidth().height(20.dp)) {
                val width = maxWidth
                val inset = 6.dp
                val plotW = width - inset * 2
                // Matches the chart: by date when known (kept clear of the goal at the edge), else on even steps.
                val todayX = positions?.lastOrNull()?.let { inset + plotW * (it.toFloat() * GOAL_RESERVE) }
                    ?: (inset + plotW * ((count - 1).coerceAtLeast(0).toFloat() / count.coerceAtLeast(1)))
                if (count > 1) BodyLabel(startLabel, ChickenSize.callout, ChickenColors.fgSecondary)
                CenteredLabel("Today", todayX, width, ChickenColors.fgPrimary, ChickenSize.callout)
                BodyLabel("Goal", ChickenSize.callout, ChickenColors.fgSecondary, Modifier.align(Alignment.TopEnd))
            }
        }
        Spacer(Modifier.height(28.dp))
        ChickenPrimaryButton("Done", onClick = onClose)
    }
}
