package com.snerksss.kochbuch.data

import android.content.Context
import android.net.Uri
import android.util.Log
import coil3.ImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.snerksss.kochbuch.BuildConfig
import com.snerksss.kochbuch.util.deriveWebBaseUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.Call
import okhttp3.Dns
import okhttp3.EventListener
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

internal fun parseApiErrorDetail(json: Json, respText: String): String? {
    if (respText.isBlank()) return null
    return try {
        val detail = json.parseToJsonElement(respText).jsonObject["detail"] ?: return null
        when (detail) {
            is JsonPrimitive -> detail.contentOrNull?.takeIf { it.isNotBlank() }
            is JsonArray -> detail.mapNotNull { el ->
                (el as? JsonObject)?.get("msg")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }
            }.joinToString(", ").takeIf { it.isNotBlank() }
            else -> null
        }
    } catch (_: Exception) {
        null
    }
}

internal fun buildRecipePage(
    items: List<RecipeSummaryDto>,
    requestedLimit: Int,
    requestedOffset: Int,
    totalCountHeader: String?,
    limitHeader: String?,
    offsetHeader: String?,
    hasMoreHeader: String?
): RecipePageDto {
    val limit = limitHeader?.toIntOrNull()?.takeIf { it > 0 } ?: requestedLimit
    val offset = offsetHeader?.toIntOrNull()?.takeIf { it >= 0 } ?: requestedOffset
    val totalCount = totalCountHeader?.toIntOrNull()?.takeIf { it >= 0 } ?: (offset + items.size)
    val hasMore = when {
        hasMoreHeader.equals("true", ignoreCase = true) -> true
        hasMoreHeader.equals("false", ignoreCase = true) -> false
        else -> (offset + items.size) < totalCount
    }
    return RecipePageDto(
        items = items,
        totalCount = totalCount,
        limit = limit,
        offset = offset,
        hasMore = hasMore
    )
}

class ApiException(val statusCode: Int, override val message: String) : Exception(message)

class ApiClient(
    context: Context,
    val store: SessionStore
) {
    private val appContext: Context = context.applicationContext
    val localCache = LocalCache(appContext)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        explicitNulls = false
    }

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val refreshMutex = Mutex()

    val okHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .dns(object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                val all = Dns.SYSTEM.lookup(hostname)
                // Prefer IPv4 first to avoid slow IPv6 fallback timeouts on mobile/Wi-Fi networks
                return all.sortedBy { if (it is Inet4Address) 0 else 1 }
            }
        })
        .apply {
            if (BuildConfig.DEBUG) {
                eventListenerFactory {
                    object : EventListener() {
                        private var startNs = 0L
                        private fun ms() = (System.nanoTime() - startNs) / 1_000_000

                        override fun callStart(call: Call) {
                            startNs = System.nanoTime()
                            Log.d("KochbuchNet", "START ${call.request().method} ${call.request().url}")
                        }
                        override fun dnsEnd(call: Call, domainName: String, inetAddressList: List<InetAddress>) {
                            Log.d("KochbuchNet", "DNS ${ms()}ms -> $inetAddressList")
                        }
                        override fun connectEnd(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy, protocol: Protocol?) {
                            Log.d("KochbuchNet", "CONNECT ${ms()}ms ($protocol)")
                        }
                        override fun callEnd(call: Call) {
                            Log.d("KochbuchNet", "END ${ms()}ms ${call.request().url}")
                        }
                        override fun callFailed(call: Call, ioe: IOException) {
                            Log.e("KochbuchNet", "FAIL ${ms()}ms ${call.request().url}: ${ioe.message}")
                        }
                    }
                }
            }
        }
        .addInterceptor { chain ->
            val orig = chain.request()
            val builder = orig.newBuilder()
            store.accessToken?.let { token ->
                if (orig.header("Authorization") == null) {
                    builder.header("Authorization", "Bearer $token")
                }
            }
            store.activeHouseholdId?.let { hhId ->
                if (orig.header("X-Household-Id") == null) {
                    builder.header("X-Household-Id", hhId)
                }
            }
            chain.proceed(builder.build())
        }
        .build()

    val publicOkHttpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .dns(object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                val all = Dns.SYSTEM.lookup(hostname)
                return all.sortedBy { if (it is Inet4Address) 0 else 1 }
            }
        })
        .build()

    val imageLoader: ImageLoader = getOrCreateAuthImageLoader(appContext, okHttpClient)

    val publicImageLoader: ImageLoader = getOrCreatePublicImageLoader(appContext, publicOkHttpClient)

    private fun apiUrl(path: String): String = "${store.serverUrl.trimEnd('/')}/api/v1$path"

    fun imageUrl(imageId: String, size: String = "medium"): String =
        "${store.serverUrl.trimEnd('/')}/api/v1/images/$imageId?size=$size"

    fun shareWebUrl(sharePath: String): String =
        "${deriveWebBaseUrl(store.serverUrl).trimEnd('/')}/${sharePath.trimStart('/')}"

    fun publicShareImageUrl(token: String, imageId: String, size: String = "medium"): String =
        "${store.serverUrl.trimEnd('/')}/api/v1/share/$token/images/$imageId?size=$size"

    fun imageCacheKey(imageId: String, size: String): String = "img_${imageId}_$size"

    fun imageRequest(
        imageId: String,
        size: String = "medium",
        placeholderSize: String? = null
    ): ImageRequest {
        val key = imageCacheKey(imageId, size)
        return ImageRequest.Builder(appContext)
            .data(imageUrl(imageId, size))
            .memoryCacheKey(key)
            .diskCacheKey(key)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .crossfade(true)
            .apply {
                if (placeholderSize != null) {
                    placeholderMemoryCacheKey(imageCacheKey(imageId, placeholderSize))
                }
            }
            .build()
    }

    fun publicShareImageRequest(
        token: String,
        imageId: String,
        size: String = "medium",
        placeholderSize: String? = null
    ): ImageRequest {
        val key = "pub_${token}_${imageId}_$size"
        return ImageRequest.Builder(appContext)
            .data(publicShareImageUrl(token, imageId, size))
            .memoryCacheKey(key)
            .diskCacheKey(key)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .networkCachePolicy(CachePolicy.ENABLED)
            .crossfade(true)
            .apply {
                if (placeholderSize != null) {
                    placeholderMemoryCacheKey("pub_${token}_${imageId}_$placeholderSize")
                }
            }
            .build()
    }

    fun prefetchImages(imageIds: Collection<String>, size: String = "medium") {
        imageIds
            .asSequence()
            .filter { it.isNotBlank() }
            .distinct()
            .forEach { id ->
                imageLoader.enqueue(imageRequest(id, size))
            }
    }

    fun totalCacheSizeBytes(): Long =
        dirSizeBytes(File(appContext.cacheDir, "image_cache")) +
            dirSizeBytes(File(appContext.cacheDir, "public_image_cache")) +
            localCache.totalSizeBytes()

    suspend fun clearAllCaches() = withContext(Dispatchers.IO) {
        try {
            imageLoader.memoryCache?.clear()
            imageLoader.diskCache?.clear()
            publicImageLoader.memoryCache?.clear()
            publicImageLoader.diskCache?.clear()
        } catch (_: Exception) {
        }
        localCache.clearAll()
    }

    companion object {
        private val loaderLock = Any()

        @Volatile
        private var sharedAuthLoader: ImageLoader? = null

        @Volatile
        private var sharedPublicLoader: ImageLoader? = null

        private fun getOrCreateAuthImageLoader(appContext: Context, client: OkHttpClient): ImageLoader {
            return sharedAuthLoader ?: synchronized(loaderLock) {
                sharedAuthLoader ?: ImageLoader.Builder(appContext)
                    .components {
                        add(OkHttpNetworkFetcherFactory(callFactory = { client }))
                    }
                    .memoryCache {
                        MemoryCache.Builder()
                            .maxSizePercent(appContext, 0.25)
                            .build()
                    }
                    .diskCache {
                        DiskCache.Builder()
                            .directory(File(appContext.cacheDir, "image_cache"))
                            .maxSizeBytes(150L * 1024 * 1024)
                            .build()
                    }
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .networkCachePolicy(CachePolicy.ENABLED)
                    .crossfade(true)
                    .build()
                    .also { sharedAuthLoader = it }
            }
        }

        private fun getOrCreatePublicImageLoader(appContext: Context, client: OkHttpClient): ImageLoader {
            return sharedPublicLoader ?: synchronized(loaderLock) {
                sharedPublicLoader ?: ImageLoader.Builder(appContext)
                    .components {
                        add(OkHttpNetworkFetcherFactory(callFactory = { client }))
                    }
                    .memoryCache {
                        MemoryCache.Builder()
                            .maxSizePercent(appContext, 0.15)
                            .build()
                    }
                    .diskCache {
                        DiskCache.Builder()
                            .directory(File(appContext.cacheDir, "public_image_cache"))
                            .maxSizeBytes(50L * 1024 * 1024)
                            .build()
                    }
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .networkCachePolicy(CachePolicy.ENABLED)
                    .crossfade(true)
                    .build()
                    .also { sharedPublicLoader = it }
            }
        }
    }

    private suspend fun executePublicGet(url: String): String = withContext(Dispatchers.IO) {
        val req = Request.Builder().url(url).get().build()
        val response = try {
            publicOkHttpClient.newCall(req).execute()
        } catch (e: IOException) {
            throw ApiException(0, "Server nicht erreichbar (${store.serverUrl}): ${e.localizedMessage ?: "Netzwerkfehler"}")
        }
        val code = response.code
        val respText = response.body?.string().orEmpty()
        response.close()
        if (code !in 200..299) {
            val detail = parseApiErrorDetail(json, respText)
            throw ApiException(code, detail ?: "Fehler ($code)")
        }
        respText
    }

    private suspend fun tryRefreshToken(): Boolean = refreshMutex.withLock {
        val rt = store.refreshToken ?: return@withLock false
        val bodyStr = json.encodeToString(RefreshRequest.serializer(), RefreshRequest(rt))
        val req = Request.Builder()
            .url(apiUrl("/auth/refresh"))
            .post(bodyStr.toRequestBody(jsonMediaType))
            .build()

        return@withLock withContext(Dispatchers.IO) {
            try {
                okHttpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        store.clearAuth()
                        return@withContext false
                    }
                    val text = resp.body?.string().orEmpty()
                    val parsed = json.decodeFromString(TokenResponse.serializer(), text)
                    store.accessToken = parsed.accessToken
                    store.refreshToken = parsed.refreshToken
                    true
                }
            } catch (_: Exception) {
                false
            }
        }
    }

    private suspend fun executeRaw(
        method: String,
        url: String,
        bodyJson: String? = null,
        retryOn401: Boolean = true
    ): String = executeRawWithHeaders(method, url, bodyJson, retryOn401).first

    private suspend fun executeRawWithHeaders(
        method: String,
        url: String,
        bodyJson: String? = null,
        retryOn401: Boolean = true
    ): Pair<String, Headers> = withContext(Dispatchers.IO) {
        val reqBuilder = Request.Builder().url(url)
        val reqBody = bodyJson?.toRequestBody(jsonMediaType)
        when (method) {
            "GET" -> reqBuilder.get()
            "POST" -> reqBuilder.post(reqBody ?: "".toRequestBody(jsonMediaType))
            "PUT" -> reqBuilder.put(reqBody ?: "".toRequestBody(jsonMediaType))
            "PATCH" -> reqBuilder.patch(reqBody ?: "".toRequestBody(jsonMediaType))
            "DELETE" -> reqBuilder.delete(reqBody)
        }

        val response = try {
            okHttpClient.newCall(reqBuilder.build()).execute()
        } catch (e: IOException) {
            throw ApiException(0, "Server nicht erreichbar (${store.serverUrl}): ${e.localizedMessage ?: "Netzwerkfehler"}")
        }

        val code = response.code
        val headers = response.headers
        val respText = response.body?.string().orEmpty()
        response.close()

        if (code == 401 && retryOn401 && !url.contains("/auth/login") && !url.contains("/auth/register")) {
            if (tryRefreshToken()) {
                return@withContext executeRawWithHeaders(method, url, bodyJson, retryOn401 = false)
            }
        }

        if (code !in 200..299) {
            val detail = parseApiErrorDetail(json, respText)
            throw ApiException(code, detail ?: "Fehler ($code)")
        }

        respText to headers
    }

    // ---------------- AUTH & PROFILE ---------------- //

    suspend fun login(email: String, password: String): TokenResponse {
        val body = json.encodeToString(LoginRequest.serializer(), LoginRequest(email, password))
        val text = executeRaw("POST", apiUrl("/auth/login"), body, retryOn401 = false)
        val res = json.decodeFromString(TokenResponse.serializer(), text)
        store.accessToken = res.accessToken
        store.refreshToken = res.refreshToken
        return res
    }

    suspend fun validateRegistrationKey(registrationKey: String): ValidateRegistrationKeyResponse {
        val body = json.encodeToString(
            ValidateRegistrationKeyRequest.serializer(),
            ValidateRegistrationKeyRequest(registrationKey)
        )
        val text = executeRaw("POST", apiUrl("/auth/register/validate-key"), body, retryOn401 = false)
        return json.decodeFromString(ValidateRegistrationKeyResponse.serializer(), text)
    }

    suspend fun register(
        registrationToken: String,
        email: String,
        password: String,
        displayName: String,
        householdName: String?
    ): TokenResponse {
        val body = json.encodeToString(
            RegisterRequest.serializer(),
            RegisterRequest(registrationToken, email, password, displayName, householdName?.ifBlank { null })
        )
        val text = executeRaw("POST", apiUrl("/auth/register"), body, retryOn401 = false)
        val res = json.decodeFromString(TokenResponse.serializer(), text)
        store.accessToken = res.accessToken
        store.refreshToken = res.refreshToken
        return res
    }

    suspend fun getRegistrationKey(): RegistrationKeyInfo {
        val text = executeRaw("GET", apiUrl("/auth/registration-key"))
        return json.decodeFromString(RegistrationKeyInfo.serializer(), text)
    }

    suspend fun regenerateRegistrationKey(): RegistrationKeyInfo {
        val text = executeRaw("POST", apiUrl("/auth/registration-key/regenerate"))
        return json.decodeFromString(RegistrationKeyInfo.serializer(), text)
    }

    suspend fun me(): UserDto {
        val text = executeRaw("GET", apiUrl("/auth/me"))
        return json.decodeFromString(UserDto.serializer(), text)
    }

    suspend fun updateProfile(
        displayName: String? = null,
        email: String? = null,
        avatarImageId: String? = null,
        includeAvatarNull: Boolean = false,
        currentPassword: String? = null
    ): UserDto {
        val obj = buildJsonObject {
            displayName?.let { put("display_name", it) }
            email?.let { put("email", it) }
            if (includeAvatarNull) {
                put("avatar_image_id", avatarImageId)
            } else if (avatarImageId != null) {
                put("avatar_image_id", avatarImageId)
            }
            currentPassword?.let { put("current_password", it) }
        }
        val text = executeRaw("PATCH", apiUrl("/auth/me"), obj.toString())
        return json.decodeFromString(UserDto.serializer(), text)
    }

    suspend fun changePassword(
        currentPassword: String,
        newPassword: String,
        logoutOtherSessions: Boolean
    ) {
        val body = json.encodeToString(
            PasswordChangeRequest.serializer(),
            PasswordChangeRequest(currentPassword, newPassword, logoutOtherSessions)
        )
        executeRaw("PUT", apiUrl("/auth/me/password"), body)
    }

    suspend fun logout() {
        try {
            executeRaw("POST", apiUrl("/auth/logout"))
        } catch (_: Exception) {
        } finally {
            store.clearAuth()
        }
    }

    suspend fun logoutAll() {
        try {
            executeRaw("POST", apiUrl("/auth/logout-all"))
        } catch (_: Exception) {
        } finally {
            store.clearAuth()
        }
    }

    // ---------------- HOUSEHOLDS ---------------- //

    suspend fun listHouseholds(): List<HouseholdDto> {
        val text = executeRaw("GET", apiUrl("/households"))
        return json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(HouseholdDto.serializer()), text)
    }

    suspend fun createHousehold(name: String): HouseholdDto {
        val body = buildJsonObject { put("name", name) }.toString()
        val text = executeRaw("POST", apiUrl("/households"), body)
        return json.decodeFromString(HouseholdDto.serializer(), text)
    }

    suspend fun listMembers(householdId: String): List<HouseholdMemberDto> {
        val text = executeRaw("GET", apiUrl("/households/$householdId/members"))
        return json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(HouseholdMemberDto.serializer()), text)
    }

    suspend fun createInvite(householdId: String): InviteResponse {
        val text = executeRaw("POST", apiUrl("/households/$householdId/invites"))
        return json.decodeFromString(InviteResponse.serializer(), text)
    }

    suspend fun joinHousehold(inviteCode: String): HouseholdDto {
        val body = buildJsonObject { put("invite_code", inviteCode) }.toString()
        val text = executeRaw("POST", apiUrl("/households/join"), body)
        return json.decodeFromString(HouseholdDto.serializer(), text)
    }

    suspend fun removeMember(householdId: String, userId: String) {
        executeRaw("DELETE", apiUrl("/households/$householdId/members/$userId"))
    }

    suspend fun listTrashedHouseholds(): List<TrashedHouseholdDto> {
        val text = executeRaw("GET", apiUrl("/households/trash"))
        return json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(TrashedHouseholdDto.serializer()), text)
    }

    suspend fun trashHousehold(householdId: String): TrashedHouseholdDto {
        val text = executeRaw("DELETE", apiUrl("/households/$householdId"))
        return json.decodeFromString(TrashedHouseholdDto.serializer(), text)
    }

    suspend fun restoreHousehold(householdId: String): HouseholdDto {
        val text = executeRaw("POST", apiUrl("/households/$householdId/restore"))
        return json.decodeFromString(HouseholdDto.serializer(), text)
    }

    suspend fun permanentlyDeleteHousehold(householdId: String) {
        executeRaw("DELETE", apiUrl("/households/$householdId/permanent"))
    }

    // ---------------- CATALOG ---------------- //

    suspend fun listIngredientCategories(): List<IngredientCategoryDto> {
        val text = executeRaw("GET", apiUrl("/catalog/ingredient-categories"))
        return json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(IngredientCategoryDto.serializer()), text)
    }

    suspend fun listIngredients(q: String? = null, category: String? = null): List<IngredientDto> {
        val urlBuilder = apiUrl("/catalog/ingredients").toHttpUrlOrNull()!!.newBuilder()
        if (!q.isNullOrBlank()) urlBuilder.addQueryParameter("q", q)
        if (!category.isNullOrBlank()) urlBuilder.addQueryParameter("category", category)
        val text = executeRaw("GET", urlBuilder.build().toString())
        return json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(IngredientDto.serializer()), text)
    }

    suspend fun createIngredient(
        name: String,
        category: String = "other",
        isPantryStaple: Boolean = false,
        scope: String = "household"
    ): IngredientDto {
        val body = json.encodeToString(
            CreateIngredientRequest.serializer(),
            CreateIngredientRequest(
                name = name,
                category = category,
                isPantryStaple = isPantryStaple,
                scope = scope
            )
        )
        val text = executeRaw("POST", apiUrl("/catalog/ingredients"), body)
        return json.decodeFromString(IngredientDto.serializer(), text)
    }

    suspend fun updateIngredient(ingredientId: String, request: UpdateIngredientRequest): IngredientDto {
        val body = json.encodeToString(UpdateIngredientRequest.serializer(), request)
        val text = executeRaw("PATCH", apiUrl("/catalog/ingredients/$ingredientId"), body)
        return json.decodeFromString(IngredientDto.serializer(), text)
    }

    suspend fun listLabels(): List<LabelDto> {
        val text = executeRaw("GET", apiUrl("/catalog/labels"))
        return json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(LabelDto.serializer()), text)
    }

    suspend fun createLabel(name: String, color: String): LabelDto {
        val body = buildJsonObject {
            put("name", name)
            put("color", color)
        }.toString()
        val text = executeRaw("POST", apiUrl("/catalog/labels"), body)
        return json.decodeFromString(LabelDto.serializer(), text)
    }

    suspend fun listEquipment(): List<EquipmentDto> {
        val text = executeRaw("GET", apiUrl("/catalog/equipment"))
        return json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(EquipmentDto.serializer()), text)
    }

    suspend fun createEquipment(name: String): EquipmentDto {
        val body = buildJsonObject { put("name", name) }.toString()
        val text = executeRaw("POST", apiUrl("/catalog/equipment"), body)
        return json.decodeFromString(EquipmentDto.serializer(), text)
    }

    // ---------------- RECIPES ---------------- //

    suspend fun listRecipes(filter: RecipeFilterQuery = RecipeFilterQuery()): List<RecipeSummaryDto> =
        listRecipesPage(filter = filter, limit = 50, offset = 0).items

    suspend fun listRecipesPage(
        filter: RecipeFilterQuery = RecipeFilterQuery(),
        limit: Int = 24,
        offset: Int = 0
    ): RecipePageDto {
        val safeLimit = limit.coerceIn(1, 200)
        val safeOffset = offset.coerceAtLeast(0)
        val ub = apiUrl("/recipes").toHttpUrlOrNull()!!.newBuilder()
        ub.addQueryParameter("status", filter.status)
        ub.addQueryParameter("limit", safeLimit.toString())
        ub.addQueryParameter("offset", safeOffset.toString())
        if (filter.q.isNotBlank()) ub.addQueryParameter("q", filter.q.trim())
        filter.labelIds.forEach { ub.addQueryParameter("label_ids", it) }
        filter.equipmentIds.forEach { ub.addQueryParameter("equipment_ids", it) }
        if (filter.ingredientIds.isNotEmpty()) {
            filter.ingredientIds.forEach { ub.addQueryParameter("ingredient_ids", it) }
            ub.addQueryParameter("ingredient_mode", filter.ingredientMode)
            if (filter.ingredientMode == "whitelist" && filter.ignorePantryStaples) {
                ub.addQueryParameter("ignore_pantry_staples", "true")
            }
        }
        filter.difficulty?.takeIf { it.isNotBlank() }?.let { ub.addQueryParameter("difficulty", it) }
        filter.maxTime?.takeIf { it > 0 }?.let { ub.addQueryParameter("max_time", it.toString()) }

        val (text, headers) = executeRawWithHeaders("GET", ub.build().toString())
        val items = json.decodeFromString(
            kotlinx.serialization.builtins.ListSerializer(RecipeSummaryDto.serializer()),
            text
        )
        return buildRecipePage(
            items = items,
            requestedLimit = safeLimit,
            requestedOffset = safeOffset,
            totalCountHeader = headers["X-Total-Count"],
            limitHeader = headers["X-Limit"],
            offsetHeader = headers["X-Offset"],
            hasMoreHeader = headers["X-Has-More"]
        )
    }

    suspend fun getRecipe(id: String): RecipeDetailDto {
        val text = executeRaw("GET", apiUrl("/recipes/$id"))
        return json.decodeFromString(RecipeDetailDto.serializer(), text)
    }

    suspend fun createRecipe(payload: RecipePayloadDto): RecipeDetailDto {
        val body = json.encodeToString(RecipePayloadDto.serializer(), payload)
        val text = executeRaw("POST", apiUrl("/recipes"), body)
        return json.decodeFromString(RecipeDetailDto.serializer(), text)
    }

    suspend fun updateRecipe(id: String, payload: RecipePayloadDto): RecipeDetailDto {
        val body = json.encodeToString(RecipePayloadDto.serializer(), payload)
        val text = executeRaw("PUT", apiUrl("/recipes/$id"), body)
        return json.decodeFromString(RecipeDetailDto.serializer(), text)
    }

    suspend fun deleteRecipe(id: String) {
        executeRaw("DELETE", apiUrl("/recipes/$id"))
    }

    suspend fun rateRecipe(id: String, rating: Int): RatingResponse {
        val body = buildJsonObject { put("rating", rating) }.toString()
        val text = executeRaw("PUT", apiUrl("/recipes/$id/rating"), body)
        return json.decodeFromString(RatingResponse.serializer(), text)
    }

    // ---------------- RECIPE NOTES & COOK LOG ---------------- //

    suspend fun listRecipeNotes(recipeId: String): List<RecipeNoteDto> {
        val text = executeRaw("GET", apiUrl("/recipes/$recipeId/notes"))
        return json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(RecipeNoteDto.serializer()), text)
    }

    suspend fun createRecipeNote(recipeId: String, request: CreateRecipeNoteRequest): RecipeNoteDto {
        val body = json.encodeToString(CreateRecipeNoteRequest.serializer(), request)
        val text = executeRaw("POST", apiUrl("/recipes/$recipeId/notes"), body)
        return json.decodeFromString(RecipeNoteDto.serializer(), text)
    }

    suspend fun updateRecipeNote(
        recipeId: String,
        noteId: String,
        request: UpdateRecipeNoteRequest
    ): RecipeNoteDto {
        val body = json.encodeToString(UpdateRecipeNoteRequest.serializer(), request)
        val text = executeRaw("PATCH", apiUrl("/recipes/$recipeId/notes/$noteId"), body)
        return json.decodeFromString(RecipeNoteDto.serializer(), text)
    }

    suspend fun deleteRecipeNote(recipeId: String, noteId: String) {
        executeRaw("DELETE", apiUrl("/recipes/$recipeId/notes/$noteId"))
    }

    // ---------------- PUBLIC SHARE LINKS ---------------- //

    suspend fun listShareLinks(recipeId: String): List<ShareLinkDto> {
        val text = executeRaw("GET", apiUrl("/recipes/$recipeId/shares"))
        return json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(ShareLinkDto.serializer()), text)
    }

    suspend fun createShareLink(recipeId: String, request: CreateShareLinkRequest): ShareLinkDto {
        val body = json.encodeToString(CreateShareLinkRequest.serializer(), request)
        val text = executeRaw("POST", apiUrl("/recipes/$recipeId/shares"), body)
        return json.decodeFromString(ShareLinkDto.serializer(), text)
    }

    suspend fun revokeShareLink(recipeId: String, shareId: String): ShareLinkDto {
        val text = executeRaw("POST", apiUrl("/recipes/$recipeId/shares/$shareId/revoke"))
        return json.decodeFromString(ShareLinkDto.serializer(), text)
    }

    suspend fun deleteShareLink(recipeId: String, shareId: String) {
        executeRaw("DELETE", apiUrl("/recipes/$recipeId/shares/$shareId"))
    }

    suspend fun getPublicSharedRecipe(token: String): PublicSharedRecipeDto {
        val text = executePublicGet(apiUrl("/share/$token"))
        return json.decodeFromString(PublicSharedRecipeDto.serializer(), text)
    }

    // ---------------- SHOPPING LIST ---------------- //

    suspend fun getShoppingList(): ShoppingListResponseDto {
        val text = executeRaw("GET", apiUrl("/shopping-list"))
        return json.decodeFromString(ShoppingListResponseDto.serializer(), text)
    }

    suspend fun addShoppingListItem(request: CreateShoppingListItemRequest): ShoppingListItemDto {
        val body = json.encodeToString(CreateShoppingListItemRequest.serializer(), request)
        val text = executeRaw("POST", apiUrl("/shopping-list/items"), body)
        return json.decodeFromString(ShoppingListItemDto.serializer(), text)
    }

    suspend fun addRecipeToShoppingList(
        recipeId: String,
        request: AddFromRecipeRequest
    ): AddFromRecipeResponseDto {
        val body = json.encodeToString(AddFromRecipeRequest.serializer(), request)
        val text = executeRaw("POST", apiUrl("/shopping-list/from-recipe/$recipeId"), body)
        return json.decodeFromString(AddFromRecipeResponseDto.serializer(), text)
    }

    suspend fun updateShoppingListItem(
        itemId: String,
        request: UpdateShoppingListItemRequest
    ): ShoppingListItemDto {
        val body = json.encodeToString(UpdateShoppingListItemRequest.serializer(), request)
        val text = executeRaw("PATCH", apiUrl("/shopping-list/items/$itemId"), body)
        return json.decodeFromString(ShoppingListItemDto.serializer(), text)
    }

    suspend fun deleteShoppingListItem(itemId: String) {
        executeRaw("DELETE", apiUrl("/shopping-list/items/$itemId"))
    }

    suspend fun deleteCheckedShoppingItems(): DeletedCountResponseDto {
        val text = executeRaw("DELETE", apiUrl("/shopping-list/checked"))
        return json.decodeFromString(DeletedCountResponseDto.serializer(), text)
    }

    suspend fun clearShoppingList(): DeletedCountResponseDto {
        val text = executeRaw("DELETE", apiUrl("/shopping-list"))
        return json.decodeFromString(DeletedCountResponseDto.serializer(), text)
    }

    // ---------------- IMAGES ---------------- //

    suspend fun uploadImage(uri: Uri): ImageUploadResponse = withContext(Dispatchers.IO) {
        val bytes = appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw ApiException(400, "Bild konnte nicht gelesen werden")
        val mime = appContext.contentResolver.getType(uri) ?: "image/jpeg"

        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "file",
                "photo.jpg",
                bytes.toRequestBody(mime.toMediaType())
            )
            .build()

        suspend fun doUpload(retryOn401: Boolean): ImageUploadResponse {
            val req = Request.Builder()
                .url(apiUrl("/images"))
                .post(multipart)
                .build()
            val resp = try {
                okHttpClient.newCall(req).execute()
            } catch (e: IOException) {
                throw ApiException(0, "Upload fehlgeschlagen: ${e.localizedMessage}")
            }
            val code = resp.code
            val text = resp.body?.string().orEmpty()
            resp.close()

            if (code == 401 && retryOn401 && tryRefreshToken()) {
                return doUpload(false)
            }
            if (code !in 200..299) {
                throw ApiException(code, "Bild-Upload fehlgeschlagen ($code)")
            }
            return json.decodeFromString(ImageUploadResponse.serializer(), text)
        }

        doUpload(true)
    }

    // ---------------- EXPORT & BULK IMPORT ---------------- //

    suspend fun downloadCookbookExport(type: String): File = withContext(Dispatchers.IO) {
        suspend fun doDownload(retryOn401: Boolean): File {
            val req = Request.Builder()
                .url(apiUrl("/cookbook/export/$type"))
                .get()
                .build()
            val resp = try {
                okHttpClient.newCall(req).execute()
            } catch (e: IOException) {
                throw ApiException(0, "Export fehlgeschlagen: ${e.localizedMessage}")
            }
            val code = resp.code
            val bytes = resp.body?.bytes()
            val cd = resp.header("Content-Disposition").orEmpty()
            resp.close()

            if (code == 401 && retryOn401 && tryRefreshToken()) {
                return doDownload(false)
            }
            if (code !in 200..299 || bytes == null) {
                throw ApiException(code, "Export fehlgeschlagen ($code)")
            }

            val filename = Regex("filename=\"([^\"]+)\"").find(cd)?.groupValues?.getOrNull(1)
                ?: "kochbuch.$type"
            val dir = File(appContext.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(dir, filename)
            outFile.writeBytes(bytes)
            return outFile
        }
        doDownload(true)
    }

    suspend fun readUriBytes(uri: Uri): ByteArray = withContext(Dispatchers.IO) {
        appContext.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw ApiException(400, "ZIP-Datei konnte nicht gelesen werden")
    }

    suspend fun importCookbookZip(
        uri: Uri,
        onlyIndices: List<Int>? = null,
        allowDuplicates: Boolean = false
    ): ImportResultDto {
        val bytes = readUriBytes(uri)
        return importCookbookZipBytes(bytes, onlyIndices, allowDuplicates)
    }

    suspend fun importCookbookZipBytes(
        bytes: ByteArray,
        onlyIndices: List<Int>? = null,
        allowDuplicates: Boolean = false
    ): ImportResultDto = withContext(Dispatchers.IO) {
        val urlBuilder = apiUrl("/cookbook/import/zip").toHttpUrlOrNull()!!.newBuilder()
        onlyIndices?.forEach { idx ->
            urlBuilder.addQueryParameter("only_indices", idx.toString())
        }
        if (allowDuplicates) {
            urlBuilder.addQueryParameter("allow_duplicates", "true")
        }
        val targetUrl = urlBuilder.build().toString()

        val multipart = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "file",
                "backup.zip",
                bytes.toRequestBody("application/zip".toMediaType())
            )
            .build()

        suspend fun doImport(retryOn401: Boolean): ImportResultDto {
            val req = Request.Builder()
                .url(targetUrl)
                .post(multipart)
                .build()
            val resp = try {
                okHttpClient.newCall(req).execute()
            } catch (e: IOException) {
                throw ApiException(0, "Import fehlgeschlagen: ${e.localizedMessage}")
            }
            val code = resp.code
            val text = resp.body?.string().orEmpty()
            resp.close()

            if (code == 401 && retryOn401 && tryRefreshToken()) {
                return doImport(false)
            }
            if (code !in 200..299) {
                val detail = parseApiErrorDetail(json, text)
                throw ApiException(code, detail ?: "Bulk-Import fehlgeschlagen ($code)")
            }
            return json.decodeFromString(ImportResultDto.serializer(), text)
        }
        doImport(true)
    }

    suspend fun downloadAgentGuide(includeCatalog: Boolean = true): File = withContext(Dispatchers.IO) {
        val url = apiUrl("/cookbook/agent-guide.md")
            .toHttpUrlOrNull()!!
            .newBuilder()
            .addQueryParameter("include_catalog", includeCatalog.toString())
            .addQueryParameter("download", "false")
            .build()
            .toString()

        suspend fun doDownload(retryOn401: Boolean): File {
            val req = Request.Builder().url(url).get().build()
            val resp = try {
                okHttpClient.newCall(req).execute()
            } catch (e: IOException) {
                throw ApiException(0, "Download fehlgeschlagen: ${e.localizedMessage}")
            }
            val code = resp.code
            val bytes = resp.body?.bytes()
            resp.close()

            if (code == 401 && retryOn401 && tryRefreshToken()) {
                return doDownload(false)
            }
            if (code !in 200..299 || bytes == null) {
                throw ApiException(code, "Agent-Anleitung konnte nicht geladen werden ($code)")
            }

            val dir = File(appContext.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(dir, "kochbuch-agent-guide.md")
            outFile.writeBytes(bytes)
            return outFile
        }
        doDownload(true)
    }
}
