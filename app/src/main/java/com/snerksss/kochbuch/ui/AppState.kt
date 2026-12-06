package com.snerksss.kochbuch.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.snerksss.kochbuch.data.ApiClient
import com.snerksss.kochbuch.data.EquipmentDto
import com.snerksss.kochbuch.data.HouseholdDto
import com.snerksss.kochbuch.data.IngredientCategoryDto
import com.snerksss.kochbuch.data.IngredientDto
import com.snerksss.kochbuch.data.LabelDto
import com.snerksss.kochbuch.data.RecipeDetailDto
import com.snerksss.kochbuch.data.RecipeFilterQuery
import com.snerksss.kochbuch.data.RecipeNoteDto
import com.snerksss.kochbuch.data.RecipePageDto
import com.snerksss.kochbuch.data.ShoppingListResponseDto
import com.snerksss.kochbuch.data.UserDto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppState(
    val api: ApiClient,
    private val scope: CoroutineScope
) {
    var authLoading by mutableStateOf(true)
        private set
    var user by mutableStateOf<UserDto?>(null)
        private set
    var households by mutableStateOf<List<HouseholdDto>>(emptyList())
        private set
    var activeHouseholdId by mutableStateOf<String?>(api.store.activeHouseholdId)
        private set
    var darkModePref by mutableStateOf(api.store.darkModePref)
        private set

    var labels by mutableStateOf<List<LabelDto>>(emptyList())
        private set
    var ingredients by mutableStateOf<List<IngredientDto>>(emptyList())
        private set
    var ingredientCategories by mutableStateOf<List<IngredientCategoryDto>>(emptyList())
        private set
    var equipment by mutableStateOf<List<EquipmentDto>>(emptyList())
        private set
    var shoppingUncheckedCount by mutableIntStateOf(0)
        private set
    var recipePageSize by mutableIntStateOf(api.store.recipePageSize)
        private set

    // In-memory Stale-While-Revalidate caches
    private val recipePageCache = mutableMapOf<Triple<String, RecipeFilterQuery, Int>, RecipePageDto>()
    private val recipeDetailCache = mutableMapOf<String, RecipeDetailDto>()
    private val recipeNotesCache = mutableMapOf<String, List<RecipeNoteDto>>()
    private val shoppingListCache = mutableMapOf<String, ShoppingListResponseDto>()

    val activeHousehold: HouseholdDto?
        get() = households.find { it.id == activeHouseholdId } ?: households.firstOrNull()

    init {
        scope.launch {
            bootstrap()
        }
    }

    private suspend fun bootstrap() {
        authLoading = true
        try {
            if (api.store.accessToken != null) {
                coroutineScope {
                    val userDeferred = async { api.me() }
                    val householdsDeferred = async { api.listHouseholds() }
                    user = userDeferred.await()
                    applyHouseholds(householdsDeferred.await())
                }
                hydrateCatalogFromDisk(activeHouseholdId)
                // Load catalog in background so RecipesScreen opens immediately
                scope.launch {
                    try {
                        refreshCatalog()
                    } catch (_: Exception) {
                    }
                }
            }
        } catch (_: Exception) {
            api.store.clearAuth()
            user = null
        } finally {
            authLoading = false
        }
    }

    private suspend fun hydrateCatalogFromDisk(householdId: String?) = withContext(Dispatchers.IO) {
        val cats = api.localCache.loadIngredientCategories()
        if (!cats.isNullOrEmpty() && ingredientCategories.isEmpty()) {
            ingredientCategories = cats
        }
        if (householdId != null) {
            val lbls = api.localCache.loadLabels(householdId)
            val ings = api.localCache.loadIngredients(householdId)
            val eqs = api.localCache.loadEquipment(householdId)
            val shop = api.localCache.loadShoppingList(householdId)
            if (lbls != null && labels.isEmpty()) labels = lbls
            if (ings != null && ingredients.isEmpty()) ingredients = ings
            if (eqs != null && equipment.isEmpty()) equipment = eqs
            if (shop != null) {
                shoppingListCache[householdId] = shop
                shoppingUncheckedCount = shop.uncheckedCount
            }
        }
    }

    private fun applyHouseholds(list: List<HouseholdDto>) {
        households = list
        val chosen = list.find { it.id == api.store.activeHouseholdId } ?: list.firstOrNull()
        if (chosen != null) {
            api.store.activeHouseholdId = chosen.id
            activeHouseholdId = chosen.id
        } else {
            api.store.activeHouseholdId = null
            activeHouseholdId = null
            labels = emptyList()
            ingredients = emptyList()
            equipment = emptyList()
            shoppingUncheckedCount = 0
        }
    }

    suspend fun loadHouseholdsAndCatalog() {
        applyHouseholds(api.listHouseholds())
        scope.launch {
            try {
                refreshCatalog()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun refreshCatalog() = coroutineScope {
        val catsDeferred = async {
            if (ingredientCategories.isEmpty()) api.listIngredientCategories().sortedBy { it.sortOrder }
            else ingredientCategories
        }
        val hhId = activeHouseholdId
        if (hhId != null) {
            val lbls = async { api.listLabels() }
            val ings = async { api.listIngredients() }
            val eqs = async { api.listEquipment() }
            val shop = async {
                try {
                    api.getShoppingList()
                } catch (_: Exception) {
                    null
                }
            }
            val catsResult = catsDeferred.await()
            val lblsResult = lbls.await()
            val ingsResult = ings.await()
            val eqsResult = eqs.await()
            val shopResult = shop.await()

            ingredientCategories = catsResult
            labels = lblsResult
            ingredients = ingsResult
            equipment = eqsResult
            if (shopResult != null) {
                shoppingListCache[hhId] = shopResult
                shoppingUncheckedCount = shopResult.uncheckedCount
            }
            scope.launch(Dispatchers.IO) {
                api.localCache.saveIngredientCategories(catsResult)
                api.localCache.saveLabels(hhId, lblsResult)
                api.localCache.saveIngredients(hhId, ingsResult)
                api.localCache.saveEquipment(hhId, eqsResult)
                if (shopResult != null) {
                    api.localCache.saveShoppingList(hhId, shopResult)
                }
            }
        } else {
            val catsResult = catsDeferred.await()
            ingredientCategories = catsResult
            labels = emptyList()
            ingredients = emptyList()
            equipment = emptyList()
            shoppingUncheckedCount = 0
            scope.launch(Dispatchers.IO) {
                api.localCache.saveIngredientCategories(catsResult)
            }
        }
    }

    private fun isDefaultFilter(filter: RecipeFilterQuery): Boolean =
        filter.q.isBlank() &&
            filter.labelIds.isEmpty() &&
            filter.ingredientIds.isEmpty() &&
            filter.equipmentIds.isEmpty() &&
            filter.difficulty == null &&
            filter.maxTime == null

    fun updateRecipePageSize(size: Int) {
        api.store.recipePageSize = size
        recipePageSize = api.store.recipePageSize
    }

    fun getCachedRecipePage(filter: RecipeFilterQuery, limit: Int): RecipePageDto? {
        val hhId = activeHouseholdId ?: return null
        val key = Triple(hhId, filter, limit)
        recipePageCache[key]?.let { return it }
        if (isDefaultFilter(filter)) {
            val disk = api.localCache.loadRecipes(hhId, filter.status)
            if (disk != null) {
                val page = RecipePageDto(
                    items = disk,
                    totalCount = disk.size,
                    limit = limit,
                    offset = 0,
                    hasMore = false
                )
                recipePageCache[key] = page
                return page
            }
        }
        return null
    }

    fun putCachedRecipePage(filter: RecipeFilterQuery, limit: Int, page: RecipePageDto) {
        val hhId = activeHouseholdId ?: return
        recipePageCache[Triple(hhId, filter, limit)] = page
        if (isDefaultFilter(filter)) {
            scope.launch(Dispatchers.IO) {
                api.localCache.saveRecipes(hhId, filter.status, page.items)
            }
        }
        api.prefetchImages(page.items.mapNotNull { it.coverImageId }.take(15), "medium")
    }

    fun getCachedRecipeDetail(recipeId: String): RecipeDetailDto? {
        recipeDetailCache[recipeId]?.let { return it }
        val disk = api.localCache.loadRecipeDetail(recipeId)
        if (disk != null) {
            recipeDetailCache[recipeId] = disk
            return disk
        }
        return null
    }

    fun putCachedRecipeDetail(recipe: RecipeDetailDto) {
        recipeDetailCache[recipe.id] = recipe
        scope.launch(Dispatchers.IO) {
            api.localCache.saveRecipeDetail(recipe)
        }
        val imageIds = buildList {
            recipe.coverImageId?.let { add(it) }
            addAll(recipe.steps.flatMap { it.imageIds }.take(12))
        }
        api.prefetchImages(imageIds, "medium")
    }

    fun removeCachedRecipe(recipeId: String) {
        recipeDetailCache.remove(recipeId)
        recipeNotesCache.remove(recipeId)
        recipePageCache.keys.toList().forEach { key ->
            recipePageCache[key]?.let { existing ->
                val filtered = existing.items.filterNot { it.id == recipeId }
                if (filtered.size != existing.items.size) {
                    recipePageCache[key] = existing.copy(
                        items = filtered,
                        totalCount = (existing.totalCount - 1).coerceAtLeast(filtered.size)
                    )
                }
            }
        }
        scope.launch(Dispatchers.IO) {
            api.localCache.removeRecipeDetail(recipeId)
        }
    }

    fun getCachedRecipeNotes(recipeId: String): List<RecipeNoteDto>? = recipeNotesCache[recipeId]

    fun putCachedRecipeNotes(recipeId: String, notes: List<RecipeNoteDto>) {
        recipeNotesCache[recipeId] = notes
    }

    fun getCachedShoppingList(): ShoppingListResponseDto? {
        val hhId = activeHouseholdId ?: return null
        shoppingListCache[hhId]?.let { return it }
        val disk = api.localCache.loadShoppingList(hhId)
        if (disk != null) {
            shoppingListCache[hhId] = disk
            return disk
        }
        return null
    }

    fun putCachedShoppingList(response: ShoppingListResponseDto) {
        val hhId = activeHouseholdId ?: return
        shoppingListCache[hhId] = response
        shoppingUncheckedCount = response.uncheckedCount.coerceAtLeast(0)
        scope.launch(Dispatchers.IO) {
            api.localCache.saveShoppingList(hhId, response)
        }
    }

    fun invalidateRecipeCaches() {
        recipePageCache.clear()
        recipeDetailCache.clear()
        recipeNotesCache.clear()
    }

    suspend fun clearAllCaches() {
        recipePageCache.clear()
        recipeDetailCache.clear()
        recipeNotesCache.clear()
        shoppingListCache.clear()
        api.clearAllCaches()
    }

    fun categoryLabelFor(key: String): String =
        ingredientCategories.find { it.key == key }?.label
            ?: if (key == "other") "Sonstiges" else key

    fun updateShoppingUncheckedCount(count: Int) {
        shoppingUncheckedCount = count.coerceAtLeast(0)
    }

    suspend fun createIngredientAndRefresh(
        name: String,
        category: String,
        isPantryStaple: Boolean,
        scope: String
    ): IngredientDto {
        val created = api.createIngredient(
            name = name,
            category = category,
            isPantryStaple = isPantryStaple,
            scope = scope
        )
        try {
            ingredients = api.listIngredients()
        } catch (_: Exception) {
            ingredients = (ingredients.filterNot { it.id == created.id } + created).sortedBy { it.name.lowercase() }
        }
        return created
    }

    suspend fun login(email: String, password: String) {
        val res = api.login(email, password)
        user = res.user
        loadHouseholdsAndCatalog()
    }

    suspend fun register(
        registrationToken: String,
        email: String,
        password: String,
        displayName: String,
        householdName: String?
    ) {
        val res = api.register(registrationToken, email, password, displayName, householdName)
        user = res.user
        loadHouseholdsAndCatalog()
    }

    suspend fun refreshUser() {
        user = api.me()
    }

    fun selectHousehold(id: String) {
        api.store.activeHouseholdId = id
        activeHouseholdId = id
        labels = emptyList()
        ingredients = emptyList()
        equipment = emptyList()
        shoppingUncheckedCount = 0
        scope.launch {
            hydrateCatalogFromDisk(id)
            try {
                refreshCatalog()
            } catch (_: Exception) {
            }
        }
    }

    suspend fun logout() {
        api.logout()
        user = null
        households = emptyList()
        activeHouseholdId = null
        labels = emptyList()
        ingredients = emptyList()
        ingredientCategories = emptyList()
        equipment = emptyList()
        shoppingUncheckedCount = 0
        recipePageCache.clear()
        recipeDetailCache.clear()
        recipeNotesCache.clear()
        shoppingListCache.clear()
        scope.launch(Dispatchers.IO) { api.localCache.clearAll() }
    }

    suspend fun logoutAll() {
        api.logoutAll()
        user = null
        households = emptyList()
        activeHouseholdId = null
        labels = emptyList()
        ingredients = emptyList()
        ingredientCategories = emptyList()
        equipment = emptyList()
        shoppingUncheckedCount = 0
        recipePageCache.clear()
        recipeDetailCache.clear()
        recipeNotesCache.clear()
        shoppingListCache.clear()
        scope.launch(Dispatchers.IO) { api.localCache.clearAll() }
    }

    fun toggleDarkMode(currentlyDark: Boolean) {
        val next = if (currentlyDark) "light" else "dark"
        api.store.darkModePref = next
        darkModePref = next
    }
}
