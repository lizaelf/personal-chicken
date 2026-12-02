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
    val shape = RoundedCornerShape(ChickenRadius.xl)
    Column(Modifier.fillMaxWidth().chickenShadow(shape).background(ChickenColors.surface, shape)) { content() }
}

@Composable
private fun ToggleRow(title: String, on: Boolean, onChange: (Boolean) -> Unit) {
    val haptics = LocalHapticFeedback.current
    Row(Modifier.fillMaxWidth().padding(horizontal = ChickenSpace.xl, vertical = ChickenSpace.sm), verticalAlignment = Alignment.CenterVertically) {
        BodyLabel(title, ChickenSize.row, modifier = Modifier.weight(1f))
        Switch(
            checked = on,
            onCheckedChange = {
                haptics.performHapticFeedback(if (it) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
                onChange(it)
            },
            colors = SwitchDefaults.colors(checkedTrackColor = ChickenColors.coral, checkedThumbColor = ChickenColors.surface, uncheckedTrackColor = ChickenColors.bgSoft, uncheckedBorderColor = Color.Transparent, uncheckedThumbColor = ChickenColors.surface),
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

/** The public privacy policy, also linked from the Google Play listing. */
const val PRIVACY_POLICY_URL = "https://lizaelf.github.io/personal-chicken/privacy-policy.html"

@Composable
fun SettingsScreen(prefs: AppPrefs, noteCount: Int, onBack: () -> Unit, onNotifications: () -> Unit, onEditGoal: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(top = 4.dp)) {
        ScreenHeader("Settings", onBack)
        Spacer(Modifier.height(16.dp))
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = ChickenSpace.gutter).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(ChickenSpace.cardGap),
        ) {
            SettingsGroup {
                Column(Modifier.padding(horizontal = ChickenSpace.xl, vertical = ChickenSpace.lg), verticalArrangement = Arrangement.spacedBy(ChickenSpace.md)) {
                    HeadingLabel("Workout days", ChickenSize.headline)
                    ChickenDayChipRow(FitnessStats.weekOrder, { it in prefs.trainingDays }, onTap = prefs::toggleTrainingDay)
                }
            }
            SettingsGroup {
                Column(Modifier.padding(horizontal = ChickenSpace.xl, vertical = ChickenSpace.lg), verticalArrangement = Arrangement.spacedBy(ChickenSpace.md)) {
                    HeadingLabel("Weight unit", ChickenSize.headline)
                    ChickenDayChipRow(listOf("kg", "lb"), { it == prefs.weightUnit }, { if (it == "kg") "Kilograms" else "Pounds" }, prefs::setUnit)
                }
            }
            SettingsGroup { ValueRow("Goal weight", if (prefs.hasGoal) prefs.formatted(prefs.goalWeightKg) else "Not set", onEditGoal) }
            SettingsGroup { ValueRow("Notifications", if (noteCount > 0) "$noteCount" else null, onNotifications) }
            SettingsGroup {
                ToggleRow("Sounds", prefs.soundsEnabled, prefs::setSounds)
                ToggleRow("Scroll haptics", prefs.scrollHapticsEnabled, prefs::setScrollHaptics)
                ToggleRow("Test data", prefs.showSampleData, prefs::setSampleData)
            }
            SettingsGroup {
                val uri = androidx.compose.ui.platform.LocalUriHandler.current
                ValueRow("Privacy policy", onClick = { uri.openUri(PRIVACY_POLICY_URL) })
                ValueRow("Version", "beta")
            }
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
            Box(Modifier.padding(bottom = 8.dp).size(64.dp).background(ChickenColors.bgMuted, CircleShape), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.icon_notification), null, modifier = Modifier.size(24.dp))
            }
            HeadingLabel("No new notifications", ChickenSize.title3)
            BodyLabel("Not even one egg in the nest.", ChickenSize.callout, ChickenColors.fgSecondary)
        }
    }
}

