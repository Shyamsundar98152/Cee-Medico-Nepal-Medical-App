package com.example.core.datastore

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.ExamModule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "cee_medico_prefs")

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark")
}

enum class AccentPreset(val label: String, val hex: Long) {
    DEFAULT("Default colours", 0xFF0284C7),
    OCEAN("Ocean", 0xFF0891B2),
    EMERALD("Emerald", 0xFF059669),
    LAVENDER("Lavender", 0xFF7C3AED),
    MIDNIGHT("Midnight", 0xFF6366F1),
    HIGH_CONTRAST("High contrast", 0xFF38BDF8),
    FOLLOW_DEVICE("Follow device", 0xFF0284C7);

    companion object {
        fun fromStored(raw: String?): AccentPreset {
            return when (raw) {
                "OCEAN_BLUE" -> DEFAULT
                "MEDICAL_TEAL" -> EMERALD
                "INDIGO_NAVY" -> MIDNIGHT
                else -> entries.firstOrNull { it.name == raw } ?: DEFAULT
            }
        }
    }
}

data class UserSettings(
    val selectedModule: ExamModule = ExamModule.NMCLE,
    val hasSelectedCourse: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentPreset: AccentPreset = AccentPreset.DEFAULT,
    val readerFontScale: Float = 1.0f,
    val notifyDailyPyq: Boolean = true,
    val notifyExamSchedule: Boolean = true,
    val notifySubscription: Boolean = true,
    val notifyAnnouncements: Boolean = true,
    val autoSyncEnabled: Boolean = true,
    val lastSyncedAtMillis: Long = 0L,
    val studyCardsPathOverride: String = ""
)

class UserPreferencesDataStore(private val context: Context) {
    private object Keys {
        val SELECTED_MODULE = stringPreferencesKey("selected_module")
        val HAS_SELECTED_COURSE = booleanPreferencesKey("has_selected_course")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val READER_FONT_SCALE = floatPreferencesKey("reader_font_scale")
        val NOTIFY_DAILY_PYQ = booleanPreferencesKey("notify_daily_pyq")
        val NOTIFY_EXAM_SCHEDULE = booleanPreferencesKey("notify_exam_schedule")
        val NOTIFY_SUBSCRIPTION = booleanPreferencesKey("notify_subscription")
        val NOTIFY_ANNOUNCEMENTS = booleanPreferencesKey("notify_announcements")
        val AUTO_SYNC = booleanPreferencesKey("auto_sync")
        val LAST_SYNCED_AT = longPreferencesKey("last_synced_at")
        val STUDY_CARDS_PATH = stringPreferencesKey("study_cards_path")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            selectedModule = ExamModule.fromId(prefs[Keys.SELECTED_MODULE]),
            hasSelectedCourse = prefs[Keys.HAS_SELECTED_COURSE] ?: false,
            themeMode = ThemeMode.entries.firstOrNull { it.name == prefs[Keys.THEME_MODE] }
                ?: ThemeMode.SYSTEM,
            accentPreset = AccentPreset.fromStored(prefs[Keys.ACCENT_PRESET]),
            readerFontScale = prefs[Keys.READER_FONT_SCALE] ?: 1.0f,
            notifyDailyPyq = prefs[Keys.NOTIFY_DAILY_PYQ] ?: true,
            notifyExamSchedule = prefs[Keys.NOTIFY_EXAM_SCHEDULE] ?: true,
            notifySubscription = prefs[Keys.NOTIFY_SUBSCRIPTION] ?: true,
            notifyAnnouncements = prefs[Keys.NOTIFY_ANNOUNCEMENTS] ?: true,
            autoSyncEnabled = prefs[Keys.AUTO_SYNC] ?: true,
            lastSyncedAtMillis = prefs[Keys.LAST_SYNCED_AT] ?: 0L,
            studyCardsPathOverride = prefs[Keys.STUDY_CARDS_PATH] ?: ""
        )
    }

    suspend fun setSelectedModule(module: ExamModule, markChosen: Boolean = true) {
        context.dataStore.edit {
            it[Keys.SELECTED_MODULE] = module.id
            if (markChosen) it[Keys.HAS_SELECTED_COURSE] = true
        }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAccentPreset(preset: AccentPreset) {
        context.dataStore.edit {
            it[Keys.ACCENT_PRESET] = preset.name
            when (preset) {
                AccentPreset.MIDNIGHT, AccentPreset.HIGH_CONTRAST -> it[Keys.THEME_MODE] = ThemeMode.DARK.name
                AccentPreset.FOLLOW_DEVICE -> it[Keys.THEME_MODE] = ThemeMode.SYSTEM.name
                else -> {}
            }
        }
    }

    suspend fun setReaderFontScale(scale: Float) {
        context.dataStore.edit { it[Keys.READER_FONT_SCALE] = scale.coerceIn(0.85f, 1.45f) }
    }

    suspend fun setNotificationPreference(
        dailyPyq: Boolean? = null,
        examSchedule: Boolean? = null,
        subscription: Boolean? = null,
        announcements: Boolean? = null
    ) {
        context.dataStore.edit { prefs ->
            dailyPyq?.let { prefs[Keys.NOTIFY_DAILY_PYQ] = it }
            examSchedule?.let { prefs[Keys.NOTIFY_EXAM_SCHEDULE] = it }
            subscription?.let { prefs[Keys.NOTIFY_SUBSCRIPTION] = it }
            announcements?.let { prefs[Keys.NOTIFY_ANNOUNCEMENTS] = it }
        }
    }

    suspend fun setAutoSyncEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SYNC] = enabled }
    }

    suspend fun setLastSyncedAt(millis: Long) {
        context.dataStore.edit { it[Keys.LAST_SYNCED_AT] = millis }
    }

    suspend fun setStudyCardsPathOverride(path: String) {
        context.dataStore.edit { it[Keys.STUDY_CARDS_PATH] = path.trim() }
    }
}
