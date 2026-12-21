package com.example.audio

import android.content.Context
import android.media.AudioManager
import android.media.audiofx.BassBoost
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.os.Build
import com.example.data.model.AudioFxConfig
import com.example.data.model.AudioHardwareCapabilities
import com.example.data.model.EQ_FREQUENCIES_10

/**
 * Manages real Android AudioFX processors attached directly to ExoPlayer's active audio session:
 * - API 28+: DynamicsProcessing (true 10-band EQ + input gain + limiter)
 * - API 24–27 fallback: android.media.audiofx.Equalizer
 * - BassBoost (0–1000 strength)
 * - Virtualizer (0–1000 strength for 3D widening)
 * - LoudnessEnhancer (supplemental hardware volume boost)
 */
class AudioEffectsController(context: Context) {

    private val appContext = context.applicationContext
    private var currentSessionId: Int = 0

    private var dynamicsProcessing: DynamicsProcessing? = null
    private var nativeEqualizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    private val bandCutoffFreqs10 = floatArrayOf(
        44f, 88f, 177f, 355f, 707f, 1414f, 2828f, 5657f, 11314f, 20000f,
    )

    private val lock = Any()

    @Volatile
    private var isShutdown: Boolean = false

    fun attach(audioSessionId: Int, initialConfig: AudioFxConfig) {
        synchronized(lock) {
            if (isShutdown || audioSessionId <= 0) return
            if (audioSessionId == currentSessionId) {
                applyLocked(initialConfig)
                return
            }
            releaseLocked()
            currentSessionId = audioSessionId

            var hasDp = false
            var hasEq = false
            var hasBass = false
            var hasVirt = false
            var hasLoud = false

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && !isShutdown) {
                runCatching {
                    val dpConfig = DynamicsProcessing.Config.Builder(
                        DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                        2,
                        true, 10,
                        false, 0,
                        false, 0,
                        true,
                    ).build()
                    dynamicsProcessing = DynamicsProcessing(0, audioSessionId, dpConfig).apply {
                        val eq = DynamicsProcessing.Eq(true, true, 10)
                        for (i in 0 until 10) {
                            eq.getBand(i).apply {
                                isEnabled = true
                                cutoffFrequency = bandCutoffFreqs10[i]
                                gain = 0f
                            }
                        }
                        setPreEqAllChannelsTo(eq)

                        val limiter = DynamicsProcessing.Limiter(
                            true,
                            true,
                            0,
                            1f,
                            60f,
                            4f,
                            -0.5f,
                            0f,
                        )
                        setLimiterAllChannelsTo(limiter)
                        enabled = true
                    }
                    hasDp = true
                }
            }

            if (!hasDp && !isShutdown) {
                runCatching {
                    nativeEqualizer = Equalizer(0, audioSessionId).apply {
                        enabled = true
                    }
                    hasEq = true
                }
            }

            if (!isShutdown) {
                runCatching {
                    bassBoost = BassBoost(0, audioSessionId).apply {
                        enabled = true
                    }
                    hasBass = true
                }
            }

            if (!isShutdown) {
                runCatching {
                    virtualizer = Virtualizer(0, audioSessionId).apply {
                        enabled = true
                    }
                    hasVirt = true
                }
            }

            if (!isShutdown) {
                runCatching {
                    loudnessEnhancer = LoudnessEnhancer(audioSessionId).apply {
                        enabled = true
                    }
                    hasLoud = true
                }
            }

            if (isShutdown) {
                releaseLocked()
                return
            }

            val hasSpatializer = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
                runCatching {
                    val am = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                    val sp = am?.spatializer
                    sp != null && sp.immersiveAudioLevel != android.media.Spatializer.SPATIALIZER_IMMERSIVE_LEVEL_NONE
                }.getOrDefault(false)
            } else {
                false
            }

            AudioEngineBridge.updateCapabilities(
                AudioHardwareCapabilities(
                    hasDynamicsProcessing = hasDp,
                    hasNativeEqualizer = hasEq,
                    hasBassBoost = hasBass,
                    hasVirtualizer = hasVirt,
                    hasLoudnessEnhancer = hasLoud,
                    hasSpatializer = hasSpatializer,
                    audioSessionId = audioSessionId,
                ),
            )

            applyLocked(initialConfig)
        }
    }

    fun apply(config: AudioFxConfig) {
        synchronized(lock) {
            if (isShutdown) return
            applyLocked(config)
        }
    }

    private fun applyLocked(config: AudioFxConfig) {
        val enabled = config.eqEnabled
        val targetGains10 = config.effectiveTenBandDb()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            dynamicsProcessing?.let { dp ->
                runCatching {
                    dp.enabled = enabled
                    val eq = DynamicsProcessing.Eq(true, enabled, 10)
                    for (i in 0 until 10) {
                        eq.getBand(i).apply {
                            isEnabled = enabled
                            cutoffFrequency = bandCutoffFreqs10[i]
                            gain = if (enabled) targetGains10[i] else 0f
                        }
                    }
                    dp.setPreEqAllChannelsTo(eq)

                    val limiter = DynamicsProcessing.Limiter(
                        true,
                        config.limiterEnabled,
                        0,
                        1f,
                        60f,
                        4f,
                        -0.5f,
                        0f,
                    )
                    dp.setLimiterAllChannelsTo(limiter)
                }
            }
        }

        nativeEqualizer?.let { eq ->
            runCatching {
                eq.enabled = enabled
                val bandRange = eq.bandLevelRange
                val minMb = bandRange.getOrElse(0) { -1200 }.toInt()
                val maxMb = bandRange.getOrElse(1) { 1200 }.toInt()
                val numBands = eq.numberOfBands.toInt()
                for (b in 0 until numBands) {
                    val centerHz = eq.getCenterFreq(b.toShort()) / 1000
                    val nearestIdx = EQ_FREQUENCIES_10.indices.minByOrNull { idx ->
                        kotlin.math.abs(EQ_FREQUENCIES_10[idx] - centerHz)
                    } ?: 0
                    val mb = (targetGains10[nearestIdx] * 100f).toInt().coerceIn(minMb, maxMb)
                    eq.setBandLevel(b.toShort(), mb.toShort())
                }
            }
        }

        bassBoost?.let { bb ->
            runCatching {
                val strength = if (enabled) (config.bassBoostPercent.coerceIn(0, 100) * 10).toShort() else 0
                bb.enabled = enabled && strength > 0
                if (bb.strengthSupported) {
                    bb.setStrength(strength)
                }
            }
        }

        virtualizer?.let { virt ->
            runCatching {
                val strength = if (enabled) (config.virtualizerPercent.coerceIn(0, 100) * 10).toShort() else 0
                virt.enabled = enabled && strength > 0
                if (virt.strengthSupported) {
                    virt.setStrength(strength)
                }
            }
        }

        loudnessEnhancer?.let { le ->
            runCatching {
                // Split gentle additional loudness hardware boost cleanly with software preamp
                val boostMb = if (enabled && config.preampDb > 0f) {
                    (config.preampDb.coerceIn(0f, 10f) * 35f).toInt()
                } else {
                    0
                }
                le.enabled = enabled && boostMb > 0
                le.setTargetGain(boostMb)
            }
        }
    }

    fun release() {
        synchronized(lock) {
            releaseLocked()
        }
    }

    fun shutdown() {
        isShutdown = true
        synchronized(lock) {
            releaseLocked()
        }
    }

    private fun releaseLocked() {
        runCatching { dynamicsProcessing?.release() }
        runCatching { nativeEqualizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        runCatching { loudnessEnhancer?.release() }
        dynamicsProcessing = null
        nativeEqualizer = null
        bassBoost = null
        virtualizer = null
        loudnessEnhancer = null
        currentSessionId = 0
    }
}
