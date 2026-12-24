package com.example.audio

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.R
import com.example.data.model.AudioFxConfig
import com.example.diagnostics.CrashReportManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground background audio service using Media3 ExoPlayer + MediaSessionService.
 * Enables seamless loudspeaker, Bluetooth, and car stereo playback without wired
 * headphones, lockscreen controls, real-time Stereo/Mono DSP downmix, preamp/limiter,
 * Android AudioFX equalizer/bass-boost/virtualizer, and live ICY RDS metadata reading.
 */
@UnstableApi
class RadioPlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private val dspProcessor = RadioDspAudioProcessor()
    private var effectsController: AudioEffectsController? = null
    private val serviceScope = CoroutineScope(
        SupervisorJob() +
            Dispatchers.Main.immediate +
            com.example.diagnostics.GitHubAutoIssueReporter.coroutineExceptionHandler,
    )
    private var lastAudioSessionId: Int = 0
    private var hasStartedPlayback: Boolean = false

    override fun onCreate() {
        super.onCreate()
        runCatching { createNotificationChannel() }
        if (!CrashReportManager.isSafeModeActive()) {
            effectsController = AudioEffectsController(this)
        }
        dspProcessor.updateConfig(AudioEngineBridge.config.value)

        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("MiRADIO/1.0 (Android; Media3)")
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(7_000)
            .setReadTimeoutMs(10_000)

        val mediaSourceFactory = DefaultMediaSourceFactory(this)
            .setDataSourceFactory(httpDataSourceFactory)

        val audioAttributes = AudioAttributes.Builder()
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .setUsage(C.USAGE_MEDIA)
            .build()

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean,
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(false) // Ensure 16-bit PCM path for universal Mono/Stereo DSP
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(dspProcessor))
                    .build()
            }
        }

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                lastAudioSessionId = audioSessionId
                if (hasStartedPlayback && audioSessionId > 0) {
                    dispatchEffectsAttach(audioSessionId, AudioEngineBridge.config.value)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    hasStartedPlayback = true
                    // Read ExoPlayer property strictly on the main thread
                    val sessionId = player.audioSessionId
                    lastAudioSessionId = sessionId
                    if (sessionId > 0) {
                        dispatchEffectsAttach(sessionId, AudioEngineBridge.config.value)
                    }
                }
            }
        })

        // Collect on Dispatchers.Main.immediate so player.audioSessionId is never read off-thread.
        // Only attach hardware AudioFX after actual playback starts (prevents cold-launch HAL crashes).
        serviceScope.launch {
            AudioEngineBridge.config.collect { fxConfig ->
                dspProcessor.updateConfig(fxConfig)
                if (hasStartedPlayback) {
                    val sessionId = player.audioSessionId.takeIf { it > 0 } ?: lastAudioSessionId
                    if (sessionId > 0) {
                        dispatchEffectsAttach(sessionId, fxConfig)
                    }
                }
            }
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivity)
            .build()
    }

    private fun dispatchEffectsAttach(sessionId: Int, fxConfig: AudioFxConfig) {
        if (CrashReportManager.isSafeModeActive()) return
        val controller = effectsController ?: return
        // AudioEffect constructors require a Looper (Main thread) for JNI native event handlers
        serviceScope.launch(Dispatchers.Main.immediate) {
            runCatching { controller.attach(sessionId, fxConfig) }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.playbackState == ExoPlayer.STATE_ENDED) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        effectsController?.shutdown()
        effectsController = null
        mediaSession?.run {
            runCatching { player.release() }
            runCatching { release() }
            mediaSession = null
        }
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = getString(R.string.notification_channel_desc)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    companion object {
        const val CHANNEL_ID = "onda_libre_playback"
    }
}
