package com.deep.dive.ui.components

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.InfiniteTransition
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

private val EaseInOutCss = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)

private fun parseMascotPath(d: String): Path = PathParser().parsePathString(d).toPath()

/** A looping value defined by (timeMs to value) points. */
@Composable
private fun InfiniteTransition.track(
    duration: Int,
    vararg points: Pair<Int, Float>
): State<Float> = animateFloat(
    initialValue = points.first().second,
    targetValue = points.last().second,
    animationSpec = infiniteRepeatable(
        keyframes {
            durationMillis = duration
            points.forEach { (time, value) -> value at time using EaseInOutCss }
        }
    ),
    label = "track"
)

/**
 * Exact animated DeepDive mascot ported from the provided Mascot.kt specification.
 *
 * Lifecycle-aware: pauses the infinite animation transition when the screen is not
 * in the foreground/RESUMED state to avoid unnecessary CPU and battery usage.
 */
@Composable
fun Mascot(modifier: Modifier = Modifier.width(64.dp)) {
    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val body = remember {
        parseMascotPath("M245 595C250 470 410 391 565 391C690 395 788 480 787 578C785 710 660 812 515 812C380 810 244 715 245 595Z")
    }
    val belly = remember {
        parseMascotPath("M362 482C325 520 325 600 355 660C395 740 460 805 535 810C660 815 750 730 778 638L690 600Z")
    }
    val face = remember {
        parseMascotPath("M352 540C355 460 450 391 565 391C690 395 787 480 787 578C785 660 710 710 620 710C500 705 355 630 352 540Z")
    }
    val tail = remember { Path() }

    val bodyX: Float
    val bodyY: Float
    val bodyRot: Float
    val squashX: Float
    val squashY: Float
    val faceX: Float
    val eyeX: Float
    val eyeY: Float
    val blink: Float
    val tip: Float

    if (isResumed) {
        val t = rememberInfiniteTransition(label = "mascot")
        bodyX = t.track(5000, 0 to 0f, 500 to 0f, 800 to 0f, 1100 to -30f, 2000 to -30f, 2750 to 30f, 3750 to 30f, 4500 to 0f, 5000 to 0f).value
        bodyY = t.track(5000, 0 to 0f, 500 to 0f, 800 to 0f, 1100 to -8f, 2000 to -8f, 2750 to -8f, 3750 to -8f, 4500 to 0f, 5000 to 0f).value
        bodyRot = t.track(5000, 0 to 0f, 500 to 0f, 800 to 0f, 1100 to -10f, 2000 to -10f, 2750 to 10f, 3750 to 10f, 4500 to 0f, 5000 to 0f).value
        squashX = t.track(5000, 0 to 1f, 500 to 1f, 800 to 1.05f, 1100 to 1f, 5000 to 1f).value
        squashY = t.track(5000, 0 to 1f, 500 to 1f, 800 to 0.94f, 1100 to 1f, 5000 to 1f).value
        faceX = t.track(5000, 0 to 0f, 500 to 0f, 1100 to -22f, 2000 to -22f, 2750 to 14f, 3750 to 14f, 4500 to 0f, 5000 to 0f).value
        eyeX = t.track(5000, 0 to 0f, 500 to 0f, 1100 to -45f, 2000 to -45f, 2750 to 45f, 3750 to 45f, 4500 to 0f, 5000 to 0f).value
        eyeY = t.track(5000, 0 to 0f, 500 to 0f, 1100 to 8f, 2000 to 8f, 2750 to 8f, 3750 to 8f, 4500 to 0f, 5000 to 0f).value
        blink = t.track(4000, 0 to 1f, 3720 to 1f, 3840 to 0.1f, 4000 to 1f).value
        tip = t.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(800, easing = EaseInOutCss), RepeatMode.Reverse),
            label = "tip"
        ).value
    } else {
        bodyX = 0f
        bodyY = 0f
        bodyRot = 0f
        squashX = 1f
        squashY = 1f
        faceX = 0f
        eyeX = 0f
        eyeY = 0f
        blink = 1f
        tip = 0f
    }

    Canvas(modifier = modifier.aspectRatio(580f / 640f)) {
        val k = size.width / 580f
        withTransform({
            scale(k, k, pivot = Offset.Zero)
            translate(-230f, -190f)
            // whole body sway
            translate(bodyX, bodyY)
            rotate(bodyRot, pivot = Offset(515f, 810f))
            scale(squashX, squashY, pivot = Offset(515f, 810f))
        }) {
            fun m(a: Float, b: Float) = a + (b - a) * tip
            tail.reset()
            tail.moveTo(250f, 560f)
            tail.cubicTo(290f, 420f, m(470f, 480f), m(230f, 235f), m(645f, 665f), m(209f, 222f))
            tail.cubicTo(m(715f, 732f), m(205f, 225f), m(748f, 758f), m(255f, 272f), m(733f, 740f), m(280f, 298f))
            tail.cubicTo(m(718f, 722f), m(305f, 320f), m(680f, 684f), m(320f, 328f), 672f, 365f)
            tail.cubicTo(668f, 390f, 685f, 420f, 700f, 440f)
            tail.lineTo(450f, 500f)
            tail.close()
            drawPath(
                tail,
                Brush.linearGradient(
                    listOf(Color(0xFF96C0FA), Color(0xFFC5A8FA)),
                    start = Offset(250f, 360f),
                    end = Offset(748f, 360f)
                )
            )
            drawPath(
                body,
                Brush.linearGradient(
                    listOf(Color(0xFF6674D8), Color(0xFF8A6FE0)),
                    start = Offset(788f, 391f),
                    end = Offset(245f, 812f)
                )
            )
            drawPath(
                belly,
                Brush.linearGradient(
                    listOf(Color(0xFFD3BCFA), Color(0xFFAE98FA)),
                    start = Offset(325f, 482f),
                    end = Offset(778f, 815f)
                )
            )

            withTransform({ translate(faceX, 0f) }) {
                drawPath(face, Color(0xFF5F5CC0))
                val h = 106f * blink
                listOf(515f, 626f).forEach { cx ->
                    drawOval(
                        color = Color(0xFF2B2945),
                        topLeft = Offset(cx - 28f + eyeX, 537f - h / 2 + eyeY),
                        size = Size(56f, h)
                    )
                }
            }
        }
    }
}
