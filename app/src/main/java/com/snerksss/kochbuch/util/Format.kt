package com.snerksss.kochbuch.util

import androidx.compose.ui.graphics.Color
import com.snerksss.kochbuch.data.RecipeIngredientDto
import com.snerksss.kochbuch.data.RecipeStepDto
import com.snerksss.kochbuch.data.RecipeSummaryDto
import com.snerksss.kochbuch.data.ShoppingListItemDto
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.text.Collator
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.round

private val germanSymbols = DecimalFormatSymbols(Locale.GERMANY)
private val amountFormatter = DecimalFormat("#.##", germanSymbols)
private val dateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy", Locale.GERMANY)
private val dateTimeFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy, HH:mm", Locale.GERMANY)

fun formatAmount(value: Double): String {
    if (!value.isFinite()) return "0"
    val rounded = round(value * 100.0) / 100.0
    return amountFormatter.format(rounded)
}

fun formatDuration(minutes: Int?): String {
    if (minutes == null || minutes <= 0) return "–"
    if (minutes < 60) return "$minutes Min."
    val h = minutes / 60
    val m = minutes % 60
    return if (m > 0) "$h Std. $m Min." else "$h Std."
}

fun difficultyLabel(difficulty: String): String = when (difficulty) {
    "easy" -> "Leicht"
    "hard" -> "Schwer"
    else -> "Mittel"
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFFD97706)): Color {
    return try {
        val clean = hex.removePrefix("#")
        val colorInt = clean.toLong(16)
        when (clean.length) {
            6 -> Color(0xFF000000 or colorInt)
            8 -> Color(colorInt)
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}

data class NamedGroup<T>(
    val groupName: String?,
    val items: List<T>
)

fun <T> groupByGroupName(
    items: List<T>,
    groupSelector: (T) -> String?
): List<NamedGroup<T>> {
    val map = LinkedHashMap<String?, MutableList<T>>()
    for (item in items) {
        val key = groupSelector(item)?.trim()?.ifBlank { null }
        map.getOrPut(key) { mutableListOf() }.add(item)
    }
    return map.map { (name, list) -> NamedGroup(name, list) }
}

fun parseIsoInstant(iso: String?): Instant? {
    if (iso.isNullOrBlank()) return null
    return try {
        Instant.parse(iso.trim())
    } catch (_: Exception) {
        try {
            OffsetDateTime.parse(iso.trim()).toInstant()
        } catch (_: Exception) {
            null
        }
    }
}

fun formatIsoDate(iso: String?): String {
    val instant = parseIsoInstant(iso) ?: return iso?.take(10).orEmpty()
    return dateFormatter.format(instant.atZone(ZoneId.systemDefault()))
}

fun formatIsoDateTime(iso: String?): String {
    val instant = parseIsoInstant(iso) ?: return iso.orEmpty()
    return dateTimeFormatter.format(instant.atZone(ZoneId.systemDefault()))
}

fun formatRelativeCookedDate(iso: String?): String {
    val instant = parseIsoInstant(iso) ?: return "–"
    val zone = ZoneId.systemDefault()
    val date = instant.atZone(zone).toLocalDate()
    val today = LocalDate.now(zone)
    return when (date) {
        today -> "Heute"
        today.minusDays(1) -> "Gestern"
        else -> dateFormatter.format(date)
    }
}

fun isIsoExpired(iso: String?): Boolean {
    val instant = parseIsoInstant(iso) ?: return false
    return instant.isBefore(Instant.now())
}

internal fun deriveWebBaseUrl(serverUrl: String): String {
    val trimmed = serverUrl.trim().trimEnd('/')
    val parsed = trimmed.toHttpUrlOrNull() ?: return trimmed
    val host = parsed.host
    val newHost = if (host.startsWith("api.", ignoreCase = true) && host.length > 4) {
        host.substring(4)
    } else {
        host
    }
    val defaultPort = if (parsed.isHttps) 443 else 80
    val portSuffix = if (parsed.port != defaultPort) ":${parsed.port}" else ""
    return "${parsed.scheme}://$newHost$portSuffix"
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val kb = 1024.0
    val mb = kb * 1024.0
    return when {
        bytes < kb -> "$bytes B"
        bytes < mb -> "${amountFormatter.format(bytes / kb)} KB"
        else -> "${amountFormatter.format(bytes / mb)} MB"
    }
}

fun normalizedInitialLetter(text: String): String {
    val first = text.trim().firstOrNull() ?: return "#"
    val upper = first.toString().uppercase(Locale.GERMANY).firstOrNull() ?: return "#"
    val normalized = when (upper) {
        'Ä' -> 'A'
        'Ö' -> 'O'
        'Ü' -> 'U'
        else -> upper
    }
    return if (normalized in 'A'..'Z') normalized.toString() else "#"
}

fun <T> searchAndSortCatalog(
    items: List<T>,
    query: String,
    nameSelector: (T) -> String
): List<T> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) {
        return items.sortedBy { nameSelector(it).lowercase(Locale.GERMANY) }
    }
    return items
        .filter { nameSelector(it).contains(trimmed, ignoreCase = true) }
        .sortedWith(
            compareBy<T>(
                {
                    val name = nameSelector(it)
                    when {
                        name.equals(trimmed, ignoreCase = true) -> 0
                        name.startsWith(trimmed, ignoreCase = true) -> 1
                        else -> 2
                    }
                },
                { nameSelector(it).lowercase(Locale.GERMANY) }
            )
        )
}

fun sortRecipesAlphabetically(recipes: List<RecipeSummaryDto>): List<RecipeSummaryDto> {
    val collator = Collator.getInstance(Locale.GERMANY).apply {
        strength = Collator.PRIMARY
    }
    return recipes.sortedWith { a, b ->
        val ta = a.title.trim()
        val tb = b.title.trim()
        val cmp = collator.compare(ta, tb)
        if (cmp != 0) cmp else ta.lowercase(Locale.GERMANY).compareTo(tb.lowercase(Locale.GERMANY))
    }
}

private val defaultCategoryMeta: Map<String, Pair<Int, String>> = mapOf(
    "produce" to (10 to "Obst & Gemüse"),
    "meat_fish" to (20 to "Fleisch, Geflügel & Fisch"),
    "dairy_eggs" to (30 to "Milchprodukte & Eier"),
    "bakery" to (40 to "Brot & Backwaren"),
    "flour_baking" to (50 to "Mehl & Backzutaten"),
    "pasta_rice_grains" to (60 to "Nudeln, Reis & Getreide"),
    "canned_jarred" to (70 to "Konserven & Gläser"),
    "frozen" to (80 to "Tiefkühl"),
    "oils_sauces" to (90 to "Öle, Essig & Saucen"),
    "spices_herbs" to (100 to "Gewürze & Kräuter"),
    "nuts_seeds" to (110 to "Nüsse & Samen"),
    "sweets_snacks" to (120 to "Süßes & Snacks"),
    "beverages" to (130 to "Getränke"),
    "household" to (140 to "Haushalt"),
    "other" to (999 to "Sonstiges")
)

fun defaultCategorySortOrder(key: String): Int =
    defaultCategoryMeta[key]?.first ?: 999

fun fallbackCategoryLabel(key: String): String =
    defaultCategoryMeta[key]?.second ?: "Sonstiges"

fun groupAndSortIngredients(
    ingredients: List<RecipeIngredientDto>,
    categorySortOrder: Map<String, Int> = emptyMap()
): List<NamedGroup<RecipeIngredientDto>> {
    if (ingredients.isEmpty()) return emptyList()

    val collator = Collator.getInstance(Locale.GERMANY).apply {
        strength = Collator.PRIMARY
    }
    fun sortGroupItems(items: List<RecipeIngredientDto>): List<RecipeIngredientDto> =
        items.sortedWith { a, b ->
            val orderA = categorySortOrder[a.category] ?: defaultCategorySortOrder(a.category)
            val orderB = categorySortOrder[b.category] ?: defaultCategorySortOrder(b.category)
            if (orderA != orderB) {
                orderA.compareTo(orderB)
            } else {
                val na = a.ingredientName.trim()
                val nb = b.ingredientName.trim()
                val cmp = collator.compare(na, nb)
                if (cmp != 0) cmp else na.lowercase(Locale.GERMANY).compareTo(nb.lowercase(Locale.GERMANY))
            }
        }

    val namedMap = LinkedHashMap<String, Pair<String, MutableList<RecipeIngredientDto>>>()
    val ungrouped = mutableListOf<RecipeIngredientDto>()

    for (ing in ingredients) {
        val display = ing.groupName?.trim()?.ifBlank { null }
        if (display == null) {
            ungrouped.add(ing)
        } else {
            val normKey = display.lowercase(Locale.GERMANY)
            val entry = namedMap[normKey]
            if (entry == null) {
                namedMap[normKey] = display to mutableListOf(ing)
            } else {
                entry.second.add(ing)
            }
        }
    }

    val result = mutableListOf<NamedGroup<RecipeIngredientDto>>()
    namedMap.values.forEach { (label, items) ->
        result.add(NamedGroup(label, sortGroupItems(items)))
    }
    if (ungrouped.isNotEmpty()) {
        val ungroupedTitle = if (namedMap.isNotEmpty()) "Weitere Zutaten" else null
        result.add(NamedGroup(ungroupedTitle, sortGroupItems(ungrouped)))
    }
    return result
}

fun groupStepsChronologically(steps: List<RecipeStepDto>): List<NamedGroup<RecipeStepDto>> {
    if (steps.isEmpty()) return emptyList()
    val sorted = steps.sortedBy { it.stepNumber }
    val result = mutableListOf<NamedGroup<RecipeStepDto>>()
    var currentNormKey: String? = null
    var currentLabel: String? = null
    var currentBucket = mutableListOf<RecipeStepDto>()
    var initialized = false

    for (step in sorted) {
        val display = step.groupName?.trim()?.ifBlank { null }
        val normKey = display?.lowercase(Locale.GERMANY)
        if (!initialized) {
            initialized = true
            currentNormKey = normKey
            currentLabel = display
            currentBucket.add(step)
        } else if (normKey == currentNormKey) {
            currentBucket.add(step)
        } else {
            result.add(NamedGroup(currentLabel, currentBucket))
            currentNormKey = normKey
            currentLabel = display
            currentBucket = mutableListOf(step)
        }
    }
    if (currentBucket.isNotEmpty()) {
        result.add(NamedGroup(currentLabel, currentBucket))
    }
    return result
}

enum class RecipeSortOrder(val label: String) {
    DEFAULT("Standard"),
    RATING_DESC("Beste Bewertung"),
    FASTEST("Schnellste zuerst"),
    MOST_COOKED("Am häufigsten gekocht"),
    LEAST_RECENTLY_COOKED("Lange nicht gekocht"),
    TITLE_ASC("A–Z")
}

fun sortRecipes(
    recipes: List<RecipeSummaryDto>,
    order: RecipeSortOrder
): List<RecipeSummaryDto> = when (order) {
    RecipeSortOrder.DEFAULT -> recipes
    RecipeSortOrder.TITLE_ASC -> sortRecipesAlphabetically(recipes)
    RecipeSortOrder.RATING_DESC -> recipes.sortedWith(
        compareByDescending<RecipeSummaryDto> { it.averageRating ?: -1.0 }
            .thenByDescending { it.ratingCount }
            .thenBy { it.title.lowercase(Locale.GERMANY) }
    )
    RecipeSortOrder.FASTEST -> recipes.sortedWith(
        compareBy<RecipeSummaryDto> { it.totalTimeMinutes?.takeIf { t -> t > 0 } ?: Int.MAX_VALUE }
            .thenBy { it.title.lowercase(Locale.GERMANY) }
    )
    RecipeSortOrder.MOST_COOKED -> recipes.sortedWith(
        compareByDescending<RecipeSummaryDto> { it.cookCount }
            .thenBy { it.title.lowercase(Locale.GERMANY) }
    )
    RecipeSortOrder.LEAST_RECENTLY_COOKED -> recipes.sortedWith(
        compareBy<RecipeSummaryDto> { parseIsoInstant(it.lastCookedAt)?.toEpochMilli() ?: Long.MIN_VALUE }
            .thenBy { it.title.lowercase(Locale.GERMANY) }
    )
}

fun formatShoppingListAsText(items: List<ShoppingListItemDto>): String {
    val open = items.filter { !it.isChecked }
    if (open.isEmpty()) return "Einkaufsliste ist leer."
    val grouped = LinkedHashMap<String, MutableList<ShoppingListItemDto>>()
    for (item in open) {
        grouped.getOrPut(item.categoryLabel.ifBlank { "Sonstiges" }) { mutableListOf() }.add(item)
    }
    return buildString {
        appendLine("Einkaufsliste:")
        grouped.forEach { (cat, catItems) ->
            appendLine()
            appendLine("— $cat —")
            catItems.forEach { item ->
                val qty = if (item.amount != null && item.amount > 0) {
                    val unitPart = item.unit?.takeIf { it.isNotBlank() }?.let { " $it" } ?: ""
                    "${formatAmount(item.amount)}$unitPart "
                } else {
                    ""
                }
                val notePart = item.note?.trim()?.takeIf { it.isNotEmpty() }?.let { " ($it)" } ?: ""
                appendLine("• $qty${item.displayName}$notePart")
            }
        }
    }.trim()
}
