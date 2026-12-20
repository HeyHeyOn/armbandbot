package com.heyheyon.armbandbot

import android.content.SharedPreferences

fun SharedPreferences.safeInt(key: String, defaultValue: Int): Int = when (val value = all[key]) {
    is Int -> value
    is String -> value.toIntOrNull() ?: defaultValue
    is Long -> value.toInt()
    is Float -> value.toInt()
    else -> defaultValue
}
