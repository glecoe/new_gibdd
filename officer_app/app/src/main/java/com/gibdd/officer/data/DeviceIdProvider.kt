package com.gibdd.officer.data

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings

/**
 * Идентификатор устройства сотрудника: стабильный ANDROID_ID,
 * иначе сгенерированный UUID (см. AppPreferences).
 */
object DeviceIdProvider {

    @SuppressLint("HardwareIds")
    fun androidIdOrNull(context: Context): String? = try {
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            ?.takeIf { it.isNotBlank() && it != "9774d56d682e549c" }
    } catch (_: Exception) {
        null
    }
}
