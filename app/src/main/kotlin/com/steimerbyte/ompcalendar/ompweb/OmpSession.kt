package com.steimerbyte.ompcalendar.ompweb

import android.content.Context
import android.content.Intent
import com.steimerbyte.ompcalendar.R
import com.steimerbyte.ompcalendar.activities.LoginActivity

internal object OmpPrefs {
    const val NAME = "omp_web_session"
    const val KEY_BASE_URL = "omp_base_url"
    const val KEY_USERNAME = "omp_username"
    const val KEY_COOKIE = "omp_session_cookie"
}

internal class OmpAndroidStorage(context: Context) : OmpSessionStore {
    private val prefs = context.applicationContext
        .getSharedPreferences(OmpPrefs.NAME, Context.MODE_PRIVATE)

    override fun baseUrl(): String = prefs.getString(OmpPrefs.KEY_BASE_URL, "").orEmpty()

    override fun username(): String = prefs.getString(OmpPrefs.KEY_USERNAME, "").orEmpty()

    override fun cookie(): String = prefs.getString(OmpPrefs.KEY_COOKIE, "").orEmpty()

    override fun saveSession(baseUrl: String, username: String, cookie: String) {
        prefs.edit()
            .putString(OmpPrefs.KEY_BASE_URL, baseUrl)
            .putString(OmpPrefs.KEY_USERNAME, username)
            .putString(OmpPrefs.KEY_COOKIE, cookie)
            .apply()
    }

    override fun updateCookie(cookie: String) {
        prefs.edit().putString(OmpPrefs.KEY_COOKIE, cookie).apply()
    }

    override fun clearCookie() {
        prefs.edit().remove(OmpPrefs.KEY_COOKIE).apply()
    }
}

object OmpSession {
    const val EXTRA_MESSAGE = "omp_login_message"

    private fun prefs(context: Context) = context.applicationContext
        .getSharedPreferences(OmpPrefs.NAME, Context.MODE_PRIVATE)

    fun baseUrl(context: Context): String =
        prefs(context).getString(OmpPrefs.KEY_BASE_URL, "").orEmpty()

    fun username(context: Context): String =
        prefs(context).getString(OmpPrefs.KEY_USERNAME, "").orEmpty()

    private fun cookie(context: Context): String =
        prefs(context).getString(OmpPrefs.KEY_COOKIE, "").orEmpty()

    /** Basis-URL und Sitzungscookie vorhanden. */
    fun isConfigured(context: Context): Boolean =
        baseUrl(context).isNotBlank() && cookie(context).isNotBlank()

    /** Cookie entfernen, Basis-URL und Benutzername fuer das Login-Formular behalten. */
    fun clearSession(context: Context) {
        prefs(context).edit().remove(OmpPrefs.KEY_COOKIE).apply()
    }

    /** Cookie entfernen und LoginActivity mit Begruendung starten. */
    fun handleUnauthorized(context: Context) {
        clearSession(context)
        val appContext = context.applicationContext
        val intent = Intent(appContext, LoginActivity::class.java).apply {
            putExtra(EXTRA_MESSAGE, appContext.getString(R.string.omp_session_expired))
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        }
        appContext.startActivity(intent)
    }
}

private val ompApiLock = Any()

@Volatile
private var ompApiInstance: OmpWebApi? = null

val Context.ompApi: OmpWebApi
    get() = ompApiInstance ?: synchronized(ompApiLock) {
        ompApiInstance ?: OmpWebApi(applicationContext).also { ompApiInstance = it }
    }
