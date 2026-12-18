package com.example.audio

import com.example.data.model.AudioFxConfig
import com.example.data.model.AudioHardwareCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * In-process bridge connecting ViewModel audio preferences directly to RadioPlaybackService
 * for zero-latency Stereo/Mono, EQ, Bass Boost, Virtualizer, Preamp, and Limiter updates.
 */
object AudioEngineBridge {

    private val _config = MutableStateFlow(AudioFxConfig())
    val config: StateFlow<AudioFxConfig> = _config.asStateFlow()

    private val _capabilities = MutableStateFlow(AudioHardwareCapabilities())
    val capabilities: StateFlow<AudioHardwareCapabilities> = _capabilities.asStateFlow()

    fun updateConfig(newConfig: AudioFxConfig) {
        _config.value = newConfig
    }

    fun updateCapabilities(newCaps: AudioHardwareCapabilities) {
        _capabilities.value = newCaps
    }
}
