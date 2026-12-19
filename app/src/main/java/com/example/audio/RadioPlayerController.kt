package com.example.audio

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.data.model.RadioStation
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class PlaybackUiState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isReconnecting: Boolean = false,
    val reconnectAttempt: Int = 0,
    val maxReconnectAttempts: Int = 4,
    val liveIcyTitle: String? = null,
    val errorMessage: String? = null,
    val activeStreamUrl: String? = null,
)

@UnstableApi
class RadioPlayerController(context: Context) {

    private val appContext = context.applicationContext
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var pendingStation: RadioStation? = null
    private var activeStation: RadioStation? = null
    private var userStopped: Boolean = false
    private val mainHandler = Handler(Looper.getMainLooper())
    private var reconnectRunnable: Runnable? = null
    private val retryDelaysMs = longArrayOf(2_000L, 4_000L, 7_000L, 12_000L)

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                cancelReconnect()
            } else {
                AudioEngineBridge.resetMeters()
            }
            _state.update {
                it.copy(
                    isPlaying = isPlaying,
                    isReconnecting = if (isPlaying) false else it.isReconnecting,
                    reconnectAttempt = if (isPlaying) 0 else it.reconnectAttempt,
                )
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            if (playbackState == Player.STATE_READY) {
                cancelReconnect()
            }
            _state.update {
                it.copy(
                    isBuffering = buffering,
                    isReconnecting = if (playbackState == Player.STATE_READY) false else it.isReconnecting,
                    reconnectAttempt = if (playbackState == Player.STATE_READY) 0 else it.reconnectAttempt,
                    errorMessage = if (playbackState == Player.STATE_READY) null else it.errorMessage,
                )
            }
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            val icyTitle = mediaMetadata.title?.toString()?.trim()?.takeIf { it.isNotBlank() }
                ?: mediaMetadata.displayTitle?.toString()?.trim()?.takeIf { it.isNotBlank() }
            if (icyTitle != null && icyTitle != activeStation?.name) {
                _state.update { it.copy(liveIcyTitle = icyTitle) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            AudioEngineBridge.resetMeters()
            val canRetry = !userStopped && activeStation != null &&
                error.errorCode != PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED &&
                error.errorCode != PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED

            val currentAttempt = _state.value.reconnectAttempt
            if (canRetry && currentAttempt < retryDelaysMs.size) {
                val nextAttempt = currentAttempt + 1
                val delayMs = retryDelaysMs[currentAttempt]
                _state.update {
                    it.copy(
                        isPlaying = false,
                        isBuffering = true,
                        isReconnecting = true,
                        reconnectAttempt = nextAttempt,
                        errorMessage = null,
                    )
                }
                scheduleReconnect(delayMs)
                return
            }

            cancelReconnect()
            val message = when (error.errorCode) {
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                -> "Sin conexión con la emisión. Comprueba datos o Wi-Fi."
                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
                -> "Esta emisora no responde ahora. Prueba otra o reintenta."
                PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
                PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
                -> "Formato de audio no compatible en esta emisión."
                else -> "Error al sintonizar la emisión en directo."
            }
            _state.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    isReconnecting = false,
                    reconnectAttempt = 0,
                    errorMessage = message,
                )
            }
        }
    }

    private fun scheduleReconnect(delayMs: Long) {
        reconnectRunnable?.let { mainHandler.removeCallbacks(it) }
        val runnable = Runnable {
            val station = activeStation
            if (!userStopped && station != null) {
                controller?.let { mc ->
                    mc.prepare()
                    mc.play()
                }
            }
        }
        reconnectRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun cancelReconnect() {
        reconnectRunnable?.let { mainHandler.removeCallbacks(it) }
        reconnectRunnable = null
    }

    fun connect() {
        if (controllerFuture != null) return
        val sessionToken = SessionToken(
            appContext,
            ComponentName(appContext, RadioPlaybackService::class.java),
        )
        val future = MediaController.Builder(appContext, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching {
                val mediaController = future.get()
                controller = mediaController
                mediaController.addListener(playerListener)
                _state.update {
                    it.copy(
                        isPlaying = mediaController.isPlaying,
                        isBuffering = mediaController.playbackState == Player.STATE_BUFFERING,
                    )
                }
                pendingStation?.let { station ->
                    pendingStation = null
                    playStation(station)
                }
            }.onFailure {
                _state.update {
                    it.copy(errorMessage = "No se pudo iniciar el motor de audio en segundo plano.")
                }
            }
        }, ContextCompat.getMainExecutor(appContext))
    }

    fun playStation(station: RadioStation) {
        cancelReconnect()
        userStopped = false
        activeStation = station
        _state.update {
            it.copy(
                isBuffering = true,
                isReconnecting = false,
                reconnectAttempt = 0,
                errorMessage = null,
                liveIcyTitle = null,
                activeStreamUrl = station.streamUrl,
            )
        }

        val mediaController = controller
        if (mediaController == null) {
            pendingStation = station
            connect()
            return
        }

        val metadata = MediaMetadata.Builder()
            .setTitle(station.name)
            .setArtist(
                buildString {
                    append(station.displayFrequencyWithUnit)
                    if (station.primaryGenre.isNotBlank()) {
                        append(" • ")
                        append(station.primaryGenre)
                    }
                }
            )
            .setAlbumTitle("RADIO LIBRE • Sin auriculares")
            .apply {
                if (station.faviconUrl.startsWith("http")) {
                    setArtworkUri(Uri.parse(station.faviconUrl))
                }
            }
            .build()

        val mediaItem = MediaItem.Builder()
            .setMediaId(station.uuid)
            .setUri(station.streamUrl)
            .setMediaMetadata(metadata)
            .build()

        mediaController.setMediaItem(mediaItem)
        mediaController.prepare()
        mediaController.play()
    }

    fun togglePlayPause(fallbackStation: RadioStation?) {
        val mediaController = controller
        if (mediaController == null) {
            if (fallbackStation != null) playStation(fallbackStation)
            return
        }
        if (mediaController.isPlaying || _state.value.isReconnecting) {
            userStopped = true
            cancelReconnect()
            mediaController.pause()
            _state.update { it.copy(isReconnecting = false, reconnectAttempt = 0, isBuffering = false) }
        } else if (mediaController.currentMediaItem != null) {
            userStopped = false
            _state.update { it.copy(errorMessage = null, isReconnecting = false, reconnectAttempt = 0) }
            mediaController.prepare()
            mediaController.play()
        } else if (fallbackStation != null) {
            playStation(fallbackStation)
        }
    }

    fun stop() {
        userStopped = true
        cancelReconnect()
        AudioEngineBridge.resetMeters()
        controller?.stop()
        _state.update {
            it.copy(
                isPlaying = false,
                isBuffering = false,
                isReconnecting = false,
                reconnectAttempt = 0,
                liveIcyTitle = null,
            )
        }
    }

    fun updateStationMetadata(station: RadioStation) {
        activeStation = station
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun release() {
        cancelReconnect()
        AudioEngineBridge.resetMeters()
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
    }
}
