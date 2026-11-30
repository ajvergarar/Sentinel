package com.sanmateo.sentinel.data

import android.content.Context
import android.content.SharedPreferences

/**
 * PATRÓN SINGLETON para las preferencias y la sesión.
 * Persistencia con SharedPreferences: la sesión y los ajustes se mantienen aunque se cierre la app.
 * Se inicializa una vez en SentinelApp.
 */
object PrefsManager {

    private const val FILE_NAME = "sentinel_prefs"
    private const val KEY_MONITORING = "monitoring_enabled"
    private const val KEY_INTERVAL = "interval_seconds"
    private const val KEY_SERVER = "server_url"
    private const val KEY_TOKEN = "token"
    private const val KEY_USERNAME = "username"
    private const val KEY_FULL_NAME = "full_name"
    private const val KEY_ROLE = "role"
    private const val KEY_LOGIN_AT = "login_at"
    private const val KEY_SHORTCUT = "shortcut_asked"

    /** La sesión dura 10 minutos; pasado ese tiempo la app pide iniciar sesión otra vez. */
    const val SESSION_MINUTES = 10L

    /** 10.0.2.2 es la forma en que el emulador de Android llega al localhost de tu PC. */
    const val DEFAULT_SERVER = "http://10.0.2.2:5000"

    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        if (!::prefs.isInitialized) {
            prefs = context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
        }
    }

    var monitoringEnabled: Boolean
        get() = prefs.getBoolean(KEY_MONITORING, true)
        set(value) = prefs.edit().putBoolean(KEY_MONITORING, value).apply()

    /** Cada cuántos segundos la app consulta al servidor. */
    var intervalSeconds: Int
        get() = prefs.getInt(KEY_INTERVAL, 5)
        set(value) = prefs.edit().putInt(KEY_INTERVAL, value).apply()

    var serverUrl: String
        get() = prefs.getString(KEY_SERVER, DEFAULT_SERVER) ?: DEFAULT_SERVER
        set(value) = prefs.edit().putString(KEY_SERVER, value).apply()

    // ---- Sesión ----
    var token: String?
        get() = prefs.getString(KEY_TOKEN, null)
        private set(value) = prefs.edit().putString(KEY_TOKEN, value).apply()

    val username: String get() = prefs.getString(KEY_USERNAME, "") ?: ""
    val fullName: String get() = prefs.getString(KEY_FULL_NAME, "") ?: ""
    val role: String get() = prefs.getString(KEY_ROLE, "analyst") ?: "analyst"

    private val loginAt: Long get() = prefs.getLong(KEY_LOGIN_AT, 0L)

    /** Hay sesión y todavía no pasaron los 10 minutos. */
    val isLoggedIn: Boolean
        get() = !token.isNullOrEmpty() && System.currentTimeMillis() - loginAt < SESSION_MINUTES * 60_000L

    var shortcutAsked: Boolean
        get() = prefs.getBoolean(KEY_SHORTCUT, false)
        set(value) = prefs.edit().putBoolean(KEY_SHORTCUT, value).apply()
    val isAdmin: Boolean get() = role == "admin"

    fun saveSession(token: String, username: String, fullName: String, role: String) {
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putString(KEY_USERNAME, username)
            .putString(KEY_FULL_NAME, fullName)
            .putString(KEY_ROLE, role)
            .putLong(KEY_LOGIN_AT, System.currentTimeMillis())
            .apply()
    }

    fun logout() {
        prefs.edit().remove(KEY_TOKEN).remove(KEY_USERNAME).remove(KEY_FULL_NAME).remove(KEY_ROLE).remove(KEY_LOGIN_AT).apply()
    }
}
