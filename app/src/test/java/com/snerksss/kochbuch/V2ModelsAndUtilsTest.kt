package com.snerksss.kochbuch

import com.snerksss.kochbuch.data.AddFromRecipeRequest
import com.snerksss.kochbuch.data.CreateIngredientRequest
import com.snerksss.kochbuch.data.ImportResultDto
import com.snerksss.kochbuch.data.IngredientCategoryDto
import com.snerksss.kochbuch.data.IngredientDto
import com.snerksss.kochbuch.data.PublicSharedRecipeDto
import com.snerksss.kochbuch.data.RecipeDetailDto
import com.snerksss.kochbuch.data.RecipeIngredientDto
import com.snerksss.kochbuch.data.RecipeNoteDto
import com.snerksss.kochbuch.data.RecipeStepDto
import com.snerksss.kochbuch.data.RecipeSummaryDto
import com.snerksss.kochbuch.data.ShareLinkDto
import com.snerksss.kochbuch.data.ShoppingListResponseDto
import com.snerksss.kochbuch.data.TrashedHouseholdDto
import com.snerksss.kochbuch.data.buildRecipePage
import com.snerksss.kochbuch.util.deriveWebBaseUrl
import com.snerksss.kochbuch.util.formatIsoDate
import com.snerksss.kochbuch.util.formatIsoDateTime
import com.snerksss.kochbuch.util.groupAndSortIngredients
import com.snerksss.kochbuch.util.groupByGroupName
import com.snerksss.kochbuch.util.groupStepsChronologically
import com.snerksss.kochbuch.util.isIsoExpired
import com.snerksss.kochbuch.util.normalizedInitialLetter
import com.snerksss.kochbuch.util.searchAndSortCatalog
import com.snerksss.kochbuch.util.sortRecipesAlphabetically
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V2ModelsAndUtilsTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    @Test
    fun ingredientCategoryAndIngredient_deserializesWithDefaultsAndExplicitCategory() {
        val catJson = """{"key":"flour_baking","label":"Mehl & Backzutaten","sort_order":30}"""
        val cat = json.decodeFromString(IngredientCategoryDto.serializer(), catJson)
        assertEquals("flour_baking", cat.key)
        assertEquals("Mehl & Backzutaten", cat.label)
        assertEquals(30, cat.sortOrder)

        val explicitIng = json.decodeFromString(
            IngredientDto.serializer(),
            """{"id":"1","name":"Dinkelmehl","category":"flour_baking","is_pantry_staple":false,"is_global":true}"""
        )
        assertEquals("flour_baking", explicitIng.category)
        assertTrue(explicitIng.isGlobal)

        val defaultIng = json.decodeFromString(
            IngredientDto.serializer(),
            """{"id":"2","name":"Salz"}"""
        )
        assertEquals("other", defaultIng.category)
        assertFalse(defaultIng.isPantryStaple)
    }

    @Test
    fun createIngredientRequest_serializesScopeAndCategory() {
        val encoded = json.encodeToString(
            CreateIngredientRequest.serializer(),
            CreateIngredientRequest(
                name = "Dinkelgrieß",
                category = "flour_baking",
                isPantryStaple = false,
                scope = "global"
            )
        )
        assertTrue(encoded.contains(""""category":"flour_baking""""))
        assertTrue(encoded.contains(""""scope":"global""""))
        assertTrue(encoded.contains(""""is_pantry_staple":false"""))
    }

    @Test
    fun recipeSummaryAndDetail_deserializeCookStatsAndGroups() {
        val summaryPayload = """
            {
              "id": "rec-1",
              "household_id": "hh-1",
              "status": "published",
              "title": "Orangenkuchen",
              "last_cooked_at": "2026-12-06T18:30:00Z",
              "cook_count": 3
            }
        """.trimIndent()
        val summary = json.decodeFromString(RecipeSummaryDto.serializer(), summaryPayload)
        assertEquals("2026-12-06T18:30:00Z", summary.lastCookedAt)
        assertEquals(3, summary.cookCount)

        val detailPayload = """
            {
              "id": "rec-1",
              "household_id": "hh-1",
              "status": "published",
              "title": "Orangenkuchen",
              "last_cooked_at": "2026-12-06T18:30:00Z",
              "cook_count": 3,
              "ingredients": [
                {
                  "id": "ri-1",
                  "ingredient_id": "i-1",
                  "ingredient_name": "Mehl",
                  "category": "flour_baking",
                  "amount": 250.0,
                  "unit": "g",
                  "group_name": "Für den Teig"
                }
              ],
              "steps": [
                {
                  "id": "s-1",
                  "step_number": 1,
                  "instruction": "Mehl sieben",
                  "group_name": "Teig zubereiten"
                }
              ]
            }
        """.trimIndent()
        val detail = json.decodeFromString(RecipeDetailDto.serializer(), detailPayload)
        assertEquals(3, detail.cookCount)
        assertEquals("flour_baking", detail.ingredients.first().category)
        assertEquals("Für den Teig", detail.ingredients.first().groupName)
        assertEquals("Teig zubereiten", detail.steps.first().groupName)
    }

    @Test
    fun recipeNoteSharePublicAndTrash_deserialize() {
        val noteJson = """
            {
              "id": "n-1",
              "recipe_id": "r-1",
              "author_id": "u-1",
              "author_name": "Simon",
              "note_type": "cooked",
              "content": "Mit 180 °C perfekt!",
              "cooked_at": "2026-12-06T18:30:00Z",
              "created_at": "2026-12-06T18:30:00Z",
              "updated_at": "2026-12-06T18:30:00Z"
            }
        """.trimIndent()
        val note = json.decodeFromString(RecipeNoteDto.serializer(), noteJson)
        assertEquals("cooked", note.noteType)
        assertEquals("Simon", note.authorName)

        val shareJson = """
            {
              "id": "sh-1",
              "recipe_id": "r-1",
              "token": "abc123",
              "share_path": "/share/abc123",
              "label": "Für Mama",
              "is_active": true,
              "access_count": 4,
              "created_at": "2026-12-06T19:00:00Z"
            }
        """.trimIndent()
        val share = json.decodeFromString(ShareLinkDto.serializer(), shareJson)
        assertEquals("/share/abc123", share.sharePath)
        assertEquals(4, share.accessCount)

        val publicJson = """
            {
              "title": "Orangenkuchen",
              "yield_type": "servings",
              "yield_value": 4.0,
              "yield_unit": "Personen",
              "difficulty": "easy",
              "time_mode": "manual",
              "shared_at": "2026-12-06T19:00:00Z"
            }
        """.trimIndent()
        val pub = json.decodeFromString(PublicSharedRecipeDto.serializer(), publicJson)
        assertEquals("Orangenkuchen", pub.title)
        assertEquals("easy", pub.difficulty)

        val trashJson = """
            {
              "id": "hh-2",
              "name": "Altes Kochbuch",
              "role": "owner",
              "member_count": 2,
              "recipe_count": 14,
              "created_at": "2026-01-01T00:00:00Z",
              "deleted_at": "2026-12-05T12:00:00Z",
              "purge_at": "2027-01-04T12:00:00Z",
              "days_remaining": 29
            }
        """.trimIndent()
        val trashed = json.decodeFromString(TrashedHouseholdDto.serializer(), trashJson)
        assertEquals(29, trashed.daysRemaining)
        assertEquals(14, trashed.recipeCount)
    }

    @Test
    fun shoppingListAndAddFromRecipe_serializeAndDeserialize() {
        val listJson = """
            {
              "items": [
                {
                  "id": "item-1",
                  "ingredient_id": "ing-1",
                  "display_name": "Orangen",
                  "category": "produce",
                  "category_label": "Obst & Gemüse",
                  "is_pantry_staple": false,
                  "amount": 4.0,
                  "unit": "Stück",
                  "note": "Bio",
                  "is_checked": false,
                  "source_recipe_id": "rec-1",
                  "source_recipe_title": "Orangenkuchen",
                  "created_at": "2026-12-06T18:00:00Z",
                  "updated_at": "2026-12-06T18:00:00Z"
                }
              ],
              "unchecked_count": 1,
              "checked_count": 0
            }
        """.trimIndent()
        val list = json.decodeFromString(ShoppingListResponseDto.serializer(), listJson)
        assertEquals(1, list.uncheckedCount)
        assertEquals("Obst & Gemüse", list.items.first().categoryLabel)

        val addReq = json.encodeToString(
            AddFromRecipeRequest.serializer(),
            AddFromRecipeRequest(
                scaleFactor = 1.5,
                excludePantryStaples = false,
                recipeIngredientIds = listOf("ri-1", "ri-2")
            )
        )
        assertTrue(addReq.contains(""""scale_factor":1.5"""))
        assertTrue(addReq.contains(""""exclude_pantry_staples":false"""))
        assertTrue(addReq.contains(""""recipe_ingredient_ids":["ri-1","ri-2"]"""))
    }

    @Test
    fun groupByGroupName_preservesFirstAppearanceOrderAndNormalizesBlank() {
        val items = listOf(
            "Salz" to null,
            "Mehl" to "Teig",
            "Wasser" to "  ",
            "Zucker" to "Teig",
            "Sahne" to "Topping"
        )
        val grouped = groupByGroupName(items) { it.second }
        assertEquals(3, grouped.size)
        assertNull(grouped[0].groupName)
        assertEquals(listOf("Salz", "Wasser"), grouped[0].items.map { it.first })
        assertEquals("Teig", grouped[1].groupName)
        assertEquals(listOf("Mehl", "Zucker"), grouped[1].items.map { it.first })
        assertEquals("Topping", grouped[2].groupName)
        assertEquals(listOf("Sahne"), grouped[2].items.map { it.first })
    }

    @Test
    fun deriveWebBaseUrl_stripsApiPrefixAndPreservesPort() {
        assertEquals("https://kochbuch.lenaundsimon.de", deriveWebBaseUrl("https://api.kochbuch.lenaundsimon.de"))
        assertEquals("https://kochbuch.lenaundsimon.de", deriveWebBaseUrl("https://api.kochbuch.lenaundsimon.de/"))
        assertEquals("http://localhost:8000", deriveWebBaseUrl("http://localhost:8000"))
        assertEquals("https://example.com", deriveWebBaseUrl("https://example.com"))
    }

    @Test
    fun isoDateFormattingAndExpiry_workCleanly() {
        assertTrue(formatIsoDate("2026-12-06T18:30:00Z").matches(Regex("""\d{2}\.\d{2}\.2026""")))
        assertTrue(formatIsoDateTime("2026-12-06T18:30:00Z").contains(","))
        assertTrue(isIsoExpired("2020-01-01T00:00:00Z"))
        assertFalse(isIsoExpired("2099-01-01T00:00:00Z"))
        assertFalse(isIsoExpired(null))
    }

    @Test
    fun normalizedInitialLetter_handlesGermanUmlautsAndSymbols() {
        assertEquals("A", normalizedInitialLetter("Apfel"))
        assertEquals("A", normalizedInitialLetter("  äpfel"))
        assertEquals("O", normalizedInitialLetter("Öl"))
        assertEquals("U", normalizedInitialLetter("überbacken"))
        assertEquals("#", normalizedInitialLetter("00-Mehl"))
        assertEquals("#", normalizedInitialLetter(""))
    }

    @Test
    fun searchAndSortCatalog_ranksExactThenPrefixThenContains() {
        val items = listOf("Weizenmehl", "Mehl", "Mehltyp 405", "Dinkelmehl", "Zucker")
        val ranked = searchAndSortCatalog(items, "mehl") { it }
        assertEquals(listOf("Mehl", "Mehltyp 405", "Dinkelmehl", "Weizenmehl"), ranked)

        val sortedAll = searchAndSortCatalog(items, "") { it }
        assertEquals(listOf("Dinkelmehl", "Mehl", "Mehltyp 405", "Weizenmehl", "Zucker"), sortedAll)
    }

    @Test
    fun importResultDto_deserializesExtendedAndLegacyPayloads() {
        val extendedJson = """
            {
              "imported_recipes": 1,
              "skipped_duplicates_count": 1,
              "imported_images": 1,
              "created_ingredients": 0,
              "created_labels": 0,
              "created_equipment": 0,
              "added_recipes": [
                { "index": 0, "recipe_id": "rec-new", "title": "Neues Rezept", "status": "draft" }
              ],
              "skipped_duplicates": [
                {
                  "index": 1,
                  "title": "Doppeltes Rezept",
                  "status": "published",
                  "existing_recipe_id": "rec-old",
                  "existing_recipe_title": "Doppeltes Rezept",
                  "ingredient_count": 5,
                  "step_count": 3
                }
              ]
            }
        """.trimIndent()
        val extended = json.decodeFromString(ImportResultDto.serializer(), extendedJson)
        assertEquals(1, extended.importedRecipes)
        assertEquals(1, extended.skippedDuplicatesCount)
        assertEquals(1, extended.addedRecipes.size)
        assertEquals("Neues Rezept", extended.addedRecipes.first().title)
        assertEquals("draft", extended.addedRecipes.first().status)
        assertEquals(1, extended.skippedDuplicates.size)
        assertEquals(5, extended.skippedDuplicates.first().ingredientCount)
        assertEquals(3, extended.skippedDuplicates.first().stepCount)

        val legacyJson = """
            {
              "imported_recipes": 2,
              "imported_images": 4,
              "created_ingredients": 1,
              "created_labels": 0,
              "created_equipment": 1
            }
        """.trimIndent()
        val legacy = json.decodeFromString(ImportResultDto.serializer(), legacyJson)
        assertEquals(2, legacy.importedRecipes)
        assertEquals(0, legacy.skippedDuplicatesCount)
        assertTrue(legacy.addedRecipes.isEmpty())
        assertTrue(legacy.skippedDuplicates.isEmpty())
    }

    @Test
    fun sortRecipesAlphabetically_ordersGermanTitlesAndUmlauts() {
        val recipes = listOf(
            RecipeSummaryDto(id = "1", householdId = "h", status = "published", title = "Zwiebelsuppe"),
            RecipeSummaryDto(id = "2", householdId = "h", status = "published", title = "Äpfel im Schlafrock"),
            RecipeSummaryDto(id = "3", householdId = "h", status = "published", title = "banana bread"),
            RecipeSummaryDto(id = "4", householdId = "h", status = "published", title = "Apfelkuchen")
        )
        val sorted = sortRecipesAlphabetically(recipes)
        assertEquals(
            listOf("Äpfel im Schlafrock", "Apfelkuchen", "banana bread", "Zwiebelsuppe"),
            sorted.map { it.title }
        )
    }

    @Test
    fun buildRecipePage_parsesHeadersAndFallsBackSafely() {
        val sampleItems = listOf(
            RecipeSummaryDto(id = "1", householdId = "h", status = "published", title = "A"),
            RecipeSummaryDto(id = "2", householdId = "h", status = "published", title = "B")
        )

        val withMore = buildRecipePage(
            items = sampleItems,
            requestedLimit = 24,
            requestedOffset = 0,
            totalCountHeader = "50",
            limitHeader = "24",
            offsetHeader = "0",
            hasMoreHeader = "true"
        )
        assertEquals(50, withMore.totalCount)
        assertEquals(24, withMore.limit)
        assertEquals(0, withMore.offset)
        assertTrue(withMore.hasMore)

        val endPage = buildRecipePage(
            items = sampleItems,
            requestedLimit = 24,
            requestedOffset = 48,
            totalCountHeader = "50",
            limitHeader = "24",
            offsetHeader = "48",
            hasMoreHeader = "false"
        )
        assertEquals(50, endPage.totalCount)
        assertEquals(48, endPage.offset)
        assertFalse(endPage.hasMore)

        val fallback = buildRecipePage(
            items = sampleItems,
            requestedLimit = 12,
            requestedOffset = 10,
            totalCountHeader = null,
            limitHeader = null,
            offsetHeader = null,
            hasMoreHeader = null
        )
        assertEquals(12, fallback.totalCount)
        assertEquals(12, fallback.limit)
        assertEquals(10, fallback.offset)
        assertFalse(fallback.hasMore)
    }

    @Test
    fun groupAndSortIngredients_mergesCaseInsensitiveAndMovesUngroupedToEnd() {
        val ingredients = listOf(
            RecipeIngredientDto("1", "i1", "Salz", category = "spices_herbs", amount = 1.0, unit = "TL", groupName = null),
            RecipeIngredientDto("2", "i2", "Zucker", category = "flour_baking", amount = 50.0, unit = "g", groupName = "Für den Teig"),
            RecipeIngredientDto("3", "i3", "Sahne", category = "dairy_eggs", amount = 200.0, unit = "ml", groupName = "Topping"),
            RecipeIngredientDto("4", "i4", "Mehl", category = "flour_baking", amount = 250.0, unit = "g", groupName = "  für den teig "),
            RecipeIngredientDto("5", "i5", "Äpfel", category = "produce", amount = 3.0, unit = "Stück", groupName = " "),
            RecipeIngredientDto("6", "i6", "Butter", category = "dairy_eggs", amount = 100.0, unit = "g", groupName = "Für den Teig")
        )
        val sortOrders = mapOf("produce" to 10, "dairy_eggs" to 30, "flour_baking" to 50, "spices_herbs" to 100)

        val grouped = groupAndSortIngredients(ingredients, sortOrders)
        assertEquals(3, grouped.size)
        assertEquals("Für den Teig", grouped[0].groupName)
        assertEquals(listOf("Butter", "Mehl", "Zucker"), grouped[0].items.map { it.ingredientName })
        assertEquals("Topping", grouped[1].groupName)
        assertEquals(listOf("Sahne"), grouped[1].items.map { it.ingredientName })
        assertEquals("Weitere Zutaten", grouped[2].groupName)
        assertEquals(listOf("Äpfel", "Salz"), grouped[2].items.map { it.ingredientName })

        val onlyUngrouped = groupAndSortIngredients(
            listOf(
                RecipeIngredientDto("1", "i1", "Zwiebel", category = "produce", amount = 1.0, unit = "Stück"),
                RecipeIngredientDto("2", "i2", "Apfel", category = "produce", amount = 1.0, unit = "Stück")
            ),
            sortOrders
        )
        assertEquals(1, onlyUngrouped.size)
        assertNull(onlyUngrouped[0].groupName)
        assertEquals(listOf("Apfel", "Zwiebel"), onlyUngrouped[0].items.map { it.ingredientName })
    }

    @Test
    fun groupStepsChronologically_preservesStepNumberOrder() {
        val steps = listOf(
            RecipeStepDto("3", stepNumber = 3, instruction = "Backen", groupName = "Teig"),
            RecipeStepDto("1", stepNumber = 1, instruction = "Mischen", groupName = "Teig"),
            RecipeStepDto("2", stepNumber = 2, instruction = "Füllung rühren", groupName = "Füllung")
        )
        val grouped = groupStepsChronologically(steps)
        assertEquals(3, grouped.size)
        assertEquals(listOf(1, 2, 3), grouped.flatMap { g -> g.items.map { it.stepNumber } })
        assertEquals("Teig", grouped[0].groupName)
        assertEquals("Füllung", grouped[1].groupName)
        assertEquals("Teig", grouped[2].groupName)
    }
}
