package com.snerksss.kochbuch.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
fun ConfirmDialog(
    title: String,
    description: String,
    confirmLabel: String = "Bestätigen",
    cancelLabel: String = "Abbrechen",
    isDanger: Boolean = true,
    loading: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!loading) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = if (isDanger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(title) },
        text = { Text(description) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = !loading,
                colors = if (isDanger) {
                    ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                } else {
                    ButtonDefaults.buttonColors()
                }
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(confirmLabel)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !loading) {
                Text(cancelLabel)
            }
        }
    )
}

@Composable
fun SlideToConfirmDialog(
    title: String,
    description: String,
    confirmLabel: String = "Endgültig löschen",
    cancelLabel: String = "Abbrechen",
    sliderPrompt: String = "Zum Freigeben ziehen",
    unlockedLabel: String = "Freigegeben – jetzt bestätigen",
    acknowledgeText: String? = null,
    loading: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    var acknowledged by remember { mutableStateOf(acknowledgeText == null) }
    var sliderUnlocked by remember { mutableStateOf(false) }
    val canConfirm = acknowledged && sliderUnlocked && !loading

    AlertDialog(
        onDismissRequest = { if (!loading) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium
                )
                if (acknowledgeText != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = !loading) {
                                val next = !acknowledged
                                acknowledged = next
                                if (!next) sliderUnlocked = false
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Checkbox(
                                checked = acknowledged,
                                onCheckedChange = { checked ->
                                    if (!loading) {
                                        acknowledged = checked
                                        if (!checked) sliderUnlocked = false
                                    }
                                },
                                enabled = !loading
                            )
                            Text(
                                text = acknowledgeText,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                val stepHint = when {
                    !acknowledged -> "Schritt 1: Hinweis oben bestätigen"
                    !sliderUnlocked -> "${if (acknowledgeText != null) "Schritt 2" else "Schritt 1"}: Regler ganz nach rechts ziehen"
                    else -> "Bereit: Jetzt unten auf „$confirmLabel“ tippen"
                }
                Text(
                    text = stepHint,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (acknowledged && sliderUnlocked) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (acknowledged && sliderUnlocked) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                SlideToUnlockTrack(
                    unlocked = sliderUnlocked,
                    enabled = acknowledged && !loading,
                    prompt = sliderPrompt,
                    unlockedLabel = unlockedLabel,
                    onUnlocked = { sliderUnlocked = true }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                enabled = canConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                if (loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(
                        text = confirmLabel,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !loading) {
                Text(cancelLabel)
            }
        }
    )
}

@Composable
private fun SlideToUnlockTrack(
    unlocked: Boolean,
    enabled: Boolean,
    prompt: String,
    unlockedLabel: String,
    onUnlocked: () -> Unit
) {
    val thumbSize = 44.dp
    val horizontalPadding = 4.dp
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val offsetAnim = remember { Animatable(0f) }

    LaunchedEffect(unlocked, enabled) {
        if (!unlocked && offsetAnim.value != 0f) {
            offsetAnim.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 420f))
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
    ) {
        val horizontalPaddingPx = with(density) { horizontalPadding.roundToPx() }
        val maxDragPx = with(density) {
            (maxWidth - thumbSize - horizontalPadding * 2).toPx().coerceAtLeast(1f)
        }
        val visualOffsetPx = if (unlocked) maxDragPx else offsetAnim.value.coerceIn(0f, maxDragPx)
        val progress = (visualOffsetPx / maxDragPx).coerceIn(0f, 1f)

        val borderColor = when {
            unlocked -> MaterialTheme.colorScheme.error
            enabled -> MaterialTheme.colorScheme.outline
            else -> MaterialTheme.colorScheme.outlineVariant
        }
        val trackColor = when {
            unlocked -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
            enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
        }

        Surface(
            shape = RoundedCornerShape(50),
            color = trackColor,
            border = BorderStroke(1.dp, borderColor),
            modifier = Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(50))
        ) {
            Box(
                modifier = Modifier.matchParentSize(),
                contentAlignment = Alignment.CenterStart
            ) {
                val fillWidthPx = horizontalPaddingPx + visualOffsetPx + with(density) { thumbSize.toPx() * 0.5f }
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(with(density) { fillWidthPx.toDp() })
                        .background(
                            MaterialTheme.colorScheme.error.copy(
                                alpha = if (unlocked) 0.22f else 0.16f
                            )
                        )
                )

                if (unlocked) {
                    Text(
                        text = unlockedLabel,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = thumbSize + 8.dp)
                    )
                } else {
                    Text(
                        text = prompt,
                        style = MaterialTheme.typography.labelLarge,
                        color = if (enabled) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        },
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = thumbSize + 8.dp, end = 12.dp)
                            .alpha((1f - progress * 1.4f).coerceIn(0f, 1f))
                    )
                }

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .offset { IntOffset(horizontalPaddingPx + visualOffsetPx.roundToInt(), 0) }
                        .size(thumbSize)
                        .clip(CircleShape)
                        .background(
                            if (enabled || unlocked) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.outlineVariant
                            }
                        )
                        .draggable(
                            orientation = Orientation.Horizontal,
                            enabled = enabled && !unlocked,
                            state = rememberDraggableState { delta ->
                                scope.launch {
                                    offsetAnim.snapTo((offsetAnim.value + delta).coerceIn(0f, maxDragPx))
                                }
                            },
                            onDragStopped = {
                                scope.launch {
                                    if (offsetAnim.value / maxDragPx >= 0.90f) {
                                        onUnlocked()
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        offsetAnim.animateTo(
                                            maxDragPx,
                                            spring(dampingRatio = 0.75f, stiffness = 420f)
                                        )
                                    } else {
                                        offsetAnim.animateTo(
                                            0f,
                                            spring(dampingRatio = 0.75f, stiffness = 420f)
                                        )
                                    }
                                }
                            }
                        )
                ) {
                    Icon(
                        imageVector = if (unlocked) Icons.Default.Check else Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onError,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
