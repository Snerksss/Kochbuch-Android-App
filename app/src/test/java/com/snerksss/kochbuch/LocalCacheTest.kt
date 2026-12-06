package com.snerksss.kochbuch

import com.snerksss.kochbuch.data.EquipmentDto
import com.snerksss.kochbuch.data.IngredientCategoryDto
import com.snerksss.kochbuch.data.IngredientDto
import com.snerksss.kochbuch.data.LabelDto
import com.snerksss.kochbuch.data.LocalCache
import com.snerksss.kochbuch.data.RecipeDetailDto
import com.snerksss.kochbuch.data.RecipeSummaryDto
import com.snerksss.kochbuch.data.ShoppingListItemDto
import com.snerksss.kochbuch.data.ShoppingListResponseDto
import com.snerksss.kochbuch.util.formatFileSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class LocalCacheTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun catalogAndRecipesAndShopping_roundTripCorrectly() {
        val dir = tempFolder.newFolder("cache")
        val cache = LocalCache(dir)

        val categories = listOf(IngredientCategoryDto("produce", "Obst & Gemüse", 10))
        cache.saveIngredientCategories(categories)
        assertEquals(categories, cache.loadIngredientCategories())

        val ingredients = listOf(IngredientDto("i1", "Tomaten", "produce", false, true))
        cache.saveIngredients("hh-1", ingredients)
        assertEquals(ingredients, cache.loadIngredients("hh-1"))
        assertNull(cache.loadIngredients("hh-2"))

        val labels = listOf(LabelDto("l1", "Vegan", "#059669", false))
        cache.saveLabels("hh-1", labels)
        assertEquals(labels, cache.loadLabels("hh-1"))

        val equipment = listOf(EquipmentDto("e1", "Backofen", false))
        cache.saveEquipment("hh-1", equipment)
        assertEquals(equipment, cache.loadEquipment("hh-1"))

        val summaries = listOf(
            RecipeSummaryDto(
                id = "r1",
                householdId = "hh-1",
                status = "published",
                title = "Tomatensuppe",
                cookCount = 2
            )
        )
        cache.saveRecipes("hh-1", "published", summaries)
        assertEquals(summaries, cache.loadRecipes("hh-1", "published"))
        assertNull(cache.loadRecipes("hh-1", "draft"))

        val detail = RecipeDetailDto(
            id = "r1",
            householdId = "hh-1",
            status = "published",
            title = "Tomatensuppe",
            cookCount = 2
        )
        cache.saveRecipeDetail(detail)
        assertEquals(detail, cache.loadRecipeDetail("r1"))
        cache.removeRecipeDetail("r1")
        assertNull(cache.loadRecipeDetail("r1"))

        val shopping = ShoppingListResponseDto(
            items = listOf(
                ShoppingListItemDto(
                    id = "s1",
                    displayName = "Tomaten",
                    category = "produce",
                    categoryLabel = "Obst & Gemüse",
                    isChecked = false
                )
            ),
            uncheckedCount = 1,
            checkedCount = 0
        )
        cache.saveShoppingList("hh-1", shopping)
        assertEquals(shopping, cache.loadShoppingList("hh-1"))

        assertTrue(cache.totalSizeBytes() > 0L)
        cache.clearAll()
        assertEquals(0L, cache.totalSizeBytes())
        assertNull(cache.loadIngredientCategories())
        assertNull(cache.loadShoppingList("hh-1"))
    }

    @Test
    fun corruptCacheFile_returnsNullInsteadOfCrashing() {
        val dir = tempFolder.newFolder("corrupt")
        val cache = LocalCache(dir)
        File(dir, "ingredient_categories.json").writeText("{not-valid-json", Charsets.UTF_8)
        assertNull(cache.loadIngredientCategories())
        assertNotNull(dir)
    }

    @Test
    fun formatFileSize_formatsBytesKbAndMb() {
        assertEquals("0 B", formatFileSize(0))
        assertEquals("512 B", formatFileSize(512))
        assertEquals("2 KB", formatFileSize(2048))
        assertTrue(formatFileSize(3L * 1024L * 1024L).contains("MB"))
    }
}
