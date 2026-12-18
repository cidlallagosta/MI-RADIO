package com.example.data.model

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager

/**
 * Inspects real Android audio outputs and system features to report honestly whether
 * an OEM analog FM hardware tuner API or wired headset antenna is available.
 * Modern Android devices do not expose a public third-party RF FM tuner API without
 * vendor-locked system apps and a physical wired antenna.
 */
object FmHardwareDetector {

    fun inspect(context: Context): FmHardwareReport {
        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)

        val wiredConnected = outputs.any {
            it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }
        val bluetoothConnected = outputs.any {
            it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
        }
        val speakerAvailable = outputs.any {
            it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
        }

        // Check for vendor FM tuner system capability (rare on third-party accessible Android)
        val hasFmPackageFeature = context.packageManager.systemAvailableFeatures.any {
            val name = it.name?.lowercase().orEmpty()
            name.contains("fm.radio") || name.contains("fmradio") || name.contains("tuner.fm")
        }

        val summary = if (hasFmPackageFeature && !wiredConnected) {
            "Sintonizador FM detectado, pero sin antena física (auriculares con cable)."
        } else if (hasFmPackageFeature && wiredConnected) {
            "Sintonizador FM y auriculares detectados (el acceso del fabricante sigue bloqueado para aplicaciones externas)."
        } else {
            "Este dispositivo no permite acceder a un chip de radio FM analógica desde aplicaciones externas."
        }

        val recommendation = if (bluetoothConnected) {
            "Modo Sin Auriculares activo: emitiendo señal oficial en directo por Bluetooth del coche sin cables."
        } else {
            "Modo Sin Auriculares activo: escucha todas las emisoras FM por altavoz o Bluetooth mediante su emisión oficial en directo con seguimiento AF por GPS."
        }

        return FmHardwareReport(
            wiredHeadsetConnected = wiredConnected,
            bluetoothAudioConnected = bluetoothConnected,
            speakerAvailable = speakerAvailable,
            oemFmChipExposed = hasFmPackageFeature,
            summaryText = summary,
            recommendationText = recommendation,
        )
    }
}
