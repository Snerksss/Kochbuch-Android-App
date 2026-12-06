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
data class IngredientCategoryDto(
    val key: String,
    val label: String,
    @SerialName("sort_order") val sortOrder: Int
)

@Serializable
data class IngredientDto(
    val id: String,
    val name: String,
    val category: String = "other",
    @SerialName("is_pantry_staple") val isPantryStaple: Boolean = false,
    @SerialName("is_global") val isGlobal: Boolean = false
)

@Serializable
data class CreateIngredientRequest(
    val name: String,
    val category: String = "other",
    @SerialName("is_pantry_staple") val isPantryStaple: Boolean = false,
    val scope: String = "household"
)

@Serializable
data class UpdateIngredientRequest(
    val name: String? = null,
    val category: String? = null,
    @SerialName("is_pantry_staple") val isPantryStaple: Boolean? = null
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
    @SerialName("last_cooked_at") val lastCookedAt: String? = null,
    @SerialName("cook_count") val cookCount: Int = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = ""
)

@Serializable
data class RecipeIngredientDto(
    val id: String,
    @SerialName("ingredient_id") val ingredientId: String,
    @SerialName("ingredient_name") val ingredientName: String,
    val category: String = "other",
    @SerialName("is_pantry_staple") val isPantryStaple: Boolean = false,
    val amount: Double,
    val unit: String,
    val note: String? = null,
    @SerialName("group_name") val groupName: String? = null,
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
    @SerialName("group_name") val groupName: String? = null,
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
    @SerialName("last_cooked_at") val lastCookedAt: String? = null,
    @SerialName("cook_count") val cookCount: Int = 0,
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
    @SerialName("group_name") val groupName: String? = null,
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
    @SerialName("group_name") val groupName: String? = null,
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
data class ImportedRecipeItemDto(
    val index: Int,
    @SerialName("recipe_id") val recipeId: String,
    val title: String,
    val status: String = "published"
)

@Serializable
data class SkippedDuplicateItemDto(
    val index: Int,
    val title: String,
    val status: String = "published",
    @SerialName("existing_recipe_id") val existingRecipeId: String,
    @SerialName("existing_recipe_title") val existingRecipeTitle: String,
    @SerialName("ingredient_count") val ingredientCount: Int = 0,
    @SerialName("step_count") val stepCount: Int = 0
)

@Serializable
data class ImportResultDto(
    @SerialName("imported_recipes") val importedRecipes: Int = 0,
    @SerialName("skipped_duplicates_count") val skippedDuplicatesCount: Int = 0,
    @SerialName("imported_images") val importedImages: Int = 0,
    @SerialName("created_ingredients") val createdIngredients: Int = 0,
    @SerialName("created_labels") val createdLabels: Int = 0,
    @SerialName("created_equipment") val createdEquipment: Int = 0,
    @SerialName("added_recipes") val addedRecipes: List<ImportedRecipeItemDto> = emptyList(),
    @SerialName("skipped_duplicates") val skippedDuplicates: List<SkippedDuplicateItemDto> = emptyList()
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

data class RecipePageDto(
    val items: List<RecipeSummaryDto>,
    val totalCount: Int,
    val limit: Int,
    val offset: Int,
    val hasMore: Boolean
)

@Serializable
data class RecipeNoteDto(
    val id: String,
    @SerialName("recipe_id") val recipeId: String,
    @SerialName("author_id") val authorId: String? = null,
    @SerialName("author_name") val authorName: String? = null,
    @SerialName("author_avatar_image_id") val authorAvatarImageId: String? = null,
    @SerialName("note_type") val noteType: String,
    val content: String = "",
    @SerialName("cooked_at") val cookedAt: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = ""
)

@Serializable
data class CreateRecipeNoteRequest(
    val content: String = "",
    @SerialName("note_type") val noteType: String = "note",
    @SerialName("cooked_at") val cookedAt: String? = null
)

@Serializable
data class UpdateRecipeNoteRequest(
    val content: String? = null,
    @SerialName("note_type") val noteType: String? = null,
    @SerialName("cooked_at") val cookedAt: String? = null
)

@Serializable
data class ShareLinkDto(
    val id: String,
    @SerialName("recipe_id") val recipeId: String,
    val token: String,
    @SerialName("share_path") val sharePath: String,
    val label: String? = null,
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("revoked_at") val revokedAt: String? = null,
    @SerialName("is_active") val isActive: Boolean = true,
    @SerialName("access_count") val accessCount: Int = 0,
    @SerialName("last_accessed_at") val lastAccessedAt: String? = null,
    @SerialName("created_at") val createdAt: String = ""
)

@Serializable
data class CreateShareLinkRequest(
    @SerialName("duration_preset") val durationPreset: String = "7d",
    @SerialName("expires_at") val expiresAt: String? = null,
    val label: String? = null
)

@Serializable
data class PublicSharedRecipeDto(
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
    val labels: List<LabelDto> = emptyList(),
    val equipment: List<EquipmentDto> = emptyList(),
    val ingredients: List<RecipeIngredientDto> = emptyList(),
    val steps: List<RecipeStepDto> = emptyList(),
    @SerialName("expires_at") val expiresAt: String? = null,
    @SerialName("shared_at") val sharedAt: String = ""
)

@Serializable
data class TrashedHouseholdDto(
    val id: String,
    val name: String,
    val role: String,
    @SerialName("member_count") val memberCount: Int = 0,
    @SerialName("recipe_count") val recipeCount: Int = 0,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("deleted_at") val deletedAt: String = "",
    @SerialName("purge_at") val purgeAt: String = "",
    @SerialName("days_remaining") val daysRemaining: Int = 0
)

@Serializable
data class ShoppingListItemDto(
    val id: String,
    @SerialName("ingredient_id") val ingredientId: String? = null,
    @SerialName("display_name") val displayName: String,
    val category: String = "other",
    @SerialName("category_label") val categoryLabel: String = "Sonstiges",
    @SerialName("is_pantry_staple") val isPantryStaple: Boolean = false,
    val amount: Double? = null,
    val unit: String? = null,
    val note: String? = null,
    @SerialName("is_checked") val isChecked: Boolean = false,
    @SerialName("source_recipe_id") val sourceRecipeId: String? = null,
    @SerialName("source_recipe_title") val sourceRecipeTitle: String? = null,
    @SerialName("created_at") val createdAt: String = "",
    @SerialName("updated_at") val updatedAt: String = ""
)

@Serializable
data class ShoppingListResponseDto(
    val items: List<ShoppingListItemDto> = emptyList(),
    @SerialName("unchecked_count") val uncheckedCount: Int = 0,
    @SerialName("checked_count") val checkedCount: Int = 0
)

@Serializable
data class CreateShoppingListItemRequest(
    @SerialName("ingredient_id") val ingredientId: String? = null,
    @SerialName("custom_name") val customName: String? = null,
    val category: String? = null,
    val amount: Double? = null,
    val unit: String? = null,
    val note: String? = null,
    @SerialName("merge_existing") val mergeExisting: Boolean = true
)

@Serializable
data class UpdateShoppingListItemRequest(
    @SerialName("is_checked") val isChecked: Boolean? = null,
    val amount: Double? = null,
    val unit: String? = null,
    val note: String? = null,
    val category: String? = null,
    @SerialName("custom_name") val customName: String? = null
)

@Serializable
data class AddFromRecipeRequest(
    @SerialName("scale_factor") val scaleFactor: Double = 1.0,
    @SerialName("exclude_pantry_staples") val excludePantryStaples: Boolean = true,
    @SerialName("recipe_ingredient_ids") val recipeIngredientIds: List<String>? = null
)

@Serializable
data class AddFromRecipeResponseDto(
    @SerialName("added_count") val addedCount: Int = 0,
    @SerialName("merged_count") val mergedCount: Int = 0,
    @SerialName("skipped_pantry_count") val skippedPantryCount: Int = 0,
    val items: List<ShoppingListItemDto> = emptyList()
)

@Serializable
data class DeletedCountResponseDto(
    @SerialName("deleted_count") val deletedCount: Int = 0
)
