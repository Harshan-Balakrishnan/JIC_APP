package com.janushan.icecream.ui.components

import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.janushan.icecream.ui.theme.JicBackground
import com.janushan.icecream.ui.theme.Milk
import com.janushan.icecream.ui.theme.MidnightNavy
import com.janushan.icecream.ui.theme.RoyalBlue
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.sin

private val TWO_PI: Float = (2.0 * PI).toFloat()

/** True when the user turned system animations off (Settings > Accessibility / Developer options). */
@Composable
fun rememberReduceMotion(): Boolean {
    val resolver = LocalContext.current.contentResolver
    return remember {
        runCatching {
            Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        }.getOrDefault(false)
    }
}

private fun DrawScope.drawMilkWave(level: Float, amplitude: Float, phase: Float, cycles: Float, color: Color) {
    val w = size.width
    val h = size.height
    val steps = 40
    val path = Path()
    path.moveTo(0f, h)
    for (i in 0..steps) {
        val fraction = i.toFloat() / steps
        path.lineTo(w * fraction, level + amplitude * sin(fraction * cycles * TWO_PI + phase))
    }
    path.lineTo(w, h)
    path.close()
    drawPath(path, color)
}

private class MilkDrop(
    val x: Float,       // 0..1 across the screen
    val drift: Float,   // sideways travel while airborne
    val peak: Float,    // flight height as a fraction of screen height
    val start: Float,   // splash progress at which it is launched
    val radius: Float   // fraction of screen width
)

/**
 * Branded launch animation: milk rises from the bottom of a royal-blue screen, throws up droplets,
 * settles flat, and the Janushan logo appears on the white milk.
 * One-shot (about 1.9 s). Respects the system "animations off" setting.
 */
@Composable
fun MilkSplashScreen(
    logoUrl: String = "",
    tagline: String = "A Scoop of Happiness",
    onFinished: () -> Unit
) {
    val reduceMotion = rememberReduceMotion()
    val progress = remember { Animatable(if (reduceMotion) 1f else 0f) }
    val finished by rememberUpdatedState(onFinished)

    LaunchedEffect(reduceMotion) {
        if (reduceMotion) {
            delay(600)
        } else {
            progress.animateTo(1f, tween(1500, easing = FastOutSlowInEasing))
            delay(400)
        }
        finished()
    }

    val slosh = rememberInfiniteTransition(label = "milkSlosh")
    val animatedPhase by slosh.animateFloat(
        initialValue = 0f,
        targetValue = TWO_PI,
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )
    val phase = if (reduceMotion) 0f else animatedPhase

    val drops = remember {
        val rnd = kotlin.random.Random(11)
        List(16) { i ->
            MilkDrop(
                x = 0.08f + 0.84f * rnd.nextFloat(),
                drift = (rnd.nextFloat() - 0.5f) * 0.12f,
                peak = 0.07f + 0.17f * rnd.nextFloat(),
                start = 0.10f + 0.60f * i / 16f,
                radius = 0.007f + 0.011f * rnd.nextFloat()
            )
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(MidnightNavy, RoyalBlue)))
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val p = progress.value
            val level = h * (1.06f - 1.2f * p)
            val calm = 1f - p * p            // waves flatten as the screen fills
            val amplitude = h * 0.035f * calm

            drawMilkWave(level + h * 0.02f, amplitude, -phase, 1.2f, Milk.copy(alpha = 0.55f))
            drawMilkWave(level, amplitude, phase, 1.4f, Milk)

            drops.forEach { d ->
                val tau = (p - d.start) / 0.28f
                if (tau in 0f..1f) {
                    val baseY = h * (1.06f - 1.2f * d.start)
                    val lift = h * d.peak * 4f * tau * (1f - tau)
                    drawCircle(
                        color = Milk.copy(alpha = (1f - tau * tau).coerceIn(0f, 1f)),
                        radius = w * d.radius,
                        center = Offset(w * (d.x + d.drift * tau), baseY - lift)
                    )
                }
            }
            if (p >= 0.999f) drawRect(Milk)
        }

        Column(
            Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            JanushanLogo(
                Modifier
                    .size(230.dp)
                    .graphicsLayer {
                        val a = ((progress.value - 0.55f) / 0.30f).coerceIn(0f, 1f)
                        alpha = a
                        scaleX = 0.88f + 0.12f * a
                        scaleY = 0.88f + 0.12f * a
                    },
                logoUrl
            )
            Spacer(Modifier.height(8.dp))
            Text(
                tagline,
                color = RoyalBlue,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 3.sp,
                modifier = Modifier.graphicsLayer {
                    alpha = ((progress.value - 0.70f) / 0.25f).coerceIn(0f, 1f)
                }
            )
        }
    }
}

/**
 * Milk-pour edge for the bottom of a hero image. Draw it inside the image Box, aligned bottom.
 * [color] must equal the background that sits below the image. [progress] 0..1 raises the droplets once.
 */
@Composable
fun MilkWaveEdge(
    modifier: Modifier = Modifier,
    color: Color = JicBackground,
    progress: Float = 1f
) {
    androidx.compose.foundation.Canvas(
        modifier
            .fillMaxWidth()
            .height(42.dp)
    ) {
        val w = size.width
        val h = size.height
        val surface = h * 0.62f
        val path = Path()
        path.moveTo(0f, h)
        val steps = 48
        for (i in 0..steps) {
            val fraction = i.toFloat() / steps
            path.lineTo(w * fraction, surface + h * 0.10f * sin(fraction * 2.2f * TWO_PI))
        }
        path.lineTo(w, h)
        path.close()
        drawPath(path, color)

        val droplets = listOf(0.16f to 0.55f, 0.41f to 0.80f, 0.68f to 0.62f, 0.88f to 0.74f)
        droplets.forEachIndexed { index, (fx, lift) ->
            val r = w * (0.010f + 0.004f * (index % 2))
            drawCircle(
                color = color.copy(alpha = progress.coerceIn(0f, 1f)),
                radius = r,
                center = Offset(w * fx, surface - h * 0.45f * lift * progress)
            )
        }
    }
}
