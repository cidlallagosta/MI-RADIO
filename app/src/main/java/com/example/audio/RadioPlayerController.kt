package com.example.audio

import android.content.ComponentName
import android.content.Context
import android.net.Uri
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

    private val _state = MutableStateFlow(PlaybackUiState())
    val state: StateFlow<PlaybackUiState> = _state.asStateFlow()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { it.copy(isPlaying = isPlaying) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            _state.update {
                it.copy(
                    isBuffering = buffering,
                    errorMessage = if (playbackState == Player.STATE_READY) null else it.errorMessage,
                )
            }
        }

        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
            val icyTitle = mediaMetadata.title?.toString()?.trim()?.takeIf { it.isNotBlank() }
                ?: mediaMetadata.displayTitle?.toString()?.trim()?.takeIf { it.isNotBlank() }
            if (icyTitle != null && icyTitle != _state.value.activeStationName) {
                _state.update { it.copy(liveIcyTitle = icyTitle) }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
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
                    errorMessage = message,
                )
            }
        }
    }

    private var activeStationName: String? = null

    private val PlaybackUiState.activeStationName: String?
        get() = this@RadioPlayerController.activeStationName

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
        activeStationName = station.name
        _state.update {
            it.copy(
                isBuffering = true,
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
        if (mediaController.isPlaying) {
            mediaController.pause()
        } else if (mediaController.currentMediaItem != null) {
            _state.update { it.copy(errorMessage = null) }
            mediaController.prepare()
            mediaController.play()
        } else if (fallbackStation != null) {
            playStation(fallbackStation)
        }
    }

    fun stop() {
        controller?.stop()
        _state.update {
            it.copy(isPlaying = false, isBuffering = false, liveIcyTitle = null)
        }
    }

    fun updateStationMetadata(station: RadioStation) {
        activeStationName = station.name
    }

    fun clearError() {
        _state.update { it.copy(errorMessage = null) }
    }

    fun release() {
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        controller = null
    }
}
