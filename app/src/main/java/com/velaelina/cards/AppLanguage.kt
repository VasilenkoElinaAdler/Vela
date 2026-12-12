package com.velaelina.cards

import android.content.Context
import android.content.res.Configuration
import android.content.pm.ApplicationInfo
import java.util.Locale

/** Explicit application locale, never inferred from the current Android system language. */
internal enum class AppLanguage(val tag: String, val labelRes: Int) {
    ES("es", R.string.locale_es),
    EN("en", R.string.locale_en),
    FR("fr", R.string.locale_fr),
    RU("ru", R.string.locale_ru);

    fun localizedContext(context: Context): Context =
        context.createConfigurationContext(Configuration(context.resources.configuration).apply {
            setLocale(Locale.forLanguageTag(tag))
        })

    companion object {
        private const val KEY = "app_locale_v1"
        // Debug QA can select all locales; non-debug activation requires final acceptance.
        fun developmentPreview(context: Context): Boolean =
            context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0

        fun restore(context: Context): AppLanguage {
            if (!developmentPreview(context)) return ES
            val tag = context.getSharedPreferences("vela_progress", Context.MODE_PRIVATE).getString(KEY, "es")
            return entries.firstOrNull { it.tag == tag } ?: ES
        }

        fun select(context: Context, language: AppLanguage): Boolean {
            if (!developmentPreview(context) && language != ES) return false
            val prefs = context.getSharedPreferences("vela_progress", Context.MODE_PRIVATE)
            return synchronized(prefs) {
                val previous = prefs.getString(KEY, null)
                if (prefs.edit().putString(KEY, language.tag).commit()) true
                else {
                    prefs.edit().putString(KEY, previous).commit()
                    false
                }
            }
        }
    }
}
