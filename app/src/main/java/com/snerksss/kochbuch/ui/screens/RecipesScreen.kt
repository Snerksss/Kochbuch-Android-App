package com.snerksss.kochbuch.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.RestaurantMenu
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.snerksss.kochbuch.data.ApiException
import com.snerksss.kochbuch.data.RecipeFilterQuery
import com.snerksss.kochbuch.data.RecipePageDto
import com.snerksss.kochbuch.data.RecipeSummaryDto
import com.snerksss.kochbuch.data.SessionStore
import com.snerksss.kochbuch.ui.AppState
import com.snerksss.kochbuch.ui.components.CatalogMultiSelectDialog
import com.snerksss.kochbuch.ui.components.CompactTopBar
import com.snerksss.kochbuch.ui.components.IngredientBrowserDialog
import com.snerksss.kochbuch.ui.components.NoActiveHouseholdState
import com.snerksss.kochbuch.ui.components.SpinWheelDialog
import com.snerksss.kochbuch.ui.components.StarRatingBar
import com.snerksss.kochbuch.ui.theme.LocalIsDarkTheme
import com.snerksss.kochbuch.ui.theme.difficultyBadgeColors
import com.snerksss.kochbuch.util.RecipeSortOrder
import com.snerksss.kochbuch.util.difficultyLabel
import com.snerksss.kochbuch.util.formatAmount
import com.snerksss.kochbuch.util.formatDuration
import com.snerksss.kochbuch.util.parseHexColor
import com.snerksss.kochbuch.util.searchAndSortCatalog
import com.snerksss.kochbuch.util.sortRecipes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecipesScreen(
    appState: AppState,
    onOpenRecipe: (String) -> Unit,
    onNewRecipe: () -> Unit,
    onOpenHousehold: () -> Unit,
    bottomBar: @Composable () -> Unit = {}
) {
    val isDark = LocalIsDarkTheme.current
    val active = appState.activeHousehold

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
    var labelsExpanded by remember { mutableStateOf(false) }

    val scope = rememberCoroutineScope()
    var recipes by remember { mutableStateOf<List<RecipeSummaryDto>>(emptyList()) }
    var totalCount by remember { mutableIntStateOf(0) }
    var hasMore by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var loadingMore by remember { mutableStateOf(false) }
    var refreshing by remember { mutableStateOf(false) }
    var showPageSizeMenu by remember { mutableStateOf(false) }
    var sortOrder by remember { mutableStateOf(RecipeSortOrder.DEFAULT) }
    var showSortMenu by remember { mutableStateOf(false) }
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

    LaunchedEffect(appState.activeHouseholdId, filter, appState.recipePageSize) {
        if (appState.activeHouseholdId == null) {
            recipes = emptyList()
            totalCount = 0
            hasMore = false
            loading = false
            error = null
            return@LaunchedEffect
        }
        val pageSize = appState.recipePageSize
        val cached = appState.getCachedRecipePage(filter, pageSize)
        if (cached != null) {
            recipes = cached.items
            totalCount = cached.totalCount
            hasMore = cached.hasMore
            loading = false
        } else {
            loading = true
        }
        if (search.isNotBlank()) delay(220)
        error = null
        try {
            val fresh = appState.api.listRecipesPage(filter = filter, limit = pageSize, offset = 0)
            recipes = fresh.items
            totalCount = fresh.totalCount
            hasMore = fresh.hasMore
            appState.putCachedRecipePage(filter, pageSize, fresh)
            appState.markOffline(false)
        } catch (e: Exception) {
            if (e is ApiException && e.statusCode == 0) {
                appState.markOffline(true)
            } else if (cached == null) {
                error = e.message
            }
        } finally {
            loading = false
        }
    }

    Scaffold(
        topBar = {
            CompactTopBar(
                title = {
                    if (active != null) {
                        Box {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { showHouseholdMenu = true }
                            ) {
                                Text(
                                    text = active.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Icon(
                                    Icons.Default.KeyboardArrowDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp)
                                )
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
                    } else {
                        Text("Küchenbuch", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                centerContent = if (active != null) {
                    {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(modifier = Modifier.padding(2.dp)) {
                                listOf("published" to "Rezepte", "draft" to "Entwürfe").forEach { (tabKey, tabLabel) ->
                                    val sel = statusTab == tabKey
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (sel) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable { statusTab = tabKey }
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .widthIn(min = 66.dp)
                                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                        ) {
                                            Text(
                                                text = tabLabel,
                                                color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    null
                },
                actions = {
                    IconButton(
                        onClick = { appState.toggleDarkMode(isDark) },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            if (isDark) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = "Design umschalten",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            )
        },
        floatingActionButton = {
            if (active != null) {
                ExtendedFloatingActionButton(
                    onClick = onNewRecipe,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text("Neues Rezept") }
                )
            }
        },
        bottomBar = bottomBar,
        contentWindowInsets = WindowInsets(0, 0, 0, 0)
    ) { padding ->
        if (active == null) {
            NoActiveHouseholdState(
                onOpenHousehold = onOpenHousehold,
                modifier = Modifier.padding(padding)
            )
            return@Scaffold
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Compact Search + Labels Expand Chevron + Filter + Spin Wheel Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 10.dp, top = 6.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(start = 10.dp, end = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            Icons.Default.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (search.isEmpty()) {
                                Text(
                                    text = "Rezepte suchen...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = search,
                                onValueChange = { search = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (search.isNotEmpty()) {
                            IconButton(
                                onClick = { search = "" },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Default.Clear,
                                    contentDescription = "Löschen",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        if (appState.labels.isNotEmpty()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { labelsExpanded = !labelsExpanded }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                if (selectedLabels.isNotEmpty() && !labelsExpanded) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.primary,
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text(
                                            text = "${selectedLabels.size}",
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(2.dp))
                                }
                                Icon(
                                    imageVector = if (labelsExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                    contentDescription = "Labels ein-/ausklappen",
                                    tint = if (labelsExpanded || selectedLabels.isNotEmpty()) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                BadgedBox(
                    badge = {
                        if (activeFilterCount > 0) {
                            Badge { Text("$activeFilterCount") }
                        }
                    }
                ) {
                    IconButton(
                        onClick = { showFilterSheet = true },
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(Icons.Default.FilterList, contentDescription = "Filter", modifier = Modifier.size(21.dp))
                    }
                }

                IconButton(
                    onClick = { showWheel = true },
                    enabled = recipes.isNotEmpty(),
                    modifier = Modifier.size(38.dp)
                ) {
                    Icon(
                        Icons.Default.Casino,
                        contentDescription = "Glücksrad",
                        tint = if (recipes.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            // Collapsible Label Quick Filter Chips (hidden by default)
            AnimatedVisibility(visible = labelsExpanded && appState.labels.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 4.dp),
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
            } else {
                PullToRefreshBox(
                    isRefreshing = refreshing,
                    onRefresh = {
                        scope.launch {
                            refreshing = true
                            error = null
                            try {
                                val pageSize = appState.recipePageSize
                                val fresh = appState.api.listRecipesPage(filter = filter, limit = pageSize, offset = 0)
                                recipes = fresh.items
                                totalCount = fresh.totalCount
                                hasMore = fresh.hasMore
                                appState.putCachedRecipePage(filter, pageSize, fresh)
                                appState.refreshCatalog()
                                appState.markOffline(false)
                            } catch (e: Exception) {
                                if (e is ApiException && e.statusCode == 0) {
                                    appState.markOffline(true)
                                } else {
                                    error = e.message
                                }
                            } finally {
                                refreshing = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (recipes.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxSize().padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    Icons.Default.RestaurantMenu,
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
                        val displayedRecipes = remember(recipes, sortOrder) {
                            sortRecipes(recipes, sortOrder)
                        }
                        LazyColumn(
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 96.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            item(key = "list_meta") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val countText = if (hasMore || recipes.size < totalCount) {
                                        "${recipes.size} von $totalCount Rezepten"
                                    } else {
                                        "$totalCount Rezepte"
                                    }
                                    Text(
                                        text = countText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .clickable { showSortMenu = true }
                                                    .padding(vertical = 2.dp, horizontal = 4.dp)
                                            ) {
                                                Icon(
                                                    Icons.AutoMirrored.Filled.Sort,
                                                    contentDescription = "Sortieren",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Spacer(Modifier.width(3.dp))
                                                Text(
                                                    text = sortOrder.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = showSortMenu,
                                                onDismissRequest = { showSortMenu = false }
                                            ) {
                                                RecipeSortOrder.entries.forEach { opt ->
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(
                                                                text = opt.label,
                                                                fontWeight = if (opt == sortOrder) FontWeight.Bold else FontWeight.Normal
                                                            )
                                                        },
                                                        onClick = {
                                                            showSortMenu = false
                                                            sortOrder = opt
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        Box {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier
                                                    .clickable { showPageSizeMenu = true }
                                                    .padding(vertical = 2.dp, horizontal = 4.dp)
                                            ) {
                                                Text(
                                                    text = "Pro Seite: ${appState.recipePageSize}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Icon(
                                                    Icons.Default.KeyboardArrowDown,
                                                    contentDescription = "Seitengröße wählen",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                            DropdownMenu(
                                                expanded = showPageSizeMenu,
                                                onDismissRequest = { showPageSizeMenu = false }
                                            ) {
                                                SessionStore.ALLOWED_PAGE_SIZES.forEach { sizeOption ->
                                                    DropdownMenuItem(
                                                        text = {
                                                            Text(
                                                                text = "$sizeOption pro Seite",
                                                                fontWeight = if (sizeOption == appState.recipePageSize) FontWeight.Bold else FontWeight.Normal
                                                            )
                                                        },
                                                        onClick = {
                                                            showPageSizeMenu = false
                                                            appState.updateRecipePageSize(sizeOption)
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            items(displayedRecipes, key = { it.id }) { recipe ->
                                RecipeCard(
                                    recipe = recipe,
                                    appState = appState,
                                    onClick = { onOpenRecipe(recipe.id) }
                                )
                            }

                            if (hasMore) {
                                item(key = "load_more") {
                                    OutlinedButton(
                                        onClick = {
                                            if (loadingMore) return@OutlinedButton
                                            scope.launch {
                                                loadingMore = true
                                                error = null
                                                try {
                                                    val pageSize = appState.recipePageSize
                                                    val nextPage = appState.api.listRecipesPage(
                                                        filter = filter,
                                                        limit = pageSize,
                                                        offset = recipes.size
                                                    )
                                                    val existingIds = recipes.map { it.id }.toSet()
                                                    val added = nextPage.items.filterNot { it.id in existingIds }
                                                    val combined = recipes + added
                                                    recipes = combined
                                                    totalCount = nextPage.totalCount
                                                    hasMore = nextPage.hasMore
                                                    appState.api.prefetchImages(
                                                        added.mapNotNull { it.coverImageId },
                                                        "medium"
                                                    )
                                                    appState.putCachedRecipePage(
                                                        filter,
                                                        pageSize,
                                                        RecipePageDto(
                                                            items = combined,
                                                            totalCount = nextPage.totalCount,
                                                            limit = pageSize,
                                                            offset = 0,
                                                            hasMore = nextPage.hasMore
                                                        )
                                                    )
                                                } catch (e: Exception) {
                                                    error = e.message ?: "Weitere Rezepte konnten nicht geladen werden"
                                                } finally {
                                                    loadingMore = false
                                                }
                                            }
                                        },
                                        enabled = !loadingMore,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (loadingMore) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                            Spacer(Modifier.width(8.dp))
                                        }
                                        Text("Mehr laden (${recipes.size} / $totalCount)")
                                    }
                                }
                            }
                        }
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
        var debouncedIngSearch by remember { mutableStateOf("") }
        var showIngredientBrowser by remember { mutableStateOf(false) }
        var showEquipmentBrowser by remember { mutableStateOf(false) }
        LaunchedEffect(ingSearch) {
            if (ingSearch.isBlank()) {
                debouncedIngSearch = ""
            } else {
                delay(200)
                debouncedIngSearch = ingSearch
            }
        }
        ModalBottomSheet(onDismissRequest = { showFilterSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .imePadding()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Filter",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = {
                                selectedLabels = emptyList()
                                selectedIngredients = emptyList()
                                selectedEquipment = emptyList()
                                difficulty = null
                                maxTimeText = ""
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Zurücksetzen",
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Button(
                            onClick = { showFilterSheet = false },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = "Anwenden",
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                HorizontalDivider()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {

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

                if (selectedIngredients.isNotEmpty()) {
                    val selectedIngObjs = remember(selectedIngredients, appState.ingredients) {
                        val set = selectedIngredients.toSet()
                        appState.ingredients.filter { it.id in set }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        selectedIngObjs.forEach { ing ->
                            FilterChip(
                                selected = true,
                                onClick = { selectedIngredients = selectedIngredients - ing.id },
                                label = { Text(ing.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                trailingIcon = {
                                    Icon(
                                        Icons.Default.Close,
                                        contentDescription = "Entfernen",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = ingSearch,
                    onValueChange = { ingSearch = it },
                    placeholder = {
                        Text(
                            "Zutat suchen...",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    trailingIcon = {
                        if (ingSearch.isNotEmpty()) {
                            IconButton(onClick = { ingSearch = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Leeren")
                            }
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (debouncedIngSearch.isNotBlank()) {
                    val allMatches = remember(debouncedIngSearch, selectedIngredients, appState.ingredients) {
                        val selectedSet = selectedIngredients.toSet()
                        searchAndSortCatalog(
                            appState.ingredients.filterNot { it.id in selectedSet },
                            debouncedIngSearch
                        ) { it.name }
                    }
                    if (allMatches.isEmpty()) {
                        Text(
                            text = "Keine passende Zutat gefunden.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            allMatches.take(12).forEach { ing ->
                                FilterChip(
                                    selected = false,
                                    onClick = { selectedIngredients = selectedIngredients + ing.id },
                                    label = {
                                        Text(
                                            "${ing.name} · ${appState.categoryLabelFor(ing.category)}",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                        if (allMatches.size > 12) {
                            TextButton(onClick = { showIngredientBrowser = true }) {
                                Text("Alle ${allMatches.size} Treffer durchsuchen…")
                            }
                        }
                    }
                } else {
                    OutlinedButton(
                        onClick = { showIngredientBrowser = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Category, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Zutaten-Katalog durchsuchen (${appState.ingredients.size})")
                    }
                    Text(
                        text = "Nach Kategorie oder A–Z filtern",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                Text("Maximale Zeit", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                val currentMaxTime = maxTimeText.toIntOrNull()
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf(30 to "≤ 30 Min", 60 to "≤ 1 Std", 120 to "≤ 2 Std").forEach { (minutes, lbl) ->
                        FilterChip(
                            selected = currentMaxTime == minutes,
                            onClick = {
                                maxTimeText = if (currentMaxTime == minutes) "" else minutes.toString()
                            },
                            label = {
                                Text(
                                    text = lbl,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        )
                    }
                }
                OutlinedTextField(
                    value = maxTimeText,
                    onValueChange = { maxTimeText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Max. Zeit (Minuten)") },
                    trailingIcon = {
                        if (maxTimeText.isNotEmpty()) {
                            IconButton(onClick = { maxTimeText = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Leeren")
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Equipment
                Text("Geräte", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                val sortedEquipment = remember(appState.equipment) {
                    appState.equipment.sortedBy { it.name.lowercase() }
                }
                if (sortedEquipment.size <= 12) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        sortedEquipment.forEach { eq ->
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
                } else {
                    val selectedEqObjs = sortedEquipment.filter { it.id in selectedEquipment }
                    val previewEqObjs = sortedEquipment.filterNot { it.id in selectedEquipment }.take(8)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        (selectedEqObjs + previewEqObjs).forEach { eq ->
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
                    OutlinedButton(
                        onClick = { showEquipmentBrowser = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Alle ${sortedEquipment.size} Geräte durchsuchen…")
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

        if (showIngredientBrowser) {
            IngredientBrowserDialog(
                ingredients = appState.ingredients,
                categories = appState.ingredientCategories,
                categoryLabelFor = appState::categoryLabelFor,
                initialSelectedIds = selectedIngredients.toSet(),
                initialQuery = ingSearch,
                singleSelect = false,
                onConfirmMulti = { chosen ->
                    selectedIngredients = chosen.toList()
                    showIngredientBrowser = false
                },
                onDismiss = { showIngredientBrowser = false }
            )
        }

        if (showEquipmentBrowser) {
            CatalogMultiSelectDialog(
                title = "Geräte wählen",
                items = appState.equipment.map { it.id to it.name },
                initialSelectedIds = selectedEquipment.toSet(),
                onConfirm = { chosen ->
                    selectedEquipment = chosen.toList()
                    showEquipmentBrowser = false
                },
                onDismiss = { showEquipmentBrowser = false }
            )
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
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(136.dp)
            ) {
                if (recipe.coverImageId != null) {
                    AsyncImage(
                        model = appState.api.imageRequest(recipe.coverImageId, "medium"),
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
                                Icons.Default.RestaurantMenu,
                                contentDescription = null,
                                modifier = Modifier.size(48.dp),
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                            )
                        }
                    }
                }

                val diffBadge = difficultyBadgeColors(recipe.difficulty)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = diffBadge.container,
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp)
                ) {
                    Text(
                        text = difficultyLabel(recipe.difficulty),
                        color = diffBadge.content,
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

            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
                        maxLines = 1,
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
                    val yieldPart = "${formatAmount(recipe.yieldValue)} ${recipe.yieldUnit}"
                    val metaText = if (recipe.cookCount > 0) "$yieldPart · ${recipe.cookCount}× gekocht" else yieldPart
                    Text(
                        text = metaText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    StarRatingBar(rating = recipe.averageRating, count = recipe.ratingCount, starSize = 15.dp)
                }
            }
        }
    }
}
