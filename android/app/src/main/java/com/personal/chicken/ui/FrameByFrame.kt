package com.personal.chicken.ui

import androidx.compose.animation.core.AnimationVector
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.VectorizedFiniteAnimationSpec

/**
 * Plays an animation on whole frames, 12 a second by default, like hand-drawn animation, as `.frameByFrame` does on
 * iOS. The curve and the length are the base animation's; only the in-between frames are dropped.
 */
fun <T> frameByFrame(base: FiniteAnimationSpec<T>, fps: Int = 12): FiniteAnimationSpec<T> = FrameByFrameSpec(base, fps)

private class FrameByFrameSpec<T>(private val base: FiniteAnimationSpec<T>, private val fps: Int) : FiniteAnimationSpec<T> {
    override fun <V : AnimationVector> vectorize(converter: TwoWayConverter<T, V>): VectorizedFiniteAnimationSpec<V> =
        SteppedSpec(base.vectorize(converter), 1_000_000_000L / fps)
}

private class SteppedSpec<V : AnimationVector>(
    private val base: VectorizedFiniteAnimationSpec<V>,
    private val frameNanos: Long,
) : VectorizedFiniteAnimationSpec<V> {
    private fun held(playTimeNanos: Long) = playTimeNanos - playTimeNanos % frameNanos

    override fun getValueFromNanos(playTimeNanos: Long, initialValue: V, targetValue: V, initialVelocity: V): V =
        base.getValueFromNanos(held(playTimeNanos), initialValue, targetValue, initialVelocity)

    override fun getVelocityFromNanos(playTimeNanos: Long, initialValue: V, targetValue: V, initialVelocity: V): V =
        base.getVelocityFromNanos(held(playTimeNanos), initialValue, targetValue, initialVelocity)

    override fun getDurationNanos(initialValue: V, targetValue: V, initialVelocity: V): Long =
        base.getDurationNanos(initialValue, targetValue, initialVelocity)
}
