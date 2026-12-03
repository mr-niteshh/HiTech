package com.hitech.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.themeStore: DataStore<Preferences> by preferencesDataStore(name = "hitech_theme")

/** Remembers the theme the user picked (kept after logout, it is a device preference). */
@Singleton
class ThemeStore @Inject constructor(@ApplicationContext private val context: Context) {
    private val key = stringPreferencesKey("theme")

    val theme: Flow<String> = context.themeStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { it[key] ?: if (com.hitech.BuildConfig.APP_KIND == "admin") "ocean" else "classic" }

    private val greetKey = stringPreferencesKey("last_greeted")

    val lastGreeted: Flow<String> = context.themeStore.data
        .catch { emit(androidx.datastore.preferences.core.emptyPreferences()) }
        .map { it[greetKey] ?: "" }

    suspend fun markGreeted(value: String) {
        context.themeStore.edit { it[greetKey] = value }
    }

    suspend fun set(id: String) {
        context.themeStore.edit { it[key] = id }
    }
}
