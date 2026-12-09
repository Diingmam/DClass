package com.diing.helper.domain

import android.content.Context

/**
 * 学校列表的「最近访问」记录。
 *
 * 只保存稳定的入口标识，不保存整个 School；目录更新后仍能按标识找回。
 * 存储用 SharedPreferences 而不是 Room，避免为一个纯 UI 历史记录改数据库。
 */
object RecentSchools {
    private const val PREFS = "recent_schools"
    private const val KEY = "keys"
    private const val MAX = 8

    fun load(context: Context): List<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, "")
            .orEmpty()
            .split('\n')
            .map { it.trim() }
            .filter { it.isNotEmpty() }

    /** 选中后把该入口提到最前，返回最新列表。 */
    fun remember(context: Context, school: School): List<String> {
        val next = updateRecentKeys(load(context), school.recentKey(), MAX)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, next.joinToString("\n"))
            .apply()
        return next
    }

    fun remove(context: Context, key: String): List<String> {
        val next = load(context).filterNot { it == key }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY, next.joinToString("\n"))
            .apply()
        return next
    }
}

/** 学校入口的稳定标识；拾光目录的 adapterId 全局唯一，内置学校用 source + name。 */
fun School.recentKey(): String =
    source + ":" + adapterId.ifBlank { name }

internal fun updateRecentKeys(existing: List<String>, key: String, max: Int = 8): List<String> {
    if (key.isBlank() || max <= 0) return existing.take(max.coerceAtLeast(0))
    return (listOf(key) + existing.filterNot { it == key }).take(max)
}
