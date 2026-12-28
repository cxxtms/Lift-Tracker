package com.lifttracker.app

import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.lifttracker.app.voice.AudioInput
import com.lifttracker.app.voice.SpeechModelInstaller
import com.lifttracker.app.voice.SpeechModels
import com.lifttracker.app.voice.VoiceDictionary
import com.lifttracker.app.voice.VoiceListener
import com.lifttracker.app.voice.VoiceRequest
import com.lifttracker.app.voice.VoiceSettings
import com.lifttracker.app.voice.XAsrModel
import com.lifttracker.app.voice.XAsrRuntime
import com.lifttracker.app.voice.XAsrVoiceEngine
import org.junit.AfterClass
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.DataInputStream
import java.io.EOFException
import java.io.File
import java.io.InputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * The real X-ASR model on recordings with known words, run through the same engine dictation uses
 * (voice detector, stretches, hotwords), with a WAV file in place of the microphone.
 *
 * Needs the model archive, silero_vad.onnx and the WAV files in /data/local/tmp/xasr-test/ on the
 * device (pushed by hand, 137 MB); without them every test here is skipped. The model is installed
 * into a folder of the test's own, never the app's.
 */
@RunWith(AndroidJUnit4::class)
class XAsrRecognitionTest {
    private val app get() = ApplicationProvider.getApplicationContext<LiftTrackerApp>()

    /** 16-bit mono 16 kHz PCM from a WAV file. */
    private class WavInput(private val file: File) : AudioInput {
        private var input: DataInputStream? = null
        private var left = 0L

        override fun open(): Boolean {
            val stream = DataInputStream(file.inputStream().buffered())
            fun int32() = Integer.reverseBytes(stream.readInt())
            fun int16() = java.lang.Short.reverseBytes(stream.readShort()).toInt()
            check(stream.readInt() == 0x52494646) { "Not RIFF" }
            int32()
            check(stream.readInt() == 0x57415645) { "Not WAVE" }
            while (true) {
                val id = stream.readInt()
                val size = int32().toLong() and 0xFFFFFFFFL
                when (id) {
                    0x666d7420 -> { // "fmt "
                        check(int16() == 1 && int16() == 1) { "Not mono PCM" }
                        check(int32() == 16_000) { "Not 16 kHz" }
                        stream.skipBytes(6)
                        check(int16() == 16) { "Not 16-bit" }
                        stream.skipBytes((size - 16).toInt())
                    }
                    0x64617461 -> { left = size / 2; break } // "data"
                    else -> stream.skipBytes(size.toInt())
                }
            }
            input = stream
            return true
        }

        override fun read(buffer: FloatArray): Int {
            val stream = input ?: return -1
            if (left <= 0) return -1
            val n = minOf(buffer.size.toLong(), left).toInt()
            try {
                for (i in 0 until n) buffer[i] = java.lang.Short.reverseBytes(stream.readShort()) / 32768f
            } catch (e: EOFException) {
                return -1
            }
            left -= n
            return n
        }

        override fun close() { input?.close(); input = null }
    }

    private class Heard(val text: String, val partials: Int, val millis: Long)

    private fun transcribe(wav: String, words: List<String> = emptyList()): Heard {
        val done = CountDownLatch(1)
        var final: String? = null
        var error: String? = null
        var partials = 0
        val engine = XAsrVoiceEngine(model) { WavInput(File(fixtures, wav)) }
        val started = SystemClock.elapsedRealtime()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            engine.start(
                VoiceRequest(language = "", biasing = words),
                object : VoiceListener {
                    override fun onPartial(text: String) { partials++ }
                    override fun onFinal(text: String) { final = text; done.countDown() }
                    override fun onError(message: String) { error = message; done.countDown() }
                },
            )
        }
        assertTrue("$wav took too long", done.await(180, TimeUnit.SECONDS))
        val millis = SystemClock.elapsedRealtime() - started
        val text = final ?: throw AssertionError("$wav: $error")
        Log.i(TAG, "$wav words=$words → \"$text\" ($partials partials, $millis ms)")
        return Heard(text, partials, millis)
    }

    @Before fun installOnce() {
        assumeTrue("X-ASR test files aren't on the device", available)
        if (installed) return
        val archive = File(fixtures, "model.tar.bz2")
        val vad = File(fixtures, XAsrModel.VAD)
        assertEquals(XAsrModel.SOURCE.archiveSha256, SpeechModels.sha256(archive))
        assertEquals(XAsrModel.SOURCE.vadSha256, SpeechModels.sha256(vad))
        val started = SystemClock.elapsedRealtime()
        SpeechModelInstaller.install(archive, vad, XAsrModel.SOURCE, model)
        Log.i(TAG, "installed in ${SystemClock.elapsedRealtime() - started} ms")
        // 136 MB the emulator needn't keep while the model runs.
        archive.delete()
        installed = true
    }

    @Test fun vocabIsBuiltFromTheModelsPieces() {
        val lines = File(model, XAsrModel.VOCAB).readLines()
        assertEquals(5000, lines.size)
        assertEquals(listOf("<blk>\t0.0", "<sos/eos>\t0.0", "▁,\t0.0"), lines.take(3))
        assertTrue(lines.any { it.startsWith("▁the\t-3.41") })
        // Every piece the recognizer can write, in the same order as its tokens.
        val tokens = File(model, XAsrModel.TOKENS).readLines().map { it.substringBefore(' ') }
        assertEquals(tokens, lines.map { it.substringBefore('\t') })
    }

    @Test fun english() {
        val heard = transcribe("en_squat.wav").text.lowercase()
        assertTrue(heard, "squat" in heard && "kilos" in heard)
    }

    @Test fun chinese() {
        val heard = transcribe("zh_bench.wav").text
        assertTrue(heard, "卧推" in heard && "公斤" in heard)
    }

    @Test fun chineseWithEnglishWords() {
        val heard = transcribe("mixed_deadlift.wav").text
        assertTrue(heard, "今天" in heard && "deadlift" in heard.lowercase().replace(" ", ""))
    }

    /** With the lifting words as hotwords and the dictionary's fixes, as dictation in the app does it. */
    @Test fun liftingWordsComeOutRight() {
        val dictionary = VoiceDictionary.of(VoiceSettings(), emptyList())
        val corrector = dictionary.corrector()
        fun said(wav: String) = corrector.correct(transcribe(wav, dictionary.biasing).text).text
        assertTrue(said("en_rdl.wav").contains("Romanian deadlift", ignoreCase = true))
        assertTrue(said("en_snatch.wav").contains("clean and jerk", ignoreCase = true))
        assertTrue("保加利亚分腿蹲" in said("zh_bulgarian.wav"))
        assertTrue("罗马尼亚硬拉" in said("zh_rdl.wav"))
    }

    @Test fun theVocabularyDoesNotPutWordsIntoOtherSpeech() {
        val dictionary = VoiceDictionary.of(VoiceSettings(), emptyList())
        val plain = transcribe("en_plain.wav").text
        assertEquals(plain, dictionary.corrector().correct(transcribe("en_plain.wav", dictionary.biasing).text).text)
        val plainChinese = transcribe("zh_plain.wav").text
        assertEquals(plainChinese, dictionary.corrector().correct(transcribe("zh_plain.wav", dictionary.biasing).text).text)
    }

    companion object {
        private const val TAG = "XAsrTest"
        private const val ON_DEVICE = "/data/local/tmp/xasr-test"
        /**
         * The recordings are made on a Mac (16 kHz mono WAV) with
         * `say -v <voice> -o <name>.wav --data-format=LEI16@16000 "<text>"`:
         * en_squat "I did five sets of squats with one hundred kilos.", zh_bench "今天卧推做了五组，每组八十公斤。",
         * mixed_deadlift "今天练了 deadlift，感觉不错。", en_rdl "Three sets of Romanian deadlifts.",
         * en_snatch "Snatch, then clean and jerk.", zh_bulgarian "保加利亚分腿蹲四组。", zh_rdl "罗马尼亚硬拉三组。",
         * en_plain "I was tired today, so I stopped early.", zh_plain "今天有点累，明天继续。"
         */
        private val FILES = listOf(
            "model.tar.bz2", XAsrModel.VAD, "en_squat.wav", "zh_bench.wav", "mixed_deadlift.wav", "en_rdl.wav", "en_snatch.wav",
            "zh_bulgarian.wav", "zh_rdl.wav", "en_plain.wav", "zh_plain.wav",
        )
        private val context get() = ApplicationProvider.getApplicationContext<LiftTrackerApp>()
        private val fixtures by lazy { File(context.noBackupFilesDir, "xasr-test-files") }
        private val model by lazy { File(context.noBackupFilesDir, "xasr-test-model") }
        private var installed = false

        /** Copies the files from /data/local/tmp (readable by the shell only) into the app's own folder. */
        private val available: Boolean by lazy {
            fixtures.mkdirs()
            FILES.all { name ->
                val size = shellCat("stat -c %s $ON_DEVICE/$name").use { it.readBytes().decodeToString().trim().toLongOrNull() } ?: return@all false
                val target = File(fixtures, name)
                if (target.length() != size) shellCat("cat $ON_DEVICE/$name").use { input -> target.outputStream().use { input.copyTo(it) } }
                assertEquals("copy of $name", size, target.length())
                true
            }
        }

        private fun shellCat(command: String): InputStream =
            ParcelFileDescriptor.AutoCloseInputStream(InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command))

        @AfterClass @JvmStatic fun cleanUp() {
            // Frees the 0.6 GB recognizer before the next test class runs.
            XAsrRuntime.releaseForRemoval()
            fixtures.deleteRecursively()
            model.deleteRecursively()
        }
    }
}
