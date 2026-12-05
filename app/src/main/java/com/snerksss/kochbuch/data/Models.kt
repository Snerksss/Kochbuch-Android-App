package com.snerksss.kochbuch.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UserDto(
    val id: String,
    val email: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("avatar_image_id") val avatarImageId: String? = null,
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class TokenResponse(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    @SerialName("token_type") val tokenType: String = "bearer",
    val user: UserDto
)

@Serializable
data class ValidateRegistrationKeyRequest(
    @SerialName("registration_key") val registrationKey: String
)

@Serializable
data class ValidateRegistrationKeyResponse(
    @SerialName("registration_token") val registrationToken: String,
    @SerialName("expires_at") val expiresAt: String
)

@Serializable
data class RegistrationKeyInfo(
    @SerialName("registration_key") val registrationKey: String,
    @SerialName("created_at") val createdAt: String,
    @SerialName("used_count") val usedCount: Int
)

@Serializable
data class RegisterRequest(
    @SerialName("registration_token") val registrationToken: String,
    val email: String,
    val password: String,
    @SerialName("display_name") val displayName: String,
    @SerialName("household_name") val householdName: String? = null
)

@Serializable
data class LoginRequest(
    val email: String,
    val password: String
)

@Serializable
data class RefreshRequest(
    @SerialName("refresh_token") val refreshToken: String
)

@Serializable
data class UserProfileUpdateRequest(
    @SerialName("display_name") val displayName: String? = null,
    val email: String? = null,
    @SerialName("avatar_image_id") val avatarImageId: String? = null,
    @SerialName("current_password") val currentPassword: String? = null
)

@Serializable
data class PasswordChangeRequest(
    @SerialName("current_password") val currentPassword: String,
    @SerialName("new_password") val newPassword: String,
    @SerialName("logout_other_sessions") val logoutOtherSessions: Boolean = false
)

@Serializable
data class HouseholdDto(
    val id: String,
    val name: String,
    val role: String,
    @SerialName("member_count") val memberCount: Int,
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class HouseholdMemberDto(
    @SerialName("user_id") val userId: String,
    @SerialName("display_name") val displayName: String,
    val email: String,
    @SerialName("avatar_image_id") val avatarImageId: String? = null,
    val role: String,
    @SerialName("joined_at") val joinedAt: String = ""
)

@Serializable
data class InviteResponse(
    @SerialName("invite_code") val inviteCode: String,
    @SerialName("expires_at") val expiresAt: String
)

@Serializable
data class IngredientDto(
    val id: String,
    val name: String,
    @SerialName("is_pantry_staple") val isPantryStaple: Boolean = false,
    @SerialName("is_global") val isGlobal: Boolean = false
)

@Serializable
data class LabelDto(
    val id: String,
    val name: String,
    val color: String = "#d97706",
    @SerialName("is_default") val isDefault: Boolean = false
)

@Serializable
data class EquipmentDto(
    val id: String,
    val name: String,
    @SerialName("is_default") val isDefault: Boolean = false
)

@Serializable
data class RecipeSummaryDto(
    val id: String,
    @SerialName("household_id") val householdId: String,
    val status: String,
    val title: String,
    val description: String? = null,
    @SerialName("cover_image_id") val coverImageId: String? = null,
    @SerialName("yield_type") val yieldType: String = "servings",
    @SerialName("yield_value") val yieldValue: Double = 4.0,
    @SerialName("yield_unit") val yieldUnit: String = "Personen",
    val difficulty: String = "medium",
    @SerialName("time_mode") val timeMode: String = "manual",
    @SerialName("total_time_minutes") val totalTimeMinutes: Int? = null,
    @SerialName("average_rating") val averageRating: Double? = null,
    @SerialName("rating_count") val ratingCount: Int = 0,
    @SerialName("my_rating") val myRating: Int? = null,
    val labels: List<LabelDto> = emptyList(),
    val equipment: List<EquipmentDto> = emptyList(),
    @SerialName("ingredient_count") val ingredientCount: Int = 0,
    @SerialName("step_count") val stepCount: Int = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = ""
)

@Serializable
data class RecipeIngredientDto(
    val id: String,
    @SerialName("ingredient_id") val ingredientId: String,
    @SerialName("ingredient_name") val ingredientName: String,
    @SerialName("is_pantry_staple") val isPantryStaple: Boolean = false,
    val amount: Double,
    val unit: String,
    val note: String? = null,
    @SerialName("sort_order") val sortOrder: Int = 0
)

@Serializable
data class RecipeStepIngredientDto(
    val id: String,
    @SerialName("recipe_ingredient_id") val recipeIngredientId: String,
    @SerialName("ingredient_id") val ingredientId: String,
    @SerialName("ingredient_name") val ingredientName: String,
    val unit: String,
    @SerialName("base_ingredient_amount") val baseIngredientAmount: Double,
    @SerialName("allocation_mode") val allocationMode: String,
    @SerialName("allocation_value") val allocationValue: Double,
    @SerialName("resolved_amount") val resolvedAmount: Double,
    @SerialName("placeholder_key") val placeholderKey: String
)

@Serializable
data class RecipeStepDto(
    val id: String,
    @SerialName("step_number") val stepNumber: Int,
    val title: String? = null,
    val instruction: String = "",
    @SerialName("duration_minutes") val durationMinutes: Int? = null,
    @SerialName("duration_type") val durationType: String = "active",
    @SerialName("step_ingredients") val stepIngredients: List<RecipeStepIngredientDto> = emptyList(),
    @SerialName("image_ids") val imageIds: List<String> = emptyList()
)

@Serializable
data class RecipeDetailDto(
    val id: String,
    @SerialName("household_id") val householdId: String,
    val status: String,
    val title: String,
    val description: String? = null,
    @SerialName("cover_image_id") val coverImageId: String? = null,
    @SerialName("yield_type") val yieldType: String = "servings",
    @SerialName("yield_value") val yieldValue: Double = 4.0,
    @SerialName("yield_unit") val yieldUnit: String = "Personen",
    val difficulty: String = "medium",
    @SerialName("time_mode") val timeMode: String = "manual",
    @SerialName("prep_time_minutes") val prepTimeMinutes: Int? = null,
    @SerialName("cook_time_minutes") val cookTimeMinutes: Int? = null,
    @SerialName("total_time_minutes") val totalTimeMinutes: Int? = null,
    @SerialName("average_rating") val averageRating: Double? = null,
    @SerialName("rating_count") val ratingCount: Int = 0,
    @SerialName("my_rating") val myRating: Int? = null,
    val labels: List<LabelDto> = emptyList(),
    val equipment: List<EquipmentDto> = emptyList(),
    @SerialName("ingredient_count") val ingredientCount: Int = 0,
    @SerialName("step_count") val stepCount: Int = 0,
    val ingredients: List<RecipeIngredientDto> = emptyList(),
    val steps: List<RecipeStepDto> = emptyList(),
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = ""
)

@Serializable
data class RecipeIngredientInputDto(
    @SerialName("client_id") val clientId: String? = null,
    @SerialName("ingredient_id") val ingredientId: String,
    val amount: Double,
    val unit: String,
    val note: String? = null,
    @SerialName("sort_order") val sortOrder: Int = 0
)

@Serializable
data class RecipeStepIngredientInputDto(
    @SerialName("recipe_ingredient_ref") val recipeIngredientRef: String,
    @SerialName("allocation_mode") val allocationMode: String = "percent",
    @SerialName("allocation_value") val allocationValue: Double,
    @SerialName("placeholder_key") val placeholderKey: String
)

@Serializable
data class RecipeStepInputDto(
    @SerialName("step_number") val stepNumber: Int,
    val title: String? = null,
    val instruction: String = "",
    @SerialName("duration_minutes") val durationMinutes: Int? = null,
    @SerialName("duration_type") val durationType: String = "active",
    @SerialName("step_ingredients") val stepIngredients: List<RecipeStepIngredientInputDto> = emptyList(),
    @SerialName("image_ids") val imageIds: List<String> = emptyList()
)

@Serializable
data class RecipePayloadDto(
    val title: String,
    val description: String? = null,
    val status: String = "draft",
    @SerialName("cover_image_id") val coverImageId: String? = null,
    @SerialName("yield_type") val yieldType: String = "servings",
    @SerialName("yield_value") val yieldValue: Double = 4.0,
    @SerialName("yield_unit") val yieldUnit: String = "Personen",
    val difficulty: String = "medium",
    @SerialName("time_mode") val timeMode: String = "auto",
    @SerialName("total_time_minutes") val totalTimeMinutes: Int? = null,
    @SerialName("label_ids") val labelIds: List<String> = emptyList(),
    @SerialName("equipment_ids") val equipmentIds: List<String> = emptyList(),
    val ingredients: List<RecipeIngredientInputDto> = emptyList(),
    val steps: List<RecipeStepInputDto> = emptyList()
)

@Serializable
data class RatingResponse(
    @SerialName("recipe_id") val recipeId: String,
    @SerialName("my_rating") val myRating: Int,
    @SerialName("average_rating") val averageRating: Double,
    @SerialName("rating_count") val ratingCount: Int
)

@Serializable
data class ImageUploadResponse(
    val id: String,
    val width: Int,
    val height: Int,
    @SerialName("mime_type") val mimeType: String
)

@Serializable
data class ImportResultDto(
    @SerialName("imported_recipes") val importedRecipes: Int,
    @SerialName("imported_images") val importedImages: Int,
    @SerialName("created_ingredients") val createdIngredients: Int,
    @SerialName("created_labels") val createdLabels: Int,
    @SerialName("created_equipment") val createdEquipment: Int
)

@Serializable
data class ApiErrorBody(
    val detail: String? = null
)

data class RecipeFilterQuery(
    val q: String = "",
    val status: String = "published",
    val labelIds: List<String> = emptyList(),
    val ingredientIds: List<String> = emptyList(),
    val ingredientMode: String = "mix",
    val ignorePantryStaples: Boolean = true,
    val equipmentIds: List<String> = emptyList(),
    val difficulty: String? = null,
    val maxTime: Int? = null
)
