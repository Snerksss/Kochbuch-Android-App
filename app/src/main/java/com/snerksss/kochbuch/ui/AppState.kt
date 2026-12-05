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
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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
                coroutineScope {
                    val userDeferred = async { api.me() }
                    val householdsDeferred = async { api.listHouseholds() }
                    user = userDeferred.await()
                    applyHouseholds(householdsDeferred.await())
                }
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

    private fun applyHouseholds(list: List<HouseholdDto>) {
        households = list
        val chosen = list.find { it.id == api.store.activeHouseholdId } ?: list.firstOrNull()
        if (chosen != null) {
            api.store.activeHouseholdId = chosen.id
            activeHouseholdId = chosen.id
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
        val lbls = async { api.listLabels() }
        val ings = async { api.listIngredients() }
        val eqs = async { api.listEquipment() }
        labels = lbls.await()
        ingredients = ings.await()
        equipment = eqs.await()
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
