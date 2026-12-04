package com.snerksss.kochbuch.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.snerksss.kochbuch.data.ApiClient
import com.snerksss.kochbuch.data.EquipmentDto
import com.snerksss.kochbuch.data.HouseholdDto
import com.snerksss.kochbuch.data.IngredientDto
import com.snerksss.kochbuch.data.LabelDto
import com.snerksss.kochbuch.data.UserDto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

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
    var equipment by mutableStateOf<List<EquipmentDto>>(emptyList())
        private set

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
                user = api.me()
                loadHouseholdsAndCatalog()
            }
        } catch (_: Exception) {
            api.store.clearAuth()
            user = null
        } finally {
            authLoading = false
        }
    }

    suspend fun loadHouseholdsAndCatalog() {
        val list = api.listHouseholds()
        households = list
        val chosen = list.find { it.id == api.store.activeHouseholdId } ?: list.firstOrNull()
        if (chosen != null) {
            api.store.activeHouseholdId = chosen.id
            activeHouseholdId = chosen.id
            refreshCatalog()
        }
    }

    suspend fun refreshCatalog() {
        labels = api.listLabels()
        ingredients = api.listIngredients()
        equipment = api.listEquipment()
    }

    suspend fun login(email: String, password: String) {
        val res = api.login(email, password)
        user = res.user
        loadHouseholdsAndCatalog()
    }

    suspend fun register(email: String, password: String, displayName: String, householdName: String?) {
        val res = api.register(email, password, displayName, householdName)
        user = res.user
        loadHouseholdsAndCatalog()
    }

    suspend fun refreshUser() {
        user = api.me()
    }

    fun selectHousehold(id: String) {
        api.store.activeHouseholdId = id
        activeHouseholdId = id
        scope.launch {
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
        equipment = emptyList()
    }

    suspend fun logoutAll() {
        api.logoutAll()
        user = null
        households = emptyList()
        activeHouseholdId = null
    }

    fun toggleDarkMode(currentlyDark: Boolean) {
        val next = if (currentlyDark) "light" else "dark"
        api.store.darkModePref = next
        darkModePref = next
    }
}
