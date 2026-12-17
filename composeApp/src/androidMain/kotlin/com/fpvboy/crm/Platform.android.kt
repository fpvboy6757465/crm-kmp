package com.fpvboy.crm

import android.content.Context
import java.util.Calendar

object AndroidApp {
    lateinit var context: Context
}

actual fun platformName(): String = "Android"

actual fun todayIso(): String {
    val calendar = Calendar.getInstance()
    val year = calendar.get(Calendar.YEAR)
    val month = calendar.get(Calendar.MONTH) + 1
    val day = calendar.get(Calendar.DAY_OF_MONTH)
    return "$year-${month.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}"
}

actual object LocalStore {
    private val prefs by lazy {
        AndroidApp.context.getSharedPreferences("crm_kmp", Context.MODE_PRIVATE)
    }

    actual fun get(key: String): String? = prefs.getString(key, null)

    actual fun put(key: String, value: String?) {
        prefs.edit().apply {
            if (value == null) remove(key) else putString(key, value)
        }.apply()
    }
}
