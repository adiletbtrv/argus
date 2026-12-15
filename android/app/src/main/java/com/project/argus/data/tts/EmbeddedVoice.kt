package com.project.argus.data.tts

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import com.github.olga_yakovleva.rhvoice.SynthesisParameters
import com.github.olga_yakovleva.rhvoice.TTSClient
import com.github.olga_yakovleva.rhvoice.TTSEngine
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.ZipInputStream

/** All JNI calls and AudioTrack ownership stay on one worker. Cancellation crosses threads. */
internal class EmbeddedVoice(private val app: Context, private val pack: Pack) {
    enum class Pack(val directory: String, val archives: List<String>, val profiles: List<String>) {
        RUSSIAN("speech-ru-2.10-4.1", listOf("russian", "anna"), listOf("Anna")),
        KYRGYZ("speech-1.19-4.0", listOf("kyrgyz", "nazgul", "azamat"), listOf("Nazgul", "Azamat"))
    }

    private val worker = Executors.newSingleThreadExecutor()
    private val generation = AtomicLong()
    private var engine: TTSEngine? = null

    fun prepare(done: (Boolean) -> Unit) {
        worker.execute {
            val ready = runCatching {
                if (engine == null) {
                    val root = File(app.noBackupFilesDir, pack.directory)
                    val paths = pack.archives.map { unpack(root, it) }
                    val core = TTSEngine("", root.absolutePath, paths, "") { _, _, _ -> }
                    if (!core.voices.map { it.name }.containsAll(pack.profiles)) {
                        core.shutdown()
                        error("Missing $pack voice data")
                    }
                    engine = core
                }
            }.isSuccess
            done(ready)
        }
    }

    private fun unpack(root: File, name: String): String {
        val dir = File(root, name)
        if (dir.isDirectory) return dir.absolutePath
        val staging = File(root, "$name.tmp").apply { mkdirs() }
        ZipInputStream(app.assets.open("rhvoice/$name.zip")).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val out = File(staging, entry.name)
                require(out.canonicalPath.startsWith(staging.canonicalPath + File.separator))
                if (entry.isDirectory) out.mkdirs() else {
                    out.parentFile?.mkdirs()
                    java.nio.file.Files.copy(zip, out.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
                }
            }
        }
        check(staging.renameTo(dir))
        return dir.absolutePath
    }

    fun speak(text: String, voice: String, speed: Float, done: (Boolean) -> Unit) {
        val token = generation.get()
        worker.execute {
            val stream = SpeechStream { generation.get() == token }
            val ok = runCatching {
                if (generation.get() == token) {
                    val params = SynthesisParameters().apply {
                        voiceProfile = voice
                        rate = speed.toDouble()
                    }
                    checkNotNull(engine).speak(text, params, stream)
                    stream.drain()
                }
            }.isSuccess
            stream.close()
            done(ok || generation.get() != token)
        }
    }

    fun stop() { generation.incrementAndGet() }

    fun shutdown() {
        stop()
        worker.execute { engine?.shutdown() }
        worker.shutdown()
    }

    private class SpeechStream(val active: () -> Boolean) : TTSClient {
        private var track: AudioTrack? = null
        private var frames = 0
        private var sampleRate = 24000
        private var failed = false

        override fun rangeStart(start: Int, end: Int) = active()

        override fun setSampleRate(rate: Int): Boolean {
            if (track != null && sampleRate != rate) return false
            sampleRate = rate
            return active()
        }

        private fun createTrack(): AudioTrack {
            val mono = AudioFormat.CHANNEL_OUT_MONO
            val pcm = AudioFormat.ENCODING_PCM_16BIT
            return AudioTrack.Builder()
                .setAudioAttributes(AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                .setAudioFormat(AudioFormat.Builder().setSampleRate(sampleRate)
                    .setChannelMask(mono).setEncoding(pcm).build())
                .setBufferSizeInBytes(maxOf(AudioTrack.getMinBufferSize(sampleRate, mono, pcm), sampleRate / 5))
                .build().also { track = it; it.play() }
        }

        override fun playSpeech(samples: ShortArray): Boolean {
            if (!active()) return false
            return runCatching {
                val out = track ?: createTrack()
                frames += streamPcm(samples, active, out::write)
                active()
            }.getOrElse { failed = true; false }
        }

        fun drain() {
            if (!active()) return
            check(!failed && frames > 0)
            val out = checkNotNull(track)
            val deadline = android.os.SystemClock.elapsedRealtime() + 2000
            while (active() && out.playbackHeadPosition < frames &&
                android.os.SystemClock.elapsedRealtime() < deadline) Thread.sleep(10)
        }

        fun close() {
            track?.let { out ->
                runCatching { out.pause(); out.flush() }
                out.release()
            }
        }
    }
}

/** Android can accept only part of a buffer. Check for P1 preemption every 20 ms at 24 kHz. */
internal fun streamPcm(
    samples: ShortArray,
    active: () -> Boolean,
    sink: (ShortArray, Int, Int) -> Int
): Int {
    var offset = 0
    while (active() && offset < samples.size) {
        val size = minOf(480, samples.size - offset)
        val count = sink(samples, offset, size)
        check(count in 1..size)
        offset += count
    }
    return offset
}
