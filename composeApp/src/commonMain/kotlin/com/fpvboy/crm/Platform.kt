package com.fpvboy.crm

expect fun platformName(): String
expect fun todayIso(): String

expect object LocalStore {
    fun get(key: String): String?
    fun put(key: String, value: String?)
}
