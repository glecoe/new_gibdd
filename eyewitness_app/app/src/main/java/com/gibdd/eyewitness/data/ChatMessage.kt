package com.gibdd.eyewitness.data

import android.net.Uri
import com.gibdd.eyewitness.network.IncidentOut
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** Тип пузыря в ленте очевидца. */
enum class MessageKind { TEXT, PHOTO, GEO }

/**
 * Одно сообщение в ленте очевидца. Инцидент с сервера может разворачиваться
 * сразу в несколько пузырей (текст + фото + гео), поэтому id уникален с суффиксом.
 */
data class ChatMessage(
    val id: String,
    val kind: MessageKind,
    val text: String? = null,
    val photoUrl: String? = null,        // ссылка на фото с сервера
    val localPhotoUri: Uri? = null,      // локальное фото для мгновенного показа
    val addr: String? = null,            // адрес для гео-пузыря
    val lat: Double? = null,
    val lon: Double? = null,
    val time: String = "",               // ЧЧ:ММ
    val pending: Boolean = false,        // отправляется прямо сейчас
    val failed: Boolean = false,         // не удалось отправить
)

object ChatMapper {

    private val isoParsers = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSSSS",
        "yyyy-MM-dd'T'HH:mm:ss.SSS",
        "yyyy-MM-dd'T'HH:mm:ss",
    ).map { SimpleDateFormat(it, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") } }

    private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

    private fun formatTime(createdAt: String?): String {
        if (createdAt.isNullOrBlank()) return ""
        val clean = createdAt.removeSuffix("Z")
        for (p in isoParsers) {
            try {
                return timeFmt.format(p.parse(clean)!!)
            } catch (_: Exception) { /* пробуем следующий формат */ }
        }
        return ""
    }

    /** Разворачивает инцидент в упорядоченный список пузырей. */
    fun fromIncident(inc: IncidentOut): List<ChatMessage> {
        val time = formatTime(inc.createdAt)
        val out = mutableListOf<ChatMessage>()

        if (!inc.description.isNullOrBlank()) {
            out += ChatMessage(
                id = "${inc.id}-t",
                kind = MessageKind.TEXT,
                text = inc.description,
                time = time,
            )
        }
        inc.media.forEachIndexed { i, m ->
            out += ChatMessage(
                id = "${inc.id}-p$i",
                kind = MessageKind.PHOTO,
                photoUrl = m.url,
                time = time,
            )
        }
        if (inc.latitude != null && inc.longitude != null) {
            out += ChatMessage(
                id = "${inc.id}-g",
                kind = MessageKind.GEO,
                lat = inc.latitude,
                lon = inc.longitude,
                addr = String.format(Locale.US, "%.5f, %.5f", inc.latitude, inc.longitude),
                time = time,
            )
        }
        // Инцидент совсем без контента — показываем как пустой текст, чтобы не терять.
        if (out.isEmpty()) {
            out += ChatMessage(id = "${inc.id}-t", kind = MessageKind.TEXT, text = "", time = time)
        }
        return out
    }
}
