package com.personal.chicken.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.chicken.R
import com.personal.chicken.data.AppPrefs
import com.personal.chicken.data.FitnessStats
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlin.math.roundToInt

private val bgMuted = Color(0xFFF0E4D8)

/** A back chevron and the screen's title, as `ChickenScreenHeader` on iOS. */
@Composable
private fun ScreenHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = ChickenSpace.gutter), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Box(Modifier.size(32.dp).plainClickable(onClick = onBack).semantics { contentDescription = "Back" }, contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(width = 8.dp, height = 14.dp)) {
                val w = 2.dp.toPx()
                drawLine(ChickenColors.fgPrimary, Offset(size.width, 0f), Offset(0f, size.height / 2), w, StrokeCap.Round)
                drawLine(ChickenColors.fgPrimary, Offset(0f, size.height / 2), Offset(size.width, size.height), w, StrokeCap.Round)
            }
        }
        HeadingLabel(title, ChickenSize.title2)
    }
}

@Composable
private fun SettingsGroup(content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().background(ChickenColors.surface, RoundedCornerShape(ChickenRadius.xl))) { content() }
}

@Composable
private fun ToggleRow(title: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val haptics = LocalHapticFeedback.current
    Row(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        BodyLabel(title, ChickenSize.row, modifier = Modifier.weight(1f))
        Switch(
            checked = on,
            onCheckedChange = {
                haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                onChange(it)
            },
            colors = SwitchDefaults.colors(checkedTrackColor = ChickenColors.coral, checkedThumbColor = Color.White, uncheckedTrackColor = ChickenColors.bgSoft, uncheckedBorderColor = Color.Transparent, uncheckedThumbColor = Color.White),
        )
    }
}

@Composable
private fun ValueRow(title: String, value: String? = null, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.plainClickable(onClick = onClick) else Modifier).padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BodyLabel(title, ChickenSize.row, modifier = Modifier.weight(1f))
        if (!value.isNullOrEmpty()) BodyLabel(value, ChickenSize.callout, ChickenColors.fgSecondary)
        if (onClick != null) {
            Spacer(Modifier.width(8.dp))
            Canvas(Modifier.size(width = 7.dp, height = 12.dp)) {
                val w = 2.dp.toPx()
                drawLine(ChickenColors.fgSecondary, Offset(0f, 0f), Offset(size.width, size.height / 2), w, StrokeCap.Round)
                drawLine(ChickenColors.fgSecondary, Offset(size.width, size.height / 2), Offset(0f, size.height), w, StrokeCap.Round)
            }
        }
    }
}

/** Chips on the seven-column Workout days grid, so shorter rows keep the same chip width. */
@Composable
private fun ChipRow(items: List<String>, selected: (String) -> Boolean, onTap: (String) -> Unit) {
    val haptics = LocalHapticFeedback.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { item ->
            val on = selected(item)
            Box(
                Modifier.weight(1f).height(36.dp).background(if (on) ChickenColors.coral else ChickenColors.bgSoft, CircleShape)
                    .plainClickable { haptics.performHapticFeedback(HapticFeedbackType.SegmentTick); onTap(item) },
                contentAlignment = Alignment.Center,
            ) { BodyLabel(item, ChickenSize.callout, if (on) ChickenColors.surface else ChickenColors.fgSecondary) }
        }
        repeat(7 - items.size) { Spacer(Modifier.weight(1f)) }
    }
}

@Composable
fun SettingsScreen(prefs: AppPrefs, noteCount: Int, onBack: () -> Unit, onNotifications: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(top = 4.dp)) {
        ScreenHeader("Settings", onBack)
        Spacer(Modifier.height(16.dp))
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ChickenSpace.gutter).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SettingsGroup { ValueRow("Notifications", if (noteCount > 0) "$noteCount" else null, onNotifications) }
            SettingsGroup {
                ToggleRow("Sounds", prefs.soundsEnabled, prefs::setSounds)
                ToggleRow("Scroll haptics", prefs.scrollHapticsEnabled, prefs::setScrollHaptics)
            }
            SettingsGroup {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BodyLabel("Workout days", ChickenSize.row)
                    ChipRow(FitnessStats.weekOrder, { it in prefs.trainingDays }, prefs::toggleTrainingDay)
                }
            }
            SettingsGroup {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BodyLabel("Weight", ChickenSize.row)
                    ChipRow(listOf("kg", "lb"), { it == prefs.weightUnit }, prefs::setUnit)
                }
            }
            SettingsGroup { ValueRow("Version", "beta") }
        }
        Box(Modifier.fillMaxWidth().padding(bottom = 8.dp), contentAlignment = Alignment.Center) {
            BodyLabel("made by Lisa Pasichnyk", ChickenSize.callout, ChickenColors.fgSecondary)
        }
    }
}

/** Notifications. The iOS app has none to show yet, so this is its empty state. */
@Composable
fun NotificationsScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(top = 4.dp)) {
        ScreenHeader("Notifications", onBack)
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.padding(bottom = 8.dp).size(64.dp).background(bgMuted, CircleShape), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.icon_notification), null, modifier = Modifier.size(24.dp))
            }
            HeadingLabel("No new notifications", ChickenSize.title3)
            BodyLabel("Not even one egg in the nest.", ChickenSize.callout, ChickenColors.fgSecondary)
        }
    }
}

/** "Your current weight": two wheels, whole and tenth, in the chosen unit, and Log weight. Drag down to close. */
@Composable
fun WeightSheet(prefs: AppPrefs, initialKg: Double, onLog: (Double) -> Unit, onClose: () -> Unit) {
    val display = prefs.display(initialKg)
    val startWhole = display.toInt().coerceIn(30, 200)
    val startTenth = ((display * 10).roundToInt() % 10)
    val wholes = remember { (30..200).toList() }
    val tenths = remember { (0..9).toList() }
    var drag by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val density = LocalDensity.current
    var whole by remember { androidx.compose.runtime.mutableIntStateOf(startWhole) }
    var tenth by remember { androidx.compose.runtime.mutableIntStateOf(startTenth) }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.25f)).plainClickable(onClick = onClose))
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .graphicsLayer { translationY = drag }
                .background(ChickenColors.surface, RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .height(424.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.fillMaxWidth().pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = { if (drag > with(density) { 100.dp.toPx() }) onClose() else drag = 0f },
                    ) { _, amount -> drag = (drag + amount).coerceAtLeast(0f) }
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(Modifier.padding(top = 8.dp).size(36.dp, 5.dp).background(ChickenColors.fgSecondary.copy(alpha = 0.35f), CircleShape))
                HeadingLabel("Your current weight", ChickenSize.title2, modifier = Modifier.padding(top = 15.dp, bottom = 20.dp))
            }
            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                Wheel(wholes, wholes.indexOf(startWhole), Modifier.width(96.dp)) { whole = wholes[it] }
                HeadingLabel(".", 40.sp)
                Wheel(tenths, startTenth, Modifier.width(56.dp)) { tenth = tenths[it] }
                HeadingLabel(prefs.weightUnit, ChickenSize.title2, modifier = Modifier.padding(start = 4.dp))
            }
            Box(
                Modifier.padding(bottom = 12.dp).fillMaxWidth().height(72.dp).chickenShadow(RoundedCornerShape(ChickenRadius.lg))
                    .background(ChickenColors.coral, RoundedCornerShape(ChickenRadius.lg))
                    .plainClickable {
                        val value = whole + tenth / 10.0
                        onLog(if (prefs.weightUnit == "lb") value / AppPrefs.KG_TO_LB else value)
                        onClose()
                    },
                contentAlignment = Alignment.Center,
            ) { HeadingLabel("Log weight", ChickenSize.title3, Color(0xFFFEFCF4)) }
        }
    }
}

/** A snapping wheel of numbers; the centre row is the choice, and each step ticks. */
@Composable
private fun Wheel(values: List<Int>, start: Int, modifier: Modifier, onSelect: (Int) -> Unit) {
    val rowHeight = 44.dp
    val state = rememberLazyListState(initialFirstVisibleItemIndex = start)
    val haptics = LocalHapticFeedback.current
    val rowPx = with(LocalDensity.current) { rowHeight.toPx() }
    val centred by remember {
        derivedStateOf { (state.firstVisibleItemIndex + (state.firstVisibleItemScrollOffset / rowPx).roundToInt()).coerceIn(0, values.size - 1) }
    }
    LaunchedEffect(state) {
        snapshotFlow { centred }.distinctUntilChanged().collect { onSelect(it) }
    }
    LaunchedEffect(state) {
        snapshotFlow { centred }.distinctUntilChanged().drop(1).collect { haptics.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick) }
    }
    LazyColumn(
        state = state,
        flingBehavior = rememberSnapFlingBehavior(state),
        contentPadding = PaddingValues(vertical = rowHeight * 2),
        modifier = modifier.height(rowHeight * 5),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        items(values.size) { index ->
            Box(Modifier.height(rowHeight).fillMaxWidth(), contentAlignment = Alignment.Center) {
                HeadingLabel("${values[index]}", 34.sp, if (index == centred) ChickenColors.fgPrimary else ChickenColors.fgSecondary.copy(alpha = 0.55f))
            }
        }
    }
}
