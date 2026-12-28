package com.lifttracker.app.l10n

import android.app.Activity
import android.app.LocaleManager
import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import android.os.LocaleList
import androidx.annotation.StringRes
import com.lifttracker.app.R
import java.util.Locale

/** The interface language the user picked. [SYSTEM] follows the phone (Chinese on a Simplified Chinese phone, else English). */
enum class AppLanguage(val tag: String) {
    SYSTEM(""),
    ENGLISH("en"),
    CHINESE("zh-CN");

    companion object {
        /** The choice a language tag stands for ("zh-Hans-CN" and "zh" are Chinese; anything else set by hand is English). */
        fun fromTag(tag: String?): AppLanguage = when {
            tag.isNullOrBlank() -> SYSTEM
            Locale.forLanguageTag(tag).language == "zh" -> CHINESE
            else -> ENGLISH
        }
    }
}

/**
 * The app's texts in the language in use, for screens, notifications and messages alike.
 *
 * Android 13 and newer keep an app's language themselves (it is also in the phone's Settings › Apps ›
 * Language), so [LocaleManager] holds the choice there. On older versions it is a preference, and
 * [wrap] gives activities a context in that language.
 *
 * Changing the language recreates the activity, so texts read with [str] while composing are never stale.
 */
object L10n {
    private const val PREFS = "lifttracker_language"
    private const val KEY = "language"

    @Volatile private var app: Context? = null
    /** Before Android 13: the resources in the chosen language. */
    @Volatile private var localized: Resources? = null

    /** Unit tests run without Android resources and look texts up here. */
    @Volatile internal var testTexts: ((Int) -> String)? = null

    /** Called by the application class before anything else runs. */
    fun init(context: Context) {
        app = context.applicationContext ?: context
        if (Build.VERSION.SDK_INT < 33) localized = localize(context, stored(context))
    }

    private val resources: Resources? get() = localized ?: app?.resources

    internal fun text(@StringRes id: Int): String =
        testTexts?.invoke(id) ?: resources?.getString(id) ?: "#$id"

    /** The language of the texts now shown: "en" or "zh". */
    val language: String get() = text(R.string.l10n_language)

    val isChinese: Boolean get() = language == "zh"

    /** For dates and numbers inside the app's texts. */
    val locale: Locale get() = if (isChinese) Locale.SIMPLIFIED_CHINESE else Locale.US

    fun current(context: Context): AppLanguage =
        if (Build.VERSION.SDK_INT >= 33) {
            val locales = context.getSystemService(LocaleManager::class.java).applicationLocales
            AppLanguage.fromTag(if (locales.isEmpty) "" else locales[0].toLanguageTag())
        } else {
            stored(context)
        }

    /** Switches the interface to [language]; the activity comes back in it. */
    fun set(activity: Activity, language: AppLanguage) {
        if (language == current(activity)) return
        if (Build.VERSION.SDK_INT >= 33) {
            activity.getSystemService(LocaleManager::class.java).applicationLocales = LocaleList.forLanguageTags(language.tag)
        } else {
            activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, language.name).apply()
            localized = localize(activity.applicationContext, language)
            activity.recreate()
        }
    }

    /** [base] in the chosen language, for an activity's `attachBaseContext`. */
    fun wrap(base: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return base
        val language = stored(base)
        return if (language == AppLanguage.SYSTEM) base else base.createConfigurationContext(configuration(base, language))
    }

    /** The phone's own languages, whatever language the app is set to. */
    fun systemLocales(context: Context? = app): List<Locale> {
        val list = if (Build.VERSION.SDK_INT >= 33 && context != null) {
            context.getSystemService(LocaleManager::class.java).systemLocales
        } else {
            Resources.getSystem().configuration.locales
        }
        return (0 until list.size()).map { list[it] }
    }

    private fun stored(context: Context): AppLanguage {
        val name = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        return AppLanguage.entries.firstOrNull { it.name == name } ?: AppLanguage.SYSTEM
    }

    private fun configuration(context: Context, language: AppLanguage) =
        Configuration(context.resources.configuration).apply { setLocales(LocaleList(Locale.forLanguageTag(language.tag))) }

    private fun localize(context: Context, language: AppLanguage): Resources? =
        if (language == AppLanguage.SYSTEM) null else context.createConfigurationContext(configuration(context, language)).resources
}

/**
 * A text of the app in the language in use, with `%1$s`-style places filled in from [args].
 * Works outside composables too (messages, notifications, menus). See [L10n].
 */
fun str(@StringRes id: Int, vararg args: Any?): String {
    val text = L10n.text(id)
    return if (args.isEmpty()) text else String.format(L10n.locale, text, *args)
}
