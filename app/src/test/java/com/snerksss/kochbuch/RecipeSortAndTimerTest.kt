package com.snerksss.kochbuch

import com.snerksss.kochbuch.data.RecipeSummaryDto
import com.snerksss.kochbuch.data.ShoppingListItemDto
import com.snerksss.kochbuch.ui.CookTimerManager
import com.snerksss.kochbuch.ui.computeRemainingSeconds
import com.snerksss.kochbuch.ui.formatTimerSeconds
import com.snerksss.kochbuch.util.RecipeSortOrder
import com.snerksss.kochbuch.util.formatShoppingListAsText
import com.snerksss.kochbuch.util.sortRecipes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipeSortAndTimerTest {

    private val sampleRecipes = listOf(
        RecipeSummaryDto(
            id = "r1",
            householdId = "h1",
            status = "published",
            title = "Zwiebelsuppe",
            totalTimeMinutes = 45,
            averageRating = 4.2,
            ratingCount = 3,
            cookCount = 2,
            lastCookedAt = "2026-11-10T18:00:00Z"
        ),
        RecipeSummaryDto(
            id = "r2",
            householdId = "h1",
            status = "published",
            title = "Apfelkuchen",
            totalTimeMinutes = 20,
            averageRating = 4.9,
            ratingCount = 5,
            cookCount = 7,
            lastCookedAt = "2026-12-01T18:00:00Z"
        ),
        RecipeSummaryDto(
            id = "r3",
            householdId = "h1",
            status = "published",
            title = "Bolognese",
            totalTimeMinutes = null,
            averageRating = null,
            ratingCount = 0,
            cookCount = 0,
            lastCookedAt = null
        )
    )

    @Test
    fun sortRecipes_handlesAllOrders() {
        assertEquals(
            listOf("r1", "r2", "r3"),
            sortRecipes(sampleRecipes, RecipeSortOrder.DEFAULT).map { it.id }
        )
        assertEquals(
            listOf("r2", "r1", "r3"),
            sortRecipes(sampleRecipes, RecipeSortOrder.RATING_DESC).map { it.id }
        )
        assertEquals(
            listOf("r2", "r1", "r3"),
            sortRecipes(sampleRecipes, RecipeSortOrder.FASTEST).map { it.id }
        )
        assertEquals(
            listOf("r2", "r1", "r3"),
            sortRecipes(sampleRecipes, RecipeSortOrder.MOST_COOKED).map { it.id }
        )
        assertEquals(
            listOf("r3", "r1", "r2"),
            sortRecipes(sampleRecipes, RecipeSortOrder.LEAST_RECENTLY_COOKED).map { it.id }
        )
        assertEquals(
            listOf("r2", "r3", "r1"),
            sortRecipes(sampleRecipes, RecipeSortOrder.TITLE_ASC).map { it.id }
        )
    }

    @Test
    fun formatShoppingListAsText_groupsOpenItemsAndExcludesChecked() {
        val items = listOf(
            ShoppingListItemDto(
                id = "1",
                displayName = "Tomaten",
                categoryLabel = "Obst & Gemüse",
                amount = 500.0,
                unit = "g",
                note = "reif",
                isChecked = false
            ),
            ShoppingListItemDto(
                id = "2",
                displayName = "Milch",
                categoryLabel = "Milchprodukte",
                amount = 1.0,
                unit = "L",
                isChecked = true
            )
        )
        val text = formatShoppingListAsText(items)
        assertTrue(text.contains("Obst & Gemüse"))
        assertTrue(text.contains("500 g Tomaten (reif)"))
        assertFalse(text.contains("Milch"))
    }

    @Test
    fun timerHelpersAndManager_workWithInjectedClock() {
        assertEquals(10, computeRemainingSeconds(endTimeMs = 10_000L, nowMs = 0L))
        assertEquals(1, computeRemainingSeconds(endTimeMs = 10_000L, nowMs = 9_500L))
        assertEquals(0, computeRemainingSeconds(endTimeMs = 10_000L, nowMs = 10_000L))
        assertEquals("05:09", formatTimerSeconds(309))
        assertEquals("1:01:05", formatTimerSeconds(3665))

        var fakeNow = 1_000L
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val mgr = CookTimerManager(scope = scope, clock = { fakeNow })
            mgr.startOrRestart("t1", "r1", 1, "Schritt 1", durationSeconds = 10)
            mgr.startOrRestart("t2", "r1", 2, "Schritt 2", durationSeconds = 30)
            assertEquals(2, mgr.timers.size)

            fakeNow = 6_000L
            mgr.tickOnce(fakeNow)
            assertEquals(5, mgr.findTimer("t1")?.remainingSeconds)
            assertEquals(25, mgr.findTimer("t2")?.remainingSeconds)

            // Pause t1 at 5s remaining
            mgr.togglePauseResume("t1")
            assertFalse(mgr.findTimer("t1")!!.isRunning)

            // Advance 10s: t1 stays paused at 5s, t2 drops to 15s
            fakeNow = 16_000L
            mgr.tickOnce(fakeNow)
            assertEquals(5, mgr.findTimer("t1")?.remainingSeconds)
            assertEquals(15, mgr.findTimer("t2")?.remainingSeconds)
            assertNull(mgr.justFinished)

            // Advance 20s: t2 finishes
            fakeNow = 36_000L
            mgr.tickOnce(fakeNow)
            assertTrue(mgr.findTimer("t2")!!.isFinished)
            assertNotNull(mgr.justFinished)
            assertEquals("t2", mgr.justFinished?.id)

            mgr.acknowledgeFinished()
            assertNull(mgr.justFinished)
        } finally {
            scope.cancel()
        }
    }
}
