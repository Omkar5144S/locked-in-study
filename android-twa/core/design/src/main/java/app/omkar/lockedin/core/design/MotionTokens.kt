package app.omkar.lockedin.core.design

import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.InfiniteRepeatableSpec
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween

/**
 * Milestone H-D1: shared motion constants across screens, cards, progress bars, and timer glow.
 */
object MotionTokens {
    const val fastOutMs: Int = 200
    const val mediumOutMs: Int = 300
    const val cardTapMs: Int = 100
    const val cardTapScale: Float = 1.02f
    const val breathMs: Int = 3000

    val easing: Easing = FastOutSlowInEasing

    fun <T> fastOut(): TweenSpec<T> = tween(durationMillis = fastOutMs, easing = easing)

    fun <T> mediumOut(): TweenSpec<T> = tween(durationMillis = mediumOutMs, easing = easing)

    fun <T> cardTap(): TweenSpec<T> = tween(durationMillis = cardTapMs, easing = easing)

    fun breath(): InfiniteRepeatableSpec<Float> = infiniteRepeatable(
        animation = tween(durationMillis = breathMs, easing = easing),
        repeatMode = RepeatMode.Reverse
    )
}
