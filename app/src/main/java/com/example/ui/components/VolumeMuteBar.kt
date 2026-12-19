package com.example.ui.components

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.localization.LocalExtraStrings
import kotlin.math.roundToInt

@Composable
fun VolumeMuteBar(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val extra = LocalExtraStrings.current
    val audioManager = remember {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val maxVolume = remember {
        audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    }
    var currentVolume by remember {
        mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC))
    }
    var volumeBeforeMute by remember {
        mutableIntStateOf(currentVolume.takeIf { it > 0 } ?: (maxVolume / 2).coerceAtLeast(1))
    }

    DisposableEffect(context) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val vol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                currentVolume = vol
                if (vol > 0) volumeBeforeMute = vol
            }
        }
        val filter = IntentFilter("android.media.VOLUME_CHANGED_ACTION")
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
        onDispose {
            runCatching { context.unregisterReceiver(receiver) }
        }
    }

    val percent = ((currentVolume.toFloat() / maxVolume.toFloat()) * 100f).roundToInt()

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 14.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(
                onClick = {
                    val target = if (currentVolume > 0) {
                        volumeBeforeMute = currentVolume
                        0
                    } else {
                        volumeBeforeMute.coerceIn(1, maxVolume)
                    }
                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                    currentVolume = target
                },
                modifier = Modifier.testTag("tuner_mute_button"),
            ) {
                Icon(
                    imageVector = if (currentVolume == 0) {
                        Icons.AutoMirrored.Rounded.VolumeOff
                    } else {
                        Icons.AutoMirrored.Rounded.VolumeUp
                    },
                    contentDescription = if (currentVolume == 0) extra.unmuteDesc else extra.muteDesc,
                    tint = if (currentVolume == 0) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(22.dp),
                )
            }

            Slider(
                value = currentVolume.toFloat(),
                onValueChange = { raw ->
                    val next = raw.roundToInt().coerceIn(0, maxVolume)
                    if (next != currentVolume) {
                        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, next, 0)
                        currentVolume = next
                        if (next > 0) volumeBeforeMute = next
                    }
                },
                valueRange = 0f..maxVolume.toFloat(),
                modifier = Modifier
                    .weight(1f)
                    .testTag("tuner_volume_slider"),
            )

            Text(
                text = "$percent%",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
