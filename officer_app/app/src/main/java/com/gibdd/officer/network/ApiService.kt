package com.gibdd.officer.network

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

interface ApiService {

    // --- Авторизация ---
    @POST("auth/login-json")
    suspend fun login(@Body request: LoginRequest): TokenResponse

    @GET("auth/me")
    suspend fun me(): UserOut

    @POST("auth/fcm-token")
    suspend fun updateFcmToken(@Body request: FcmTokenRequest): UserOut

    // --- Патруль ---
    @POST("patrol/start")
    suspend fun startPatrol(): PatrolOut

    @POST("patrol/stop")
    suspend fun stopPatrol(): PatrolOut

    @GET("patrol/status")
    suspend fun patrolStatus(): PatrolStatus

    // --- Инциденты (просто лента, без статусов и принятия — как в боте) ---
    @GET("incidents")
    suspend fun listIncidents(): List<IncidentOut>

    // --- Бан пользователей ---
    @POST("ban/{id}")
    suspend fun banUser(@Path("id") id: Int): UserOut

    @DELETE("ban/{id}")
    suspend fun unbanUser(@Path("id") id: Int): UserOut

    // --- Администрирование ---
    @GET("admin/users")
    suspend fun listUsers(): List<UserOut>

    @POST("admin/users")
    suspend fun createUser(@Body request: UserCreateRequest): UserOut

    @PATCH("admin/users/{id}/role")
    suspend fun updateRole(@Path("id") id: Int, @Body request: RoleUpdateRequest): UserOut

    @DELETE("admin/users/{id}")
    suspend fun deactivateUser(@Path("id") id: Int): UserOut

    @PATCH("admin/notifications")
    suspend fun toggleNotifications(@Body request: NotificationsUpdateRequest): UserOut
}
