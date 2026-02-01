package com.example.venturetravels.i18n

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

object LanguageManager {

    private const val PREFS = "language_prefs"
    private const val KEY_LANG = "app_language"
    /*
     * Supported tags:
     *  ""   → follow system default
     *  "en" → English
     *  "af" → Afrikaans
     *  "fr" → French
     *  "zu" → isiZulu
     *  "es" → Spanish
     *  "it" → Italian
     *  "nl" → Dutch
     */
    private val SUPPORTED_TAGS = setOf(
        "",
        "en", // English
        "af", // Afrikaans
        "fr", // French
        "zu", // isiZulu
        "es", // Spanish
        "it", // Italian
        "nl"  // Dutch
    )

    /**
     * Apply the last saved language on app start.
     * If nothing was saved, it follows the system language.
     */
    fun applySavedLanguage(context: Context) {
        val storedTag = context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LANG, "") ?: ""

        val tag = sanitizeTag(storedTag)
        setLanguage(tag, persist = false, context = context)
    }

    /**
     * Change the app language at runtime.
     *
     * @param tag BCP-47 language tag:
     *  - ""   → follow system default
     *  - "en" → English
     *  - "af" → Afrikaans
     *  - "fr" → French
     *  - "zu" → isiZulu
     *  - "es" → Spanish
     *  - "it" → Italian
     *  - "nl" → Dutch
     *
     * @param persist whether to store the choice in SharedPreferences
     *                (default true – use false when just re-applying on startup).
     */
    fun setLanguage(tag: String, persist: Boolean = true, context: Context? = null) {
        val safeTag = sanitizeTag(tag)

        val locales = if (safeTag.isBlank()) {
            // Empty list = follow system
            LocaleListCompat.getEmptyLocaleList()
        } else {
            LocaleListCompat.forLanguageTags(safeTag)
        }

        AppCompatDelegate.setApplicationLocales(locales)

        if (persist && context != null) {
            saveLanguage(context, safeTag)
        }
    }

    /**
     * Save the given language tag so it can be restored next launch.
     */
    fun saveLanguage(context: Context, tag: String) {
        val safeTag = sanitizeTag(tag)
        context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LANG, safeTag)
            .apply()
    }

    /**
     * Ensure the tag is one of the supported ones.
     * If not, fall back to "" (follow system).
     */
    private fun sanitizeTag(tag: String): String {
        return if (SUPPORTED_TAGS.contains(tag)) tag else ""
    }
}
