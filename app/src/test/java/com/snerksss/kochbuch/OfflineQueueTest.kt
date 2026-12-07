package com.snerksss.kochbuch

import com.snerksss.kochbuch.data.HouseholdDto
import com.snerksss.kochbuch.data.LocalCache
import com.snerksss.kochbuch.data.PendingShoppingOp
import com.snerksss.kochbuch.data.ShoppingListItemDto
import com.snerksss.kochbuch.data.UserDto
import com.snerksss.kochbuch.data.applyPendingShoppingOps
import com.snerksss.kochbuch.data.mergePendingShoppingOp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class OfflineQueueTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun mergePendingShoppingOp_deduplicatesAndRespectsDelete() {
        var queue = emptyList<PendingShoppingOp>()
        queue = mergePendingShoppingOp(queue, PendingShoppingOp("s1", "toggle", isChecked = true, createdAtMs = 1L))
        queue = mergePendingShoppingOp(queue, PendingShoppingOp("s1", "toggle", isChecked = false, createdAtMs = 2L))
        assertEquals(1, queue.size)
        assertEquals(false, queue.first().isChecked)

        // Delete supersedes prior toggle
        queue = mergePendingShoppingOp(queue, PendingShoppingOp("s1", "delete", createdAtMs = 3L))
        assertEquals(1, queue.size)
        assertEquals("delete", queue.first().opType)

        // Stale toggle after delete is ignored
        queue = mergePendingShoppingOp(queue, PendingShoppingOp("s1", "toggle", isChecked = true, createdAtMs = 4L))
        assertEquals(1, queue.size)
        assertEquals("delete", queue.first().opType)
    }

    @Test
    fun applyPendingShoppingOps_overlaysToggleAndDelete() {
        val items = listOf(
            ShoppingListItemDto(id = "s1", displayName = "Milch", isChecked = false),
            ShoppingListItemDto(id = "s2", displayName = "Eier", isChecked = false),
            ShoppingListItemDto(id = "s3", displayName = "Butter", isChecked = true)
        )
        val ops = listOf(
            PendingShoppingOp("s1", "toggle", isChecked = true),
            PendingShoppingOp("s2", "delete")
        )
        val result = applyPendingShoppingOps(items, ops)
        assertEquals(2, result.size)
        assertEquals("s1", result[0].id)
        assertTrue(result[0].isChecked)
        assertEquals("s3", result[1].id)
    }

    @Test
    fun localCache_persistsUserHouseholdsAndPendingOps() {
        val dir = tempFolder.newFolder("offline_cache")
        val cache = LocalCache(dir)

        val user = UserDto(id = "u1", email = "test@example.com", displayName = "Lena")
        val households = listOf(HouseholdDto(id = "hh1", name = "Zuhause", role = "owner", memberCount = 2))
        val ops = listOf(PendingShoppingOp("s1", "toggle", isChecked = true, createdAtMs = 100L))

        cache.saveUser(user)
        cache.saveHouseholds(households)
        cache.savePendingShoppingOps("hh1", ops)

        assertEquals(user, cache.loadUser())
        assertEquals(households, cache.loadHouseholds())
        assertEquals(ops, cache.loadPendingShoppingOps("hh1"))

        cache.savePendingShoppingOps("hh1", emptyList())
        assertTrue(cache.loadPendingShoppingOps("hh1").isEmpty())
    }
}
