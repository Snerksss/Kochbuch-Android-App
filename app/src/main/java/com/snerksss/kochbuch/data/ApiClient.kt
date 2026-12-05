package com.snerksss.kochbuch.data

import android.content.Context
import android.net.Uri
import android.util.Log
import coil3.ImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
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

class ApiException(val statusCode: Int, override val message: String) : Exception(message)

class ApiClient(
    private val context: Context,
    val store: SessionStore
) {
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
        .eventListenerFactory {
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

    val imageLoader: ImageLoader = ImageLoader.Builder(context)
        .components {
            add(OkHttpNetworkFetcherFactory(callFactory = { okHttpClient }))
        }
        .build()

    private fun apiUrl(path: String): String = "${store.serverUrl.trimEnd('/')}/api/v1$path"

    fun imageUrl(imageId: String, size: String = "medium"): String =
        "${store.serverUrl.trimEnd('/')}/api/v1/images/$imageId?size=$size"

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
    ): String = withContext(Dispatchers.IO) {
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
        val respText = response.body?.string().orEmpty()
        response.close()

        if (code == 401 && retryOn401 && !url.contains("/auth/login") && !url.contains("/auth/register")) {
            if (tryRefreshToken()) {
                return@withContext executeRaw(method, url, bodyJson, retryOn401 = false)
            }
        }

        if (code !in 200..299) {
            val detail = parseApiErrorDetail(json, respText)
            throw ApiException(code, detail ?: "Fehler ($code)")
        }

        respText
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

    // ---------------- CATALOG ---------------- //

    suspend fun listIngredients(q: String? = null): List<IngredientDto> {
        val urlBuilder = apiUrl("/catalog/ingredients").toHttpUrlOrNull()!!.newBuilder()
        if (!q.isNullOrBlank()) urlBuilder.addQueryParameter("q", q)
        val text = executeRaw("GET", urlBuilder.build().toString())
        return json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(IngredientDto.serializer()), text)
    }

    suspend fun createIngredient(name: String, isPantryStaple: Boolean = false): IngredientDto {
        val body = buildJsonObject {
            put("name", name)
            put("is_pantry_staple", isPantryStaple)
        }.toString()
        val text = executeRaw("POST", apiUrl("/catalog/ingredients"), body)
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

    suspend fun listRecipes(filter: RecipeFilterQuery = RecipeFilterQuery()): List<RecipeSummaryDto> {
        val ub = apiUrl("/recipes").toHttpUrlOrNull()!!.newBuilder()
        ub.addQueryParameter("status", filter.status)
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

        val text = executeRaw("GET", ub.build().toString())
        return json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(RecipeSummaryDto.serializer()), text)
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

    // ---------------- IMAGES ---------------- //

    suspend fun uploadImage(uri: Uri): ImageUploadResponse = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw ApiException(400, "Bild konnte nicht gelesen werden")
        val mime = context.contentResolver.getType(uri) ?: "image/jpeg"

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
            val dir = File(context.cacheDir, "exports").apply { mkdirs() }
            val outFile = File(dir, filename)
            outFile.writeBytes(bytes)
            return outFile
        }
        doDownload(true)
    }

    suspend fun importCookbookZip(uri: Uri): ImportResultDto = withContext(Dispatchers.IO) {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw ApiException(400, "ZIP-Datei konnte nicht gelesen werden")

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
                .url(apiUrl("/cookbook/import/zip"))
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
}
