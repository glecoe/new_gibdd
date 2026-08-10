package com.gibdd.officer.network

import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Path

interface ApiService {

    // --- Авторизация по штрих-коду / устройству ---
    @POST("auth/enroll")
    suspend fun enroll(@Body request: StaffEnrollRequest): TokenResponse

    @POST("auth/staff-login")
    suspend fun staffLogin(@Body request: StaffDeviceLoginRequest): TokenResponse

    @GET("auth/me")
    suspend fun me(): UserOut

    @POST("auth/fcm-token")
    suspend fun updateFcmToken(@Body request: FcmTokenRequest): UserOut

    // --- Лента обращений ---
    @GET("incidents")
    suspend fun listIncidents(): List<IncidentOut>

    // --- Бан ---
    @POST("ban/{id}")
    suspend fun banUser(@Path("id") id: Int): UserOut

    @DELETE("ban/{id}")
    suspend fun unbanUser(@Path("id") id: Int): UserOut

    // --- Сотрудники и штрих-коды ---
    @GET("admin/users")
    suspend fun listUsers(): List<UserOut>

    @PATCH("admin/users/{id}/role")
    suspend fun updateRole(@Path("id") id: Int, @Body request: RoleUpdateRequest): UserOut

    @DELETE("admin/users/{id}")
    suspend fun deactivateUser(@Path("id") id: Int): UserOut

    @POST("admin/enrollments")
    suspend fun createEnrollment(@Body request: EnrollmentCreateRequest): EnrollmentOut

    @GET("admin/enrollments")
    suspend fun listEnrollments(): List<EnrollmentOut>

    @DELETE("admin/enrollments/{id}")
    suspend fun revokeEnrollment(@Path("id") id: Int): EnrollmentOut

    @PATCH("admin/notifications")
    suspend fun toggleNotifications(@Body request: NotificationsUpdateRequest): UserOut
}
