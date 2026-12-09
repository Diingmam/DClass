package com.diing.helper.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.diing.helper.widget.WidgetUpdater
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "app_settings")

data class AppSettings(
    val lastBackupAt: Long = 0L,
    val permissionGuideDone: Boolean = false,
    val lastCarryOverDate: Long = 0L,
    val scheduleBg: String = "F5F6F8",
    val scheduleBgImage: String = "",
    val themeMode: String = "system",
    val reminderEnabled: Boolean = true,
    val reminderLeadMinutes: Int = 30,
    val autoControlMode: String = "OFF",
    val compatWearableSync: Boolean = false
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val lastBackupAt = longPreferencesKey("last_backup_at")
        val permissionGuideDone = booleanPreferencesKey("permission_guide_done")
        val lastCarryOverDate = longPreferencesKey("last_carry_over_date")
        val scheduleBg = stringPreferencesKey("schedule_bg")
        val scheduleBgImage = stringPreferencesKey("schedule_bg_image")
        val themeMode = stringPreferencesKey("theme_mode")
        val reminderEnabled = booleanPreferencesKey("reminder_enabled")
        val reminderLeadMinutes = intPreferencesKey("reminder_lead_minutes")
        val autoControlMode = stringPreferencesKey("auto_control_mode")
        val compatWearableSync = booleanPreferencesKey("compat_wearable_sync")
        val droppedCoursesBackup = stringPreferencesKey("dropped_courses_backup")
        val periodDeleteSnapshot = stringPreferencesKey("period_delete_snapshot")
    }

    val flow: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            lastBackupAt = p[Keys.lastBackupAt] ?: 0L,
            permissionGuideDone = p[Keys.permissionGuideDone] ?: false,
            lastCarryOverDate = p[Keys.lastCarryOverDate] ?: 0L,
            scheduleBg = p[Keys.scheduleBg] ?: "F5F6F8",
            scheduleBgImage = p[Keys.scheduleBgImage] ?: "",
            themeMode = p[Keys.themeMode] ?: "system",
            reminderEnabled = p[Keys.reminderEnabled] ?: true,
            reminderLeadMinutes = (p[Keys.reminderLeadMinutes] ?: 30).coerceIn(0, 60),
            autoControlMode = p[Keys.autoControlMode] ?: "OFF",
            compatWearableSync = p[Keys.compatWearableSync] ?: false
        )
    }

    suspend fun setThemeMode(value: String) {
        context.dataStore.edit { it[Keys.themeMode] = value }
        // 桌面小组件要同步读，另存一份轻量偏好
        context.getSharedPreferences("widget_prefs", Context.MODE_PRIVATE)
            .edit().putString("theme_mode", value).apply()
        WidgetUpdater.refresh(context)
    }

    suspend fun setScheduleBg(value: String) {
        context.dataStore.edit { it[Keys.scheduleBg] = value }
    }

    suspend fun setScheduleBgImage(path: String) {
        context.dataStore.edit { it[Keys.scheduleBgImage] = path }
    }

    suspend fun setLastBackupAt(value: Long) {
        context.dataStore.edit { it[Keys.lastBackupAt] = value }
    }

    suspend fun setPermissionGuideDone(value: Boolean) {
        context.dataStore.edit { it[Keys.permissionGuideDone] = value }
    }

    suspend fun setLastCarryOverDate(value: Long) {
        context.dataStore.edit { it[Keys.lastCarryOverDate] = value }
    }

    suspend fun setReminderEnabled(value: Boolean) {
        context.dataStore.edit { it[Keys.reminderEnabled] = value }
    }

    suspend fun setReminderLeadMinutes(value: Int) {
        context.dataStore.edit { it[Keys.reminderLeadMinutes] = value.coerceIn(0, 60) }
    }

    suspend fun setAutoControlMode(value: String) {
        context.dataStore.edit { it[Keys.autoControlMode] = value }
    }

    suspend fun setCompatWearableSync(value: Boolean) {
        context.dataStore.edit { it[Keys.compatWearableSync] = value }
    }

    /** 保存因删除节次而被移除的课程备份（JSON） */
    suspend fun saveDroppedCoursesBackup(json: String) {
        context.dataStore.edit { it[Keys.droppedCoursesBackup] = json }
    }

    /** 读取被移除课程的备份 JSON，无备份时返回空串 */
    suspend fun readDroppedCoursesBackup(): String =
        context.dataStore.data.first()[Keys.droppedCoursesBackup] ?: ""

    /** 清空被移除课程的备份 */
    suspend fun clearDroppedCoursesBackup() {
        context.dataStore.edit { it.remove(Keys.droppedCoursesBackup) }
    }

    /** 保存删除节次前的完整快照（节次 + 全部课程） */
    suspend fun savePeriodDeleteSnapshot(json: String) {
        context.dataStore.edit { it[Keys.periodDeleteSnapshot] = json }
    }

    /** 读取删除节次前的完整快照，无快照时返回空串 */
    suspend fun readPeriodDeleteSnapshot(): String =
        context.dataStore.data.first()[Keys.periodDeleteSnapshot] ?: ""

    /** 清空删除节次快照 */
    suspend fun clearPeriodDeleteSnapshot() {
        context.dataStore.edit { it.remove(Keys.periodDeleteSnapshot) }
    }
}
