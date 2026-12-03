package com.abinashgogoi.quizforge.data

import androidx.room.TypeConverter
import org.json.JSONArray

/**
 * Room converters. Question options are stored as a JSON array so every
 * language (including RTL scripts and emoji) survives a round trip unchanged.
 */
class Converters {

    @TypeConverter
    fun listToJson(value: List<String>): String = JSONArray(value).toString()

    @TypeConverter
    fun jsonToList(value: String): List<String> = try {
        val array = JSONArray(value)
        List(array.length()) { array.optString(it, "") }
    } catch (_: Exception) {
        emptyList()
    }

    @TypeConverter
    fun typeToString(value: QType): String = value.name

    @TypeConverter
    fun stringToType(value: String): QType =
        runCatching { QType.valueOf(value) }.getOrDefault(QType.MCQ)
}
