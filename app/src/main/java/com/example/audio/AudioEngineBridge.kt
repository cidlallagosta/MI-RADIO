package com.example.audio

import com.example.data.model.AudioFxConfig
import com.example.data.model.AudioHardwareCapabilities
import com.example.data.model.AudioMeterLevels
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-process bridge connecting ViewModel audio preferences directly to RadioPlaybackService
 * for zero-latency Stereo/Mono, EQ, Bass Boost, Virtualizer, Preamp, Limiter, and live VU meter updates.
 */
object AudioEngineBridge {

    private val _config = MutableStateFlow(AudioFxConfig())
    val config: StateFlow<AudioFxConfig> = _config.asStateFlow()

    private val _capabilities = MutableStateFlow(AudioHardwareCapabilities())
    val capabilities: StateFlow<AudioHardwareCapabilities> = _capabilities.asStateFlow()

    private val _meterLevels = MutableStateFlow(AudioMeterLevels())
    val meterLevels: StateFlow<AudioMeterLevels> = _meterLevels.asStateFlow()

    fun updateConfig(newConfig: AudioFxConfig) {
        _config.value = newConfig
    }

    fun updateCapabilities(newCaps: AudioHardwareCapabilities) {
        _capabilities.value = newCaps
    }

    fun updateMeterLevels(levels: AudioMeterLevels) {
        _meterLevels.value = levels
    }

    fun resetMeters() {
        _meterLevels.value = AudioMeterLevels()
    }
}
