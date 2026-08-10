package com.gibdd.eyewitness.data

import android.annotation.SuppressLint
import android.content.Context
import android.os.Build
import android.provider.Settings
import java.security.MessageDigest

/**
 * Идентификатор и «отпечаток» устройства очевидца.
 *
 * device_id (см. AppPreferences): стабильный ANDROID_ID, иначе сгенерированный UUID.
 *
 * fingerprint: хэш набора характеристик устройства
 * (ANDROID_ID + Build.BRAND/MANUFACTURER/MODEL/DEVICE/HARDWARE/BOARD/PRODUCT).
 * Сервер использует его, чтобы бан следовал за устройством даже при переустановке.
 */
object DeviceIdProvider {

    @SuppressLint("HardwareIds")
    fun androidIdOrNull(context: Context): String? = try {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            ?.takeIf { it.isNotBlank() && it != "9774d56d682e549c" }
    } catch (_: Exception) {
        null
    }

    /** Отпечаток устройства: ANDROID_ID + базовые поля Build, свёрнутые в SHA-256. */
    fun fingerprint(context: Context): String {
        val parts = listOf(
            androidIdOrNull(context) ?: "",
            Build.BRAND, Build.MANUFACTURER, Build.MODEL,
            Build.DEVICE, Build.HARDWARE, Build.BOARD, Build.PRODUCT,
        )
        val raw = parts.joinToString("|")
        return try {
            MessageDigest.getInstance("SHA-256")
                .digest(raw.toByteArray())
                .joinToString("") { "%02x".format(it) }
        } catch (_: Exception) {
            raw.hashCode().toString()
        }
    }
}
