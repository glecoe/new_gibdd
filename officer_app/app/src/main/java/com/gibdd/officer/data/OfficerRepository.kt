package com.gibdd.officer.data

import android.content.Context
import com.gibdd.officer.network.ApiFactory
import com.gibdd.officer.network.ApiService
import com.gibdd.officer.network.EnrollmentCreateRequest
import com.gibdd.officer.network.EnrollmentOut
import com.gibdd.officer.network.FcmTokenRequest
import com.gibdd.officer.network.IncidentOut
import com.gibdd.officer.network.NotificationsUpdateRequest
import com.gibdd.officer.network.RoleUpdateRequest
import com.gibdd.officer.network.StaffDeviceLoginRequest
import com.gibdd.officer.network.StaffEnrollRequest
import com.gibdd.officer.network.UserOut

class OfficerRepository(
    private val context: Context,
    private val prefs: AppPreferences,
) {
    private var cachedBaseUrl: String? = null
    private var api: ApiService? = null

    private suspend fun api(): ApiService {
        val baseUrl = prefs.getBaseUrl()
        if (api == null || cachedBaseUrl != baseUrl) {
            api = ApiFactory.create(baseUrl, prefs)
            cachedBaseUrl = baseUrl
        }
        return api!!
    }

    suspend fun isLoggedIn(): Boolean = prefs.getToken() != null

    private suspend fun saveFrom(token: String, user: UserOut) {
        prefs.saveSession(token, user.id, user.fullName, user.role, user.notificationsEnabled)
    }

    /** Активация по штрих-коду: привязываем устройство, получаем номер и роль. */
    suspend fun enroll(code: String, fullName: String?): UserOut {
        val deviceId = prefs.getOrCreateDeviceId()
        val resp = api().enroll(StaffEnrollRequest(code.trim(), deviceId, fullName?.ifBlank { null }))
        saveFrom(resp.accessToken, resp.user)
        return resp.user
    }

    /** Тихий вход уже привязанного устройства. null — устройство не активировано. */
    suspend fun tryDeviceLogin(): UserOut? {
        val deviceId = prefs.getOrCreateDeviceId()
        return try {
            val resp = api().staffLogin(StaffDeviceLoginRequest(deviceId))
            saveFrom(resp.accessToken, resp.user)
            resp.user
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Возобновление сессии при старте. Сначала проверяем сохранённый токен через
     * /auth/me; если он протух — пробуем вход по устройству. null — войти не вышло
     * (нужно показать онбординг).
     */
    suspend fun resumeSession(): UserOut? {
        if (prefs.getToken() != null) {
            try {
                val u = api().me()
                prefs.updateRoleAndNotifs(u.role, u.notificationsEnabled)
                return u
            } catch (_: Exception) {
                // токен недействителен — пробуем переавторизацию по устройству
            }
        }
        return tryDeviceLogin()
    }

    suspend fun logout() = prefs.clear()

    suspend fun currentRole(): String? = prefs.getUserRole()
    suspend fun currentName(): String? = prefs.getUserName()
    suspend fun currentUserId(): Int? = prefs.getUserId()
    suspend fun notificationsEnabled(): Boolean = prefs.getNotifs()

    suspend fun registerFcmToken(token: String) {
        if (!isLoggedIn()) return
        try { api().updateFcmToken(FcmTokenRequest(token)) } catch (_: Exception) {}
    }

    // --- Обращения ---
    suspend fun incidents(): List<IncidentOut> = api().listIncidents()

    // --- Бан ---
    suspend fun banUser(id: Int): UserOut = api().banUser(id)
    suspend fun unbanUser(id: Int): UserOut = api().unbanUser(id)

    // --- Сотрудники / штрих-коды ---
    suspend fun users(): List<UserOut> = api().listUsers()
    suspend fun updateRole(id: Int, role: String): UserOut = api().updateRole(id, RoleUpdateRequest(role))
    suspend fun deactivateUser(id: Int): UserOut = api().deactivateUser(id)

    suspend fun createEnrollment(role: String): EnrollmentOut =
        api().createEnrollment(EnrollmentCreateRequest(role))

    suspend fun enrollments(): List<EnrollmentOut> = api().listEnrollments()
    suspend fun revokeEnrollment(id: Int): EnrollmentOut = api().revokeEnrollment(id)

    suspend fun toggleNotifications(enabled: Boolean): UserOut {
        val updated = api().toggleNotifications(NotificationsUpdateRequest(enabled))
        prefs.updateRoleAndNotifs(updated.role, updated.notificationsEnabled)
        return updated
    }
}
