package com.greenchoice.app.data

import androidx.room.TypeConverter
import org.json.JSONArray

class ScanConverters {

    @TypeConverter
    fun fromStringList(value: List<String>?): String {
        val arr = JSONArray()
        value?.forEach { item ->
            val trimmed = item.trim()
            if (trimmed.isNotEmpty()) arr.put(trimmed)
        }
        return arr.toString()
    }

    @TypeConverter
    fun toStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            List(arr.length()) { index -> arr.optString(index).trim() }
                .filter { it.isNotEmpty() }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
