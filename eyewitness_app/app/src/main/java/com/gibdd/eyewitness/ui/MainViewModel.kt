package com.gibdd.eyewitness.ui

import android.app.Application
import android.location.Geocoder
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.gibdd.eyewitness.data.AppPreferences
import com.gibdd.eyewitness.data.ChatMapper
import com.gibdd.eyewitness.data.ChatMessage
import com.gibdd.eyewitness.data.IncidentRepository
import com.gibdd.eyewitness.data.LocationHelper
import com.gibdd.eyewitness.data.MessageKind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Состояние экрана трансляции геолокации. */
data class GeoUiState(
    val live: Boolean = false,
    val elapsedSec: Int = 0,
    val lat: Double? = null,
    val lon: Double? = null,
    val addr: String? = null,
    val resolving: Boolean = false,
)

class MainViewModel(app: Application) : AndroidViewModel(app) {

    private val prefs = AppPreferences(app)
    private val repo = IncidentRepository(app, prefs)
    private val clock = SimpleDateFormat("HH:mm", Locale.getDefault())

    private val serverMsgs = MutableStateFlow<List<ChatMessage>>(emptyList())
    private val pendingMsgs = MutableStateFlow<List<ChatMessage>>(emptyList())

    val messages: StateFlow<List<ChatMessage>> =
        combine(serverMsgs, pendingMsgs) { server, pending -> server + pending }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _witnessId = MutableStateFlow("#······")
    val witnessId: StateFlow<String> = _witnessId.asStateFlow()

    private val _draft = MutableStateFlow("")
    val draft: StateFlow<String> = _draft.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private val _geo = MutableStateFlow(GeoUiState())
    val geo: StateFlow<GeoUiState> = _geo.asStateFlow()

    private val _pendingPhoto = MutableStateFlow<Uri?>(null)
    val pendingPhoto: StateFlow<Uri?> = _pendingPhoto.asStateFlow()

    fun setPendingPhoto(uri: Uri?) { _pendingPhoto.value = uri }
    fun clearPendingPhoto() { _pendingPhoto.value = null }

    private val _serverUrl = MutableStateFlow(AppPreferences.DEFAULT_BASE_URL)
    val serverUrl: StateFlow<String> = _serverUrl.asStateFlow()

    private var broadcastJob: Job? = null

    init {
        viewModelScope.launch {
            _serverUrl.value = prefs.getBaseUrl()
            try {
                _witnessId.value = formatId(repo.witnessNo())
            } catch (_: Exception) { }
            refresh()
        }
    }

    private fun formatId(no: Int) = "#" + String.format(Locale.US, "%06d", no)
    private fun now() = clock.format(Date())

    fun clearError() { _error.value = null }
    fun onDraftChange(value: String) { _draft.value = value }

    fun refresh() {
        viewModelScope.launch {
            try {
                val incidents = repo.myIncidents()
                serverMsgs.value = incidents.sortedBy { it.id }.flatMap { ChatMapper.fromIncident(it) }
            } catch (_: Exception) { }
        }
    }

    fun sendText() {
        val text = _draft.value.trim()
        if (text.isEmpty()) return
        _draft.value = ""
        val temp = ChatMessage("local-${System.nanoTime()}", MessageKind.TEXT, text = text, time = now(), pending = true)
        addPending(temp)
        viewModelScope.launch {
            try { repo.sendText(text); confirm(temp.id) } catch (e: Exception) { markFailed(temp.id, e) }
        }
    }

    fun sendPhoto(uri: Uri, caption: String?) {
        val temp = ChatMessage(
            "local-${System.nanoTime()}", MessageKind.PHOTO,
            localPhotoUri = uri, text = caption?.takeIf { it.isNotBlank() }, time = now(), pending = true,
        )
        addPending(temp)
        viewModelScope.launch {
            try { repo.sendPhoto(uri, caption); confirm(temp.id) } catch (e: Exception) { markFailed(temp.id, e) }
        }
    }

    fun sendGeoOnce(lat: Double, lon: Double, addr: String?) {
        val temp = ChatMessage(
            "local-${System.nanoTime()}", MessageKind.GEO,
            lat = lat, lon = lon, addr = addr ?: String.format(Locale.US, "%.5f, %.5f", lat, lon),
            time = now(), pending = true,
        )
        addPending(temp)
        viewModelScope.launch {
            try { repo.sendGeo(lat, lon); confirm(temp.id) } catch (e: Exception) { markFailed(temp.id, e) }
        }
    }

    fun locateForGeoScreen() {
        viewModelScope.launch {
            _geo.value = _geo.value.copy(resolving = true)
            val loc = LocationHelper.getCurrentLocation(getApplication())
            if (loc != null) {
                val addr = reverseGeocode(loc.first, loc.second)
                _geo.value = _geo.value.copy(lat = loc.first, lon = loc.second, addr = addr, resolving = false)
            } else {
                _geo.value = _geo.value.copy(resolving = false)
            }
        }
    }

    fun toggleBroadcast() {
        if (_geo.value.live) stopBroadcast() else startBroadcast()
    }

    private fun startBroadcast() {
        broadcastJob?.cancel()
        _geo.value = _geo.value.copy(live = true, elapsedSec = 0)
        broadcastJob = viewModelScope.launch {
            var sinceLastSend = 0
            sendCurrentLocation()
            while (true) {
                delay(1000)
                val s = _geo.value
                if (!s.live) break
                _geo.value = s.copy(elapsedSec = s.elapsedSec + 1)
                sinceLastSend++
                if (sinceLastSend >= 20) { sinceLastSend = 0; sendCurrentLocation() }
            }
        }
    }

    private fun stopBroadcast() {
        broadcastJob?.cancel()
        broadcastJob = null
        _geo.value = _geo.value.copy(live = false)
    }

    private suspend fun sendCurrentLocation() {
        val loc = LocationHelper.getCurrentLocation(getApplication()) ?: return
        val addr = reverseGeocode(loc.first, loc.second)
        _geo.value = _geo.value.copy(lat = loc.first, lon = loc.second, addr = addr)
        sendGeoOnce(loc.first, loc.second, addr)
    }

    private suspend fun reverseGeocode(lat: Double, lon: Double): String? =
        withContext(Dispatchers.IO) {
            try {
                @Suppress("DEPRECATION")
                val list = Geocoder(getApplication(), Locale.getDefault()).getFromLocation(lat, lon, 1)
                val a = list?.firstOrNull() ?: return@withContext null
                listOfNotNull(a.thoroughfare, a.subThoroughfare).joinToString(", ")
                    .ifBlank { a.getAddressLine(0) ?: "" }.ifBlank { null }
            } catch (_: Exception) { null }
        }

    fun saveServerUrl(url: String) {
        viewModelScope.launch {
            prefs.saveBaseUrl(url)
            _serverUrl.value = prefs.getBaseUrl()
            refresh()
        }
    }

    private fun addPending(m: ChatMessage) { pendingMsgs.value = pendingMsgs.value + m }

    private fun confirm(localId: String) {
        pendingMsgs.value = pendingMsgs.value.filterNot { it.id == localId }
        refresh()
    }

    private fun markFailed(localId: String, e: Exception) {
        pendingMsgs.value = pendingMsgs.value.map {
            if (it.id == localId) it.copy(pending = false, failed = true) else it
        }
        _error.value = "Не удалось отправить: ${e.message ?: "ошибка сети"}"
    }

    override fun onCleared() {
        broadcastJob?.cancel()
        super.onCleared()
    }
}
