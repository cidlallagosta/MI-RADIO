package com.example.audio

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.data.model.AudioChannelMode
import com.example.data.model.AudioFxConfig
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.tanh

/**
 * Real-time PCM 16-bit audio processor plugged directly into ExoPlayer's AudioSink.
 * Applies:
 * 1) True Stereo → Mono downmix ((L + R) / 2) on every frame.
 * 2) Preamp / Volume booster gain (0 dB to +10 dB).
 * 3) Soft-knee peak limiter to prevent harsh digital clipping at high boost levels.
 */
@UnstableApi
class RadioDspAudioProcessor : BaseAudioProcessor() {

    @Volatile
    private var monoEnabled: Boolean = false

    @Volatile
    private var linearGain: Float = 1f

    @Volatile
    private var limiterEnabled: Boolean = true

    fun updateConfig(config: AudioFxConfig) {
        monoEnabled = config.resolvedChannelMode == AudioChannelMode.MONO
        val db = if (config.eqEnabled) config.preampDb.coerceIn(0f, 10f) else 0f
        linearGain = 10.0.pow((db / 20.0)).toFloat()
        limiterEnabled = config.limiterEnabled
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT) {
            throw UnhandledAudioFormatException(inputAudioFormat)
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outputBuffer = replaceOutputBuffer(remaining)
        val channels = inputAudioFormat.channelCount
        val bytesPerFrame = channels * 2
        val applyMono = monoEnabled && channels == 2
        val gain = linearGain
        val limit = limiterEnabled
        val bypassMath = !applyMono && abs(gain - 1f) < 0.005f && !limit

        if (bypassMath) {
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        val limitCeiling = 0.94f // ~ -0.5 dBFS soft ceiling
        while (inputBuffer.remaining() >= bytesPerFrame) {
            if (channels == 2) {
                var left = inputBuffer.short / 32768f
                var right = inputBuffer.short / 32768f

                if (applyMono) {
                    val mono = (left + right) * 0.5f
                    left = mono
                    right = mono
                }

                left = applyGainAndLimit(left, gain, limit, limitCeiling)
                right = applyGainAndLimit(right, gain, limit, limitCeiling)

                outputBuffer.putShort((left * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                outputBuffer.putShort((right * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
            } else {
                for (ch in 0 until channels) {
                    val sample = inputBuffer.short / 32768f
                    val processed = applyGainAndLimit(sample, gain, limit, limitCeiling)
                    outputBuffer.putShort((processed * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
                }
            }
        }

        // Preserve any trailing bytes
        while (inputBuffer.hasRemaining()) {
            outputBuffer.put(inputBuffer.get())
        }

        outputBuffer.flip()
    }

    private fun applyGainAndLimit(sample: Float, gain: Float, limit: Boolean, ceiling: Float): Float {
        val boosted = sample * gain
        if (!limit) {
            return boosted.coerceIn(-1f, 1f)
        }
        val mag = abs(boosted)
        if (mag <= 0.78f) return boosted
        // Smooth tanh soft-knee saturation between 0.78 and ceiling to avoid harsh digital clipping
        val sign = if (boosted >= 0f) 1f else -1f
        val excess = (mag - 0.78f) / (1f - 0.78f)
        val compressed = 0.78f + (ceiling - 0.78f) * tanh(excess.toDouble()).toFloat()
        return sign * compressed.coerceAtMost(ceiling)
    }
}
