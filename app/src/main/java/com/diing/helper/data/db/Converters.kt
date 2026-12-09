package com.diing.helper.data.db

import androidx.room.TypeConverter
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class Converters {
    private val json = Json { ignoreUnknownKeys = true }

    @TypeConverter
    fun intListToString(value: List<Int>): String = json.encodeToString(value)

    @TypeConverter
    fun stringToIntList(value: String): List<Int> =
        runCatching { json.decodeFromString<List<Int>>(value) }.getOrDefault(emptyList())

    @TypeConverter
    fun stringListToString(value: List<String>): String = json.encodeToString(value)

    @TypeConverter
    fun stringToStringList(value: String): List<String> =
        runCatching { json.decodeFromString<List<String>>(value) }.getOrDefault(emptyList())
}
