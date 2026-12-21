package cz.skolnicek.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import cz.skolnicek.app.data.model.Language
import cz.skolnicek.app.data.model.SubjectSort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "skolnicek_prefs")

enum class ThemeMode(val label: String) {
    SYSTEM("Systém"),
    LIGHT("Světlý"),
    DARK("Tmavý"),
}

enum class AccentChoice(val label: String, val seed: Long?) {
    DYNAMIC("Systémové barvy (Material You)", null),
    TEAL("Modrozelená", 0xFF00696DL),
    BLUE("Modrá", 0xFF1B5E9EL),
    INDIGO("Indigo", 0xFF4A4FA8L),
    VIOLET("Fialová", 0xFF6B4EA8L),
    GREEN("Zelená", 0xFF2E6B3EL),
    AMBER("Jantarová", 0xFF8A5A00L),
    ORANGE("Oranžová", 0xFF9A4520L),
    RED("Červená", 0xFF9E2B2BL),
    PINK("Růžová", 0xFF8E3B6BL),
    SLATE("Břidlicová", 0xFF3F5A66L),
}

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accent: AccentChoice = AccentChoice.DYNAMIC,
    val dynamicColor: Boolean = true,
    val syncUri: String? = null,
    val syncName: String? = null,
    val lastSyncHash: String? = null,
    val lastSyncAt: Long = 0L,
    val notificationsAsked: Boolean = false,
    val onboardingDone: Boolean = false,
    val subjectSort: SubjectSort = SubjectSort.NAME,
    val language: Language = Language.SYSTEM,
)

class UserPrefs(private val context: Context) {

    private object Keys {
        val THEME = stringPreferencesKey("theme_mode")
        val ACCENT = stringPreferencesKey("accent")
        val DYNAMIC = booleanPreferencesKey("dynamic_color")
        val SYNC_URI = stringPreferencesKey("sync_uri")
        val SYNC_NAME = stringPreferencesKey("sync_name")
        val LAST_HASH = stringPreferencesKey("sync_last_hash")
        val LAST_TIME = longPreferencesKey("sync_last_time")
        val NOTIFIED = stringSetPreferencesKey("notified_keys")
        val NOTIF_ASKED = booleanPreferencesKey("notifications_asked")
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val SUBJECT_SORT = stringPreferencesKey("subject_sort")
        val LANGUAGE = stringPreferencesKey("language")
    }

    val settings: Flow<UserSettings> = context.dataStore.data.map { preferences ->
        val dynamicColor = preferences[Keys.DYNAMIC] ?: true
        val storedAccent = AccentChoice.entries.firstOrNull { it.name == preferences[Keys.ACCENT] }
            ?: AccentChoice.DYNAMIC
        UserSettings(
            themeMode = ThemeMode.entries.firstOrNull { it.name == preferences[Keys.THEME] } ?: ThemeMode.SYSTEM,
            accent = if (dynamicColor) {
                AccentChoice.DYNAMIC
            } else {
                storedAccent.takeIf { it != AccentChoice.DYNAMIC } ?: AccentChoice.TEAL
            },
            dynamicColor = dynamicColor,
            syncUri = preferences[Keys.SYNC_URI],
            syncName = preferences[Keys.SYNC_NAME],
            lastSyncHash = preferences[Keys.LAST_HASH],
            lastSyncAt = preferences[Keys.LAST_TIME] ?: 0L,
            notificationsAsked = preferences[Keys.NOTIF_ASKED] ?: false,
            onboardingDone = preferences[Keys.ONBOARDING_DONE] ?: false,
            subjectSort = SubjectSort.entries.firstOrNull { it.name == preferences[Keys.SUBJECT_SORT] }
                ?: SubjectSort.NAME,
            language = Language.entries.firstOrNull { it.name == preferences[Keys.LANGUAGE] }
                ?: Language.SYSTEM,
        )
    }

    suspend fun current(): UserSettings = settings.first()

    suspend fun setThemeMode(mode: ThemeMode) = context.dataStore.edit { it[Keys.THEME] = mode.name }

    suspend fun setAccent(accent: AccentChoice) = context.dataStore.edit { it[Keys.ACCENT] = accent.name }

    suspend fun setDynamicColor(enabled: Boolean) = context.dataStore.edit { it[Keys.DYNAMIC] = enabled }

    suspend fun setSyncFile(uri: String, name: String?) = context.dataStore.edit {
        it[Keys.SYNC_URI] = uri
        if (name != null) it[Keys.SYNC_NAME] = name
        it.remove(Keys.LAST_HASH)
        it[Keys.LAST_TIME] = 0L
    }

    suspend fun clearSyncFile() = context.dataStore.edit {
        it.remove(Keys.SYNC_URI)
        it.remove(Keys.SYNC_NAME)
        it.remove(Keys.LAST_HASH)
        it[Keys.LAST_TIME] = 0L
    }

    suspend fun markSynced(hash: String) = context.dataStore.edit {
        it[Keys.LAST_HASH] = hash
        it[Keys.LAST_TIME] = System.currentTimeMillis()
    }

    suspend fun markNotificationsAsked() = context.dataStore.edit { it[Keys.NOTIF_ASKED] = true }

    suspend fun setOnboardingDone(done: Boolean) = context.dataStore.edit { it[Keys.ONBOARDING_DONE] = done }

    suspend fun setSubjectSort(sort: SubjectSort) = context.dataStore.edit { it[Keys.SUBJECT_SORT] = sort.name }

    suspend fun setLanguage(language: Language) = context.dataStore.edit { it[Keys.LANGUAGE] = language.name }

    /** Vrací true, pokud klíč ještě nebyl doručen (a rovnou ho uloží). */
    suspend fun claimNotificationKey(key: String): Boolean {
        var claimed = false
        context.dataStore.edit { preferences ->
            val current = preferences[Keys.NOTIFIED] ?: emptySet()
            if (key in current) return@edit
            claimed = true
            val pruned = (current + key).sorted().takeLast(400).toSet()
            preferences[Keys.NOTIFIED] = pruned
        }
        return claimed
    }
}
