package com.snerksss.kochbuch.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.snerksss.kochbuch.ui.theme.OrangePrimary
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val KNIFE_PATH_DATA =
    "M 3.91,3.5 C 2.35,5.06 2.35,7.59 3.91,9.16 L 8.1,13.34 L 9.52,11.93 L 18.88,21.29 L 20.29,19.88 L 3.91,3.5 Z"

private const val UTENSIL_RIGHT_PATH_DATA =
    "M 14.88,11.53 C 16.41,12.24 18.56,11.74 20.15,10.15 C 22.06,8.24 22.43,5.50 20.96,4.03 C 19.50,2.57 16.76,2.93 14.84,4.84 C 13.25,6.43 12.75,8.58 13.46,10.11 L 3.7,19.87 L 5.11,21.28 L 14.88,11.53 Z"

private val MergeEasing = CubicBezierEasing(0.20f, 1.0f, 0.32f, 1.05f)

@Composable
fun AnimatedStartupSplash(
    waitingForAuth: Boolean,
    onMotionSettled: () -> Unit
) {
    val merge = remember { Animatable(0f) }
    val ringProgress = remember { Animatable(0f) }
    val titleProgress = remember { Animatable(0f) }

    val knifePath = remember { PathParser().parsePathString(KNIFE_PATH_DATA).toPath() }
    val rightUtensilPath = remember { PathParser().parsePathString(UTENSIL_RIGHT_PATH_DATA).toPath() }

    val density = LocalDensity.current
    val ringStroke = remember(density) { Stroke(width = with(density) { 2.5.dp.toPx() }) }
    val titleSlidePx = remember(density) { with(density) { 12.dp.toPx() } }

    LaunchedEffect(Unit) {
        withFrameNanos { }
        withFrameNanos { }
        delay(50)

        val mergeJob = launch {
            merge.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 520, easing = MergeEasing)
            )
        }
        val ringJob = launch {
            delay(240)
            ringProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 440, easing = FastOutSlowInEasing)
            )
        }
        val titleJob = launch {
            delay(260)
            titleProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
            )
        }
        mergeJob.join()
        ringJob.join()
        titleJob.join()
        onMotionSettled()
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .drawWithCache {
                val bgBrush = Brush.verticalGradient(
                    colors = listOf(OrangePrimary, Color(0xFFD94E09))
                )
                val glowCenter = Offset(size.width / 2f, size.height / 2f)
                val glowRadius = size.minDimension * 0.45f
                val glowBrush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.14f), Color.Transparent),
                    center = glowCenter,
                    radius = glowRadius
                )
                onDrawBehind {
                    drawRect(brush = bgBrush)
                    drawCircle(
                        brush = glowBrush,
                        radius = glowRadius,
                        center = glowCenter
                    )
                }
            }
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Canvas(modifier = Modifier.size(128.dp)) {
                val progress = merge.value
                val inv = 1f - progress
                val alpha = (progress * 1.5f).coerceIn(0f, 1f)
                val utensilColor = Color.White.copy(alpha = alpha)
                val scaleFactor = size.minDimension / 24f

                val ringVal = ringProgress.value
                if (ringVal > 0f && ringVal < 1f) {
                    val startR = 28.dp.toPx()
                    val endR = 84.dp.toPx()
                    val ringRadius = startR + (endR - startR) * ringVal
                    val ringAlpha = (0.45f * (1f - ringVal)).coerceIn(0f, 1f)
                    drawCircle(
                        color = Color.White.copy(alpha = ringAlpha),
                        radius = ringRadius,
                        center = center,
                        style = ringStroke
                    )
                }

                val startOffsetX = 56.dp.toPx()
                val startOffsetY = (-24).dp.toPx()

                // Knife sweeping in from top-left
                withTransform({
                    translate(left = -startOffsetX * inv, top = startOffsetY * inv)
                    rotate(degrees = -28f * inv, pivot = center)
                    scale(scaleX = scaleFactor, scaleY = scaleFactor, pivot = Offset.Zero)
                }) {
                    drawPath(path = knifePath, color = utensilColor)
                }

                // Right utensil sweeping in from top-right
                withTransform({
                    translate(left = startOffsetX * inv, top = startOffsetY * inv)
                    rotate(degrees = 28f * inv, pivot = center)
                    scale(scaleX = scaleFactor, scaleY = scaleFactor, pivot = Offset.Zero)
                }) {
                    drawPath(path = rightUtensilPath, color = utensilColor)
                }
            }

            Spacer(Modifier.height(12.dp))

            Text(
                text = "Küchenbuch",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.graphicsLayer {
                    val t = titleProgress.value.coerceIn(0f, 1f)
                    alpha = t
                    translationY = titleSlidePx * (1f - t)
                }
            )

            Spacer(Modifier.height(18.dp))

            Box(modifier = Modifier.height(24.dp), contentAlignment = Alignment.Center) {
                if (waitingForAuth) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }
    }
}
