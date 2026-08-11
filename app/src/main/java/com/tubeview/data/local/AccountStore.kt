package com.tubeview.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

// Separate DataStore file for the signed-in YouTube account session.
private val Context.accountDataStore by preferencesDataStore(name = "tubeview_account")

/**
 * A single HTTP cookie from the YouTube/Google login, persisted locally.
 * NOTE: cookies are stored in plain DataStore (local app-private storage only).
 * They are never uploaded anywhere.
 */
@Serializable
data class CookieEntry(
    val name: String,
    val value: String,
    val domain: String = ".youtube.com"
)

/**
 * Persists the signed-in YouTube account cookies (SID/SAPISID/HSID/...).
 * The in-memory [com.tubeview.data.auth.SessionManager] uses these to sign
 * InnerTube + NewPipe requests.
 */
class AccountStore(private val context: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private val COOKIES_KEY = stringPreferencesKey("cookies")

    suspend fun saveCookies(cookies: List<CookieEntry>) {
        context.accountDataStore.edit { it[COOKIES_KEY] = json.encodeToString(cookies) }
    }

    suspend fun loadCookies(): List<CookieEntry> = decode(context.accountDataStore.data.first()[COOKIES_KEY])

    fun cookiesFlow(): Flow<List<CookieEntry>> =
        context.accountDataStore.data.map { prefs -> decode(prefs[COOKIES_KEY]) }

    fun isLoggedInFlow(): Flow<Boolean> = cookiesFlow().map { list ->
        list.any { it.name == "SAPISID" || it.name == "__Secure-1PAPISID" }
    }

    suspend fun clear() {
        context.accountDataStore.edit { it.remove(COOKIES_KEY) }
    }

    private fun decode(raw: String?): List<CookieEntry> =
        try { if (raw.isNullOrBlank()) emptyList() else json.decodeFromString(raw) }
        catch (_: Exception) { emptyList() }
}
