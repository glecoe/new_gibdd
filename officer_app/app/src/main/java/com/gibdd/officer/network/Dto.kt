package com.gibdd.officer.network

import com.google.gson.annotations.SerializedName

data class UserOut(
    val id: Int,
    val phone: String?,
    @SerializedName("full_name") val fullName: String?,
    val role: String,
    @SerializedName("notifications_enabled") val notificationsEnabled: Boolean,
    @SerializedName("is_active") val isActive: Boolean,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("is_ban") val isBan: Boolean = false,
    @SerializedName("ban_until") val banUntil: String? = null,
    @SerializedName("created_by_id") val createdById: Int? = null,
    @SerializedName("created_by_name") val createdByName: String? = null,
)

data class TokenResponse(
    @SerializedName("access_token") val accessToken: String,
    @SerializedName("token_type") val tokenType: String,
    val user: UserOut,
)

data class MediaOut(
    val id: Int,
    val filename: String,
    @SerializedName("media_type") val mediaType: String?,
    val url: String,
)

data class IncidentOut(
    val id: Int,
    @SerializedName("author_id") val authorId: Int,
    val description: String?,
    val latitude: Double?,
    val longitude: Double?,
    @SerializedName("created_at") val createdAt: String,
    val media: List<MediaOut> = emptyList(),
)

// --- Вход по штрих-коду ---
data class StaffEnrollRequest(
    val code: String,
    @SerializedName("device_id") val deviceId: String,
    @SerializedName("full_name") val fullName: String? = null,
)

data class StaffDeviceLoginRequest(
    @SerializedName("device_id") val deviceId: String,
)

// --- Штрих-коды активации ---
data class EnrollmentCreateRequest(val role: String)

data class EnrollmentOut(
    val id: Int,
    val code: String,
    val role: String,
    @SerializedName("created_by_id") val createdById: Int?,
    @SerializedName("created_by_name") val createdByName: String?,
    @SerializedName("created_at") val createdAt: String,
    @SerializedName("expires_at") val expiresAt: String?,
    val used: Boolean,
    @SerializedName("used_by_id") val usedById: Int?,
    @SerializedName("used_by_name") val usedByName: String?,
    @SerializedName("used_at") val usedAt: String?,
)

// --- Прочее ---
data class RoleUpdateRequest(val role: String)
data class NotificationsUpdateRequest(val enabled: Boolean)
data class FcmTokenRequest(@SerializedName("fcm_token") val fcmToken: String)
