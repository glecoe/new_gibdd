package com.gibdd.officer.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.gibdd.officer.MainActivity

/**
 * Показывает локальное уведомление о новом инциденте.
 * Используется при опросе сервера (без Firebase): когда приложение
 * обнаруживает инцидент, которого раньше не видело, оно само выводит
 * уведомление в шторку телефона.
 */
object LocalNotifier {

    private const val CHANNEL_ID = "incidents"

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Инциденты",
                    NotificationManager.IMPORTANCE_HIGH,
                ).apply { description = "Уведомления о новых сообщениях очевидцев" }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun notifyNewIncident(context: Context, incidentId: Int, description: String?) {
        ensureChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context, incidentId, intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle("Новое сообщение от очевидца")
            .setContentText(description?.ifBlank { null } ?: "Поступило сообщение о происшествии")
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        // Проверяем разрешение на уведомления (Android 13+)
        try {
            NotificationManagerCompat.from(context).notify(incidentId, notification)
        } catch (_: SecurityException) {
            // Нет разрешения POST_NOTIFICATIONS — молча выходим
        }
    }
}
