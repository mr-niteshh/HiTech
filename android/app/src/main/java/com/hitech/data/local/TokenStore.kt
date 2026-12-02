package com.hitech.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.hitech.data.remote.TokenResponse
import com.hitech.domain.model.Role
import com.hitech.domain.model.Session
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val Context.sessionStore: DataStore<Preferences> by preferencesDataStore(name = "hitech_session")

/**
 * Holds the login session. Tokens live in the app's private storage (backup is disabled in the
 * manifest). For extra hardening you can later wrap these values with Android Keystore encryption.
 */
@Singleton
class TokenStore @Inject constructor(@ApplicationContext private val context: Context) {

    private object K {
        val ACCESS = stringPreferencesKey("access")
        val REFRESH = stringPreferencesKey("refresh")
        val USER_ID = stringPreferencesKey("user_id")
        val USERNAME = stringPreferencesKey("username")
        val FULL_NAME = stringPreferencesKey("full_name")
        val ROLE = stringPreferencesKey("role")
        val ADMIN = booleanPreferencesKey("is_admin")
        val REMEMBER = booleanPreferencesKey("remember")
    }

    val session: Flow<Session?> = context.sessionStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { p ->
            val role = Role.from(p[K.ROLE])
            val access = p[K.ACCESS]
            val refresh = p[K.REFRESH]
            if (role == null || access == null || refresh == null) null
            else Session(
                accessToken = access,
                refreshToken = refresh,
                userId = p[K.USER_ID].orEmpty(),
                username = p[K.USERNAME].orEmpty(),
                fullName = p[K.FULL_NAME].orEmpty(),
                role = role,
                isAdmin = p[K.ADMIN] ?: true,
            )
        }
        .distinctUntilChanged()

    suspend fun saveLogin(resp: TokenResponse, remember: Boolean) {
        context.sessionStore.edit {
            it[K.ACCESS] = resp.accessToken
            it[K.REFRESH] = resp.refreshToken
            it[K.USER_ID] = resp.user.id
            it[K.USERNAME] = resp.user.username
            it[K.FULL_NAME] = resp.user.fullName
            it[K.ROLE] = resp.user.role
            it[K.ADMIN] = resp.user.isAdmin ?: true
            it[K.REMEMBER] = remember
        }
    }

    /** After refresh / password change: new tokens, keep everything else. */
    suspend fun saveTokens(resp: TokenResponse) {
        context.sessionStore.edit {
            it[K.ACCESS] = resp.accessToken
            it[K.REFRESH] = resp.refreshToken
            it[K.FULL_NAME] = resp.user.fullName
            resp.user.isAdmin?.let { a -> it[K.ADMIN] = a }
        }
    }

    suspend fun clear() {
        context.sessionStore.edit { it.clear() }
    }

    /** "Remember me" off => the session only lasts until the app is closed. */
    suspend fun clearIfNotRemembered() {
        context.sessionStore.edit { if (it[K.REMEMBER] != true) it.clear() }
    }
}
