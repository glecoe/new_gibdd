package com.gibdd.officer.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gibdd.officer.data.AppPreferences
import com.gibdd.officer.data.Conversation
import com.gibdd.officer.data.LocalNotifier
import com.gibdd.officer.data.OfficerChat
import com.gibdd.officer.data.OfficerRepository
import com.gibdd.officer.network.EnrollmentOut
import com.gibdd.officer.network.IncidentOut
import com.gibdd.officer.network.UserOut
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale

data class SessionState(
    val loggedIn: Boolean = false,
    val role: String = "",
    val name: String = "",
    val userId: Int = -1,
    val notificationsEnabled: Boolean = true,
) {
    val number: String get() = if (userId >= 0) "#" + String.format(Locale.US, "%06d", userId) else "#······"
    val isChief: Boolean get() = role == "chief"
    val isAdminOrChief: Boolean get() = role == "chief" || role == "admin"
}

class OfficerViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = AppPreferences(app)
    private val repo = OfficerRepository(app, prefs)

    private val _session = MutableStateFlow(SessionState())
    val session: StateFlow<SessionState> = _session.asStateFlow()

    private val _enrolling = MutableStateFlow(false)
    val enrolling: StateFlow<Boolean> = _enrolling.asStateFlow()

    private val _enrollError = MutableStateFlow<String?>(null)
    val enrollError: StateFlow<String?> = _enrollError.asStateFlow()

    // Окно «вы активированы» с номером и ролью после сканирования.
    private val _justEnrolled = MutableStateFlow<UserOut?>(null)
    val justEnrolled: StateFlow<UserOut?> = _justEnrolled.asStateFlow()

    private val _incidents = MutableStateFlow<List<IncidentOut>>(emptyList())
    private val _seen = MutableStateFlow<Map<Int, Int>>(emptyMap())
    private val _selectedAuthor = MutableStateFlow<Int?>(null)
    val selectedAuthor: StateFlow<Int?> = _selectedAuthor.asStateFlow()

    val conversations: StateFlow<List<Conversation>> =
        combine(_incidents, _seen) { inc, seen -> OfficerChat.conversations(inc, seen) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val selectedConversation: StateFlow<Conversation?> =
        combine(conversations, _selectedAuthor) { list, sel -> list.find { it.authorId == sel } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _users = MutableStateFlow<List<UserOut>>(emptyList())
    val users: StateFlow<List<UserOut>> = _users.asStateFlow()

    private val _enrollments = MutableStateFlow<List<EnrollmentOut>>(emptyList())
    val enrollments: StateFlow<List<EnrollmentOut>> = _enrollments.asStateFlow()

    private val _lastCreatedCode = MutableStateFlow<EnrollmentOut?>(null)
    val lastCreatedCode: StateFlow<EnrollmentOut?> = _lastCreatedCode.asStateFlow()

    private val _serverUrl = MutableStateFlow(AppPreferences.DEFAULT_BASE_URL)
    val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()

    private var knownIds: Set<Int>? = null
    private var pollJob: Job? = null

    init {
        viewModelScope.launch {
            _serverUrl.value = prefs.getBaseUrl()
            // Проверяем сохранённый токен на сервере; если протух — вход по устройству,
            // иначе чистим сессию и показываем онбординг.
            val user = repo.resumeSession()
            if (user != null) {
                applySession(user.role, user.fullName, user.id, user.notificationsEnabled)
                registerFcmTokenSafely()
                startPolling()
            } else {
                repo.logout()
            }
        }
    }

    private fun applySession(role: String?, name: String?, id: Int?, notifs: Boolean) {
        _session.value = SessionState(
            loggedIn = true, role = role ?: "", name = name ?: "",
            userId = id ?: -1, notificationsEnabled = notifs,
        )
    }

    fun saveServerUrl(url: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            prefs.saveBaseUrl(url)
            _serverUrl.value = prefs.getBaseUrl()
            onDone()
        }
    }

    // --- Активация по штрих-коду ---
    fun enroll(code: String, fullName: String? = null) {
        if (code.isBlank()) return
        viewModelScope.launch {
            _enrolling.value = true
            _enrollError.value = null
            try {
                val user = repo.enroll(code, fullName)
                applySession(user.role, user.fullName, user.id, user.notificationsEnabled)
                _justEnrolled.value = user
                registerFcmTokenSafely()
                startPolling()
            } catch (e: Exception) {
                _enrollError.value = parseError(e)
            } finally {
                _enrolling.value = false
            }
        }
    }

    fun consumeJustEnrolled() { _justEnrolled.value = null }
    fun clearEnrollError() { _enrollError.value = null }

    private fun registerFcmTokenSafely() {
        try {
            com.google.firebase.messaging.FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token -> viewModelScope.launch { repo.registerFcmToken(token) } }
        } catch (_: Throwable) { }
    }

    fun logout() {
        viewModelScope.launch {
            pollJob?.cancel(); pollJob = null
            repo.logout()
            _session.value = SessionState()
            _incidents.value = emptyList()
            _seen.value = emptyMap()
            _selectedAuthor.value = null
            _users.value = emptyList()
            _enrollments.value = emptyList()
            knownIds = null
        }
    }

    // --- Лента обращений ---
    private fun startPolling() {
        if (pollJob != null) return
        pollJob = viewModelScope.launch {
            while (true) {
                loadIncidentsInternal()
                delay(15_000)
            }
        }
    }

    fun loadIncidents() { viewModelScope.launch { loadIncidentsInternal() } }

    private suspend fun loadIncidentsInternal() {
        try {
            val fresh = repo.incidents()
            // Бейджи непрочитанных: при первой загрузке считаем всё прочитанным.
            if (_seen.value.isEmpty()) _seen.value = OfficerChat.maxIncidentByAuthor(fresh)
            detectAndNotify(fresh)
            _incidents.value = fresh
        } catch (e: Exception) {
            // Токен протух во время сессии — гасим опрос, чтобы не спамить 401.
            if ((e.message ?: "").contains("401")) {
                pollJob?.cancel(); pollJob = null
                repo.logout()
                _session.value = SessionState()
                _incidents.value = emptyList()
                knownIds = null
            }
        }
    }

    private fun detectAndNotify(fresh: List<IncidentOut>) {
        val prev = knownIds
        knownIds = fresh.map { it.id }.toSet()
        if (prev == null) return
        if (!_session.value.notificationsEnabled) return
        val newOnes = fresh.filter { it.id !in prev }
        val ctx = getApplication<Application>().applicationContext
        for (i in newOnes) LocalNotifier.notifyNewIncident(ctx, i.id, i.description)
    }

    fun selectConversation(authorId: Int) {
        _selectedAuthor.value = authorId
        // Помечаем все инциденты этого автора прочитанными
        val maxForAuthor = _incidents.value.filter { it.authorId == authorId }.maxOfOrNull { it.id } ?: 0
        _seen.value = _seen.value.toMutableMap().apply { put(authorId, maxForAuthor) }
    }

    fun clearSelection() { _selectedAuthor.value = null }

    fun banAuthor(authorId: Int, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            try { repo.banUser(authorId); onResult(true, null) }
            catch (e: Exception) { onResult(false, parseError(e)) }
        }
    }

    // --- Сотрудники / штрих-коды ---
    fun loadUsers() { viewModelScope.launch { try { _users.value = repo.users() } catch (_: Exception) {} } }
    fun loadEnrollments() { viewModelScope.launch { try { _enrollments.value = repo.enrollments() } catch (_: Exception) {} } }

    fun createEnrollment(role: String, onResult: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            try {
                val token = repo.createEnrollment(role)
                _lastCreatedCode.value = token
                loadEnrollments()
                onResult(true, null)
            } catch (e: Exception) { onResult(false, parseError(e)) }
        }
    }

    fun clearLastCreatedCode() { _lastCreatedCode.value = null }

    fun revokeEnrollment(id: Int) {
        viewModelScope.launch { try { repo.revokeEnrollment(id); loadEnrollments() } catch (_: Exception) {} }
    }

    fun changeRole(id: Int, role: String) {
        viewModelScope.launch { try { repo.updateRole(id, role); loadUsers() } catch (_: Exception) {} }
    }

    fun deactivate(id: Int) {
        viewModelScope.launch { try { repo.deactivateUser(id); loadUsers() } catch (_: Exception) {} }
    }

    fun toggleMyNotifications(enabled: Boolean) {
        viewModelScope.launch {
            try {
                val updated = repo.toggleNotifications(enabled)
                _session.value = _session.value.copy(notificationsEnabled = updated.notificationsEnabled)
            } catch (_: Exception) { }
        }
    }

    /** Инцидент по id из кэша — нужен экрану просмотра медиа. */
    fun incidentById(id: Int): com.gibdd.officer.network.IncidentOut? =
        _incidents.value.find { it.id == id }

    private fun parseError(e: Exception): String {
        val msg = e.message ?: "Ошибка"
        return when {
            msg.contains("404") -> "Код активации не найден"
            msg.contains("400") -> "Код недействителен или уже использован"
            msg.contains("403") -> "Недостаточно прав"
            else -> "Ошибка соединения: $msg"
        }
    }

    override fun onCleared() { pollJob?.cancel(); super.onCleared() }
}
