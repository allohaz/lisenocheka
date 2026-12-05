package com.vocab.app

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sin

private val FOX_YAWS = listOf(0f, 40f, 90f, 135f, 180f, 225f, 270f, 320f)
private val FOX_RES = listOf(
    R.drawable.fox_0, R.drawable.fox_1, R.drawable.fox_2, R.drawable.fox_3,
    R.drawable.fox_4, R.drawable.fox_5, R.drawable.fox_6, R.drawable.fox_7
)

private fun nearest(angle: Float): Int {
    val a = ((angle % 360f) + 360f) % 360f
    var best = 0
    var bd = 999f
    for (i in FOX_YAWS.indices) {
        val d = abs(a - FOX_YAWS[i]).let { if (it > 180f) 360f - it else it }
        if (d < bd) { bd = d; best = i }
    }
    return best
}

/** Лис: крутится пальцем и по нажатию, дышит, подпрыгивает при bounceKey. */
@Composable
fun FoxMascot(modifier: Modifier = Modifier, height: Dp = 200.dp, interactive: Boolean = true, bounceKey: Int = 0) {
    val scope = rememberCoroutineScope()
    val angle = remember { Animatable(0f) }
    val jump = remember { Animatable(0f) }
    val inf = rememberInfiniteTransition(label = "fox")
    val breath by inf.animateFloat(
        0f, 1f, infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Reverse), label = "b"
    )
    LaunchedEffect(bounceKey) {
        if (bounceKey > 0) {
            jump.snapTo(0f)
            jump.animateTo(1f, tween(170))
            jump.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
        }
    }
    // две соседние кадра-«повороты» смешиваются по доле угла — вращение выглядит плавнее
    val ang = ((angle.value % 360f) + 360f) % 360f
    var i0 = FOX_YAWS.indexOfLast { it <= ang }.let { if (it < 0) FOX_YAWS.size - 1 else it }
    val i1 = (i0 + 1) % FOX_YAWS.size
    val y0 = FOX_YAWS[i0]
    val y1 = if (i1 == 0) 360f else FOX_YAWS[i1]
    val frac = ((if (ang < y0) ang + 360f else ang) - y0) / (y1 - y0)
    // эмоции в покое: время от времени лис показывает позу
    var pose by remember { mutableStateOf(0) }
    var touched by remember { mutableStateOf(false) }
    LaunchedEffect(interactive) {
        if (!interactive) return@LaunchedEffect
        val poses = listOf(1, 2, 11, 8, 12, 4, 3)
        var k = 0
        kotlinx.coroutines.delay(2500)
        while (true) {
            if (!touched) {
                pose = poses[k % poses.size]; k++
                kotlinx.coroutines.delay(2000)
                pose = 0
            }
            kotlinx.coroutines.delay(3500L + (k * 700L) % 2500L)
        }
    }
    val w = height * 0.8f
    Box(
        modifier.size(w, height)
            .then(
                if (interactive) Modifier
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { _, dx ->
                            touched = true; pose = 0; scope.launch { angle.snapTo(angle.value - dx * 0.5f) }
                        }
                    }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        scope.launch {
                            launch { jump.animateTo(1f, tween(140)); jump.animateTo(0f, spring(Spring.DampingRatioMediumBouncy)) }
                            touched = true; pose = 0
                            angle.animateTo(angle.value + 360f, tween(1300, easing = androidx.compose.animation.core.FastOutSlowInEasing))
                            touched = false
                        }
                    }
                else Modifier
            ),
        contentAlignment = Alignment.BottomCenter
    ) {
        Box(
            Modifier.align(Alignment.BottomCenter).width(w * 0.55f).height(height * 0.05f)
                .graphicsLayer { alpha = 0.18f - 0.08f * jump.value }
                .clip(CircleShape).background(Color.Black)
        )
        val posesRes = remember { listOf(0) + (1..12).map { n -> n } }
        val ctx = androidx.compose.ui.platform.LocalContext.current
        val lay: androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit = {
            transformOrigin = TransformOrigin(0.5f, 1f)
            val b = sin(breath * Math.PI).toFloat()
            scaleY = 1f + 0.025f * b + 0.12f * jump.value
            scaleX = 1f - 0.012f * b - 0.05f * jump.value
            translationY = -size.height * 0.18f * jump.value
        }
        androidx.compose.animation.Crossfade(pose, animationSpec = tween(450), label = "pose") { p ->
            if (p == 0) {
                Box(Modifier.fillMaxSize()) {
                    Image(
                        painterResource(FOX_RES[i0]), null, contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().graphicsLayer { lay(); alpha = 1f - frac }
                    )
                    if (frac > 0.02f) Image(
                        painterResource(FOX_RES[i1]), null, contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize().graphicsLayer { lay(); alpha = frac }
                    )
                }
            } else {
                val id = remember(p) { ctx.resources.getIdentifier("fox_pose_$p", "drawable", ctx.packageName) }
                if (id != 0) Image(painterResource(id), null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().graphicsLayer(lay))
            }
        }
    }
}
