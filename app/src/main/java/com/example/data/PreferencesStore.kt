package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.JournalThemeId
import com.example.data.model.StoryDraft
import com.example.reminder.ReminderFrequency
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.myStoryDataStore: DataStore<Preferences> by preferencesDataStore(name = "my_story_prefs")

data class ReminderSettings(
    val enabled: Boolean = false,
    val frequency: ReminderFrequency = ReminderFrequency.DAILY,
    val hour: Int = 20,
    val minute: Int = 0
)

class PreferencesStore(private val context: Context) {
    private val appContext = context.applicationContext

    val themeIdFlow: Flow<JournalThemeId> = appContext.myStoryDataStore.data.map { prefs ->
        JournalThemeId.fromRaw(prefs[KEY_THEME_ID])
    }

    val currentQuestionIdFlow: Flow<String?> = appContext.myStoryDataStore.data.map { prefs ->
        prefs[KEY_DAILY_QUESTION_ID]
    }

    val reminderSettingsFlow: Flow<ReminderSettings> = appContext.myStoryDataStore.data.map { prefs ->
        ReminderSettings(
            enabled = prefs[KEY_REMINDER_ENABLED] ?: false,
            frequency = ReminderFrequency.fromRaw(prefs[KEY_REMINDER_FREQUENCY]),
            hour = prefs[KEY_REMINDER_HOUR] ?: 20,
            minute = prefs[KEY_REMINDER_MINUTE] ?: 0
        )
    }

    suspend fun saveThemeId(themeId: JournalThemeId) {
        appContext.myStoryDataStore.edit { prefs ->
            prefs[KEY_THEME_ID] = themeId.name
        }
    }

    suspend fun saveDailyQuestionId(questionId: String) {
        appContext.myStoryDataStore.edit { prefs ->
            prefs[KEY_DAILY_QUESTION_ID] = questionId
        }
    }

    suspend fun saveReminderSettings(settings: ReminderSettings) {
        appContext.myStoryDataStore.edit { prefs ->
            prefs[KEY_REMINDER_ENABLED] = settings.enabled
            prefs[KEY_REMINDER_FREQUENCY] = settings.frequency.name
            prefs[KEY_REMINDER_HOUR] = settings.hour.coerceIn(0, 23)
            prefs[KEY_REMINDER_MINUTE] = settings.minute.coerceIn(0, 59)
        }
    }

    suspend fun saveDraft(draft: StoryDraft) {
        val safeKey = draftKey(draft.questionId)
        appContext.myStoryDataStore.edit { prefs ->
            if (!draft.hasContent()) {
                prefs.remove(stringPreferencesKey("${safeKey}_title"))
                prefs.remove(stringPreferencesKey("${safeKey}_body"))
                prefs.remove(stringPreferencesKey("${safeKey}_mood"))
                prefs.remove(stringPreferencesKey("${safeKey}_stage"))
            } else {
                prefs[stringPreferencesKey("${safeKey}_title")] = draft.title
                prefs[stringPreferencesKey("${safeKey}_body")] = draft.body
                prefs[stringPreferencesKey("${safeKey}_mood")] = draft.mood
                prefs[stringPreferencesKey("${safeKey}_stage")] = draft.lifeStage
            }
        }
    }

    suspend fun loadDraft(questionId: String): StoryDraft? {
        val safeKey = draftKey(questionId)
        val prefs = appContext.myStoryDataStore.data.first()
        val draft = StoryDraft(
            questionId = questionId,
            title = prefs[stringPreferencesKey("${safeKey}_title")].orEmpty(),
            body = prefs[stringPreferencesKey("${safeKey}_body")].orEmpty(),
            mood = prefs[stringPreferencesKey("${safeKey}_mood")].orEmpty(),
            lifeStage = prefs[stringPreferencesKey("${safeKey}_stage")].orEmpty()
        )
        return draft.takeIf { it.hasContent() }
    }

    suspend fun clearDraft(questionId: String) {
        val safeKey = draftKey(questionId)
        appContext.myStoryDataStore.edit { prefs ->
            prefs.remove(stringPreferencesKey("${safeKey}_title"))
            prefs.remove(stringPreferencesKey("${safeKey}_body"))
            prefs.remove(stringPreferencesKey("${safeKey}_mood"))
            prefs.remove(stringPreferencesKey("${safeKey}_stage"))
        }
    }

    suspend fun clearAll() {
        appContext.myStoryDataStore.edit { prefs ->
            prefs.clear()
        }
    }

    private fun draftKey(questionId: String): String =
        "draft_${questionId.replace(Regex("[^a-zA-Z0-9_-]"), "_")}"

    companion object {
        private val KEY_THEME_ID = stringPreferencesKey("theme_id")
        private val KEY_DAILY_QUESTION_ID = stringPreferencesKey("daily_question_id")
        private val KEY_REMINDER_ENABLED = booleanPreferencesKey("reminder_enabled")
        private val KEY_REMINDER_FREQUENCY = stringPreferencesKey("reminder_frequency")
        private val KEY_REMINDER_HOUR = intPreferencesKey("reminder_hour")
        private val KEY_REMINDER_MINUTE = intPreferencesKey("reminder_minute")
    }
}
