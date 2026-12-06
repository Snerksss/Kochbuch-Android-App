package com.snerksss.kochbuch.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.snerksss.kochbuch.data.IngredientDto
import com.snerksss.kochbuch.data.RecipeIngredientInputDto
import com.snerksss.kochbuch.data.RecipePayloadDto
import com.snerksss.kochbuch.data.RecipeStepIngredientDto
import com.snerksss.kochbuch.data.RecipeStepIngredientInputDto
import com.snerksss.kochbuch.data.RecipeStepInputDto
import com.snerksss.kochbuch.ui.AppState
import com.snerksss.kochbuch.ui.components.CatalogMultiSelectDialog
import com.snerksss.kochbuch.ui.components.CompactTopBar
import com.snerksss.kochbuch.ui.components.IngredientBrowserDialog
import com.snerksss.kochbuch.ui.components.NewIngredientSheet
import com.snerksss.kochbuch.ui.components.PhotoPickerSheet
import com.snerksss.kochbuch.ui.components.StepTextView
import com.snerksss.kochbuch.util.formatAmount
import com.snerksss.kochbuch.util.groupByGroupName
import com.snerksss.kochbuch.util.parseHexColor
import com.snerksss.kochbuch.util.searchAndSortCatalog
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.max
import kotlin.math.round

private data class WizIng(
    val clientId: String,
    val ingredientId: String,
    val name: String,
    val amount: Double,
    val unit: String,
    val note: String,
    val groupName: String = ""
)

private data class WizStepIng(
    val id: String,
    val recipeIngClientId: String,
    val mode: String, // "percent" | "amount"
    val value: Double,
    val placeholderKey: String
)

private data class WizStep(
    val id: String,
    val title: String = "",
    val instruction: String = "",
    val durationMinutes: String = "",
    val groupName: String = "",
    val stepIngredients: List<WizStepIng> = emptyList(),
    val imageIds: List<String> = emptyList()
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecipeWizardScreen(
    editRecipeId: String?,
    appState: AppState,
    onBack: () -> Unit,
    onPublished: (String) -> Unit
) {
    val scope = rememberCoroutineScope()

    var currentTab by remember { mutableIntStateOf(0) } // 0: Basis, 1: Zutaten, 2: Schritte, 3: Vorschau
    var recipeId by remember { mutableStateOf(editRecipeId) }
    var loadingInitial by remember { mutableStateOf(editRecipeId != null) }
    var saving by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }

    // Step 0: Basis
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var coverImageId by remember { mutableStateOf<String?>(null) }
    var yieldType by remember { mutableStateOf("servings") }
    var yieldValue by remember { mutableStateOf("4") }
    var yieldUnit by remember { mutableStateOf("Personen") }
    var difficulty by remember { mutableStateOf("medium") }
    var timeMode by remember { mutableStateOf("auto") }
    var manualTime by remember { mutableStateOf("") }
    var selectedLabelIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedEquipmentIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var newLabelName by remember { mutableStateOf("") }
    var newEquipmentName by remember { mutableStateOf("") }
    var showLabelBrowser by remember { mutableStateOf(false) }
    var showEquipmentBrowser by remember { mutableStateOf(false) }

    // Step 1: Zutaten
    var ingredients by remember { mutableStateOf<List<WizIng>>(emptyList()) }
    var ingQuery by remember { mutableStateOf("") }
    var debouncedIngQuery by remember { mutableStateOf("") }
    var selectedCatalogIngId by remember { mutableStateOf<String?>(null) }
    var ingAmount by remember { mutableStateOf("100") }
    var ingUnit by remember { mutableStateOf("g") }
    var ingNote by remember { mutableStateOf("") }
    var ingGroupName by remember { mutableStateOf("") }
    var showNewIngSheet by remember { mutableStateOf(false) }
    var showIngBrowser by remember { mutableStateOf(false) }
    var newIngAddAfterCreate by remember { mutableStateOf(false) }

    LaunchedEffect(ingQuery) {
        if (ingQuery.isBlank()) {
            debouncedIngQuery = ""
        } else {
            delay(200)
            debouncedIngQuery = ingQuery
        }
    }

    // Step 2: Schritte
    var steps by remember { mutableStateOf(listOf(WizStep(id = UUID.randomUUID().toString()))) }

    // Photo picker target: "cover" or step.id
    var photoTarget by remember { mutableStateOf<String?>(null) }
    var uploadingPhoto by remember { mutableStateOf(false) }

    // Ingredient Picker Dialog for a Step
    var pickerStepId by remember { mutableStateOf<String?>(null) }
    var pickerIngClientId by remember { mutableStateOf("") }
    var pickerMode by remember { mutableStateOf("percent") }
    var pickerValue by remember { mutableDoubleStateOf(100.0) }
    var showIngDropdown by remember { mutableStateOf(false) }

    LaunchedEffect(editRecipeId) {
        if (editRecipeId != null) {
            try {
                val r = appState.api.getRecipe(editRecipeId)
                title = r.title
                description = r.description ?: ""
                coverImageId = r.coverImageId
                yieldType = r.yieldType
                yieldValue = formatAmount(r.yieldValue)
                yieldUnit = r.yieldUnit
                difficulty = r.difficulty
                timeMode = r.timeMode
                manualTime = r.totalTimeMinutes?.toString() ?: ""
                selectedLabelIds = r.labels.map { it.id }
                selectedEquipmentIds = r.equipment.map { it.id }
                ingredients = r.ingredients.map {
                    WizIng(
                        clientId = it.id,
                        ingredientId = it.ingredientId,
                        name = it.ingredientName,
                        amount = it.amount,
                        unit = it.unit,
                        note = it.note ?: "",
                        groupName = it.groupName ?: ""
                    )
                }
                if (r.steps.isNotEmpty()) {
                    steps = r.steps.map { s ->
                        WizStep(
                            id = s.id,
                            title = s.title ?: "",
                            instruction = s.instruction,
                            durationMinutes = s.durationMinutes?.toString() ?: "",
                            groupName = s.groupName ?: "",
                            stepIngredients = s.stepIngredients.map { si ->
                                WizStepIng(
                                    id = si.id,
                                    recipeIngClientId = si.recipeIngredientId,
                                    mode = si.allocationMode,
                                    value = si.allocationValue,
                                    placeholderKey = si.placeholderKey
                                )
                            },
                            imageIds = s.imageIds
                        )
                    }
                }
            } catch (e: Exception) {
                error = e.message
            } finally {
                loadingInitial = false
            }
        }
    }

    val autoTotalTime = steps.sumOf { it.durationMinutes.toIntOrNull() ?: 0 }

    fun usedPercentFor(clientId: String): Double {
        val base = ingredients.find { it.clientId == clientId } ?: return 0.0
        var sum = 0.0
        steps.forEach { st ->
            st.stepIngredients.filter { it.recipeIngClientId == clientId }.forEach { si ->
                sum += if (si.mode == "percent") si.value else if (base.amount > 0) (si.value / base.amount) * 100.0 else 0.0
            }
        }
        return sum
    }

    fun buildPayload(status: String): RecipePayloadDto {
        val parsedYield = yieldValue.replace(",", ".").toDoubleOrNull()?.takeIf { it > 0 } ?: 4.0
        return RecipePayloadDto(
            title = title.trim().ifBlank { "Unbenannter Entwurf" },
            description = description.trim().ifBlank { null },
            status = status,
            coverImageId = coverImageId,
            yieldType = yieldType,
            yieldValue = parsedYield,
            yieldUnit = yieldUnit.trim().ifBlank { if (yieldType == "servings") "Personen" else "Stück" },
            difficulty = difficulty,
            timeMode = timeMode,
            totalTimeMinutes = if (timeMode == "auto") autoTotalTime else manualTime.toIntOrNull(),
            labelIds = selectedLabelIds,
            equipmentIds = selectedEquipmentIds,
            ingredients = ingredients.mapIndexed { idx, ing ->
                RecipeIngredientInputDto(
                    clientId = ing.clientId,
                    ingredientId = ing.ingredientId,
                    amount = ing.amount,
                    unit = ing.unit,
                    note = ing.note.ifBlank { null },
                    groupName = ing.groupName.trim().ifBlank { null },
                    sortOrder = idx
                )
            },
            steps = steps
                .filter { it.instruction.isNotBlank() || it.title.isNotBlank() || it.imageIds.isNotEmpty() }
                .mapIndexed { idx, st ->
                    RecipeStepInputDto(
                        stepNumber = idx + 1,
                        title = st.title.trim().ifBlank { null },
                        instruction = st.instruction,
                        durationMinutes = st.durationMinutes.toIntOrNull(),
                        durationType = "active",
                        groupName = st.groupName.trim().ifBlank { null },
                        stepIngredients = st.stepIngredients.map { si ->
                            RecipeStepIngredientInputDto(
                                recipeIngredientRef = si.recipeIngClientId,
                                allocationMode = si.mode,
                                allocationValue = si.value,
                                placeholderKey = si.placeholderKey
                            )
                        },
                        imageIds = st.imageIds
                    )
                }
        )
    }

    fun save(status: String) {
        if (status == "published" && title.isBlank()) {
            error = "Bitte gib dem Rezept einen Titel."
            currentTab = 0
            return
        }
        scope.launch {
            saving = true
            error = null
            feedback = null
            try {
                val payload = buildPayload(status)
                val saved = if (recipeId != null) {
                    appState.api.updateRecipe(recipeId!!, payload)
                } else {
                    appState.api.createRecipe(payload)
                }
                recipeId = saved.id
                appState.invalidateRecipeCaches()
                appState.putCachedRecipeDetail(saved)
                if (status == "draft") {
                    feedback = "Entwurf gespeichert!"
                } else {
                    onPublished(saved.id)
                }
            } catch (e: Exception) {
                error = e.message ?: "Speichern fehlgeschlagen"
            } finally {
                saving = false
            }
        }
    }

    Scaffold(
        topBar = {
            CompactTopBar(
                title = {
                    Text(
                        if (editRecipeId != null) "Rezept bearbeiten" else "Neues Rezept",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück", modifier = Modifier.size(20.dp))
                    }
                },
                actions = {
                    TextButton(onClick = { save("draft") }, enabled = !saving) {
                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Entwurf")
                    }
                }
            )
        }
    ) { padding ->
        if (loadingInitial) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .consumeWindowInsets(padding)
                .imePadding()
        ) {
            PrimaryScrollableTabRow(
                selectedTabIndex = currentTab,
                edgePadding = 8.dp
            ) {
                listOf("1. Basis", "2. Zutaten", "3. Schritte", "4. Fertig").forEachIndexed { idx, lbl ->
                    Tab(
                        selected = currentTab == idx,
                        onClick = { currentTab = idx },
                        text = {
                            Text(
                                lbl,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                feedback?.let { msg ->
                    Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(msg, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
                error?.let { err ->
                    Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(err, color = MaterialTheme.colorScheme.onErrorContainer, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }

                when (currentTab) {
                    // ==================== TAB 0: BASISDATEN ==================== //
                    0 -> {
                        OutlinedTextField(
                            value = title,
                            onValueChange = { title = it },
                            label = { Text("Rezeptname *") },
                            placeholder = { Text("z. B. Fluffige Vanille-Waffeln") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = description,
                            onValueChange = { description = it },
                            label = { Text("Beschreibung") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Cover Photo (Camera + Gallery)
                        Text("Titelbild", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        if (coverImageId != null) {
                            Box(modifier = Modifier.fillMaxWidth().height(180.dp)) {
                                AsyncImage(
                                    model = appState.api.imageRequest(coverImageId!!, "medium"),
                                    imageLoader = appState.api.imageLoader,
                                    contentDescription = "Titelbild",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp))
                                )
                                IconButton(
                                    onClick = { coverImageId = null },
                                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                                ) {
                                    Surface(shape = RoundedCornerShape(50), color = Color(0xAA000000)) {
                                        Icon(Icons.Default.Delete, contentDescription = "Entfernen", tint = Color.White, modifier = Modifier.padding(6.dp))
                                    }
                                }
                            }
                        } else {
                            OutlinedButton(
                                onClick = { photoTarget = "cover" },
                                enabled = !uploadingPhoto,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.AddAPhoto, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (uploadingPhoto) "Lädt hoch..." else "Foto aufnehmen / auswählen")
                            }
                        }

                        // Yield
                        Text("Menge / Ausbeute", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = yieldType == "servings",
                                onClick = { yieldType = "servings"; yieldUnit = "Personen" },
                                shape = SegmentedButtonDefaults.itemShape(0, 2)
                            ) { Text("Personen", maxLines = 1, softWrap = false) }
                            SegmentedButton(
                                selected = yieldType == "count",
                                onClick = { yieldType = "count"; if (yieldUnit == "Personen") yieldUnit = "Stück" },
                                shape = SegmentedButtonDefaults.itemShape(1, 2)
                            ) { Text("Anzahl", maxLines = 1, softWrap = false) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = yieldValue,
                                onValueChange = { yieldValue = it },
                                label = { Text("Menge") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.width(100.dp)
                            )
                            OutlinedTextField(
                                value = yieldUnit,
                                onValueChange = { yieldUnit = it },
                                label = { Text("Einheit (z. B. Waffeln)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Difficulty
                        Text("Schwierigkeit", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            listOf("easy" to "Leicht", "medium" to "Mittel", "hard" to "Schwer").forEachIndexed { idx, (v, l) ->
                                SegmentedButton(
                                    selected = difficulty == v,
                                    onClick = { difficulty = v },
                                    shape = SegmentedButtonDefaults.itemShape(idx, 3)
                                ) { Text(l, maxLines = 1, softWrap = false) }
                            }
                        }

                        // Time Mode
                        Text("Zubereitungszeit", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = timeMode == "auto",
                                onClick = { timeMode = "auto" },
                                shape = SegmentedButtonDefaults.itemShape(0, 2)
                            ) { Text("Auto ($autoTotalTime Min.)", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                            SegmentedButton(
                                selected = timeMode == "manual",
                                onClick = { timeMode = "manual" },
                                shape = SegmentedButtonDefaults.itemShape(1, 2)
                            ) { Text("Manuell", maxLines = 1, softWrap = false) }
                        }
                        if (timeMode == "manual") {
                            OutlinedTextField(
                                value = manualTime,
                                onValueChange = { manualTime = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Gesamtzeit in Minuten") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        // Labels
                        Text("Labels", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        val sortedLabels = remember(appState.labels) {
                            appState.labels.sortedBy { it.name.lowercase() }
                        }
                        val displayedLabels = if (sortedLabels.size <= 12) {
                            sortedLabels
                        } else {
                            sortedLabels.filter { it.id in selectedLabelIds } +
                                sortedLabels.filterNot { it.id in selectedLabelIds }.take(8)
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            displayedLabels.forEach { lbl ->
                                val active = selectedLabelIds.contains(lbl.id)
                                FilterChip(
                                    selected = active,
                                    onClick = {
                                        selectedLabelIds = if (active) selectedLabelIds - lbl.id else selectedLabelIds + lbl.id
                                    },
                                    label = { Text(lbl.name) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = parseHexColor(lbl.color),
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }
                        if (sortedLabels.size > 12) {
                            OutlinedButton(
                                onClick = { showLabelBrowser = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Alle ${sortedLabels.size} Labels durchsuchen…")
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = newLabelName,
                                onValueChange = { newLabelName = it },
                                placeholder = { Text("Neues Label...") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    scope.launch {
                                        try {
                                            val created = appState.api.createLabel(newLabelName.trim(), "#ea580c")
                                            appState.refreshCatalog()
                                            selectedLabelIds = selectedLabelIds + created.id
                                            newLabelName = ""
                                        } catch (e: Exception) {
                                            error = e.message
                                        }
                                    }
                                },
                                enabled = newLabelName.isNotBlank()
                            ) { Icon(Icons.Default.Add, contentDescription = "Anlegen") }
                        }

                        // Equipment
                        Text("Geräte", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        val sortedEquipment = remember(appState.equipment) {
                            appState.equipment.sortedBy { it.name.lowercase() }
                        }
                        val displayedEquipment = if (sortedEquipment.size <= 12) {
                            sortedEquipment
                        } else {
                            sortedEquipment.filter { it.id in selectedEquipmentIds } +
                                sortedEquipment.filterNot { it.id in selectedEquipmentIds }.take(8)
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            displayedEquipment.forEach { eq ->
                                val active = selectedEquipmentIds.contains(eq.id)
                                FilterChip(
                                    selected = active,
                                    onClick = {
                                        selectedEquipmentIds = if (active) selectedEquipmentIds - eq.id else selectedEquipmentIds + eq.id
                                    },
                                    label = { Text(eq.name) }
                                )
                            }
                        }
                        if (sortedEquipment.size > 12) {
                            OutlinedButton(
                                onClick = { showEquipmentBrowser = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Alle ${sortedEquipment.size} Geräte durchsuchen…")
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = newEquipmentName,
                                onValueChange = { newEquipmentName = it },
                                placeholder = { Text("Neues Gerät...") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = {
                                    scope.launch {
                                        try {
                                            val created = appState.api.createEquipment(newEquipmentName.trim())
                                            appState.refreshCatalog()
                                            selectedEquipmentIds = selectedEquipmentIds + created.id
                                            newEquipmentName = ""
                                        } catch (e: Exception) {
                                            error = e.message
                                        }
                                    }
                                },
                                enabled = newEquipmentName.isNotBlank()
                            ) { Icon(Icons.Default.Add, contentDescription = "Anlegen") }
                        }
                    }

                    // ==================== TAB 1: ZUTATEN ==================== //
                    1 -> {
                        val existingIngGroups = ingredients.mapNotNull { it.groupName.trim().ifBlank { null } }.distinct()

                        fun appendIngredient(ingDto: IngredientDto, amt: Double) {
                            ingredients = ingredients + WizIng(
                                clientId = UUID.randomUUID().toString(),
                                ingredientId = ingDto.id,
                                name = ingDto.name,
                                amount = amt,
                                unit = ingUnit.trim().ifBlank { "g" },
                                note = ingNote.trim(),
                                groupName = ingGroupName.trim()
                            )
                            ingQuery = ""
                            debouncedIngQuery = ""
                            selectedCatalogIngId = null
                            ingAmount = "100"
                            ingNote = ""
                        }

                        Card(
                            shape = RoundedCornerShape(18.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Zutat hinzufügen", fontWeight = FontWeight.Bold)
                                OutlinedTextField(
                                    value = ingQuery,
                                    onValueChange = {
                                        ingQuery = it
                                        selectedCatalogIngId = null
                                    },
                                    label = { Text("Zutat (z. B. Mehl, Eier...)") },
                                    singleLine = true,
                                    trailingIcon = {
                                        IconButton(onClick = { showIngBrowser = true }) {
                                            Icon(Icons.Default.Search, contentDescription = "Katalog durchsuchen")
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )

                                // Autocomplete suggestions (debounced + prefix-ranked across 560+ catalog items)
                                val trimmedQuery = debouncedIngQuery.trim()
                                val hasExactMatch = trimmedQuery.isNotEmpty() && appState.ingredients.any {
                                    it.name.equals(trimmedQuery, ignoreCase = true)
                                }
                                if (trimmedQuery.isNotEmpty() && selectedCatalogIngId == null) {
                                    val matches = remember(trimmedQuery, appState.ingredients) {
                                        searchAndSortCatalog(appState.ingredients, trimmedQuery) { it.name }.take(8)
                                    }
                                    if (matches.isNotEmpty()) {
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            matches.forEach { m ->
                                                val catLabel = appState.categoryLabelFor(m.category)
                                                FilterChip(
                                                    selected = false,
                                                    onClick = {
                                                        ingQuery = m.name
                                                        selectedCatalogIngId = m.id
                                                    },
                                                    label = { Text("${m.name} · $catLabel", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                                )
                                            }
                                        }
                                    }
                                    if (!hasExactMatch) {
                                        OutlinedButton(
                                            onClick = {
                                                newIngAddAfterCreate = false
                                                showNewIngSheet = true
                                            },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(
                                                "+ „$trimmedQuery“ als neue Zutat mit Kategorie anlegen…",
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(
                                        value = ingAmount,
                                        onValueChange = { ingAmount = it },
                                        label = { Text("Menge") },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = ingUnit,
                                        onValueChange = { ingUnit = it },
                                        label = { Text("Einheit") },
                                        singleLine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                OutlinedTextField(
                                    value = ingNote,
                                    onValueChange = { ingNote = it },
                                    label = { Text("Notiz (optional, z. B. gesiebt)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = ingGroupName,
                                    onValueChange = { if (it.length <= 120) ingGroupName = it },
                                    label = { Text("Gruppe / Komponente (optional, z. B. Für den Teig)") },
                                    singleLine = true,
                                    trailingIcon = {
                                        if (ingGroupName.isNotEmpty()) {
                                            IconButton(onClick = { ingGroupName = "" }) {
                                                Icon(Icons.Default.Close, contentDescription = "Gruppe leeren")
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                if (existingIngGroups.isNotEmpty()) {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        existingIngGroups.forEach { grp ->
                                            FilterChip(
                                                selected = ingGroupName.trim() == grp,
                                                onClick = {
                                                    ingGroupName = if (ingGroupName.trim() == grp) "" else grp
                                                },
                                                label = { Text(grp) }
                                            )
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        val amt = ingAmount.replace(",", ".").toDoubleOrNull()
                                        if (amt == null || amt <= 0) {
                                            error = "Bitte gültige Menge > 0 eingeben."
                                            return@Button
                                        }
                                        val targetName = ingQuery.trim()
                                        if (targetName.isEmpty()) {
                                            error = "Bitte eine Zutat eingeben."
                                            return@Button
                                        }
                                        error = null
                                        val directDto = selectedCatalogIngId?.let { id ->
                                            appState.ingredients.find { it.id == id }
                                        } ?: appState.ingredients.find {
                                            it.name.equals(targetName, ignoreCase = true)
                                        }
                                        if (directDto != null) {
                                            appendIngredient(directDto, amt)
                                        } else {
                                            newIngAddAfterCreate = true
                                            showNewIngSheet = true
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text("Zur Liste hinzufügen")
                                }
                            }
                        }

                        Text("Zutatenliste (${ingredients.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        groupByGroupName(ingredients) { it.groupName }.forEach { grp ->
                            if (grp.groupName != null) {
                                Text(
                                    text = grp.groupName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            grp.items.forEach { ing ->
                                Surface(
                                    color = MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            "${formatAmount(ing.amount)} ${ing.unit}",
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(ing.name, fontWeight = FontWeight.SemiBold)
                                            if (ing.note.isNotBlank()) {
                                                Text(ing.note, style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                        IconButton(onClick = { ingredients = ingredients.filterNot { it.clientId == ing.clientId } }) {
                                            Icon(Icons.Default.Delete, contentDescription = "Entfernen")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // ==================== TAB 2: SCHRITTE ==================== //
                    2 -> {
                        val combinedGroups = (
                            ingredients.mapNotNull { it.groupName.trim().ifBlank { null } } +
                                steps.mapNotNull { it.groupName.trim().ifBlank { null } }
                            ).distinct()

                        steps.forEachIndexed { idx, st ->
                            Card(
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Schritt ${idx + 1}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                        if (steps.size > 1) {
                                            IconButton(onClick = { steps = steps.filterNot { it.id == st.id } }) {
                                                Icon(Icons.Default.Delete, contentDescription = "Entfernen")
                                            }
                                        }
                                    }

                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = st.title,
                                            onValueChange = { v -> steps = steps.map { if (it.id == st.id) it.copy(title = v) else it } },
                                            label = { Text("Titel (optional)") },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f)
                                        )
                                        OutlinedTextField(
                                            value = st.durationMinutes,
                                            onValueChange = { v ->
                                                val clean = v.filter { ch -> ch.isDigit() }
                                                steps = steps.map { if (it.id == st.id) it.copy(durationMinutes = clean) else it }
                                            },
                                            label = { Text("Min.") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.width(84.dp)
                                        )
                                    }

                                    OutlinedTextField(
                                        value = st.groupName,
                                        onValueChange = { v ->
                                            if (v.length <= 120) {
                                                steps = steps.map { if (it.id == st.id) it.copy(groupName = v) else it }
                                            }
                                        },
                                        label = { Text("Schritt-Gruppe (optional, z. B. Teig zubereiten)") },
                                        singleLine = true,
                                        trailingIcon = {
                                            if (st.groupName.isNotEmpty()) {
                                                IconButton(onClick = {
                                                    steps = steps.map { if (it.id == st.id) it.copy(groupName = "") else it }
                                                }) {
                                                    Icon(Icons.Default.Close, contentDescription = "Gruppe leeren")
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (combinedGroups.isNotEmpty()) {
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            combinedGroups.forEach { grp ->
                                                FilterChip(
                                                    selected = st.groupName.trim() == grp,
                                                    onClick = {
                                                        val nextGrp = if (st.groupName.trim() == grp) "" else grp
                                                        steps = steps.map { if (it.id == st.id) it.copy(groupName = nextGrp) else it }
                                                    },
                                                    label = { Text(grp) }
                                                )
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = st.instruction,
                                        onValueChange = { v -> steps = steps.map { if (it.id == st.id) it.copy(instruction = v) else it } },
                                        label = { Text("Anleitung (z. B. Rühre {{ZUTAT1}}...)") },
                                        minLines = 3,
                                        modifier = Modifier.fillMaxWidth()
                                    )

                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = {
                                                if (ingredients.isNotEmpty()) {
                                                    val first = ingredients.first()
                                                    val rem = max(5.0, (100.0 - usedPercentFor(first.clientId)).coerceIn(5.0, 100.0))
                                                    pickerIngClientId = first.clientId
                                                    pickerMode = "percent"
                                                    pickerValue = round(rem)
                                                    pickerStepId = st.id
                                                }
                                            },
                                            enabled = ingredients.isNotEmpty()
                                        ) {
                                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Zutat einfügen", maxLines = 1, softWrap = false)
                                        }

                                        OutlinedButton(
                                            onClick = { photoTarget = st.id },
                                            enabled = !uploadingPhoto
                                        ) {
                                            Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Step-Foto", maxLines = 1, softWrap = false)
                                        }
                                    }

                                    // Live preview if placeholders present
                                    if (st.stepIngredients.isNotEmpty() && st.instruction.contains("{{")) {
                                        Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                                            Column(modifier = Modifier.padding(10.dp)) {
                                                Text("Vorschau:", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                StepTextView(
                                                    instruction = st.instruction,
                                                    stepIngredients = st.stepIngredients.mapNotNull { si ->
                                                        val base = ingredients.find { it.clientId == si.recipeIngClientId } ?: return@mapNotNull null
                                                        val res = if (si.mode == "percent") base.amount * (si.value / 100.0) else si.value
                                                        RecipeStepIngredientDto(
                                                            id = si.id,
                                                            recipeIngredientId = base.clientId,
                                                            ingredientId = base.ingredientId,
                                                            ingredientName = base.name,
                                                            unit = base.unit,
                                                            baseIngredientAmount = base.amount,
                                                            allocationMode = si.mode,
                                                            allocationValue = si.value,
                                                            resolvedAmount = res,
                                                            placeholderKey = si.placeholderKey
                                                        )
                                                    },
                                                    scaleFactor = 1.0
                                                )
                                            }
                                        }
                                    }

                                    // Step image thumbnails
                                    if (st.imageIds.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            st.imageIds.forEach { imgId ->
                                                Box(modifier = Modifier.size(72.dp)) {
                                                    AsyncImage(
                                                        model = appState.api.imageRequest(imgId, "thumb"),
                                                        imageLoader = appState.api.imageLoader,
                                                        contentDescription = null,
                                                        contentScale = ContentScale.Crop,
                                                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(12.dp))
                                                    )
                                                    IconButton(
                                                        onClick = {
                                                            steps = steps.map {
                                                                if (it.id == st.id) it.copy(imageIds = it.imageIds - imgId) else it
                                                            }
                                                        },
                                                        modifier = Modifier.align(Alignment.TopEnd).size(24.dp)
                                                    ) {
                                                        Surface(shape = RoundedCornerShape(50), color = Color(0xAA000000)) {
                                                            Icon(Icons.Default.Close, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        OutlinedButton(
                            onClick = { steps = steps + WizStep(id = UUID.randomUUID().toString()) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Weiteren Schritt hinzufügen")
                        }
                    }

                    // ==================== TAB 3: VORSCHAU & VERÖFFENTLICHEN ==================== //
                    3 -> {
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(title.ifBlank { "Kein Titel angegeben" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                if (description.isNotBlank()) Text(description, style = MaterialTheme.typography.bodyMedium)
                                HorizontalDivider()
                                Text("• Ausbeute: $yieldValue $yieldUnit")
                                Text("• Zutaten: ${ingredients.size}")
                                Text("• Schritte: ${steps.count { it.instruction.isNotBlank() || it.title.isNotBlank() }}")
                                Text("• Zeit: ${if (timeMode == "auto") "$autoTotalTime Min. (Auto)" else "${manualTime.ifBlank { "–" }} Min."}")
                            }
                        }

                        Button(
                            onClick = { save("published") },
                            enabled = !saving,
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (saving) "Speichert..." else "Rezept veröffentlichen")
                        }
                    }
                }
            }

            // Bottom Wizard Navigation Bar
            Surface(tonalElevation = 3.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    OutlinedButton(
                        onClick = { currentTab = (currentTab - 1).coerceAtLeast(0) },
                        enabled = currentTab > 0
                    ) { Text("Zurück") }

                    if (currentTab < 3) {
                        Button(onClick = { currentTab += 1 }) { Text("Weiter") }
                    } else {
                        Button(onClick = { save("published") }, enabled = !saving) { Text("Veröffentlichen") }
                    }
                }
            }
        }
    }

    // Photo Picker (Camera + Gallery)
    photoTarget?.let { target ->
        PhotoPickerSheet(
            title = if (target == "cover") "Titelbild aufnehmen / wählen" else "Schritt-Foto aufnehmen / wählen",
            onPhotoSelected = { uri ->
                scope.launch {
                    uploadingPhoto = true
                    error = null
                    try {
                        val uploaded = appState.api.uploadImage(uri)
                        if (target == "cover") {
                            coverImageId = uploaded.id
                        } else {
                            steps = steps.map {
                                if (it.id == target) it.copy(imageIds = it.imageIds + uploaded.id) else it
                            }
                        }
                    } catch (e: Exception) {
                        error = e.message
                    } finally {
                        uploadingPhoto = false
                    }
                }
            },
            onDismiss = { photoTarget = null }
        )
    }

    // Step Ingredient Picker Dialog with Slider & % / Unit Toggle
    pickerStepId?.let { stId ->
        val ingObj = ingredients.find { it.clientId == pickerIngClientId }
        if (ingObj != null) {
            AlertDialog(
                onDismissRequest = { pickerStepId = null },
                title = { Text("Zutat in Schritt einfügen") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box {
                            OutlinedButton(
                                onClick = { showIngDropdown = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                val rem = max(0, (100 - usedPercentFor(ingObj.clientId).toInt()))
                                Text("${ingObj.name} (${formatAmount(ingObj.amount)} ${ingObj.unit} · $rem% frei)")
                            }
                            DropdownMenu(expanded = showIngDropdown, onDismissRequest = { showIngDropdown = false }) {
                                ingredients.forEach { cand ->
                                    DropdownMenuItem(
                                        text = { Text("${cand.name} (${formatAmount(cand.amount)} ${cand.unit})") },
                                        onClick = {
                                            pickerIngClientId = cand.clientId
                                            val rem = max(5.0, (100.0 - usedPercentFor(cand.clientId)).coerceIn(5.0, 100.0))
                                            pickerValue = if (pickerMode == "percent") round(rem) else round(cand.amount * rem) / 100.0
                                            showIngDropdown = false
                                        }
                                    )
                                }
                            }
                        }

                        // Toggle % vs Unit
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = pickerMode == "percent",
                                onClick = {
                                    if (pickerMode != "percent") {
                                        pickerMode = "percent"
                                        pickerValue = if (ingObj.amount > 0) ((pickerValue / ingObj.amount) * 100.0).coerceIn(5.0, 100.0) else 100.0
                                    }
                                },
                                shape = SegmentedButtonDefaults.itemShape(0, 2)
                            ) { Text("Prozent (%)", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                            SegmentedButton(
                                selected = pickerMode == "amount",
                                onClick = {
                                    if (pickerMode != "amount") {
                                        pickerMode = "amount"
                                        pickerValue = round(ingObj.amount * (pickerValue / 100.0) * 100.0) / 100.0
                                    }
                                },
                                shape = SegmentedButtonDefaults.itemShape(1, 2)
                            ) { Text("Menge (${ingObj.unit})", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) }
                        }

                        val maxRange = if (pickerMode == "percent") 100f else max(1f, ingObj.amount.toFloat())
                        val minRange = if (pickerMode == "percent") 5f else max(0.1f, (ingObj.amount / 20.0).toFloat())
                        Slider(
                            value = pickerValue.toFloat().coerceIn(minRange, maxRange),
                            onValueChange = { pickerValue = round(it * 10.0) / 10.0 },
                            valueRange = minRange..maxRange
                        )

                        val previewText = if (pickerMode == "percent") {
                            "${formatAmount(pickerValue)}% = ${formatAmount(ingObj.amount * pickerValue / 100.0)} ${ingObj.unit} ${ingObj.name}"
                        } else {
                            "${formatAmount(pickerValue)} ${ingObj.unit} ${ingObj.name}"
                        }
                        Text(previewText, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                    }
                },
                confirmButton = {
                    Button(onClick = {
                        steps = steps.map { s ->
                            if (s.id != stId) s
                            else {
                                val key = "ZUTAT${s.stepIngredients.size + 1}"
                                val token = "{{$key}}"
                                val nextText = if (s.instruction.isBlank()) token else "${s.instruction.trimEnd()} $token"
                                s.copy(
                                    instruction = nextText,
                                    stepIngredients = s.stepIngredients + WizStepIng(
                                        id = UUID.randomUUID().toString(),
                                        recipeIngClientId = ingObj.clientId,
                                        mode = pickerMode,
                                        value = pickerValue,
                                        placeholderKey = key
                                    )
                                )
                            }
                        }
                        pickerStepId = null
                    }) { Text("Einfügen") }
                },
                dismissButton = {
                    TextButton(onClick = { pickerStepId = null }) { Text("Abbrechen") }
                }
            )
        }
    }

    if (showNewIngSheet) {
        NewIngredientSheet(
            initialName = ingQuery.trim(),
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
                val amt = ingAmount.replace(",", ".").toDoubleOrNull()
                if (newIngAddAfterCreate && amt != null && amt > 0) {
                    ingredients = ingredients + WizIng(
                        clientId = UUID.randomUUID().toString(),
                        ingredientId = created.id,
                        name = created.name,
                        amount = amt,
                        unit = ingUnit.trim().ifBlank { "g" },
                        note = ingNote.trim(),
                        groupName = ingGroupName.trim()
                    )
                    ingQuery = ""
                    debouncedIngQuery = ""
                    selectedCatalogIngId = null
                    ingAmount = "100"
                    ingNote = ""
                } else {
                    ingQuery = created.name
                    debouncedIngQuery = created.name
                    selectedCatalogIngId = created.id
                }
                newIngAddAfterCreate = false
            },
            onDismiss = {
                showNewIngSheet = false
                newIngAddAfterCreate = false
            }
        )
    }

    if (showIngBrowser) {
        IngredientBrowserDialog(
            ingredients = appState.ingredients,
            categories = appState.ingredientCategories,
            categoryLabelFor = appState::categoryLabelFor,
            initialQuery = ingQuery,
            singleSelect = true,
            onSelectSingle = { chosen ->
                ingQuery = chosen.name
                debouncedIngQuery = chosen.name
                selectedCatalogIngId = chosen.id
                showIngBrowser = false
            },
            onDismiss = { showIngBrowser = false }
        )
    }

    if (showLabelBrowser) {
        CatalogMultiSelectDialog(
            title = "Labels wählen",
            items = appState.labels.map { it.id to it.name },
            initialSelectedIds = selectedLabelIds.toSet(),
            onConfirm = { chosen ->
                selectedLabelIds = chosen.toList()
                showLabelBrowser = false
            },
            onDismiss = { showLabelBrowser = false }
        )
    }

    if (showEquipmentBrowser) {
        CatalogMultiSelectDialog(
            title = "Geräte wählen",
            items = appState.equipment.map { it.id to it.name },
            initialSelectedIds = selectedEquipmentIds.toSet(),
            onConfirm = { chosen ->
                selectedEquipmentIds = chosen.toList()
                showEquipmentBrowser = false
            },
            onDismiss = { showEquipmentBrowser = false }
        )
    }
}
