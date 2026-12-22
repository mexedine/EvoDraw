package com.evodraw.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.evodraw.app.model.BrushType
import com.evodraw.app.model.SoundAndTouchSettings
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

class EvoSoundEngine(context: Context) {
    private val appContext = context.applicationContext
    private var soundPool: SoundPool? = null

    private var tapSoundId: Int = 0
    private var brushSoundId: Int = 0
    private var eraserSoundId: Int = 0
    private var undoSoundId: Int = 0
    private var redoSoundId: Int = 0
    private var clearSoundId: Int = 0
    private var chimeSoundId: Int = 0

    @Volatile
    private var isInitialized = false

    @Volatile
    private var lastMotionSoundTimeMs = 0L

    @Volatile
    var settings: SoundAndTouchSettings = SoundAndTouchSettings()

    init {
        Thread {
            initSoundPoolSafely()
        }.apply {
            isDaemon = true
            name = "EvoSoundInit"
            start()
        }
    }

    private fun initSoundPoolSafely() {
        try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val pool = SoundPool.Builder()
                .setMaxStreams(6)
                .setAudioAttributes(attrs)
                .build()

            val cacheDir = File(appContext.cacheDir, "evodraw_sfx").apply { mkdirs() }

            val tapFile = writeWavIfMissing(File(cacheDir, "tap.wav"), generateTapPcm())
            val brushFile = writeWavIfMissing(File(cacheDir, "brush.wav"), generateBrushGrainPcm())
            val eraserFile = writeWavIfMissing(File(cacheDir, "eraser.wav"), generateEraserGrainPcm())
            val undoFile = writeWavIfMissing(File(cacheDir, "undo.wav"), generateSweepPcm(540.0, 280.0, 90))
            val redoFile = writeWavIfMissing(File(cacheDir, "redo.wav"), generateSweepPcm(300.0, 620.0, 90))
            val clearFile = writeWavIfMissing(File(cacheDir, "clear.wav"), generateClearWhooshPcm())
            val chimeFile = writeWavIfMissing(File(cacheDir, "chime.wav"), generateChimePcm())

            tapSoundId = pool.load(tapFile.absolutePath, 1)
            brushSoundId = pool.load(brushFile.absolutePath, 1)
            eraserSoundId = pool.load(eraserFile.absolutePath, 1)
            undoSoundId = pool.load(undoFile.absolutePath, 1)
            redoSoundId = pool.load(redoFile.absolutePath, 1)
            clearSoundId = pool.load(clearFile.absolutePath, 1)
            chimeSoundId = pool.load(chimeFile.absolutePath, 1)

            soundPool = pool
            isInitialized = true
        } catch (_: Throwable) {
            isInitialized = false
        }
    }

    fun playTouchPress() {
        val current = settings
        if (!current.touchSoundsEnabled || !isInitialized) return
        val pool = soundPool ?: return
        if (tapSoundId == 0) return
        val vol = (current.soundVolume * 0.65f).coerceIn(0f, 1f)
        pool.play(tapSoundId, vol, vol, 1, 0, 1.0f)
    }

    fun playStrokeDown(brushType: BrushType) {
        val current = settings
        if (!current.drawingSoundsEnabled || !isInitialized) return
        val pool = soundPool ?: return
        val id = if (brushType == BrushType.ERASER) eraserSoundId else brushSoundId
        if (id == 0) return
        val vol = (current.soundVolume * 0.32f).coerceIn(0f, 1f)
        val pitch = brushBasePitch(brushType)
        pool.play(id, vol, vol, 1, 0, pitch)
        lastMotionSoundTimeMs = System.currentTimeMillis()
    }

    fun playDrawingMotion(distancePx: Float, brushType: BrushType) {
        val current = settings
        if (!current.drawingSoundsEnabled || !isInitialized) return
        if (distancePx < 6f) return

        val now = System.currentTimeMillis()
        if (now - lastMotionSoundTimeMs < 65L) return
        lastMotionSoundTimeMs = now

        val pool = soundPool ?: return
        val id = if (brushType == BrushType.ERASER) eraserSoundId else brushSoundId
        if (id == 0) return

        val speedFactor = (distancePx / 42f).coerceIn(0.25f, 1.0f)
        val vol = (current.soundVolume * 0.42f * speedFactor).coerceIn(0.04f, 1f)
        val pitch = (brushBasePitch(brushType) + (speedFactor - 0.5f) * 0.28f).coerceIn(0.7f, 1.6f)
        pool.play(id, vol, vol, 0, 0, pitch)
    }

    fun playUndo() {
        val current = settings
        if (!current.touchSoundsEnabled || !isInitialized) return
        val pool = soundPool ?: return
        if (undoSoundId != 0) {
            val vol = (current.soundVolume * 0.6f).coerceIn(0f, 1f)
            pool.play(undoSoundId, vol, vol, 1, 0, 1.0f)
        }
    }

    fun playRedo() {
        val current = settings
        if (!current.touchSoundsEnabled || !isInitialized) return
        val pool = soundPool ?: return
        if (redoSoundId != 0) {
            val vol = (current.soundVolume * 0.6f).coerceIn(0f, 1f)
            pool.play(redoSoundId, vol, vol, 1, 0, 1.0f)
        }
    }

    fun playClear() {
        val current = settings
        if (!current.touchSoundsEnabled || !isInitialized) return
        val pool = soundPool ?: return
        if (clearSoundId != 0) {
            val vol = (current.soundVolume * 0.65f).coerceIn(0f, 1f)
            pool.play(clearSoundId, vol, vol, 1, 0, 1.0f)
        }
    }

    fun playSuccessChime() {
        val current = settings
        if (!current.touchSoundsEnabled || !isInitialized) return
        val pool = soundPool ?: return
        if (chimeSoundId != 0) {
            val vol = (current.soundVolume * 0.7f).coerceIn(0f, 1f)
            pool.play(chimeSoundId, vol, vol, 1, 0, 1.0f)
        }
    }

    fun release() {
        try {
            soundPool?.release()
        } catch (_: Throwable) {
        }
        soundPool = null
        isInitialized = false
    }

    private fun brushBasePitch(brushType: BrushType): Float = when (brushType) {
        BrushType.PEN -> 1.15f
        BrushType.MARKER -> 0.90f
        BrushType.CALLIGRAPHY -> 1.02f
        BrushType.SPRAY -> 1.32f
        BrushType.DASHED -> 1.22f
        BrushType.GLOW -> 1.40f
        BrushType.ERASER -> 0.85f
    }

    companion object {
        private const val SAMPLE_RATE = 22050

        private fun generateTapPcm(): ShortArray {
            val durationMs = 24
            val count = SAMPLE_RATE * durationMs / 1000
            return ShortArray(count) { i ->
                val t = i.toDouble() / SAMPLE_RATE
                val env = exp(-t * 170.0)
                val freq = 760.0 - 260.0 * (i.toDouble() / count)
                val sample = sin(2.0 * PI * freq * t) * env * 0.65
                (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }

        private fun generateBrushGrainPcm(): ShortArray {
            val durationMs = 80
            val count = SAMPLE_RATE * durationMs / 1000
            val rng = Random(42)
            var prev = 0.0
            return ShortArray(count) { i ->
                val t = i.toDouble() / SAMPLE_RATE
                val norm = i.toDouble() / count
                val env = sin(PI * norm) * exp(-norm * 1.4)
                val white = rng.nextDouble(-1.0, 1.0)
                // Gentle low-pass texture resembling pencil/brush on paper
                prev = prev * 0.68 + white * 0.32
                val tone = sin(2.0 * PI * 320.0 * t) * 0.12
                val sample = (prev * 0.72 + tone) * env * 0.6
                (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }

        private fun generateEraserGrainPcm(): ShortArray {
            val durationMs = 75
            val count = SAMPLE_RATE * durationMs / 1000
            val rng = Random(99)
            var prev = 0.0
            return ShortArray(count) { i ->
                val norm = i.toDouble() / count
                val env = sin(PI * norm)
                val white = rng.nextDouble(-1.0, 1.0)
                prev = prev * 0.82 + white * 0.18
                val sample = prev * env * 0.55
                (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }

        private fun generateSweepPcm(startHz: Double, endHz: Double, durationMs: Int): ShortArray {
            val count = SAMPLE_RATE * durationMs / 1000
            var phase = 0.0
            return ShortArray(count) { i ->
                val norm = i.toDouble() / count
                val freq = startHz + (endHz - startHz) * norm
                phase += 2.0 * PI * freq / SAMPLE_RATE
                val env = sin(PI * norm) * (1.0 - norm * 0.3)
                val sample = sin(phase) * env * 0.55
                (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }

        private fun generateClearWhooshPcm(): ShortArray {
            val durationMs = 140
            val count = SAMPLE_RATE * durationMs / 1000
            val rng = Random(7)
            var prev = 0.0
            return ShortArray(count) { i ->
                val norm = i.toDouble() / count
                val env = sin(PI * norm) * exp(-norm * 1.2)
                val white = rng.nextDouble(-1.0, 1.0)
                prev = prev * 0.72 + white * 0.28
                val sample = prev * env * 0.65
                (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }

        private fun generateChimePcm(): ShortArray {
            val durationMs = 200
            val count = SAMPLE_RATE * durationMs / 1000
            return ShortArray(count) { i ->
                val t = i.toDouble() / SAMPLE_RATE
                val norm = i.toDouble() / count
                val first = sin(2.0 * PI * 587.33 * t) * exp(-t * 14.0)
                val second = if (norm > 0.35) {
                    val t2 = t - 0.07
                    sin(2.0 * PI * 880.0 * t2) * exp(-t2 * 12.0)
                } else 0.0
                val sample = (first * 0.45 + second * 0.55) * 0.6
                (sample * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }

        private fun writeWavIfMissing(file: File, pcm: ShortArray): File {
            if (file.exists() && file.length() > 44) return file
            val dataSize = pcm.size * 2
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray(Charsets.US_ASCII))
                putInt(36 + dataSize)
                put("WAVE".toByteArray(Charsets.US_ASCII))
                put("fmt ".toByteArray(Charsets.US_ASCII))
                putInt(16) // PCM chunk size
                putShort(1) // AudioFormat = PCM
                putShort(1) // NumChannels = Mono
                putInt(SAMPLE_RATE)
                putInt(SAMPLE_RATE * 2) // ByteRate
                putShort(2) // BlockAlign
                putShort(16) // BitsPerSample
                put("data".toByteArray(Charsets.US_ASCII))
                putInt(dataSize)
            }
            val pcmBytes = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN).apply {
                for (s in pcm) putShort(s)
            }
            FileOutputStream(file).use { out ->
                out.write(header.array())
                out.write(pcmBytes.array())
            }
            return file
        }
    }
}
