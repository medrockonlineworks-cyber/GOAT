package com.example.ui.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Ultra-low-latency polyphonic audio synthesizer for the GOAT Tap-Tap Shield.
 * Generates clean 16-bit PCM WAV effects on device and mixes them via Android SoundPool
 * so rapid multi-tap streaks remain crisp, tactile, and responsive with zero external assets.
 */
class TapSoundEngine(context: Context) {

    private val appContext = context.applicationContext
    private var soundPool: SoundPool? = null
    private var textToSpeech: TextToSpeech? = null
    private var shieldTapSoundId: Int = 0
    private var coinMintSoundId: Int = 0
    private val voicePhraseCounter = AtomicInteger(0)

    @Volatile
    private var isTapLoaded: Boolean = false

    @Volatile
    private var isCoinLoaded: Boolean = false

    @Volatile
    private var isTtsReady: Boolean = false

    @Volatile
    private var isReleased: Boolean = false

    init {
        runCatching {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val pool = SoundPool.Builder()
                .setMaxStreams(8)
                .setAudioAttributes(attrs)
                .build()

            pool.setOnLoadCompleteListener { _, sampleId, status ->
                if (status == 0) {
                    when (sampleId) {
                        shieldTapSoundId -> isTapLoaded = true
                        coinMintSoundId -> isCoinLoaded = true
                    }
                }
            }

            val tapFile = ensureWavFile(
                name = "goat_sfx_shield_tap_v1.wav",
                pcmBuilder = ::synthesizeShieldTapPcm,
            )
            val coinFile = ensureWavFile(
                name = "goat_sfx_coin_mint_v1.wav",
                pcmBuilder = ::synthesizeCoinMintPcm,
            )

            shieldTapSoundId = pool.load(tapFile.absolutePath, 1)
            coinMintSoundId = pool.load(coinFile.absolutePath, 1)
            soundPool = pool
        }

        runCatching {
            var ttsInstance: TextToSpeech? = null
            ttsInstance = TextToSpeech(appContext) { status ->
                if (status == TextToSpeech.SUCCESS && !isReleased) {
                    runCatching {
                        val tts = ttsInstance ?: return@runCatching
                        val langResult = tts.setLanguage(Locale.US)
                        if (
                            langResult != TextToSpeech.LANG_MISSING_DATA &&
                            langResult != TextToSpeech.LANG_NOT_SUPPORTED
                        ) {
                            tts.setAudioAttributes(
                                AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_GAME)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                    .build()
                            )
                            val preferredVoice = tts.voices
                                ?.firstOrNull { voice ->
                                    !voice.isNetworkConnectionRequired &&
                                        voice.locale?.language.equals("en", ignoreCase = true)
                                }
                            if (preferredVoice != null) {
                                tts.voice = preferredVoice
                            }
                            tts.setSpeechRate(1.14f)
                            tts.setPitch(1.06f)
                            isTtsReady = true
                        }
                    }
                }
            }
            textToSpeech = ttsInstance
        }
    }

    /**
     * Plays a crisp golden-shield tap clink. Slightly climbs in musical pitch as the
     * 200-tap ring fills toward minting a GOAT Coin.
     */
    fun playShieldTap(progressFraction: Float = 0f) {
        if (isReleased) return
        val pool = soundPool ?: return
        if (!isTapLoaded || shieldTapSoundId == 0) return
        val clamped = progressFraction.coerceIn(0f, 1f)
        val rate = (0.95f + clamped * 0.22f).coerceIn(0.92f, 1.22f)
        runCatching {
            pool.play(shieldTapSoundId, 0.82f, 0.82f, 1, 0, rate)
        }
    }

    /**
     * Plays a bright 2-note golden chime and speaks an energetic voice line
     * ("Hit me hard!", "Harder!", etc.) when completing 200 taps and minting GOAT Coins.
     */
    fun playCoinMint() {
        if (isReleased) return
        val pool = soundPool
        if (pool != null && isCoinLoaded && coinMintSoundId != 0) {
            runCatching {
                pool.play(coinMintSoundId, 0.92f, 0.92f, 2, 0, 1.0f)
            }
        }
        speakMilestoneVoice()
    }

    private fun speakMilestoneVoice() {
        if (isReleased || !isTtsReady) return
        val tts = textToSpeech ?: return
        val index = voicePhraseCounter.getAndIncrement()
        val phrase = MILESTONE_VOICE_PHRASES[index % MILESTONE_VOICE_PHRASES.size]
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }
        runCatching {
            tts.speak(phrase, TextToSpeech.QUEUE_FLUSH, params, "goat_tap_voice_$index")
        }
    }

    fun release() {
        isReleased = true
        isTapLoaded = false
        isCoinLoaded = false
        isTtsReady = false
        runCatching { soundPool?.release() }
        soundPool = null
        runCatching {
            textToSpeech?.stop()
            textToSpeech?.shutdown()
        }
        textToSpeech = null
    }

    private fun ensureWavFile(name: String, pcmBuilder: () -> ShortArray): File {
        val file = File(appContext.cacheDir, name)
        if (!file.exists() || file.length() < 44L) {
            val wavBytes = encodePcm16MonoWav(pcmBuilder(), SAMPLE_RATE)
            file.writeBytes(wavBytes)
        }
        return file
    }

    companion object {
        private const val SAMPLE_RATE = 44_100
        internal val MILESTONE_VOICE_PHRASES = listOf(
            "Hit me hard!",
            "Harder! Hit me harder!",
            "Yes! Hit me hard!",
            "Harder! Keep going!",
            "Hit me harder!",
        )

        internal fun synthesizeShieldTapPcm(): ShortArray {
            val durationSec = 0.080
            val totalSamples = (SAMPLE_RATE * durationSec).toInt()
            val samples = DoubleArray(totalSamples)
            var peak = 0.0001

            for (i in 0 until totalSamples) {
                val t = i.toDouble() / SAMPLE_RATE
                val attack = min(1.0, t / 0.0022)
                val fadeOut = if (i > totalSamples - 120) {
                    (totalSamples - i).toDouble() / 120.0
                } else {
                    1.0
                }

                // Crisp percussive strike transient (downward chirp 1450 Hz -> 640 Hz)
                val strikeEnv = exp(-t * 165.0)
                val strikePhase = 2.0 * PI * (1450.0 * t - 40500.0 * t * t).coerceAtLeast(0.0)
                val strike = sin(strikePhase) * strikeEnv * 0.55

                // Resonant golden shield ring harmonics (B5 + F#6 + D#7 shimmer)
                val bodyEnv = exp(-t * 46.0)
                val body = (
                    1.00 * sin(2.0 * PI * 987.77 * t) +
                    0.52 * sin(2.0 * PI * 1479.98 * t) +
                    0.26 * sin(2.0 * PI * 2489.02 * t)
                ) * bodyEnv * 0.48

                val v = (strike + body) * attack * fadeOut
                samples[i] = v
                peak = max(peak, kotlin.math.abs(v))
            }

            val scale = (0.86 * Short.MAX_VALUE) / peak
            return ShortArray(totalSamples) { i ->
                (samples[i] * scale).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }

        internal fun synthesizeCoinMintPcm(): ShortArray {
            val durationSec = 0.340
            val totalSamples = (SAMPLE_RATE * durationSec).toInt()
            val samples = DoubleArray(totalSamples)
            var peak = 0.0001

            for (i in 0 until totalSamples) {
                val t = i.toDouble() / SAMPLE_RATE
                val fadeOut = if (i > totalSamples - 320) {
                    (totalSamples - i).toDouble() / 320.0
                } else {
                    1.0
                }

                // Note 1: Bright E6 bell (0ms -> 170ms)
                val attack1 = min(1.0, t / 0.003)
                val env1 = exp(-t * 18.0) * attack1
                val note1 = (
                    1.00 * sin(2.0 * PI * 1318.51 * t) +
                    0.38 * sin(2.0 * PI * 2637.02 * t)
                ) * env1

                // Note 2: Sparkling B6 + E7 coin chime (starts at 75ms)
                val t2 = t - 0.075
                val note2 = if (t2 > 0.0) {
                    val attack2 = min(1.0, t2 / 0.003)
                    val env2 = exp(-t2 * 11.5) * attack2
                    (
                        1.00 * sin(2.0 * PI * 1975.53 * t2) +
                        0.40 * sin(2.0 * PI * 2637.02 * t2) +
                        0.22 * sin(2.0 * PI * 3951.07 * t2)
                    ) * env2
                } else {
                    0.0
                }

                val v = (note1 * 0.65 + note2 * 0.85) * fadeOut
                samples[i] = v
                peak = max(peak, kotlin.math.abs(v))
            }

            val scale = (0.90 * Short.MAX_VALUE) / peak
            return ShortArray(totalSamples) { i ->
                (samples[i] * scale).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
            }
        }

        internal fun encodePcm16MonoWav(samples: ShortArray, sampleRate: Int): ByteArray {
            val dataSize = samples.size * 2
            val totalFileSize = 36 + dataSize
            val out = ByteArrayOutputStream(44 + dataSize)

            fun writeAscii(text: String) {
                out.write(text.toByteArray(Charsets.US_ASCII))
            }

            fun writeIntLE(value: Int) {
                val buf = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array()
                out.write(buf)
            }

            fun writeShortLE(value: Short) {
                val buf = ByteBuffer.allocate(2).order(ByteOrder.LITTLE_ENDIAN).putShort(value).array()
                out.write(buf)
            }

            writeAscii("RIFF")
            writeIntLE(totalFileSize)
            writeAscii("WAVE")
            writeAscii("fmt ")
            writeIntLE(16) // PCM fmt chunk size
            writeShortLE(1) // PCM format
            writeShortLE(1) // Mono
            writeIntLE(sampleRate)
            writeIntLE(sampleRate * 2) // Byte rate
            writeShortLE(2) // Block align
            writeShortLE(16) // Bits per sample
            writeAscii("data")
            writeIntLE(dataSize)

            val pcmBuf = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
            for (sample in samples) {
                pcmBuf.putShort(sample)
            }
            out.write(pcmBuf.array())
            return out.toByteArray()
        }
    }
}

@Composable
fun rememberTapSoundEngine(): TapSoundEngine {
    val context = LocalContext.current
    val engine = remember(context.applicationContext) {
        TapSoundEngine(context.applicationContext)
    }
    DisposableEffect(engine) {
        onDispose {
            engine.release()
        }
    }
    return engine
}
