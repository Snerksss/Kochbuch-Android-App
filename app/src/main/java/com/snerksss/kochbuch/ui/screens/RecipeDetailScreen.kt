package com.snerksss.kochbuch.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.provider.AlarmClock
import android.view.WindowManager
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.AlarmAdd
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.snerksss.kochbuch.data.ApiException
import com.snerksss.kochbuch.data.CreateRecipeNoteRequest
import com.snerksss.kochbuch.data.RecipeIngredientDto
import com.snerksss.kochbuch.ui.AppState
import com.snerksss.kochbuch.ui.components.AddToShoppingListSheet
import com.snerksss.kochbuch.ui.components.CompactTopBar
import com.snerksss.kochbuch.ui.components.ConfirmDialog
import com.snerksss.kochbuch.ui.components.ImageZoomDialog
import com.snerksss.kochbuch.ui.components.RecipeNotesSection
import com.snerksss.kochbuch.ui.components.ShareRecipeSheet
import com.snerksss.kochbuch.ui.components.StarRatingBar
import com.snerksss.kochbuch.ui.components.StepTextView
import com.snerksss.kochbuch.ui.formatTimerSeconds
import com.snerksss.kochbuch.ui.theme.difficultyBadgeColors
import com.snerksss.kochbuch.ui.theme.successBadgeColors
import com.snerksss.kochbuch.util.difficultyLabel
import com.snerksss.kochbuch.util.formatAmount
import com.snerksss.kochbuch.util.formatDuration
import com.snerksss.kochbuch.util.groupAndSortIngredients
import com.snerksss.kochbuch.util.groupStepsChronologically
import com.snerksss.kochbuch.util.parseHexColor
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.max

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private val scalePresets = listOf(
    0.5 to "½×",
    1.0 to "1×",
    1.5 to "1,5×",
    2.0 to "2×"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecipeDetailScreen(
    recipeId: String,
    appState: AppState,
    onBack: () -> Unit,
    onEdit: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var recipe by remember(recipeId) { mutableStateOf(appState.getCachedRecipeDetail(recipeId)) }
    var notes by remember(recipeId) { mutableStateOf(appState.getCachedRecipeNotes(recipeId) ?: emptyList()) }
    var loading by remember(recipeId) { mutableStateOf(recipe == null) }
    var error by remember { mutableStateOf<String?>(null) }
    var feedback by remember { mutableStateOf<String?>(null) }

    var cookMode by remember { mutableStateOf(false) }
    var scaleFactor by remember { mutableDoubleStateOf(1.0) }
    var checkedIngredients by remember(recipeId) { mutableStateOf<Set<String>>(emptySet()) }
    var zoomImageId by remember { mutableStateOf<String?>(null) }

    var scaleIngDialog by remember { mutableStateOf<RecipeIngredientDto?>(null) }
    var scaleIngInput by remember { mutableStateOf("") }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var loggingCook by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    var showShoppingSheet by remember { mutableStateOf(false) }

    // Keep screen awake while Cook Mode is active
    DisposableEffect(cookMode) {
        val window = context.findActivity()?.window
        if (cookMode) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    LaunchedEffect(recipeId) {
        val hadCached = recipe != null
        loading = !hadCached
        error = null
        try {
            coroutineScope {
                val recipeDef = async { appState.api.getRecipe(recipeId) }
                val notesDef = async {
                    try {
                        appState.api.listRecipeNotes(recipeId)
                    } catch (_: Exception) {
                        null
                    }
                }
                val freshRecipe = recipeDef.await()
                recipe = freshRecipe
                appState.putCachedRecipeDetail(freshRecipe)
                appState.markOffline(false)

                val freshNotes = notesDef.await()
                if (freshNotes != null) {
                    notes = freshNotes
                    appState.putCachedRecipeNotes(recipeId, freshNotes)
                }
            }
        } catch (e: Exception) {
            if (e is ApiException && e.statusCode == 0) {
                appState.markOffline(true)
                if (!hadCached) {
                    error = "Dieses Rezept ist im Offline-Modus nicht gespeichert."
                }
            } else if (!hadCached) {
                error = e.message
            }
        } finally {
            loading = false
        }
    }

    fun launchSystemClockTimer(minutes: Int, message: String) {
        try {
            val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                putExtra(AlarmClock.EXTRA_LENGTH, minutes * 60)
                putExtra(AlarmClock.EXTRA_MESSAGE, message)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            feedback = "Keine Uhr-App zum Starten eines System-Timers gefunden."
        }
    }

    Scaffold(
        topBar = {
            CompactTopBar(
                title = { Text(recipe?.title ?: "Rezept", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Zurück", modifier = Modifier.size(20.dp))
                    }
                },
                actions = {
                    if (recipe != null) {
                        IconButton(onClick = { showShareSheet = true }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.Share, contentDescription = "Teilen", modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { onEdit(recipeId) }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.Edit, contentDescription = "Bearbeiten", modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { showDeleteConfirm = true }, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Default.Delete, contentDescription = "Löschen", modifier = Modifier.size(20.dp))
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (loading) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        val r = recipe
        if (r == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(error ?: "Rezept nicht gefunden")
            }
            return@Scaffold
        }

        val scaledYield = r.yieldValue * scaleFactor

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            feedback?.let { msg ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = msg,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
            // Mode Switch: Übersicht vs Koch-Modus
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = !cookMode,
                    onClick = { cookMode = false },
                    shape = SegmentedButtonDefaults.itemShape(0, 2)
                ) { Text("Übersicht") }
                SegmentedButton(
                    selected = cookMode,
                    onClick = {
                        if (r.steps.isNotEmpty()) {
                            cookMode = true
                        }
                    },
                    enabled = r.steps.isNotEmpty(),
                    shape = SegmentedButtonDefaults.itemShape(1, 2)
                ) { Text("Koch-Modus") }
            }

            if (!cookMode) {
                // ==================== OVERVIEW MODE ==================== //
                if (r.coverImageId != null) {
                    AsyncImage(
                        model = appState.api.imageRequest(r.coverImageId, "large", placeholderSize = "medium"),
                        imageLoader = appState.api.imageLoader,
                        contentDescription = r.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .clickable { zoomImageId = r.coverImageId }
                    )
                }

                // Meta & Rating Card
                Card(
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val diffBadge = difficultyBadgeColors(r.difficulty)
                        val cookBadge = successBadgeColors()
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(color = diffBadge.container, shape = RoundedCornerShape(50)) {
                                Text(
                                    difficultyLabel(r.difficulty),
                                    color = diffBadge.content,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            if (r.cookCount > 0) {
                                Surface(color = cookBadge.container, shape = RoundedCornerShape(50)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    ) {
                                        Icon(Icons.Default.Restaurant, contentDescription = null, tint = cookBadge.content, modifier = Modifier.size(12.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(
                                            "${r.cookCount}× gekocht",
                                            color = cookBadge.content,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                            r.labels.forEach { lbl ->
                                Surface(color = parseHexColor(lbl.color), shape = RoundedCornerShape(50)) {
                                    Text(
                                        lbl.name,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }

                        Text(r.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                        if (!r.description.isNullOrBlank()) {
                            Text(r.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(4.dp))
                                Text(formatDuration(r.totalTimeMinutes), style = MaterialTheme.typography.labelLarge)
                            }
                            StarRatingBar(
                                rating = r.myRating?.toDouble() ?: r.averageRating,
                                count = r.ratingCount,
                                starSize = 24.dp,
                                interactive = true,
                                onRate = { stars ->
                                    scope.launch {
                                        try {
                                            appState.api.rateRecipe(r.id, stars)
                                            val updated = appState.api.getRecipe(r.id)
                                            recipe = updated
                                            appState.putCachedRecipeDetail(updated)
                                        } catch (_: Exception) {
                                        }
                                    }
                                }
                            )
                        }

                        if (r.equipment.isNotEmpty()) {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                r.equipment.forEach { eq ->
                                    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = RoundedCornerShape(8.dp)) {
                                        Text(
                                            eq.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Ingredients + Live Scaling Card
                Card(
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Zutaten", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Menge antippen zum Umrechnen · Haken beim Abwiegen",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (abs(scaleFactor - 1.0) > 0.001) {
                                TextButton(onClick = { scaleFactor = 1.0 }) {
                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Reset", maxLines = 1, softWrap = false)
                                }
                            }
                        }

                        // Yield +/- Scaler
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                IconButton(onClick = {
                                    val next = max(0.5, scaledYield - 1.0)
                                    scaleFactor = next / r.yieldValue
                                }) { Icon(Icons.Default.Remove, contentDescription = "Weniger") }

                                Text(
                                    text = "${formatAmount(scaledYield)} ${r.yieldUnit}",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )

                                IconButton(onClick = {
                                    val next = scaledYield + 1.0
                                    scaleFactor = next / r.yieldValue
                                }) { Icon(Icons.Default.Add, contentDescription = "Mehr") }
                            }
                        }

                        // Quick portion presets
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            scalePresets.forEach { (factor, label) ->
                                FilterChip(
                                    selected = abs(scaleFactor - factor) < 0.01,
                                    onClick = { scaleFactor = factor },
                                    label = { Text(label) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        // Ingredient rows grouped & sorted by (categorySortOrder, name)
                        val categoryOrderMap = remember(appState.ingredientCategories) {
                            appState.ingredientCategories.associate { it.key to it.sortOrder }
                        }
                        val ingredientGroups = remember(r.ingredients, categoryOrderMap) {
                            groupAndSortIngredients(r.ingredients, categoryOrderMap)
                        }
                        ingredientGroups.forEach { grp ->
                            if (grp.groupName != null) {
                                Text(
                                    text = grp.groupName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                            grp.items.forEach { ri ->
                                val scaledAmt = ri.amount * scaleFactor
                                val isChecked = checkedIngredients.contains(ri.id)
                                Surface(
                                    color = if (isChecked) {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            checkedIngredients = if (isChecked) {
                                                checkedIngredients - ri.id
                                            } else {
                                                checkedIngredients + ri.id
                                            }
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = isChecked,
                                            onCheckedChange = { checked ->
                                                checkedIngredients = if (checked) {
                                                    checkedIngredients + ri.id
                                                } else {
                                                    checkedIngredients - ri.id
                                                }
                                            }
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = ri.ingredientName,
                                                fontWeight = FontWeight.SemiBold,
                                                textDecoration = if (isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                                color = if (isChecked) {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                            val catLabel = appState.categoryLabelFor(ri.category)
                                                .takeIf { it.isNotBlank() && it != "Sonstiges" }
                                            val subLine = listOfNotNull(
                                                catLabel,
                                                ri.note?.trim()?.ifBlank { null }
                                            ).joinToString(" · ")
                                            if (subLine.isNotEmpty()) {
                                                Text(
                                                    subLine,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable {
                                                    scaleIngDialog = ri
                                                    scaleIngInput = formatAmount(scaledAmt)
                                                }
                                        ) {
                                            Text(
                                                text = "${formatAmount(scaledAmt)} ${ri.unit}",
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.labelLarge,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (r.ingredients.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { showShoppingSheet = true },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Auf die Einkaufsliste")
                            }
                        }
                    }
                }

                // Steps List grouped chronologically by stepNumber
                Text("Zubereitung (${r.steps.size} Schritte)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                groupStepsChronologically(r.steps).forEach { grp ->
                    if (grp.groupName != null) {
                        Text(
                            text = grp.groupName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    grp.items.forEach { step ->
                        Card(
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text("${step.stepNumber}", color = MaterialTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Text(step.title ?: "Schritt ${step.stepNumber}", fontWeight = FontWeight.Bold)
                                    }
                                    if (step.durationMinutes != null && step.durationMinutes > 0) {
                                        Text(formatDuration(step.durationMinutes), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                }

                                StepTextView(
                                    instruction = step.instruction,
                                    stepIngredients = step.stepIngredients,
                                    scaleFactor = scaleFactor
                                )

                                if (step.imageIds.isNotEmpty()) {
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        step.imageIds.forEach { imgId ->
                                            AsyncImage(
                                                model = appState.api.imageRequest(imgId, "medium"),
                                                imageLoader = appState.api.imageLoader,
                                                contentDescription = "Schritt ${step.stepNumber}",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier
                                                    .size(width = 180.dp, height = 130.dp)
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable { zoomImageId = imgId }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Household Notes & Cook Log
                RecipeNotesSection(
                    recipeId = r.id,
                    cookCount = r.cookCount,
                    lastCookedAt = r.lastCookedAt,
                    notes = notes,
                    currentUserId = appState.user?.id,
                    isHouseholdOwner = appState.activeHousehold?.role == "owner",
                    api = appState.api,
                    onNotesChanged = { updatedNotes ->
                        notes = updatedNotes
                        appState.putCachedRecipeNotes(r.id, updatedNotes)
                    },
                    onRecipeStatsRefresh = {
                        try {
                            val updated = appState.api.getRecipe(r.id)
                            recipe = updated
                            appState.putCachedRecipeDetail(updated)
                        } catch (_: Exception) {
                        }
                    }
                )
            } else {
                // ==================== STEP-BY-STEP COOK MODE ==================== //
                val orderedSteps = remember(r.steps) { r.steps.sortedBy { it.stepNumber } }
                val pagerState = rememberPagerState(initialPage = 0, pageCount = { orderedSteps.size })
                val currentStepIdx = pagerState.currentPage
                val currentStep = orderedSteps[currentStepIdx]

                // Active timers bar across all steps (parallel timers)
                val activeTimers = appState.timerManager.timers
                if (activeTimers.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activeTimers.forEach { t ->
                            val containerColor = when {
                                t.isFinished -> MaterialTheme.colorScheme.errorContainer
                                t.isRunning -> MaterialTheme.colorScheme.primaryContainer
                                else -> MaterialTheme.colorScheme.surfaceVariant
                            }
                            val contentColor = when {
                                t.isFinished -> MaterialTheme.colorScheme.onErrorContainer
                                t.isRunning -> MaterialTheme.colorScheme.onPrimaryContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Surface(
                                color = containerColor,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.clickable {
                                    if (t.recipeId == r.id) {
                                        val idx = orderedSteps.indexOfFirst { it.stepNumber == t.stepNumber }
                                        if (idx >= 0) {
                                            scope.launch { pagerState.animateScrollToPage(idx) }
                                        }
                                    }
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                                ) {
                                    Icon(Icons.Default.Timer, contentDescription = null, tint = contentColor, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "S${t.stepNumber}: ${if (t.isFinished) "Fertig!" else formatTimerSeconds(t.remainingSeconds)}",
                                        fontFamily = FontFamily.Monospace,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = contentColor
                                    )
                                    IconButton(
                                        onClick = { appState.timerManager.dismiss(t.id) },
                                        modifier = Modifier.size(22.dp)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Timer entfernen", tint = contentColor, modifier = Modifier.size(14.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                LinearProgressIndicator(
                    progress = { (currentStepIdx + 1f) / orderedSteps.size.toFloat() },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "Schritt ${currentStepIdx + 1} von ${orderedSteps.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold
                        )
                        val groupLabel = currentStep.groupName?.trim()?.ifBlank { null }
                        if (groupLabel != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = groupLabel,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                    Text(
                        "${formatAmount(scaledYield)} ${r.yieldUnit}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Swipeable step pager
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxWidth(),
                    pageSpacing = 12.dp
                ) { pageIdx ->
                    val step = orderedSteps[pageIdx]
                    val timerId = appState.timerManager.timerIdForStep(r.id, step.stepNumber)
                    val stepTimer = appState.timerManager.findTimer(timerId)

                    Card(
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Text(
                                step.title ?: "Schritt ${step.stepNumber}",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.ExtraBold
                            )

                            if (step.stepIngredients.isNotEmpty()) {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    step.stepIngredients.forEach { si ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text(
                                                "${formatAmount(si.resolvedAmount * scaleFactor)} ${si.unit} ${si.ingredientName}",
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                fontWeight = FontWeight.Bold,
                                                style = MaterialTheme.typography.labelLarge,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            StepTextView(
                                instruction = step.instruction,
                                stepIngredients = step.stepIngredients,
                                scaleFactor = scaleFactor,
                                large = true
                            )

                            // Persistent timestamp-based Countdown Timer
                            if (step.durationMinutes != null && step.durationMinutes > 0) {
                                val stepLabel = step.title?.takeIf { it.isNotBlank() }
                                    ?.let { "Schritt ${step.stepNumber}: $it" }
                                    ?: "${r.title} – Schritt ${step.stepNumber}"
                                Surface(
                                    color = if (stepTimer?.isFinished == true) {
                                        MaterialTheme.colorScheme.errorContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = when {
                                                    stepTimer == null -> formatDuration(step.durationMinutes)
                                                    stepTimer.isFinished -> "Fertig!"
                                                    else -> formatTimerSeconds(stepTimer.remainingSeconds)
                                                },
                                                fontFamily = FontFamily.Monospace,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(
                                                onClick = { launchSystemClockTimer(step.durationMinutes, stepLabel) }
                                            ) {
                                                Icon(Icons.Default.AlarmAdd, contentDescription = "In Uhr-App starten")
                                            }
                                            if (stepTimer == null || stepTimer.isFinished) {
                                                Button(onClick = {
                                                    appState.timerManager.startOrRestart(
                                                        id = timerId,
                                                        recipeId = r.id,
                                                        stepNumber = step.stepNumber,
                                                        label = stepLabel,
                                                        durationSeconds = step.durationMinutes * 60
                                                    )
                                                }) {
                                                    Icon(Icons.Default.PlayArrow, contentDescription = null)
                                                    Text("Start")
                                                }
                                            } else {
                                                IconButton(onClick = { appState.timerManager.togglePauseResume(timerId) }) {
                                                    Icon(
                                                        if (stepTimer.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                                                        contentDescription = if (stepTimer.isRunning) "Pause" else "Weiter"
                                                    )
                                                }
                                                IconButton(onClick = { appState.timerManager.reset(timerId) }) {
                                                    Icon(Icons.Default.Refresh, contentDescription = "Reset")
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            step.imageIds.forEach { imgId ->
                                AsyncImage(
                                    model = appState.api.imageRequest(imgId, "large", placeholderSize = "medium"),
                                    imageLoader = appState.api.imageLoader,
                                    contentDescription = "Schritt ${step.stepNumber}",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(220.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { zoomImageId = imgId }
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            if (currentStepIdx > 0) {
                                scope.launch { pagerState.animateScrollToPage(currentStepIdx - 1) }
                            }
                        },
                        enabled = currentStepIdx > 0
                    ) { Text("Zurück") }

                    if (currentStepIdx < orderedSteps.size - 1) {
                        Button(onClick = {
                            scope.launch { pagerState.animateScrollToPage(currentStepIdx + 1) }
                        }) { Text("Nächster Schritt") }
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextButton(onClick = { cookMode = false }) {
                                Text("Beenden")
                            }
                            Button(
                                enabled = !loggingCook,
                                onClick = {
                                    scope.launch {
                                        loggingCook = true
                                        try {
                                            appState.api.createRecipeNote(
                                                recipeId = r.id,
                                                request = CreateRecipeNoteRequest(
                                                    content = "",
                                                    noteType = "cook_log"
                                                )
                                            )
                                            val updated = appState.api.getRecipe(r.id)
                                            recipe = updated
                                            appState.putCachedRecipeDetail(updated)
                                            val freshNotes = appState.api.listRecipeNotes(r.id)
                                            notes = freshNotes
                                            appState.putCachedRecipeNotes(r.id, freshNotes)
                                            feedback = "Guten Appetit! Als gekocht eingetragen."
                                        } catch (_: Exception) {
                                            feedback = "Koch-Modus beendet."
                                        } finally {
                                            loggingCook = false
                                            cookMode = false
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Fertig gekocht!")
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    }

    // Fullscreen pinch-to-zoom viewer
    zoomImageId?.let { imgId ->
        ImageZoomDialog(
            model = appState.api.imageRequest(imgId, "large", placeholderSize = "medium"),
            imageLoader = appState.api.imageLoader,
            contentDescription = recipe?.title,
            onDismiss = { zoomImageId = null }
        )
    }

    // Ingredient-based scaling dialog
    scaleIngDialog?.let { ing ->
        AlertDialog(
            onDismissRequest = { scaleIngDialog = null },
            title = { Text("${ing.ingredientName} anpassen") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Original: ${formatAmount(ing.amount)} ${ing.unit}. Alle anderen Zutaten werden automatisch mit skaliert.")
                    OutlinedTextField(
                        value = scaleIngInput,
                        onValueChange = { scaleIngInput = it },
                        label = { Text("Verfügbare Menge (${ing.unit})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val parsed = scaleIngInput.replace(",", ".").toDoubleOrNull()
                    if (parsed != null && parsed > 0 && ing.amount > 0) {
                        scaleFactor = parsed / ing.amount
                    }
                    scaleIngDialog = null
                }) { Text("Umrechnen") }
            },
            dismissButton = {
                TextButton(onClick = { scaleIngDialog = null }) { Text("Abbrechen") }
            }
        )
    }

    if (showDeleteConfirm && recipe != null) {
        ConfirmDialog(
            title = "Rezept löschen?",
            description = "Möchtest du „${recipe!!.title}“ wirklich unwiderruflich löschen?",
            confirmLabel = "Ja, löschen",
            loading = deleting,
            onConfirm = {
                scope.launch {
                    deleting = true
                    try {
                        appState.api.deleteRecipe(recipeId)
                        appState.removeCachedRecipe(recipeId)
                        showDeleteConfirm = false
                        onBack()
                    } catch (e: Exception) {
                        error = e.message
                    } finally {
                        deleting = false
                    }
                }
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    if (showShareSheet && recipe != null) {
        ShareRecipeSheet(
            recipeId = recipeId,
            recipeTitle = recipe!!.title,
            api = appState.api,
            onDismiss = { showShareSheet = false }
        )
    }

    if (showShoppingSheet && recipe != null) {
        AddToShoppingListSheet(
            recipe = recipe!!,
            scaleFactor = scaleFactor,
            appState = appState,
            onAdded = { res ->
                showShoppingSheet = false
                feedback = "${res.addedCount} hinzugefügt, ${res.mergedCount} zusammengeführt."
            },
            onDismiss = { showShoppingSheet = false }
        )
    }
}
