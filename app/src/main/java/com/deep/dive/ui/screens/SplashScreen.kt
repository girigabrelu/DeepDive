package com.deep.dive.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.deep.dive.R
import kotlin.math.min

private const val SPLASH_DURATION_MS = 3500

private val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_bold, FontWeight.Bold)
)

private val InOut = CubicBezierEasing(0.42f, 0f, 0.58f, 1f)
private val Ease = CubicBezierEasing(0.25f, 0.1f, 0.25f, 1f)
private val Drop = CubicBezierEasing(0.3f, 0.7f, 0.4f, 1f)

/** Value at time t (ms), from (time to value) points, eased per segment like CSS. */
private fun at(t: Float, easing: Easing, vararg p: Pair<Int, Float>): Float {
    if (t <= p.first().first) return p.first().second
    for (i in 1 until p.size) {
        val (t1, v1) = p[i]
        if (t <= t1) {
            val (t0, v0) = p[i - 1]
            return v0 + (v1 - v0) * easing.transform((t - t0) / (t1 - t0))
        }
    }
    return p.last().second
}

private fun path(d: String): Path = PathParser().parsePathString(d).toPath()

@Composable
fun SplashScreen(onFinished: () -> Unit = {}) {
    val time = remember { Animatable(0f) }
    val finished by rememberUpdatedState(onFinished)
    var hasDispatchedFinish by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (hasDispatchedFinish) return@LaunchedEffect
        time.animateTo(SPLASH_DURATION_MS.toFloat(), tween(SPLASH_DURATION_MS, easing = LinearEasing))
        if (!hasDispatchedFinish) {
            hasDispatchedFinish = true
            finished()
        }
    }

    val dark = isSystemInDarkTheme()
    val bg = if (dark) Color(0xFF16152A) else Color.White
    val brand = if (dark) Color(0xFFCFC6FF) else Color(0xFF5F5CC0)
    val body = remember { path("M245 595C250 470 410 391 565 391C690 395 788 480 787 578C785 710 660 812 515 812C380 810 244 715 245 595Z") }
    val belly = remember { path("M362 482C325 520 325 600 355 660C395 740 460 805 535 810C660 815 750 730 778 638L690 600Z") }
    val face = remember { path("M352 540C355 460 450 391 565 391C690 395 787 480 787 578C785 660 710 710 620 710C500 705 355 630 352 540Z") }
    val tail = remember { Path() }

    BoxWithConstraints(Modifier.fillMaxSize().background(bg)) {
        val mascotWidth = minOf(220.dp, maxWidth * 0.6f)

        Canvas(Modifier.fillMaxSize()) {
            drawMascot(time.value, tail, body, belly, face)
        }

        Text(
            "DeepDive",
            color = brand,
            fontFamily = Inter,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = mascotWidth * (320f / 580f) + 28.dp)
                .graphicsLayer {
                    val p = at(time.value, Ease, 1000 to 0f, 1600 to 1f)
                    alpha = p
                    translationY = (1f - p) * 12.dp.toPx()
                }
        )

        Text(
            "by glorzen",
            color = brand.copy(alpha = 0.7f),
            fontFamily = Inter,
            fontSize = 14.sp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 28.dp)
                .graphicsLayer { alpha = at(time.value, Ease, 1300 to 0f, 1900 to 1f) }
        )
    }
}

private fun DrawScope.drawMascot(t: Float, tail: Path, body: Path, belly: Path, face: Path) {
    val w = min(220.dp.toPx(), size.width * 0.6f)
    val k = w / 580f
    val left = (size.width - w) / 2
    val top = (size.height - 640f * k) / 2

    // drop in with bounce
    val y = at(t, Drop, 0 to -500f, 500 to 0f, 700 to -50f, 850 to 0f, 1000 to 0f)
    val sx = at(t, Drop, 0 to 1f, 500 to 1.15f, 700 to 0.95f, 850 to 1.05f, 1000 to 1f)
    val sy = at(t, Drop, 0 to 1f, 500 to 0.82f, 700 to 1.06f, 850 to 0.95f, 1000 to 1f)
    val a = at(t, Drop, 0 to 0f, 500 to 1f)
    // look left and right
    val look = at(t, InOut, 900 to 0f, 1300 to -22f, 1540 to -22f, 1940 to 22f, 2180 to 22f, 2500 to 0f)
    val open = at(t, Ease, 0 to 0.1f, 784 to 0.1f, 1008 to 1f, 2464 to 1f, 2604 to 0.1f, 2800 to 1f)
    // tail tip sways every 1.6s
    val phase = (t % 1600f) / 800f
    val tip = InOut.transform(if (phase <= 1f) phase else 2f - phase)

    fun m(from: Float, to: Float) = from + (to - from) * tip
    tail.reset()
    tail.moveTo(250f, 560f)
    tail.cubicTo(290f, 420f, m(470f, 480f), m(230f, 235f), m(645f, 665f), m(209f, 222f))
    tail.cubicTo(m(715f, 732f), m(205f, 225f), m(748f, 758f), m(255f, 272f), m(733f, 740f), m(280f, 298f))
    tail.cubicTo(m(718f, 722f), m(305f, 320f), m(680f, 684f), m(320f, 328f), 672f, 365f)
    tail.cubicTo(668f, 390f, 685f, 420f, 700f, 440f)
    tail.lineTo(450f, 500f)
    tail.close()

    withTransform({
        translate(left, top)
        scale(k, k, pivot = Offset.Zero)
        translate(-230f, -190f)
        translate(0f, y)
        scale(sx, sy, pivot = Offset(515f, 810f))
    }) {
        drawPath(
            tail,
            Brush.linearGradient(
                listOf(Color(0xFF96C0FA), Color(0xFFC5A8FA)),
                start = Offset(250f, 360f),
                end = Offset(748f, 360f)
            ),
            alpha = a
        )
        drawPath(
            body,
            Brush.linearGradient(
                listOf(Color(0xFF6674D8), Color(0xFF8A6FE0)),
                start = Offset(788f, 391f),
                end = Offset(245f, 812f)
            ),
            alpha = a
        )
        drawPath(
            belly,
            Brush.linearGradient(
                listOf(Color(0xFFD3BCFA), Color(0xFFAE98FA)),
                start = Offset(325f, 482f),
                end = Offset(778f, 815f)
            ),
            alpha = a
        )

        withTransform({ translate(look, 0f) }) {
            drawPath(face, Color(0xFF5F5CC0), alpha = a)
            val h = 106f * open
            listOf(515f, 626f).forEach { cx ->
                drawOval(
                    color = Color(0xFF2B2945),
                    topLeft = Offset(cx - 28f + look, 537f - h / 2),
                    size = Size(56f, h),
                    alpha = a
                )
            }
        }
    }
}
