package com.lifttracker.app

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.lifttracker.app.ui.LiftTrackerRoot
import com.lifttracker.app.viewmodel.LiftTrackerViewModel
import com.lifttracker.app.viewmodel.SettingsSection
import com.lifttracker.app.voice.SpeechModelSource
import com.lifttracker.app.voice.SpeechModels
import com.lifttracker.app.voice.XAsrRuntime
import com.lifttracker.app.voice.VoiceEngineChoice
import com.lifttracker.app.voice.VoiceSettings
import com.lifttracker.app.voice.XAsrModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.apache.commons.compress.archivers.tar.TarArchiveEntry
import org.apache.commons.compress.archivers.tar.TarArchiveOutputStream
import org.apache.commons.compress.compressors.bzip2.BZip2CompressorOutputStream
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.InetAddress
import java.net.ServerSocket
import java.security.MessageDigest

/**
 * Settings › Voice Input downloads the X-ASR model, switches voice input to it, and deletes it. The
 * "model" is a small stand-in served from this device, installed into a folder of the test's own,
 * so a real downloaded model is never touched.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class SpeechModelSettingsTest {
    private val rule = createComposeRule()
    @get:Rule val rules: RuleChain = RuleChain.outerRule(AppLanguageRule("en")).around(rule)
    private val app get() = ApplicationProvider.getApplicationContext<LiftTrackerApp>()
    private lateinit var saved: VoiceSettings
    private lateinit var work: File
    private lateinit var server: ServerSocket
    private lateinit var serverThread: Thread
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val vad = "silero".toByteArray()
    private val root = "x-asr-test"

    /** One SentencePiece piece, "▁a" with score -1. */
    private val bpeModel = byteArrayOf(0x0A, 0x0B, 0x0A, 0x04) + "▁a".toByteArray() + byteArrayOf(0x15, 0x00, 0x00, 0x80.toByte(), 0xBF.toByte())

    private val archive: ByteArray by lazy {
        val out = ByteArrayOutputStream()
        TarArchiveOutputStream(BZip2CompressorOutputStream(out)).use { tar ->
            val files = listOf(
                XAsrModel.ENCODER to "encoder".toByteArray(),
                XAsrModel.DECODER to "decoder".toByteArray(),
                XAsrModel.JOINER to "joiner".toByteArray(),
                XAsrModel.TOKENS to "<blk> 0\n".toByteArray(),
                "bpe.model" to bpeModel,
            )
            for ((name, data) in files) {
                tar.putArchiveEntry(TarArchiveEntry("$root/$name").apply { size = data.size.toLong() })
                tar.write(data)
                tar.closeArchiveEntry()
            }
        }
        out.toByteArray()
    }

    private fun sha(bytes: ByteArray) = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Before fun setUp() {
        saved = VoiceSettings.load(app)
        VoiceSettings.save(app, VoiceSettings())
        work = File(app.cacheDir, "speech-settings-test-${System.nanoTime()}")
        server = ServerSocket(0, 10, InetAddress.getByName("127.0.0.1"))
        serverThread = Thread {
            while (!server.isClosed) {
                val socket = runCatching { server.accept() }.getOrNull() ?: break
                socket.use { s ->
                    val reader = s.getInputStream().bufferedReader()
                    val path = reader.readLine()?.split(' ')?.getOrNull(1).orEmpty()
                    while (reader.readLine()?.isNotEmpty() == true) Unit
                    val body = if (path.endsWith("vad.onnx")) vad else archive
                    val out = s.getOutputStream()
                    out.write("HTTP/1.1 200 OK\r\nContent-Length: ${body.size}\r\nConnection: close\r\n\r\n".toByteArray())
                    out.write(body)
                    out.flush()
                }
            }
        }.apply { isDaemon = true; start() }
    }

    @After fun tearDown() {
        app.useSpeechModelsForTests(null)
        scope.cancel()
        server.close()
        serverThread.join(5_000)
        work.deleteRecursively()
        VoiceSettings.save(app, saved)
    }

    private fun useModels(archiveSha: String = sha(archive)) {
        val source = SpeechModelSource(
            archiveUrl = "http://127.0.0.1:${server.localPort}/model.tar.bz2",
            archiveSha256 = archiveSha,
            archiveBytes = archive.size.toLong(),
            archiveRoot = root,
            vadUrl = "http://127.0.0.1:${server.localPort}/vad.onnx",
            vadSha256 = sha(vad),
            vadBytes = vad.size.toLong(),
            installedBytes = 1_000,
        )
        app.useSpeechModelsForTests(SpeechModels(File(work, "speech"), File(work, "downloads"), source, scope, onRemoved = { XAsrRuntime.releaseForRemoval() }))
    }

    /** The voice page of the app without storage: the device's workouts are never read. */
    private fun openVoicePage() {
        val vm = LiftTrackerViewModel()
        rule.runOnUiThread { vm.voice.attach(app) }
        rule.setContent { LiftTrackerRoot(vm) }
        rule.runOnIdle { vm.openSettingsLayer(SettingsSection.VOICE) }
        scrollTo("xasr_status")
    }

    private fun scrollTo(tag: String) {
        rule.waitUntilAtLeastOneExists(hasTestTag("voice_settings_list"), 20_000)
        rule.onNodeWithTag("voice_settings_list").performScrollToNode(hasTestTag(tag))
    }

    /** Who a dictation started now would use. */
    private fun engineInUse() =
        if (VoiceSettings.load(app).engine == VoiceEngineChoice.XASR && app.speechModels.isInstalled()) VoiceEngineChoice.XASR else VoiceEngineChoice.PHONE

    @Test fun downloadSwitchesVoiceInputToTheModelAndDeleteGoesBack() {
        useModels()
        assertEquals(VoiceEngineChoice.PHONE, engineInUse())
        openVoicePage()
        rule.onNodeWithTag("xasr_status").assertTextContains("Not downloaded", substring = true)
        // Until the model is here, the phone's recognizer and its languages are offered.
        scrollTo("voice_lang_AUTO")

        scrollTo("xasr_download"); rule.onNodeWithTag("xasr_download").performClick()
        rule.waitUntilAtLeastOneExists(hasText("Installed", substring = true), 10_000)
        rule.onNodeWithTag("xasr_status").assertTextContains("in use", substring = true)
        assertTrue(app.speechModels.isInstalled())
        assertEquals(VoiceEngineChoice.XASR, engineInUse())
        // X-ASR needs no language: the phone recognizer's settings step aside.
        rule.waitUntil(20_000) { rule.onAllNodes(hasTestTag("voice_lang_AUTO")).fetchSemanticsNodes().isEmpty() }

        // Choosing the phone's recognizer keeps the model but stops using it.
        scrollTo("voice_engine_PHONE"); rule.onNodeWithTag("voice_engine_PHONE").performClick()
        assertEquals(VoiceEngineChoice.PHONE, VoiceSettings.load(app).engine)
        assertEquals(VoiceEngineChoice.PHONE, engineInUse())
        rule.onNodeWithTag("xasr_status").assertTextContains("not in use", substring = true)
        scrollTo("voice_engine_XASR"); rule.onNodeWithTag("voice_engine_XASR").performClick()

        scrollTo("xasr_delete"); rule.onNodeWithTag("xasr_delete").performClick()
        rule.onNodeWithTag("xasr_delete_confirm").performClick()
        rule.waitUntilAtLeastOneExists(hasText("Not downloaded", substring = true), 20_000)
        assertFalse(app.speechModels.isInstalled())
        assertEquals(VoiceEngineChoice.PHONE, engineInUse())
    }

    @Test fun aDamagedDownloadSaysSoAndInstallsNothing() {
        useModels(archiveSha = "0".repeat(64))
        openVoicePage()
        scrollTo("xasr_download"); rule.onNodeWithTag("xasr_download").performClick()
        rule.waitUntilAtLeastOneExists(hasTestTag("xasr_error"), 10_000)
        rule.onNodeWithTag("xasr_error").assertTextContains("checksum", substring = true)
        rule.onNodeWithTag("xasr_status").assertTextContains("Not downloaded", substring = true)
        assertFalse(app.speechModels.isInstalled())
    }
}
