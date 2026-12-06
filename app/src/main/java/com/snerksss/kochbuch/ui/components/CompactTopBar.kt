package com.snerksss.kochbuch.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun CompactTopBar(
    title: @Composable () -> Unit,
    navigationIcon: (@Composable () -> Unit)? = null,
    centerContent: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .padding(start = if (navigationIcon != null) 4.dp else 14.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (navigationIcon != null) {
                    navigationIcon()
                    Spacer(Modifier.width(2.dp))
                }
                if (centerContent == null) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        ProvideTextStyle(
                            MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        ) {
                            title()
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        content = actions
                    )
                } else {
                    Layout(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        content = {
                            Box(contentAlignment = Alignment.CenterStart) {
                                ProvideTextStyle(
                                    MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                ) {
                                    title()
                                }
                            }
                            Box(contentAlignment = Alignment.Center) {
                                centerContent()
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                content = actions
                            )
                        }
                    ) { measurables, constraints ->
                        val loose = constraints.copy(minWidth = 0, minHeight = 0)
                        val actionsPlaceable = measurables[2].measure(loose)
                        val centerPlaceable = measurables[1].measure(loose)
                        val minGapPx = 8.dp.roundToPx()
                        val maxTitleWidth = (
                            constraints.maxWidth - actionsPlaceable.width - centerPlaceable.width - minGapPx * 2
                            ).coerceAtLeast(0)
                        val titlePlaceable = measurables[0].measure(loose.copy(maxWidth = maxTitleWidth))
                        val barHeight = constraints.maxHeight

                        layout(constraints.maxWidth, barHeight) {
                            titlePlaceable.placeRelative(
                                x = 0,
                                y = (barHeight - titlePlaceable.height) / 2
                            )
                            actionsPlaceable.placeRelative(
                                x = constraints.maxWidth - actionsPlaceable.width,
                                y = (barHeight - actionsPlaceable.height) / 2
                            )
                            val freeSpace = (constraints.maxWidth - actionsPlaceable.width - titlePlaceable.width)
                                .coerceAtLeast(centerPlaceable.width)
                            val centerX = titlePlaceable.width + (freeSpace - centerPlaceable.width) / 2
                            centerPlaceable.placeRelative(
                                x = centerX,
                                y = (barHeight - centerPlaceable.height) / 2
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
        }
    }
}
