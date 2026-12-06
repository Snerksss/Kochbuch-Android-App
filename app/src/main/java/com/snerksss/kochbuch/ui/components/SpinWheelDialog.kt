package com.snerksss.kochbuch.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.snerksss.kochbuch.data.RecipeSummaryDto
import com.snerksss.kochbuch.util.difficultyLabel
import com.snerksss.kochbuch.util.formatDuration
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private val SliceColors = listOf(
    Color(0xFFEA580C),
    Color(0xFFD97706),
    Color(0xFF059669),
    Color(0xFF0284C7),
    Color(0xFF7C3AED),
    Color(0xFFDB2777),
    Color(0xFFDC2626),
    Color(0xFF0D9488),
    Color(0xFFCA8A04),
    Color(0xFF4F46E5)
)

@Composable
fun SpinWheelDialog(
    recipes: List<RecipeSummaryDto>,
    onOpenRecipe: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val wheelItems = remember(recipes) {
        if (recipes.size <= 16) recipes else recipes.shuffled().take(16)
    }
    val rotation = remember { Animatable(0f) }
    var spinning by remember { mutableStateOf(false) }
    var winner by remember { mutableStateOf<RecipeSummaryDto?>(null) }
    val scope = rememberCoroutineScope()

    val sliceAngle = if (wheelItems.isNotEmpty()) 360f / wheelItems.size else 360f

    fun spin() {
        if (spinning || wheelItems.isEmpty()) return
        scope.launch {
            spinning = true
            winner = null
            val chosenIdx = Random.nextInt(wheelItems.size)
            val targetMod = (360f - ((chosenIdx + 0.5f) * sliceAngle) % 360f) % 360f
            val currentMod = ((rotation.value % 360f) + 360f) % 360f
            val delta = (targetMod - currentMod + 360f) % 360f
            val extraSpins = (5 + Random.nextInt(3)) * 360f
            val target = rotation.value + extraSpins + delta

            rotation.animateTo(
                targetValue = target,
                animationSpec = tween(
                    durationMillis = 3800,
                    easing = CubicBezierEasing(0.15f, 0.85f, 0.2f, 1f)
                )
            )
            winner = wheelItems[chosenIdx]
            spinning = false
        }
    }

    Dialog(onDismissRequest = { if (!spinning) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Glücksrad (${recipes.size})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    IconButton(onClick = { if (!spinning) onDismiss() }) {
                        Icon(Icons.Default.Close, contentDescription = "Schließen")
                    }
                }

                Spacer(Modifier.height(12.dp))

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier.size(270.dp)
                ) {
                    val pointerColor = MaterialTheme.colorScheme.onSurface
                    val hubInnerColor = MaterialTheme.colorScheme.surface
                    Canvas(modifier = Modifier.size(260.dp).align(Alignment.Center)) {
                        val radius = size.minDimension / 2f
                        val center = Offset(size.width / 2f, size.height / 2f)

                        rotate(degrees = rotation.value, pivot = center) {
                            wheelItems.forEachIndexed { idx, recipe ->
                                val startAngle = -90f + idx * sliceAngle
                                drawArc(
                                    color = SliceColors[idx % SliceColors.size],
                                    startAngle = startAngle,
                                    sweepAngle = sliceAngle,
                                    useCenter = true,
                                    topLeft = Offset(center.x - radius, center.y - radius),
                                    size = Size(radius * 2, radius * 2)
                                )
                                // Label text
                                val midRad = Math.toRadians((startAngle + sliceAngle / 2f).toDouble())
                                val textR = radius * 0.62f
                                val tx = center.x + textR * cos(midRad).toFloat()
                                val ty = center.y + textR * sin(midRad).toFloat()
                                val label = if (recipe.title.length > 13) recipe.title.take(12) + "…" else recipe.title
                                drawContext.canvas.nativeCanvas.apply {
                                    save()
                                    rotate(startAngle + sliceAngle / 2f, tx, ty)
                                    val paint = android.graphics.Paint().apply {
                                        color = android.graphics.Color.WHITE
                                        textSize = if (wheelItems.size > 10) 24f else 28f
                                        textAlign = android.graphics.Paint.Align.CENTER
                                        isFakeBoldText = true
                                        isAntiAlias = true
                                    }
                                    drawText(label, tx, ty + 10f, paint)
                                    restore()
                                }
                            }
                        }

                        // Center hub
                        drawCircle(color = hubInnerColor, radius = 22f, center = center)
                        drawCircle(color = pointerColor, radius = 14f, center = center)
                    }

                    // Top pointer triangle
                    Canvas(modifier = Modifier.size(26.dp)) {
                        val path = Path().apply {
                            moveTo(0f, 0f)
                            lineTo(size.width, 0f)
                            lineTo(size.width / 2f, size.height)
                            close()
                        }
                        drawPath(path, color = pointerColor)
                    }
                }

                Spacer(Modifier.height(16.dp))

                Button(
                    onClick = ::spin,
                    enabled = !spinning && wheelItems.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Casino, contentDescription = null)
                    Spacer(Modifier.size(8.dp))
                    Text(if (spinning) "Dreht..." else if (winner != null) "Nochmal drehen!" else "Jetzt drehen!")
                }

                winner?.let { w ->
                    Spacer(Modifier.height(14.dp))
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Gewonnen!",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = w.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${difficultyLabel(w.difficulty)} · ${formatDuration(w.totalTimeMinutes)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Spacer(Modifier.height(8.dp))
                            Button(
                                onClick = {
                                    onDismiss()
                                    onOpenRecipe(w.id)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Rezept öffnen")
                            }
                        }
                    }
                }
            }
        }
    }
}
