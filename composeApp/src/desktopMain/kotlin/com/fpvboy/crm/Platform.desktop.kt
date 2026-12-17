package com.fpvboy.crm

import java.util.Calendar

actual fun platformName(): String = "Desktop JVM"

actual fun todayIso(): String = isoToday()

actual object LocalStore {
    private val dir = java.io.File(System.getProperty("user.home"), ".crm-kmp").apply { mkdirs() }

    private fun fileFor(key: String): java.io.File =
        java.io.File(dir, key.replace(Regex("[^A-Za-z0-9._-]"), "_"))

    actual fun get(key: String): String? {
        val file = fileFor(key)
        return if (file.isFile) runCatching { file.readText() }.getOrNull() else null
    }

    actual fun put(key: String, value: String?) {
        val file = fileFor(key)
        runCatching {
            if (value == null) file.delete() else file.writeText(value)
        }
    }
}

/** Общая для desktop/android реализация «сегодня» без java.time (minSdk 24). */
internal fun isoToday(): String {
    val calendar = Calendar.getInstance()
    val year = calendar.get(Calendar.YEAR)
    val month = calendar.get(Calendar.MONTH) + 1
    val day = calendar.get(Calendar.DAY_OF_MONTH)
    return "$year-${month.toString().padStart(2, '0')}-${day.toString().padStart(2, '0')}"
}
