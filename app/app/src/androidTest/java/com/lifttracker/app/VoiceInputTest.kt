package com.lifttracker.app

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertContentDescriptionContains
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lifttracker.app.ui.LiftTrackerRoot
import com.lifttracker.app.viewmodel.LiftTrackerViewModel
import com.lifttracker.app.viewmodel.MainTab
import com.lifttracker.app.viewmodel.SettingsSection
import com.lifttracker.app.voice.VocabularyPack
import com.lifttracker.app.voice.VoiceEngine
import com.lifttracker.app.voice.VoiceListener
import com.lifttracker.app.voice.VoiceRequest
import com.lifttracker.app.voice.VoiceSettings
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith

/**
 * Dictation into the app's text fields with a stand-in for the recognizer: what it is asked to
 * listen for, and what becomes of what it hears. No microphone, no stored workouts.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class VoiceInputTest {
    private val rule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule
    val rules: RuleChain = RuleChain.outerRule(AppLanguageRule("en")).around(rule)

    private val app get() = ApplicationProvider.getApplicationContext<LiftTrackerApp>()
    private lateinit var saved: VoiceSettings
    private val utterances = ArrayDeque<String>()
    private val requests = mutableListOf<VoiceRequest>()

    /** Keep listening until told to stop, like a real recognizer in the middle of a sentence. */
    private var keepsListening = false
    private var stops = 0

    /** Hears the next of [utterances] at each tap; an empty one is an error. */
    private inner class FakeEngine : VoiceEngine {
        private var finish: (() -> Unit)? = null
        override val needsMicrophone = false
        override fun start(request: VoiceRequest, listener: VoiceListener) {
            requests += request
            listener.onListening()
            if (keepsListening) {
                finish = { listener.onFinal(utterances.removeFirst()) }
                return
            }
            val heard = utterances.removeFirst()
            if (heard.isEmpty()) listener.onError("Nothing heard") else listener.onFinal(heard)
        }
        override fun stop() { stops++; finish?.invoke(); finish = null }
        override fun cancel() { finish = null }
    }

    @Before fun setUp() {
        saved = VoiceSettings.load(app)
        VoiceSettings.save(app, VoiceSettings())
        app.useVoiceEngineForTests { FakeEngine() }
    }

    @After fun tearDown() {
        app.useVoiceEngineForTests(null)
        VoiceSettings.save(app, saved)
    }

    private fun show(): LiftTrackerViewModel {
        val vm = LiftTrackerViewModel()
        rule.runOnUiThread { vm.voice.attach(app) }
        rule.setContent { LiftTrackerRoot(vm) }
        return vm
    }

    private fun openVoicePage(vm: LiftTrackerViewModel) {
        rule.runOnIdle { vm.openSettingsLayer(SettingsSection.VOICE) }
        rule.waitUntilAtLeastOneExists(hasTestTag("voice_try_mic"), 20_000)
    }

    /** Not by position: typing opens the keyboard, which moves the page while a tap is on its way. */
    private fun tap(tag: String) { rule.onNodeWithTag(tag).performSemanticsAction(SemanticsActions.OnClick) }

    private fun fieldText(tag: String) =
        rule.onNodeWithTag(tag).fetchSemanticsNode().config.getOrNull(SemanticsProperties.EditableText)?.text.orEmpty()

    /** Says [heard] into the try-it field and gives what ends up there. */
    private fun dictate(heard: String): String {
        rule.onNodeWithTag("voice_try").performTextReplacement("")
        val count = requests.size
        utterances += heard
        tap("voice_try_mic")
        rule.waitUntil(20_000) { requests.size > count && fieldText("voice_try").isNotEmpty() }
        return fieldText("voice_try")
    }

    @Test
    fun liftingWordsAreExpectedAndPutRightInBothLanguages() {
        openVoicePage(show())
        assertEquals("Front squat 3 sets", dictate("Front squad 3 sets"))
        assertEquals("今天做了哈克深蹲", dictate("今天做了哈克身蹲"))
        // Same sound, other characters: found with the phone's own pinyin.
        assertEquals("保加利亚分腿蹲四组", dictate("保加利亚份腿蹲四组"))
        assertEquals("今天练了 Romanian deadlift 三组", dictate("今天练了 Romanian deadlift 三组"))
        // Ordinary talk stays as it is.
        assertEquals("I was tired today, so I stopped early.", dictate("I was tired today, so I stopped early."))
        assertEquals("今天有点累，明天继续。", dictate("今天有点累，明天继续。"))

        val request = requests.first()
        val languages = (request.alsoLanguages + request.language).map { it.substringBefore('-') }.toSet()
        assertEquals(setOf("en", "zh"), languages)
        assertTrue(request.biasing.any { it.equals("Romanian deadlift", ignoreCase = true) })
        assertTrue(request.biasing.any { it == "罗马尼亚硬拉" })
    }

    @Test
    fun dictationIsAddedToWhatIsThereAndErrorsAreShown() {
        openVoicePage(show())
        rule.onNodeWithTag("voice_try").performTextInput("Leg day:")
        utterances += "back squat"
        tap("voice_try_mic")
        rule.waitUntil(20_000) { fieldText("voice_try") == "Leg day: back squat" }
        utterances += ""
        tap("voice_try_mic")
        rule.waitUntilAtLeastOneExists(hasText("Nothing heard", substring = true), 20_000)
        assertEquals("Leg day: back squat", fieldText("voice_try"))
    }

    @Test
    fun ownWordsAndPacksAreUsed() {
        val vm = show()
        openVoicePage(vm)
        val list = rule.onNodeWithTag("voice_settings_list")
        list.performScrollToNode(hasTestTag("voice_words_save"))
        rule.onNodeWithTag("voice_words").performTextReplacement("Zottmanator")
        tap("voice_words_save")
        val pack = VocabularyPack.entries.first()
        list.performScrollToNode(hasTestTag("voice_pack_${pack.name}"))
        tap("voice_pack_${pack.name}")
        rule.runOnIdle {
            assertEquals(listOf("Zottmanator"), VoiceSettings.load(app).ownWords)
            assertEquals(VocabularyPack.entries.toSet() - pack, VoiceSettings.load(app).packs)
        }
        list.performScrollToNode(hasTestTag("voice_try_mic"))
        dictate("hello there")
        assertTrue("Zottmanator" in requests.last().biasing)
    }

    @Test
    fun exercisesAreFoundBySayingThem() {
        val vm = show()
        rule.runOnIdle { vm.selectedTab = MainTab.EXERCISES }
        utterances += "Barbell bench press."
        tap("exercise_search_mic")
        rule.waitUntil(20_000) { vm.exerciseSearchQuery.equals("barbell bench press", ignoreCase = true) }
        rule.waitUntilAtLeastOneExists(hasText("Barbell Bench Press"), 20_000)
        // Said in Chinese in the English interface. It replaces the last search.
        utterances += "杠铃卧推。"
        tap("exercise_search_mic")
        rule.waitUntil(20_000) { vm.exerciseSearchQuery == "杠铃卧推" }
        rule.waitUntilAtLeastOneExists(hasText("Barbell Bench Press"), 20_000)
    }

    @Test
    fun leavingTheAppStopsRecordingAndKeepsWhatWasSaid() {
        openVoicePage(show())
        keepsListening = true
        utterances += "Leg day"
        tap("voice_try_mic")
        rule.waitUntil(20_000) { requests.size == 1 }
        rule.onNodeWithTag("voice_try_mic").assertContentDescriptionContains("Stop", substring = true, ignoreCase = true)
        assertEquals(0, stops)
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        assertEquals(1, stops)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.waitUntil(20_000) { fieldText("voice_try") == "Leg day" }
    }

    @Test
    fun theVoicePageSaysWhatIsInUse() {
        openVoicePage(show())
        rule.onNodeWithTag("voice_settings_list").performScrollToNode(hasTestTag("xasr_status"))
        rule.onNodeWithTag("xasr_status").assertTextContains("MB", substring = true)
    }
}
