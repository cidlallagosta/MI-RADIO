package com.example.data.model

enum class PlaybackSourceMode(val label: String, val shortLabel: String) {
    AUTO_NO_HEADPHONES("Automático (sin auriculares)", "Auto"),
    INTERNET_STREAM("Solo internet (alta calidad)", "Internet"),
    FM_HARDWARE_CHECK("Diagnóstico de chip FM físico", "Chip FM"),
}

private val GENRE_TRANSLATIONS = mapOf(
    "news" to "Noticias",
    "talk" to "Tertulia",
    "sport" to "Deportes",
    "sports" to "Deportes",
    "music" to "Música",
    "classical" to "Clásica",
    "oldies" to "Clásicos",
    "hits" to "Éxitos",
    "top 40" to "Éxitos",
    "electronic" to "Electrónica",
    "electronica" to "Electrónica",
    "entertainment" to "Entretenimiento",
    "information" to "Información",
    "info" to "Información",
    "education" to "Educación",
    "culture" to "Cultura",
    "public radio" to "Radio pública",
    "public" to "Pública",
    "local" to "Local",
    "national" to "Nacional",
    "latin" to "Latina",
    "world" to "Internacional",
    "comedy" to "Humor",
    "country" to "Country",
    "easy listening" to "Música suave",
    "adult contemporary" to "Actualidad",
    "spanish" to "Español",
    "español" to "Español",
)

data class RadioStation(
    val uuid: String,
    val name: String,
    val streamUrl: String,
    val faviconUrl: String = "",
    val country: String = "España",
    val countryCode: String = "ES",
    val state: String = "",
    val tags: String = "",
    val codec: String = "MP3",
    val bitrate: Int = 128,
    val votes: Int = 0,
    val homepage: String = "",
    val fmFrequencyMhz: Float? = null,
    val chainId: String? = null,
    val presetSlot: Int? = null,
    val isFavorite: Boolean = false,
) {
    val displayFrequency: String
        get() = fmFrequencyMhz?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "DIG"

    val displayFrequencyWithUnit: String
        get() = fmFrequencyMhz?.let { String.format(java.util.Locale.US, "%.1f MHz", it) } ?: "Digital"

    val primaryGenre: String
        get() {
            val first = tags.split(",")
                .map { it.trim() }
                .firstOrNull { it.isNotBlank() && it.length <= 22 }
                ?: return "FM en directo"
            val mapped = GENRE_TRANSLATIONS[first.lowercase()]
            return mapped ?: first.replaceFirstChar { it.uppercase() }
        }

    val qualityLabel: String
        get() = buildString {
            if (codec.isNotBlank()) append(codec.uppercase())
            if (bitrate > 0) {
                if (isNotEmpty()) append(" • ")
                append("$bitrate kbps")
            }
            if (isEmpty()) append("En directo")
        }
}

data class FmZone(
    val id: String,
    val displayName: String,
    val province: String,
    val latitude: Double,
    val longitude: Double,
)

data class FmHardwareReport(
    val wiredHeadsetConnected: Boolean,
    val bluetoothAudioConnected: Boolean,
    val speakerAvailable: Boolean,
    val oemFmChipExposed: Boolean,
    val summaryText: String,
    val recommendationText: String,
)

data class AfHandoverEvent(
    val stationName: String,
    val fromZone: String,
    val toZone: String,
    val newFrequencyMhz: Float?,
    val timestampMs: Long = System.currentTimeMillis(),
)
