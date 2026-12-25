package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.JournalThemeId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.myStoryDataStore: DataStore<Preferences> by preferencesDataStore(name = "my_story_prefs")

class PreferencesStore(private val context: Context) {
    private val appContext = context.applicationContext

    val themeIdFlow: Flow<JournalThemeId> = appContext.myStoryDataStore.data.map { prefs ->
        JournalThemeId.fromRaw(prefs[KEY_THEME_ID])
    }

    val currentQuestionIdFlow: Flow<String?> = appContext.myStoryDataStore.data.map { prefs ->
        prefs[KEY_DAILY_QUESTION_ID]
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

    companion object {
        private val KEY_THEME_ID = stringPreferencesKey("theme_id")
        private val KEY_DAILY_QUESTION_ID = stringPreferencesKey("daily_question_id")
    }
}
