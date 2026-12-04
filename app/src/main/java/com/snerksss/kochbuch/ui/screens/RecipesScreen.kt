package com.snerksss.kochbuch.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.snerksss.kochbuch.data.RecipeFilterQuery
import com.snerksss.kochbuch.data.RecipeSummaryDto
import com.snerksss.kochbuch.ui.AppState
import com.snerksss.kochbuch.ui.components.SpinWheelDialog
import com.snerksss.kochbuch.ui.components.StarRatingBar
import com.snerksss.kochbuch.util.difficultyLabel
import com.snerksss.kochbuch.util.formatAmount
import com.snerksss.kochbuch.util.formatDuration
import com.snerksss.kochbuch.util.parseHexColor
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecipesScreen(
    appState: AppState,
    onOpenRecipe: (String) -> Unit,
    onNewRecipe: () -> Unit,
    onOpenHousehold: () -> Unit,
    onOpenProfile: () -> Unit
) {
    val isDark = when (appState.darkModePref) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }

    var search by remember { mutableStateOf("") }
    var statusTab by remember { mutableStateOf("published") }
    var selectedLabels by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedIngredients by remember { mutableStateOf<List<String>>(emptyList()) }
    var ingredientMode by remember { mutableStateOf("mix") }
    var ignorePantry by remember { mutableStateOf(true) }
    var selectedEquipment by remember { mutableStateOf<List<String>>(emptyList()) }
    var difficulty by remember { mutableStateOf<String?>(null) }
    var maxTimeText by remember { mutableStateOf("") }

    var showFilterSheet by remember { mutableStateOf(false) }
    var showWheel by remember { mutableStateOf(false) }
    var showHouseholdMenu by remember { mutableStateOf(false) }

    var recipes by remember { mutableStateOf<List<RecipeSummaryDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    val filter = RecipeFilterQuery(
        q = search,
        status = statusTab,
        labelIds = selectedLabels,
        ingredientIds = selectedIngredients,
        ingredientMode = ingredientMode,
        ignorePantryStaples = ignorePantry,
        equipmentIds = selectedEquipment,
        difficulty = difficulty,
        maxTime = maxTimeText.toIntOrNull()
    )

    val activeFilterCount = selectedLabels.size + selectedIngredients.size + selectedEquipment.size +
        (if (difficulty != null) 1 else 0) + (if (maxTimeText.toIntOrNull() != null) 1 else 0)

    LaunchedEffect(appState.activeHouseholdId, filter) {
        if (search.isNotBlank()) delay(220)
        loading = true
        error = null
        try {
            recipes = appState.api.listRecipes(filter)
        } catch (e: Exception) {
            error = e.message
        } finally {
            loading = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Box {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { showHouseholdMenu = true }
                        ) {
                            Text(
                                text = appState.activeHousehold?.name ?: "Küchenbuch",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.Bold
                            )
                            Icon(Icons.Default.KeyboardArrowDown, contentDescription = null)
                        }
                        DropdownMenu(
                            expanded = showHouseholdMenu,
                            onDismissRequest = { showHouseholdMenu = false }
                        ) {
                            appState.households.forEach { h ->
                                DropdownMenuItem(
                                    text = { Text(h.name) },
                                    onClick = {
                                        showHouseholdMenu = false
                                        appState.selectHousehold(h.id)
                                    }
                                )
                            }
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { appState.toggleDarkMode(isDark) }) {
                        Icon(
                            if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Design umschalten"
                        )
                    }
                    IconButton(onClick = onOpenHousehold) {
                        Icon(Icons.Default.Group, contentDescription = "Haushalt")
                    }
                    IconButton(onClick = onOpenProfile) {
                        val avatar = appState.user?.avatarImageId
                        if (avatar != null) {
                            AsyncImage(
                                model = appState.api.imageUrl(avatar, "thumb"),
                                imageLoader = appState.api.imageLoader,
                                contentDescription = "Profil",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(30.dp).clip(CircleShape)
                            )
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        (appState.user?.displayName ?: "?").take(1).uppercase(),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = onNewRecipe,
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Neues Rezept") }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Tabs: Rezepte vs Entwürfe
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                SegmentedButton(
                    selected = statusTab == "published",
                    onClick = { statusTab = "published" },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) { Text("Rezepte") }
                SegmentedButton(
                    selected = statusTab == "draft",
                    onClick = { statusTab = "draft" },
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) { Text("Entwürfe") }
            }

            // Search + Filter + Spin Wheel Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Suchen (z. B. Woffeln)...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (search.isNotEmpty()) {
                            IconButton(onClick = { search = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Löschen")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.weight(1f)
                )

                BadgedBox(
                    badge = {
                        if (activeFilterCount > 0) {
                            Badge { Text("$activeFilterCount") }
                        }
                    }
                ) {
                    IconButton(onClick = { showFilterSheet = true }) {
                        Icon(Icons.Default.FilterList, contentDescription = "Filter")
                    }
                }

                IconButton(
                    onClick = { showWheel = true },
                    enabled = recipes.isNotEmpty()
                ) {
                    Icon(
                        Icons.Default.Casino,
                        contentDescription = "Glücksrad",
                        tint = if (recipes.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    )
                }
            }

            // Label Quick Filter Chips
            if (appState.labels.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    appState.labels.forEach { lbl ->
                        val selected = selectedLabels.contains(lbl.id)
                        val chipColor = parseHexColor(lbl.color)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedLabels = if (selected) selectedLabels - lbl.id else selectedLabels + lbl.id
                            },
                            label = { Text(lbl.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = chipColor,
                                selectedLabelColor = Color.White
                            )
                        )
                    }
                }
            }

            if (error != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().padding(16.dp)
                ) {
                    Text(
                        error!!,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            if (loading) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else if (recipes.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.Restaurant,
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                            tint = MaterialTheme.colorScheme.outline
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = if (statusTab == "draft") "Keine Entwürfe vorhanden" else "Keine passenden Rezepte gefunden",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (activeFilterCount > 0 || search.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            TextButton(onClick = {
                                search = ""
                                selectedLabels = emptyList()
                                selectedIngredients = emptyList()
                                selectedEquipment = emptyList()
                                difficulty = null
                                maxTimeText = ""
                            }) { Text("Filter zurücksetzen") }
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    items(recipes, key = { it.id }) { recipe ->
                        RecipeCard(
                            recipe = recipe,
                            appState = appState,
                            onClick = { onOpenRecipe(recipe.id) }
                        )
                    }
                }
            }
        }
    }

    if (showWheel) {
        SpinWheelDialog(
            recipes = recipes,
            onOpenRecipe = onOpenRecipe,
            onDismiss = { showWheel = false }
        )
    }

    if (showFilterSheet) {
        var ingSearch by remember { mutableStateOf("") }
        ModalBottomSheet(onDismissRequest = { showFilterSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Filter", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    TextButton(onClick = {
                        selectedLabels = emptyList()
                        selectedIngredients = emptyList()
                        selectedEquipment = emptyList()
                        difficulty = null
                        maxTimeText = ""
                    }) { Text("Zurücksetzen") }
                }

                // Ingredient Filter Mode: Mix / Whitelist / Blacklist
                Text("Zutaten-Filter", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    listOf("mix" to "Mix", "whitelist" to "Whitelist", "blacklist" to "Blacklist").forEachIndexed { idx, (mode, label) ->
                        SegmentedButton(
                            selected = ingredientMode == mode,
                            onClick = { ingredientMode = mode },
                            shape = SegmentedButtonDefaults.itemShape(idx, 3)
                        ) { Text(label, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                    }
                }

                if (ingredientMode == "whitelist") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = ignorePantry, onCheckedChange = { ignorePantry = it })
                        Text("Basics (Salz, Wasser, Öl) ignorieren", style = MaterialTheme.typography.bodySmall)
                    }
                }

                OutlinedTextField(
                    value = ingSearch,
                    onValueChange = { ingSearch = it },
                    placeholder = { Text("Zutat suchen...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    appState.ingredients
                        .filter { ingSearch.isBlank() || it.name.contains(ingSearch, ignoreCase = true) }
                        .take(30)
                        .forEach { ing ->
                            val sel = selectedIngredients.contains(ing.id)
                            FilterChip(
                                selected = sel,
                                onClick = {
                                    selectedIngredients = if (sel) selectedIngredients - ing.id else selectedIngredients + ing.id
                                },
                                label = { Text(ing.name) }
                            )
                        }
                }

                // Difficulty
                Text("Schwierigkeit", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(null to "Alle", "easy" to "Leicht", "medium" to "Mittel", "hard" to "Schwer").forEach { (valDiff, lbl) ->
                        FilterChip(
                            selected = difficulty == valDiff,
                            onClick = { difficulty = valDiff },
                            label = { Text(lbl) }
                        )
                    }
                }

                // Max Time
                OutlinedTextField(
                    value = maxTimeText,
                    onValueChange = { maxTimeText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Max. Zeit (Minuten)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Equipment
                Text("Geräte", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    appState.equipment.forEach { eq ->
                        val sel = selectedEquipment.contains(eq.id)
                        FilterChip(
                            selected = sel,
                            onClick = {
                                selectedEquipment = if (sel) selectedEquipment - eq.id else selectedEquipment + eq.id
                            },
                            label = { Text(eq.name) }
                        )
                    }
                }

                Button(
                    onClick = { showFilterSheet = false },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Anwenden") }

                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RecipeCard(
    recipe: RecipeSummaryDto,
    appState: AppState,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(175.dp)
            ) {
                if (recipe.coverImageId != null) {
                    AsyncImage(
                        model = appState.api.imageUrl(recipe.coverImageId, "medium"),
                        imageLoader = appState.api.imageLoader,
                        contentDescription = recipe.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.Restaurant,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            )
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                ) {
                    Text(
                        text = difficultyLabel(recipe.difficulty),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                if (recipe.totalTimeMinutes != null && recipe.totalTimeMinutes > 0) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xCC1C1917),
                        modifier = Modifier.align(Alignment.BottomEnd).padding(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Default.Schedule, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(
                                formatDuration(recipe.totalTimeMinutes),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = recipe.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!recipe.description.isNullOrBlank()) {
                    Text(
                        text = recipe.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (recipe.labels.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        recipe.labels.take(4).forEach { lbl ->
                            Surface(
                                color = parseHexColor(lbl.color),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    lbl.name,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${formatAmount(recipe.yieldValue)} ${recipe.yieldUnit}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    StarRatingBar(rating = recipe.averageRating, count = recipe.ratingCount, starSize = 15.dp)
                }
            }
        }
    }
}
