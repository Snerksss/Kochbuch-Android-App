package com.snerksss.kochbuch.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.snerksss.kochbuch.data.IngredientCategoryDto
import com.snerksss.kochbuch.data.IngredientDto
import com.snerksss.kochbuch.ui.theme.neutralBadgeColors
import com.snerksss.kochbuch.util.normalizedInitialLetter
import com.snerksss.kochbuch.util.searchAndSortCatalog
import kotlinx.coroutines.delay

@Composable
fun IngredientBrowserDialog(
    ingredients: List<IngredientDto>,
    categories: List<IngredientCategoryDto>,
    categoryLabelFor: (String) -> String,
    initialSelectedIds: Set<String> = emptySet(),
    initialQuery: String = "",
    singleSelect: Boolean = false,
    onConfirmMulti: (Set<String>) -> Unit = {},
    onSelectSingle: (IngredientDto) -> Unit = {},
    onDismiss: () -> Unit
) {
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var debouncedQuery by remember(initialQuery) { mutableStateOf(initialQuery) }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var selectedLetter by remember { mutableStateOf<String?>(null) }
    var draftSelected by remember(initialSelectedIds) { mutableStateOf(initialSelectedIds) }

    val pantryBadge = neutralBadgeColors()

    LaunchedEffect(query) {
        if (query.isBlank()) {
            debouncedQuery = ""
        } else {
            delay(150)
            debouncedQuery = query
        }
    }

    val availableCategories = remember(ingredients, categories) {
        val presentKeys = ingredients.map { it.category }.toSet()
        categories
            .filter { it.key in presentKeys }
            .sortedBy { it.sortOrder }
    }

    val categoryFiltered = remember(ingredients, selectedCategory) {
        if (selectedCategory == null) ingredients
        else ingredients.filter { it.category == selectedCategory }
    }

    val availableLetters = remember(categoryFiltered) {
        categoryFiltered
            .map { normalizedInitialLetter(it.name) }
            .distinct()
            .sortedWith(compareBy { if (it == "#") "~" else it })
    }

    val filtered = remember(ingredients, categoryFiltered, debouncedQuery, selectedLetter) {
        if (debouncedQuery.isNotBlank()) {
            searchAndSortCatalog(ingredients, debouncedQuery) { it.name }
        } else {
            val base = if (selectedLetter == null) {
                categoryFiltered
            } else {
                categoryFiltered.filter { normalizedInitialLetter(it.name) == selectedLetter }
            }
            searchAndSortCatalog(base, "") { it.name }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.86f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (singleSelect) "Zutat auswählen" else "Zutaten wählen",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (!singleSelect && draftSelected.isNotEmpty()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "${draftSelected.size}",
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Schließen")
                    }
                }

                // Search bar
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text(
                            text = "Zutat suchen (${ingredients.size})...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Leeren")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )

                // Categories & A-Z letter index (visible when not actively searching)
                if (debouncedQuery.isBlank()) {
                    if (availableCategories.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            item(key = "cat_all") {
                                FilterChip(
                                    selected = selectedCategory == null,
                                    onClick = {
                                        selectedCategory = null
                                        selectedLetter = null
                                    },
                                    label = { Text("Alle Kategorien") }
                                )
                            }
                            items(availableCategories, key = { it.key }) { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat.key,
                                    onClick = {
                                        selectedCategory = if (selectedCategory == cat.key) null else cat.key
                                        selectedLetter = null
                                    },
                                    label = { Text(cat.label) }
                                )
                            }
                        }
                    }

                    if (availableLetters.size > 1) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            item(key = "letter_all") {
                                FilterChip(
                                    selected = selectedLetter == null,
                                    onClick = { selectedLetter = null },
                                    label = { Text("A–Z") }
                                )
                            }
                            items(availableLetters, key = { it }) { letter ->
                                FilterChip(
                                    selected = selectedLetter == letter,
                                    onClick = {
                                        selectedLetter = if (selectedLetter == letter) null else letter
                                    },
                                    label = { Text(letter, fontWeight = FontWeight.Bold) }
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "${filtered.size} Zutaten",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )

                HorizontalDivider()

                // List of matching ingredients
                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Keine passenden Zutaten gefunden.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filtered, key = { it.id }) { ing ->
                            val isSelected = ing.id in draftSelected
                            Surface(
                                color = if (isSelected && !singleSelect) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (singleSelect) {
                                            onSelectSingle(ing)
                                        } else {
                                            draftSelected = if (isSelected) {
                                                draftSelected - ing.id
                                            } else {
                                                draftSelected + ing.id
                                            }
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (!singleSelect) {
                                        Checkbox(
                                            checked = isSelected,
                                            onCheckedChange = { checked ->
                                                draftSelected = if (checked) {
                                                    draftSelected + ing.id
                                                } else {
                                                    draftSelected - ing.id
                                                }
                                            }
                                        )
                                        Spacer(Modifier.width(4.dp))
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = ing.name,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = categoryLabelFor(ing.category),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (ing.isPantryStaple) {
                                        Surface(
                                            color = pantryBadge.container,
                                            shape = RoundedCornerShape(50)
                                        ) {
                                            Text(
                                                text = "Vorrat",
                                                color = pantryBadge.content,
                                                style = MaterialTheme.typography.labelSmall,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (!singleSelect) {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = { draftSelected = emptySet() },
                            enabled = draftSelected.isNotEmpty()
                        ) {
                            Text("Zurücksetzen")
                        }
                        Button(
                            onClick = { onConfirmMulti(draftSelected) }
                        ) {
                            Text("Übernehmen (${draftSelected.size})")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CatalogMultiSelectDialog(
    title: String,
    items: List<Pair<String, String>>,
    initialSelectedIds: Set<String>,
    onConfirm: (Set<String>) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedLetter by remember { mutableStateOf<String?>(null) }
    var draftSelected by remember(initialSelectedIds) { mutableStateOf(initialSelectedIds) }

    val availableLetters = remember(items) {
        items
            .map { normalizedInitialLetter(it.second) }
            .distinct()
            .sortedWith(compareBy { if (it == "#") "~" else it })
    }

    val filtered = remember(items, query, selectedLetter) {
        if (query.isNotBlank()) {
            searchAndSortCatalog(items, query) { it.second }
        } else {
            val base = if (selectedLetter == null) {
                items
            } else {
                items.filter { normalizedInitialLetter(it.second) == selectedLetter }
            }
            searchAndSortCatalog(base, "") { it.second }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .fillMaxHeight(0.8f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Schließen")
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text(
                            text = "Suchen (${items.size})...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Leeren")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                )

                if (query.isBlank() && items.size > 10 && availableLetters.size > 1) {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item(key = "letter_all") {
                            FilterChip(
                                selected = selectedLetter == null,
                                onClick = { selectedLetter = null },
                                label = { Text("A–Z") }
                            )
                        }
                        items(availableLetters, key = { it }) { letter ->
                            FilterChip(
                                selected = selectedLetter == letter,
                                onClick = {
                                    selectedLetter = if (selectedLetter == letter) null else letter
                                },
                                label = { Text(letter, fontWeight = FontWeight.Bold) }
                            )
                        }
                    }
                }

                Text(
                    text = "${filtered.size} Einträge",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )

                HorizontalDivider()

                if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Keine passenden Einträge gefunden.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(filtered, key = { it.first }) { (id, name) ->
                            val isSelected = id in draftSelected
                            Surface(
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        draftSelected = if (isSelected) {
                                            draftSelected - id
                                        } else {
                                            draftSelected + id
                                        }
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isSelected,
                                        onCheckedChange = { checked ->
                                            draftSelected = if (checked) {
                                                draftSelected + id
                                            } else {
                                                draftSelected - id
                                            }
                                        }
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = name,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { draftSelected = emptySet() },
                        enabled = draftSelected.isNotEmpty()
                    ) {
                        Text("Zurücksetzen")
                    }
                    Button(
                        onClick = { onConfirm(draftSelected) }
                    ) {
                        Text("Übernehmen (${draftSelected.size})")
                    }
                }
            }
        }
    }
}
