package com.lifttracker.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lifttracker.app.l10n.AppLanguage
import com.lifttracker.app.l10n.L10n
import com.lifttracker.app.viewmodel.LiftTrackerViewModel
import com.lifttracker.app.viewmodel.SettingsSection
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/** Settings › Language in the real app. Only opens settings: nothing of the user's is changed. */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class LanguageSwitchTest {
    private val rule = createEmptyComposeRule()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(AppLanguageRule("en")).around(rule)

    private fun viewModel(scenario: ActivityScenario<MainActivity>): LiftTrackerViewModel {
        lateinit var vm: LiftTrackerViewModel
        scenario.onActivity { vm = ViewModelProvider(it)[LiftTrackerViewModel::class.java] }
        return vm
    }

    @Test
    fun choosingALanguageBringsTheAppBackInItAtTheSamePlace() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            val vm = viewModel(scenario)
            rule.waitUntil(30_000) { vm.exercises.size > 1_000 }
            scenario.onActivity { vm.openSettingsLayer() }
            // Found from English by its Chinese name.
            rule.onNodeWithTag("settings_hub_list").performScrollToNode(hasText("Language · 语言"))
            rule.onNode(hasText("Language · 语言")).performClick()
            rule.waitUntilAtLeastOneExists(hasTestTag("language_CHINESE"), 20_000)
            rule.onNodeWithTag("language_CHINESE").performClick()

            rule.waitUntilAtLeastOneExists(hasText("语言"), 10_000)
            assertTrue(L10n.isChinese)
            scenario.onActivity { assertEquals(AppLanguage.CHINESE, L10n.current(it)) }
            assertEquals("the view model survives", vm, viewModel(scenario))
            assertEquals(SettingsSection.LANGUAGE, vm.activeSettingsSubScreen)
            // What the view model keeps as text is made again.
            rule.waitUntil(30_000) { vm.findExercise("ex_bench_press")?.summaryNotes.orEmpty().contains("胸大肌") }

            rule.onNodeWithTag("language_ENGLISH").performClick()
            rule.waitUntilAtLeastOneExists(hasText("Language"), 10_000)
            assertEquals("en", L10n.language)
            rule.waitUntil(30_000) { vm.findExercise("ex_bench_press")?.summaryNotes.orEmpty().contains("pectorals") }
        }
    }
}
