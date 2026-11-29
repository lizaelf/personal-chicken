package com.personal.chicken.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.personal.chicken.R
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import com.personal.chicken.workout.Move
import com.personal.chicken.workout.WorkoutCatalog

/** An extra workout offered on the Workouts tab, as `ExtraWorkout.all` lists them on iOS. */
private data class ExtraWorkout(
    val title: String,
    val duration: String,
    val gear: List<Pair<String, Int>>,
    val frames: String,
    val fps: Float,
    val scale: Float,
    val nudgeX: Float,
    val move: Move,
)

private val extraWorkouts = listOf(
    ExtraWorkout(
        title = "Dumbbell shoulder press",
        duration = "4 min",
        gear = listOf("Dumbbells" to R.drawable.icon_dumbbells),
        frames = "Sequence04",
        fps = 3f,
        scale = 1f,
        nudgeX = 0f,
        move = WorkoutCatalog.shoulderPress,
    ),
    ExtraWorkout(
        title = "Abs",
        duration = "20 min",
        gear = listOf("Dumbbells" to R.drawable.icon_dumbbells, "Mat" to R.drawable.icon_yoga_mat),
        frames = "Sequence01",
        fps = 9f,
        scale = 1.14f,
        nudgeX = -14f,
        move = WorkoutCatalog.abs,
    ),
)

/** Extra workouts, one card per page, swiped sideways with a tick on each new card. */
@Composable
fun WorkoutsTab(streak: Int, onStreak: () -> Unit, onOpenWorkout: (Move) -> Unit) {
    val pager = rememberPagerState { extraWorkouts.size }
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }.distinctUntilChanged().drop(1).collect {
            haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        }
    }
    Column(Modifier.fillMaxSize().padding(bottom = 16.dp)) {
        PageHeader("Extra workouts", streak, onStreak)
        Spacer(Modifier.height(16.dp))
        HorizontalPager(state = pager, modifier = Modifier.weight(1f)) { page ->
            ExtraWorkoutCard(extraWorkouts[page], { onOpenWorkout(extraWorkouts[page].move) }, Modifier.padding(horizontal = ChickenSpace.gutter))
        }
    }
}

@Composable
private fun ExtraWorkoutCard(item: ExtraWorkout, onOpen: () -> Unit, modifier: Modifier) {
    val shape = RoundedCornerShape(ChickenRadius.xl)
    Box(modifier.fillMaxSize().clip(shape)) {
        DuneCardBackground(referenceHeight = 702f, duneY = 420f, duneHeight = 315f)
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.padding(top = 24.dp, start = 24.dp, end = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                HeadingLabel(item.title, 26.sp)
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChickenChip(item.duration, R.drawable.icon_time)
                    item.gear.forEach { (title, icon) -> ChickenChip(title, icon) }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth(0.8f).align(androidx.compose.ui.Alignment.CenterHorizontally)) {
                ChickenFrames(
                    name = item.frames,
                    fps = item.fps,
                    modifier = Modifier.fillMaxSize().offset(item.nudgeX.dp, 0.dp).graphicsLayer { scaleX = item.scale; scaleY = item.scale },
                )
            }
            Box(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 24.dp)) {
                ChickenPrimaryButton("Open workout", onClick = onOpen)
            }
        }
    }
}
