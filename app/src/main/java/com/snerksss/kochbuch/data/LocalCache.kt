package com.snerksss.kochbuch.data

import android.content.Context
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class PendingShoppingOp(
    val itemId: String,
    val opType: String, // "toggle" | "delete"
    val isChecked: Boolean? = null,
    val createdAtMs: Long = 0L
)

fun mergePendingShoppingOp(
    existing: List<PendingShoppingOp>,
    incoming: PendingShoppingOp
): List<PendingShoppingOp> {
    val filtered = existing.filterNot { it.itemId == incoming.itemId }
    val priorForItem = existing.lastOrNull { it.itemId == incoming.itemId }
    if (priorForItem?.opType == "delete" && incoming.opType == "toggle") {
        // Already queued for deletion; ignore stale toggle
        return existing
    }
    return filtered + incoming
}

fun applyPendingShoppingOps(
    items: List<ShoppingListItemDto>,
    ops: List<PendingShoppingOp>
): List<ShoppingListItemDto> {
    if (ops.isEmpty()) return items
    val opByItem = ops.associateBy { it.itemId }
    return items.mapNotNull { item ->
        val op = opByItem[item.id] ?: return@mapNotNull item
        when (op.opType) {
            "delete" -> null
            "toggle" -> item.copy(isChecked = op.isChecked ?: item.isChecked)
            else -> item
        }
    }
}

class LocalCache(private val cacheDir: File) {

    constructor(context: Context) : this(File(context.applicationContext.cacheDir, "api_cache"))

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    private fun sanitize(key: String): String =
        key.replace(Regex("[^a-zA-Z0-9_-]"), "_")

    private fun fileFor(name: String): File {
        if (!cacheDir.exists()) {
            cacheDir.mkdirs()
        }
        return File(cacheDir, "$name.json")
    }

    private fun <T> save(name: String, serializer: KSerializer<T>, value: T) {
        try {
            val encoded = json.encodeToString(serializer, value)
            val target = fileFor(name)
            val tmp = File(cacheDir, "$name.tmp")
            tmp.writeText(encoded, Charsets.UTF_8)
            if (!tmp.renameTo(target)) {
                target.writeText(encoded, Charsets.UTF_8)
                tmp.delete()
            }
        } catch (_: Exception) {
        }
    }

    private fun <T> load(name: String, serializer: KSerializer<T>): T? {
        return try {
            val file = File(cacheDir, "$name.json")
            if (!file.exists()) return null
            val text = file.readText(Charsets.UTF_8)
            if (text.isBlank()) return null
            json.decodeFromString(serializer, text)
        } catch (_: Exception) {
            null
        }
    }

    fun saveUser(user: UserDto) =
        save("current_user", UserDto.serializer(), user)

    fun loadUser(): UserDto? =
        load("current_user", UserDto.serializer())

    fun saveHouseholds(list: List<HouseholdDto>) =
        save("households", ListSerializer(HouseholdDto.serializer()), list)

    fun loadHouseholds(): List<HouseholdDto>? =
        load("households", ListSerializer(HouseholdDto.serializer()))

    fun saveIngredientCategories(list: List<IngredientCategoryDto>) =
        save("ingredient_categories", ListSerializer(IngredientCategoryDto.serializer()), list)

    fun loadIngredientCategories(): List<IngredientCategoryDto>? =
        load("ingredient_categories", ListSerializer(IngredientCategoryDto.serializer()))

    fun saveIngredients(householdId: String, list: List<IngredientDto>) =
        save("ingredients_${sanitize(householdId)}", ListSerializer(IngredientDto.serializer()), list)

    fun loadIngredients(householdId: String): List<IngredientDto>? =
        load("ingredients_${sanitize(householdId)}", ListSerializer(IngredientDto.serializer()))

    fun saveLabels(householdId: String, list: List<LabelDto>) =
        save("labels_${sanitize(householdId)}", ListSerializer(LabelDto.serializer()), list)

    fun loadLabels(householdId: String): List<LabelDto>? =
        load("labels_${sanitize(householdId)}", ListSerializer(LabelDto.serializer()))

    fun saveEquipment(householdId: String, list: List<EquipmentDto>) =
        save("equipment_${sanitize(householdId)}", ListSerializer(EquipmentDto.serializer()), list)

    fun loadEquipment(householdId: String): List<EquipmentDto>? =
        load("equipment_${sanitize(householdId)}", ListSerializer(EquipmentDto.serializer()))

    fun saveRecipes(householdId: String, status: String, list: List<RecipeSummaryDto>) =
        save("recipes_${sanitize(householdId)}_${sanitize(status)}", ListSerializer(RecipeSummaryDto.serializer()), list)

    fun loadRecipes(householdId: String, status: String): List<RecipeSummaryDto>? =
        load("recipes_${sanitize(householdId)}_${sanitize(status)}", ListSerializer(RecipeSummaryDto.serializer()))

    fun saveRecipeDetail(recipe: RecipeDetailDto) =
        save("recipe_detail_${sanitize(recipe.id)}", RecipeDetailDto.serializer(), recipe)

    fun loadRecipeDetail(recipeId: String): RecipeDetailDto? =
        load("recipe_detail_${sanitize(recipeId)}", RecipeDetailDto.serializer())

    fun removeRecipeDetail(recipeId: String) {
        try {
            File(cacheDir, "recipe_detail_${sanitize(recipeId)}.json").delete()
        } catch (_: Exception) {
        }
    }

    fun saveShoppingList(householdId: String, response: ShoppingListResponseDto) =
        save("shopping_${sanitize(householdId)}", ShoppingListResponseDto.serializer(), response)

    fun loadShoppingList(householdId: String): ShoppingListResponseDto? =
        load("shopping_${sanitize(householdId)}", ShoppingListResponseDto.serializer())

    fun savePendingShoppingOps(householdId: String, ops: List<PendingShoppingOp>) {
        if (ops.isEmpty()) {
            try {
                File(cacheDir, "shopping_ops_${sanitize(householdId)}.json").delete()
            } catch (_: Exception) {
            }
        } else {
            save("shopping_ops_${sanitize(householdId)}", ListSerializer(PendingShoppingOp.serializer()), ops)
        }
    }

    fun loadPendingShoppingOps(householdId: String): List<PendingShoppingOp> =
        load("shopping_ops_${sanitize(householdId)}", ListSerializer(PendingShoppingOp.serializer())) ?: emptyList()

    fun totalSizeBytes(): Long = dirSizeBytes(cacheDir)

    fun clearAll() {
        try {
            if (cacheDir.exists()) {
                cacheDir.listFiles()?.forEach { it.deleteRecursively() }
            }
        } catch (_: Exception) {
        }
    }
}

internal fun dirSizeBytes(dir: File): Long {
    if (!dir.exists()) return 0L
    var total = 0L
    val stack = ArrayDeque<File>()
    stack.add(dir)
    while (stack.isNotEmpty()) {
        val current = stack.removeLast()
        if (current.isFile) {
            total += current.length()
        } else {
            current.listFiles()?.forEach { stack.add(it) }
        }
    }
    return total
}
