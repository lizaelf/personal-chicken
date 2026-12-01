package com.personal.chicken.workout

import android.content.Context
import android.media.MediaPlayer
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.personal.chicken.data.AppPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.max

/** One move of a workout and the chicken loop that shows it (`Move` and `ChickenMedia` on iOS). */
data class Move(
    val id: Int,
    val name: String,
    val durationSec: Float,
    val repIntervalSec: Float,
    val frames: String,
    val fps: Float,
    val scale: Float = 1f,
    val nudgeX: Float = 0f,
)

object WorkoutCatalog {
    /** Named after what its moves train, so the card promises what the workout delivers. */
    const val TITLE = "Abs & Shoulders"

    /** How long the whole workout takes, as a chip shows it. */
    val durationLabel: String get() = durationLabel(moves.sumOf { it.durationSec.toDouble() })

    /** "40 sec" under a minute, otherwise whole minutes rounded up so the promise is never short. */
    fun durationLabel(seconds: Double): String =
        if (seconds < 60) "${seconds.toInt()} sec" else "${kotlin.math.ceil(seconds / 60).toInt()} min"

    val abs = Move(1, "Abs", 20 * 5f, 5f, "Sequence01", 9f, scale = 1.14f, nudgeX = -14f)
    val shoulderPress = Move(2, "Dumbbell shoulder press", 20 * 2f, 2f, "Sequence04", 3f, scale = 1.22f, nudgeX = -6f)
    val moves = listOf(abs, shoulderPress)
}

enum class Phase { Home, Countdown, Workout, Complete }

/** The running workout: which move, how far into it, paused or not, ported from `WorkoutSession.swift`. */
class WorkoutSession(private val prefs: AppPrefs, private val cue: WorkoutCue, private val scope: CoroutineScope) {
    var moves by mutableStateOf(WorkoutCatalog.moves)
        private set
    var currentIndex by mutableIntStateOf(0)
        private set
    var elapsed by mutableFloatStateOf(0f)
        private set
    var isPaused by mutableStateOf(false)
        private set
    var isAnnouncing by mutableStateOf(false)
        private set
    var phase by mutableStateOf(Phase.Home)
        private set

    private var ticker: Job? = null
    private var intro: Job? = null
    private var lastRepBucket = -1
    private var announcementId = 0

    val currentMove: Move get() = moves[currentIndex]
    val completedPipCount: Int get() = currentIndex + 1

    /** Sets left in the move, counting down from 20. */
    val currentSet: Int get() = max(1, 20 - (elapsed / currentMove.repIntervalSec).toInt())
    val isLastSet: Boolean get() = currentSet == 1

    fun togglePause() {
        isPaused = !isPaused
    }

    fun beginCountdown(move: Move? = null) {
        moves = move?.let { listOf(it) } ?: WorkoutCatalog.moves
        currentIndex = 0
        elapsed = 0f
        isPaused = true
        isAnnouncing = false
        lastRepBucket = -1
        stopTicking()
        phase = Phase.Countdown
    }

    fun startWorkout() {
        currentIndex = 0
        resetMove()
        phase = Phase.Workout
        introduceCurrentMove()
    }

    fun goTo(target: Int) {
        if (phase != Phase.Workout || target < 0 || target >= currentIndex) return
        currentIndex = target
        resetMove()
        introduceCurrentMove()
    }

    fun skipToPrevious() {
        if (phase == Phase.Workout && currentIndex > 0) goTo(currentIndex - 1)
    }

    fun skipToNext() {
        if (phase != Phase.Workout) return
        if (currentIndex + 1 < moves.size) {
            currentIndex++
            resetMove()
            introduceCurrentMove()
        } else {
            stopTicking()
            intro?.cancel()
            isPaused = true
            isAnnouncing = false
            phase = Phase.Complete
            if (prefs.soundsEnabled) cue.speakDone()
        }
    }

    fun restart() {
        stopTicking()
        intro?.cancel()
        cue.stop()
        currentIndex = 0
        elapsed = 0f
        isPaused = false
        isAnnouncing = false
        phase = Phase.Home
    }

    private fun resetMove() {
        elapsed = 0f
        lastRepBucket = -1
        isPaused = true
        isAnnouncing = true
        stopTicking()
    }

    /** Says the move's name, then starts the clock and the set count. */
    private fun introduceCurrentMove() {
        intro?.cancel()
        // Only the latest announcement may start the count: an earlier one still waiting on its name would otherwise
        // start the rep count a second time ("twenty… twenty").
        val id = ++announcementId
        intro = scope.launch {
            isAnnouncing = true
            if (prefs.soundsEnabled) cue.speakName(currentMove.name) else delay(350)
            if (announcementId != id) return@launch
            if (phase != Phase.Workout) {
                isAnnouncing = false
                return@launch
            }
            isAnnouncing = false
            isPaused = false
            lastRepBucket = -1
            startTicking()
            cueRep()
        }
    }

    private fun startTicking() {
        stopTicking()
        ticker = scope.launch {
            while (isActive) {
                delay(250)
                if (phase != Phase.Workout || isPaused) continue
                elapsed += 0.25f
                if (elapsed >= currentMove.durationSec) {
                    skipToNext()
                    return@launch
                }
                cueRep()
            }
        }
    }

    private fun stopTicking() {
        ticker?.cancel()
        ticker = null
    }

    /** Says the set number each time a new set begins. */
    private fun cueRep() {
        val bucket = (elapsed / currentMove.repIntervalSec).toInt()
        if (bucket == lastRepBucket) return
        lastRepBucket = bucket
        if (prefs.soundsEnabled) cue.speakSet(currentSet)
    }
}

/** The recorded voice: set numbers, move names, "done" and "Coco" (`WorkoutCue.swift`). */
class WorkoutCue(private val context: Context) {
    private var player: MediaPlayer? = null

    fun stop() {
        player?.release()
        player = null
    }

    fun speakSet(number: Int) { play("sounds/sets/$number.m4a") }
    fun speakDone() { play("sounds/names/done.mp3") }
    fun speakCoco() { play("sounds/names/coco.wav", volume = 0.5f) }

    /**
     * Says a move's name and returns once it has actually finished playing, rather than trusting the file's reported
     * length, which for a compressed clip can come up short and let the first count cut a long name off.
     */
    suspend fun speakName(name: String) {
        val slug = name.lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }.joinToString("-")
        val started = System.currentTimeMillis()
        val clip = play("sounds/names/$slug.mp3")
        delay(300)
        if (clip != null) {
            while (player === clip && runCatching { clip.isPlaying }.getOrDefault(false) && System.currentTimeMillis() - started < 5000) {
                delay(50)
            }
        } else delay(500)
        delay(250)
    }

    /** Plays a bundled clip and returns its player, or null when there is none. */
    private fun play(path: String, volume: Float = 1f): MediaPlayer? {
        stop()
        return runCatching {
            context.assets.openFd(path).use { fd ->
                MediaPlayer().apply {
                    setDataSource(fd.fileDescriptor, fd.startOffset, fd.length)
                    setVolume(volume, volume)
                    prepare()
                    start()
                    setOnCompletionListener { it.release(); if (player === it) player = null }
                }
            }
        }.getOrNull()?.also { player = it }
    }
}
