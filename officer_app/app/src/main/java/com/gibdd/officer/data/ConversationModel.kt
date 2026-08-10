package com.gibdd.officer.data

import com.gibdd.officer.network.IncidentOut
import com.gibdd.officer.network.MediaOut
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

enum class MsgKind { TEXT, PHOTO, GEO }

/** Входящее сообщение очевидца в чате инспектора (только чтение). */
data class OfficerMsg(
    val id: String,
    val incidentId: Int,
    val kind: MsgKind,
    val text: String? = null,
    val media: List<MediaOut> = emptyList(),
    val lat: Double? = null,
    val lon: Double? = null,
    val addr: String? = null,
    val time: String = "",
)

/** Одно обращение = все сообщения одного очевидца. */
data class Conversation(
    val authorId: Int,
    val number: String,       // #000123
    val shortId: String,      // последние 3 символа
    val lastText: String,
    val lastKind: MsgKind,
    val time: String,
    val count: Int,
    val unread: Int,
    val live: Boolean,        // последнее сообщение — геолокация
    val messages: List<OfficerMsg>,
)

object OfficerChat {

    private val isoParsers = listOf(
        "yyyy-MM-dd'T'HH:mm:ss.SSSSSS", "yyyy-MM-dd'T'HH:mm:ss.SSS", "yyyy-MM-dd'T'HH:mm:ss",
    ).map { SimpleDateFormat(it, Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") } }
    private val timeFmt = SimpleDateFormat("HH:mm", Locale.getDefault())

    private fun parseMillis(s: String?): Long {
        if (s.isNullOrBlank()) return 0
        val clean = s.removeSuffix("Z")
        for (p in isoParsers) try { return p.parse(clean)!!.time } catch (_: Exception) {}
        return 0
    }

    private fun fmt(s: String?): String {
        val m = parseMillis(s)
        return if (m == 0L) "" else timeFmt.format(java.util.Date(m))
    }

    private fun number(id: Int) = "#" + String.format(Locale.US, "%06d", id)

    private fun messagesOf(incidents: List<IncidentOut>): List<OfficerMsg> {
        val sorted = incidents.sortedBy { parseMillis(it.createdAt) }
        val out = mutableListOf<OfficerMsg>()
        for (inc in sorted) {
            val t = fmt(inc.createdAt)
            if (!inc.description.isNullOrBlank())
                out += OfficerMsg("${inc.id}-t", inc.id, MsgKind.TEXT, text = inc.description, time = t)
            if (inc.media.isNotEmpty())
                out += OfficerMsg("${inc.id}-m", inc.id, MsgKind.PHOTO, media = inc.media, time = t)
            if (inc.latitude != null && inc.longitude != null)
                out += OfficerMsg(
                    "${inc.id}-g", inc.id, MsgKind.GEO,
                    lat = inc.latitude, lon = inc.longitude,
                    addr = String.format(Locale.US, "%.5f, %.5f", inc.latitude, inc.longitude), time = t,
                )
        }
        return out
    }

    private fun lastPreview(msgs: List<OfficerMsg>): Pair<String, MsgKind> {
        val last = msgs.lastOrNull() ?: return "" to MsgKind.TEXT
        val text = when (last.kind) {
            MsgKind.TEXT -> last.text ?: ""
            MsgKind.PHOTO -> "Фото с места"
            MsgKind.GEO -> "Геолокация"
        }
        return text to last.kind
    }

    /**
     * Группирует инциденты в обращения по авторам.
     * seen: authorId -> максимальный уже виденный id инцидента (для бейджа непрочитанных).
     */
    fun conversations(incidents: List<IncidentOut>, seen: Map<Int, Int>): List<Conversation> {
        return incidents.groupBy { it.authorId }.map { (authorId, list) ->
            val msgs = messagesOf(list)
            val (lastText, lastKind) = lastPreview(msgs)
            val latestInc = list.maxByOrNull { parseMillis(it.createdAt) }
            val seenMax = seen[authorId] ?: 0
            val unread = list.count { it.id > seenMax }
            Conversation(
                authorId = authorId,
                number = number(authorId),
                shortId = number(authorId).takeLast(3),
                lastText = lastText,
                lastKind = lastKind,
                time = fmt(latestInc?.createdAt),
                count = list.size,
                unread = unread,
                live = msgs.lastOrNull()?.kind == MsgKind.GEO,
                messages = msgs,
            )
        }.sortedByDescending { conv ->
            incidents.filter { it.authorId == conv.authorId }.maxOfOrNull { parseMillis(it.createdAt) } ?: 0
        }
    }

    fun maxIncidentByAuthor(incidents: List<IncidentOut>): Map<Int, Int> =
        incidents.groupBy { it.authorId }.mapValues { (_, l) -> l.maxOf { it.id } }
}
