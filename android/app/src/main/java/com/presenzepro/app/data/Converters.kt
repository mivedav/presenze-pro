package com.presenzepro.app.data

import androidx.room.TypeConverter

/** Converte le liste di id (sedi consentite) in stringa per SQLite. */
class Converters {
    @TypeConverter
    fun fromIdList(value: List<String>?): String = value?.joinToString(SEPARATOR) ?: ""

    @TypeConverter
    fun toIdList(value: String?): List<String> {
        if (value.isNullOrEmpty()) return emptyList()
        return value.split(SEPARATOR).filter { it.isNotEmpty() }
    }

    companion object {
        private const val SEPARATOR = "|"
    }
}
