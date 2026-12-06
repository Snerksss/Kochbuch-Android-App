package com.snerksss.kochbuch.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.snerksss.kochbuch.data.AddFromRecipeRequest
import com.snerksss.kochbuch.data.AddFromRecipeResponseDto
import com.snerksss.kochbuch.data.RecipeDetailDto
import com.snerksss.kochbuch.ui.AppState
import com.snerksss.kochbuch.ui.theme.neutralBadgeColors
import com.snerksss.kochbuch.util.formatAmount
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToShoppingListSheet(
    recipe: RecipeDetailDto,
    scaleFactor: Double,
    appState: AppState,
    onAdded: (AddFromRecipeResponseDto) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var selectedIds by remember(recipe.id) {
        mutableStateOf(
            recipe.ingredients.filterNot { it.isPantryStaple }.map { it.id }.toSet()
        )
    }
    var submitting by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val pantryBadge = neutralBadgeColors()

    ModalBottomSheet(onDismissRequest = { if (!submitting) onDismiss() }) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Auf die Einkaufsliste",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Skaliert für ${formatAmount(recipe.yieldValue * scaleFactor)} ${recipe.yieldUnit}. Vorratszutaten sind standardmäßig abgewählt.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(
                    onClick = { selectedIds = recipe.ingredients.map { it.id }.toSet() },
                    enabled = !submitting
                ) { Text("Alle auswählen") }
                TextButton(
                    onClick = {
                        selectedIds = recipe.ingredients.filterNot { it.isPantryStaple }.map { it.id }.toSet()
                    },
                    enabled = !submitting
                ) { Text("Ohne Vorrat") }
            }

            error?.let { err ->
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = err,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                recipe.ingredients.forEach { ri ->
                    val checked = selectedIds.contains(ri.id)
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !submitting) {
                                selectedIds = if (checked) selectedIds - ri.id else selectedIds + ri.id
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedIds = if (isChecked) selectedIds + ri.id else selectedIds - ri.id
                                },
                                enabled = !submitting
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(ri.ingredientName, fontWeight = FontWeight.SemiBold)
                                    if (ri.isPantryStaple) {
                                        Surface(
                                            color = pantryBadge.container,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = "Vorrat",
                                                color = pantryBadge.content,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                if (!ri.note.isNullOrBlank()) {
                                    Text(
                                        text = ri.note,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Text(
                                text = "${formatAmount(ri.amount * scaleFactor)} ${ri.unit}",
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    enabled = !submitting,
                    modifier = Modifier.weight(1f)
                ) { Text("Abbrechen") }
                Button(
                    onClick = {
                        scope.launch {
                            submitting = true
                            error = null
                            try {
                                val res = appState.api.addRecipeToShoppingList(
                                    recipeId = recipe.id,
                                    request = AddFromRecipeRequest(
                                        scaleFactor = scaleFactor,
                                        excludePantryStaples = false,
                                        recipeIngredientIds = selectedIds.toList()
                                    )
                                )
                                try {
                                    val list = appState.api.getShoppingList()
                                    appState.updateShoppingUncheckedCount(list.uncheckedCount)
                                } catch (_: Exception) {
                                }
                                onAdded(res)
                            } catch (e: Exception) {
                                error = e.message ?: "Hinzufügen fehlgeschlagen"
                            } finally {
                                submitting = false
                            }
                        }
                    },
                    enabled = !submitting && selectedIds.isNotEmpty(),
                    modifier = Modifier.weight(1f)
                ) {
                    if (submitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Hinzufügen (${selectedIds.size})")
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
