package com.lifttracker.app

import android.app.LocaleManager
import android.content.Context
import android.os.Build
import android.os.LocaleList
import androidx.test.platform.app.InstrumentationRegistry
import com.lifttracker.app.l10n.L10n
import org.junit.Assume.assumeTrue
import org.junit.rules.ExternalResource

/**
 * Runs a test with the app's interface in [tag] ("zh-CN", "en") and puts the device's own choice back
 * afterwards. Must be the outer rule, so the activity already starts in that language.
 */
class AppLanguageRule(private val tag: String) : ExternalResource() {
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private var before: LocaleList = LocaleList.getEmptyLocaleList()

    override fun before() {
        assumeTrue("Needs Android 13", Build.VERSION.SDK_INT >= 33)
        before = manager().applicationLocales
        set(LocaleList.forLanguageTags(tag))
        awaitLanguage(if (tag.startsWith("zh")) "zh" else "en")
    }

    override fun after() {
        if (Build.VERSION.SDK_INT >= 33) set(before)
    }

    private fun manager() = context.getSystemService(LocaleManager::class.java)

    private fun set(locales: LocaleList) { manager().applicationLocales = locales }

    companion object {
        /** The system tells the running app about a new language a moment later. */
        fun awaitLanguage(language: String) {
            val end = System.currentTimeMillis() + 10_000
            while (L10n.language != language) {
                check(System.currentTimeMillis() < end) { "Still in ${L10n.language}, not $language" }
                Thread.sleep(50)
            }
        }
    }
}
