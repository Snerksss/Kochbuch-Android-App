package com.snerksss.kochbuch.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.snerksss.kochbuch.data.ApiException
import com.snerksss.kochbuch.data.CreateShoppingListItemRequest
import com.snerksss.kochbuch.data.PendingShoppingOp
import com.snerksss.kochbuch.data.ShoppingListItemDto
import com.snerksss.kochbuch.data.ShoppingListResponseDto
import com.snerksss.kochbuch.data.UpdateShoppingListItemRequest
import com.snerksss.kochbuch.ui.AppState
import com.snerksss.kochbuch.ui.components.CompactTopBar
import com.snerksss.kochbuch.ui.components.ConfirmDialog
import com.snerksss.kochbuch.ui.components.NewIngredientSheet
import com.snerksss.kochbuch.ui.components.NoActiveHouseholdState
import com.snerksss.kochbuch.util.formatAmount
import com.snerksss.kochbuch.util.formatShoppingListAsText
import com.snerksss.kochbuch.util.searchAndSortCatalog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShoppingListScreen(
    appState: AppState,
    onOpenHousehold: () -> Unit,
    bottomBar: @Composable () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val active = appState.activeHousehold

    var items by remember { mutableStateOf<List<ShoppingListItemDto>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var refreshing by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    // Quick-add state
    var query by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    var selectedIngredientId by remember { mutableStateOf<String?>(null) }
    var amountText by remember { mutableStateOf("") }
    var unitText by remember { mutableStateOf("") }
    var adding by remember { mutableStateOf(false) }
    var showNewIngSheet by remember { mutableStateOf(false) }

    // Edit item dialog state
    var editingItem by remember { mutableStateOf<ShoppingListItemDto?>(null) }
    var editName by remember { mutableStateOf("") }
    var editAmount by remember { mutableStateOf("") }
    var editUnit by remember { mutableStateOf("") }
    var editNote by remember { mutableStateOf("") }
    var savingEdit by remember { mutableStateOf(false) }

    var showClearConfirm by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        if (query.isBlank()) {
            debouncedQuery = ""
        } else {
            delay(200)
            debouncedQuery = query
        }
    }

    fun persistLocalSnapshot(updated: List<ShoppingListItemDto>) {
        val snap = ShoppingListResponseDto(
            items = updated,
            uncheckedCount = updated.count { !it.isChecked },
            checkedCount = updated.count { it.isChecked }
        )
        appState.putCachedShoppingList(snap)
    }

    suspend fun reload(showSpinner: Boolean = false) {
        if (active == null) {
            items = emptyList()
            loading = false
            return
        }
        if (showSpinner) loading = true
        error = null
        try {
            appState.syncPendingShoppingOps()
            val resp = appState.api.getShoppingList()
            items = resp.items
            appState.putCachedShoppingList(resp)
            appState.markOffline(false)
        } catch (e: Exception) {
            if (e is ApiException && e.statusCode == 0) {
                appState.markOffline(true)
            } else if (items.isEmpty()) {
                error = e.message ?: "Einkaufsliste konnte nicht geladen werden"
            }
        } finally {
            loading = false
        }
    }

    LaunchedEffect(active?.id) {
        val cached = appState.getCachedShoppingList()
        if (cached != null) {
            items = cached.items
            appState.updateShoppingUncheckedCount(cached.uncheckedCount)
            loading = false
        }
        reload(showSpinner = cached == null)
    }

    fun toggleChecked(item: ShoppingListItemDto) {
        val nextChecked = !item.isChecked
        val previous = items
        val updated = items.map { if (it.id == item.id) it.copy(isChecked = nextChecked) else it }
        items = updated
        persistLocalSnapshot(updated)

        scope.launch {
            try {
                appState.api.updateShoppingListItem(
                    itemId = item.id,
                    request = UpdateShoppingListItemRequest(isChecked = nextChecked)
                )
            } catch (e: Exception) {
                val isNetworkError = e is ApiException && e.statusCode == 0
                if (isNetworkError) {
                    appState.markOffline(true)
                    appState.enqueueShoppingOp(
                        PendingShoppingOp(
                            itemId = item.id,
                            opType = "toggle",
                            isChecked = nextChecked,
                            createdAtMs = System.currentTimeMillis()
                        )
                    )
                } else {
                    items = previous
                    persistLocalSnapshot(previous)
                    error = e.message ?: "Status konnte nicht aktualisiert werden"
                }
            }
        }
    }

    fun deleteItem(item: ShoppingListItemDto) {
        val previous = items
        val updated = items.filterNot { it.id == item.id }
        items = updated
        persistLocalSnapshot(updated)

        scope.launch {
            try {
                appState.api.deleteShoppingListItem(item.id)
            } catch (e: Exception) {
                val isNetworkError = e is ApiException && e.statusCode == 0
                if (isNetworkError) {
                    appState.markOffline(true)
                    appState.enqueueShoppingOp(
                        PendingShoppingOp(
                            itemId = item.id,
                            opType = "delete",
                            createdAtMs = System.currentTimeMillis()
                        )
                    )
                } else {
                    items = previous
                    persistLocalSnapshot(previous)
                    error = e.message ?: "Artikel konnte nicht entfernt werden"
                }
            }
        }
    }

    fun openEdit(item: ShoppingListItemDto) {
        editingItem = item
        editName = item.displayName
        editAmount = item.amount?.takeIf { it > 0 }?.let { formatAmount(it) } ?: ""
        editUnit = item.unit.orEmpty()
        editNote = item.note.orEmpty()
    }

    fun submitQuickAdd(overrideIngredientId: String? = selectedIngredientId) {
        val trimmed = query.trim()
        if (trimmed.isEmpty() && overrideIngredientId == null) return
        val parsedAmount = amountText.replace(",", ".").toDoubleOrNull()?.takeIf { it > 0 }
        val parsedUnit = unitText.trim().ifBlank { null }

        scope.launch {
            adding = true
            error = null
            try {
                val matchedId = overrideIngredientId ?: appState.ingredients.find {
                    it.name.equals(trimmed, ignoreCase = true)
                }?.id
                appState.api.addShoppingListItem(
                    CreateShoppingListItemRequest(
                        ingredientId = matchedId,
                        customName = if (matchedId == null) trimmed else null,
                        category = if (matchedId == null) "other" else null,
                        amount = parsedAmount,
                        unit = parsedUnit,
                        mergeExisting = true
                    )
                )
                query = ""
                debouncedQuery = ""
                selectedIngredientId = null
                amountText = ""
                unitText = ""
                reload()
            } catch (e: Exception) {
                error = e.message ?: "Artikel konnte nicht hinzugefügt werden"
            } finally {
                adding = false
            }
        }
    }

    val uncheckedItems = items.filter { !it.isChecked }
    val checkedItems = items.filter { it.isChecked }
    val groupedUnchecked = remember(uncheckedItems) {
        val map = LinkedHashMap<String, MutableList<ShoppingListItemDto>>()
        for (item in uncheckedItems) {
            map.getOrPut(item.categoryLabel) { mutableListOf() }.add(item)
        }
        map.entries.map { it.key to it.value.toList() }
    }

    Scaffold(
        topBar = {
            CompactTopBar(
                title = { Text("Einkaufsliste", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                actions = {
                    if (active != null) {
                        if (uncheckedItems.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    val shareText = formatShoppingListAsText(items)
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Einkaufsliste teilen"))
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.Share, contentDescription = "Liste teilen", modifier = Modifier.size(20.dp))
                            }
                        }
                        if (checkedItems.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        error = null
                                        try {
                                            appState.api.deleteCheckedShoppingItems()
                                            reload()
                                        } catch (e: Exception) {
                                            error = e.message
                                        }
                                    }
                                },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.DoneAll, contentDescription = "Erledigte entfernen", modifier = Modifier.size(20.dp))
                            }
                        }
                        if (items.isNotEmpty()) {
                            IconButton(
                                onClick = { showClearConfirm = true },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Default.DeleteSweep, contentDescription = "Liste leeren", modifier = Modifier.size(20.dp))
                            }
                        }
                        IconButton(
                            onClick = { scope.launch { reload() } },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = "Aktualisieren", modifier = Modifier.size(20.dp))
                        }
                    }
                }
            )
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

        PullToRefreshBox(
            isRefreshing = refreshing,
            onRefresh = {
                scope.launch {
                    refreshing = true
                    reload()
                    refreshing = false
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (loading) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (appState.pendingShoppingOpsCount > 0) {
                        item(key = "pending_sync") {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            Icons.Default.CloudUpload,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "${appState.pendingShoppingOpsCount} lokale Änderung(en) warten auf Sync",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                    TextButton(onClick = { scope.launch { reload() } }) {
                                        Text("Sync", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }
                    }

                    if (error != null) {
                        item(key = "error") {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = error!!,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }
                    }

                    // Quick-Add Card
                    item(key = "quick_add") {
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("Schnell hinzufügen", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = query,
                                    onValueChange = {
                                        query = it
                                        selectedIngredientId = null
                                    },
                                    placeholder = {
                                        Text(
                                            "Zutat oder Artikel (z. B. Orangen, Küchenrolle)...",
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    singleLine = true,
                                    enabled = !adding,
                                    trailingIcon = {
                                        if (query.isNotEmpty()) {
                                            IconButton(onClick = {
                                                query = ""
                                                selectedIngredientId = null
                                            }) {
                                                Icon(Icons.Default.Clear, contentDescription = "Leeren")
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                val trimmedQ = debouncedQuery.trim()
                                val exactExists = trimmedQ.isNotEmpty() && appState.ingredients.any {
                                    it.name.equals(trimmedQ, ignoreCase = true)
                                }
                                if (trimmedQ.isNotEmpty() && selectedIngredientId == null) {
                                    val suggestions = remember(trimmedQ, appState.ingredients) {
                                        searchAndSortCatalog(appState.ingredients, trimmedQ) { it.name }.take(6)
                                    }
                                    if (suggestions.isNotEmpty()) {
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            suggestions.forEach { ing ->
                                                FilterChip(
                                                    selected = false,
                                                    onClick = {
                                                        query = ing.name
                                                        selectedIngredientId = ing.id
                                                    },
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
                                    }
                                    if (!exactExists) {
                                        TextButton(
                                            onClick = { showNewIngSheet = true },
                                            enabled = !adding
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("„$trimmedQ“ als neue Zutat mit Kategorie anlegen")
                                        }
                                    }
                                }

                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = amountText,
                                        onValueChange = { amountText = it },
                                        label = { Text("Menge") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        enabled = !adding,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = unitText,
                                        onValueChange = { unitText = it },
                                        label = { Text("Einheit") },
                                        singleLine = true,
                                        enabled = !adding,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(
                                        onClick = { submitQuickAdd() },
                                        enabled = !adding && query.isNotBlank()
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Hinzufügen")
                                    }
                                }
                            }
                        }
                    }

                    if (items.isEmpty()) {
                        item(key = "empty") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 48.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        Icons.Default.ShoppingCart,
                                        contentDescription = null,
                                        modifier = Modifier.size(52.dp),
                                        tint = MaterialTheme.colorScheme.outline
                                    )
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = "Deine Einkaufsliste ist leer",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Füge Artikel oben hinzu oder übernimm Zutaten direkt aus einem Rezept.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        groupedUnchecked.forEach { (catLabel, catItems) ->
                            item(key = "header_$catLabel") {
                                Text(
                                    text = catLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                            items(catItems, key = { it.id }) { item ->
                                SwipeableShoppingItemRow(
                                    item = item,
                                    onToggle = { toggleChecked(item) },
                                    onEdit = { openEdit(item) },
                                    onDelete = { deleteItem(item) }
                                )
                            }
                        }

                        if (checkedItems.isNotEmpty()) {
                            item(key = "checked_divider") {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    HorizontalDivider(modifier = Modifier.padding(top = 8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Erledigt (${checkedItems.size})",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                scope.launch {
                                                    error = null
                                                    try {
                                                        appState.api.deleteCheckedShoppingItems()
                                                        reload()
                                                    } catch (e: Exception) {
                                                        error = e.message
                                                    }
                                                }
                                            }
                                        ) {
                                            Icon(Icons.Default.DoneAll, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Erledigte entfernen")
                                        }
                                    }
                                }
                            }
                            items(checkedItems, key = { it.id }) { item ->
                                SwipeableShoppingItemRow(
                                    item = item,
                                    onToggle = { toggleChecked(item) },
                                    onEdit = { openEdit(item) },
                                    onDelete = { deleteItem(item) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Edit Shopping Item Dialog
    editingItem?.let { target ->
        AlertDialog(
            onDismissRequest = { if (!savingEdit) editingItem = null },
            title = { Text("Artikel bearbeiten") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (target.ingredientId == null) {
                        OutlinedTextField(
                            value = editName,
                            onValueChange = { editName = it },
                            label = { Text("Bezeichnung") },
                            singleLine = true,
                            enabled = !savingEdit,
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else {
                        Text(
                            text = target.displayName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = editAmount,
                            onValueChange = { editAmount = it },
                            label = { Text("Menge") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            enabled = !savingEdit,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = editUnit,
                            onValueChange = { editUnit = it },
                            label = { Text("Einheit") },
                            singleLine = true,
                            enabled = !savingEdit,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = editNote,
                        onValueChange = { editNote = it },
                        label = { Text("Notiz") },
                        singleLine = true,
                        enabled = !savingEdit,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = !savingEdit && (target.ingredientId != null || editName.isNotBlank()),
                    onClick = {
                        scope.launch {
                            savingEdit = true
                            error = null
                            try {
                                val parsedAmt = editAmount.replace(",", ".").toDoubleOrNull()?.takeIf { it > 0 }
                                appState.api.updateShoppingListItem(
                                    itemId = target.id,
                                    request = UpdateShoppingListItemRequest(
                                        customName = if (target.ingredientId == null) editName.trim() else null,
                                        amount = parsedAmt,
                                        unit = editUnit.trim().ifBlank { null },
                                        note = editNote.trim().ifBlank { null }
                                    )
                                )
                                editingItem = null
                                reload()
                            } catch (e: Exception) {
                                error = e.message ?: "Artikel konnte nicht gespeichert werden"
                            } finally {
                                savingEdit = false
                            }
                        }
                    }
                ) { Text("Speichern") }
            },
            dismissButton = {
                TextButton(
                    enabled = !savingEdit,
                    onClick = { editingItem = null }
                ) { Text("Abbrechen") }
            }
        )
    }

    if (showClearConfirm) {
        ConfirmDialog(
            title = "Einkaufsliste leeren?",
            description = "Möchtest du wirklich alle ${items.size} Einträge aus der Einkaufsliste löschen?",
            confirmLabel = "Liste leeren",
            loading = clearing,
            onConfirm = {
                scope.launch {
                    clearing = true
                    error = null
                    try {
                        appState.api.clearShoppingList()
                        showClearConfirm = false
                        reload()
                    } catch (e: Exception) {
                        error = e.message
                    } finally {
                        clearing = false
                    }
                }
            },
            onDismiss = { showClearConfirm = false }
        )
    }

    if (showNewIngSheet) {
        NewIngredientSheet(
            initialName = query.trim(),
            categories = appState.ingredientCategories,
            onCreate = { name, category, isPantryStaple, scopeChoice ->
                appState.createIngredientAndRefresh(
                    name = name,
                    category = category,
                    isPantryStaple = isPantryStaple,
                    scope = scopeChoice
                )
            },
            onCreated = { created ->
                showNewIngSheet = false
                query = created.name
                selectedIngredientId = created.id
                submitQuickAdd(overrideIngredientId = created.id)
            },
            onDismiss = { showNewIngSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableShoppingItemRow(
    item: ShoppingListItemDto,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            when (value) {
                SwipeToDismissBoxValue.StartToEnd -> {
                    onToggle()
                    false
                }
                SwipeToDismissBoxValue.EndToStart -> {
                    onDelete()
                    true
                }
                SwipeToDismissBoxValue.Settled -> false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val dir = dismissState.dismissDirection
            val bgColor = when (dir) {
                SwipeToDismissBoxValue.StartToEnd -> MaterialTheme.colorScheme.primaryContainer
                SwipeToDismissBoxValue.EndToStart -> MaterialTheme.colorScheme.errorContainer
                else -> Color.Transparent
            }
            val align = when (dir) {
                SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
                else -> Alignment.CenterEnd
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(bgColor)
                    .padding(horizontal = 20.dp),
                contentAlignment = align
            ) {
                when (dir) {
                    SwipeToDismissBoxValue.StartToEnd -> Icon(
                        Icons.Default.Check,
                        contentDescription = "Abhaken",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    SwipeToDismissBoxValue.EndToStart -> Icon(
                        Icons.Default.Delete,
                        contentDescription = "Löschen",
                        tint = MaterialTheme.colorScheme.onErrorContainer
                    )
                    else -> Unit
                }
            }
        }
    ) {
        ShoppingItemRow(
            item = item,
            onToggle = onToggle,
            onEdit = onEdit,
            onDelete = onDelete
        )
    }
}

@Composable
private fun ShoppingItemRow(
    item: ShoppingListItemDto,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        color = if (item.isChecked) {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = item.isChecked,
                onCheckedChange = { onToggle() }
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.displayName,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (item.isChecked) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
                )
                val subtitleParts = buildList {
                    if (!item.note.isNullOrBlank()) add(item.note)
                    if (!item.sourceRecipeTitle.isNullOrBlank()) add("aus: ${item.sourceRecipeTitle}")
                }
                if (subtitleParts.isNotEmpty()) {
                    Text(
                        text = subtitleParts.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (item.amount != null && item.amount > 0) {
                val unitPart = item.unit?.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""
                Surface(
                    color = if (item.isChecked) {
                        MaterialTheme.colorScheme.surfaceVariant
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = "${formatAmount(item.amount)}$unitPart",
                        color = if (item.isChecked) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.Default.Edit,
                    contentDescription = "Bearbeiten",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp)
                )
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "Entfernen",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
