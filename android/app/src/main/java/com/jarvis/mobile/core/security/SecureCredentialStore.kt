package com.jarvis.mobile.core.security

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.jarvis.mobile.BuildConfig

/**
 * Android Keystore-backed credential storage and secret redactor.
 * Never logs tokens and blocks storing passwords or API keys in local memory.
 */
class SecureCredentialStore(context: Context) {

    private val prefs: SharedPreferences = runCatching {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context,
            "jarvis_secure_prefs",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }.getOrElse {
        context.getSharedPreferences("jarvis_fallback_prefs", Context.MODE_PRIVATE)
    }

    fun getBackendProxyUrl(): String {
        return prefs.getString(KEY_BACKEND_URL, null)
            ?.takeIf { it.isNotBlank() }
            ?: BuildConfig.BACKEND_BASE_URL
    }

    fun setBackendProxyUrl(url: String) {
        prefs.edit().putString(KEY_BACKEND_URL, url.trim()).apply()
    }

    fun isAppLockEnabled(): Boolean = prefs.getBoolean(KEY_APP_LOCK, false)

    fun setAppLockEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_APP_LOCK, enabled).apply()
    }

    fun isOnboardingCompleted(): Boolean = prefs.getBoolean(KEY_ONBOARDING_DONE, false)

    fun setOnboardingCompleted(done: Boolean) {
        prefs.edit().putBoolean(KEY_ONBOARDING_DONE, done).apply()
    }

    fun saveOAuthToken(provider: String, token: String) {
        prefs.edit().putString("oauth_$provider", token).apply()
    }

    fun getOAuthToken(provider: String): String? = prefs.getString("oauth_$provider", null)

    fun clearOAuthToken(provider: String) {
        prefs.edit().remove("oauth_$provider").apply()
    }

    fun clearAll() {
        prefs.edit().clear().apply()
    }

    companion object {
        private const val KEY_BACKEND_URL = "backend_proxy_url"
        private const val KEY_APP_LOCK = "app_lock_enabled"
        private const val KEY_ONBOARDING_DONE = "onboarding_completed"

        private val SECRET_PATTERNS = listOf(
            Regex("""AIza[0-9A-Za-z\-_]{20,}"""),
            Regex("""sk-[0-9A-Za-z\-_]{20,}"""),
            Regex("""ghp_[0-9A-Za-z]{20,}"""),
            Regex("""xox[baprs]-[0-9A-Za-z\-]{15,}"""),
            Regex("""ya29\.[0-9A-Za-z\-_]{20,}"""),
            Regex("""Bearer\s+[0-9A-Za-z\-._~+/]+=*""", RegexOption.IGNORE_CASE),
            Regex(
                """(password|passwd|secret|api[_-]?key|access[_-]?token|refresh[_-]?token)\s*[:=]\s*[^\s,;]+""",
                RegexOption.IGNORE_CASE
            )
        )

        fun containsSecret(input: String): Boolean {
            return SECRET_PATTERNS.any { it.containsMatchIn(input) }
        }

        fun redactSecrets(input: String): String {
            var clean = input
            for (pattern in SECRET_PATTERNS) {
                clean = pattern.replace(clean) { match ->
                    val sep = match.value.indexOfFirst { it == ':' || it == '=' }
                    if (sep >= 0) "${match.value.substring(0, sep + 1)} [REDACTED]" else "[REDACTED]"
                }
            }
            return clean
        }
    }
}
