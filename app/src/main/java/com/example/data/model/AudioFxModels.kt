package com.example.data.model

import com.squareup.moshi.JsonClass
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow

enum class AppLanguage(val tag: String, val nativeName: String) {
    SYSTEM("", "Sistema Android"),
    SPANISH("es", "Español"),
    CATALAN("ca", "Català"),
    BASQUE("eu", "Euskara"),
    GALICIAN("gl", "Galego"),
    ;

    companion object {
        fun fromTag(tag: String?): AppLanguage =
            entries.firstOrNull { it.tag == tag } ?: SYSTEM
    }
}

enum class ScreenOrientationMode {
    AUTO,
    PORTRAIT,
    LANDSCAPE,
    ;

    fun next(): ScreenOrientationMode = when (this) {
        AUTO -> PORTRAIT
        PORTRAIT -> LANDSCAPE
        LANDSCAPE -> AUTO
    }

    companion object {
        fun fromName(name: String?): ScreenOrientationMode =
            entries.firstOrNull { it.name == name } ?: AUTO
    }
}

enum class AudioChannelMode {
    STEREO,
    MONO,
}

enum class EqBandMode {
    BANDS_5,
    BANDS_10,
    PARAMETRIC,
}

val EQ_FREQUENCIES_10 = listOf(31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)
val EQ_LABELS_10 = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

val EQ_INDICES_5 = listOf(1, 3, 5, 7, 9) // 62, 250, 1k, 4k, 16k
val EQ_LABELS_5 = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz")

enum class EqPreset(val id: String, val gains10: List<Float>) {
    FLAT("flat", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    POP("pop", listOf(-1f, 1.5f, 3.5f, 4f, 2f, 0f, -1f, 1.5f, 3f, 2f)),
    ROCK("rock", listOf(4.5f, 3.5f, 1.5f, -1f, -2f, 0f, 2.5f, 4f, 4.5f, 3.5f)),
    JAZZ("jazz", listOf(3f, 2f, 0.5f, 1.5f, -1f, -1f, 0f, 1.5f, 2.5f, 3f)),
    VOICE("voice", listOf(-4f, -3f, -1f, 2f, 4.5f, 5f, 3.5f, 1f, -1f, -2f)),
    MOVIE("movie", listOf(5f, 4f, 2f, -0.5f, -1f, 1f, 2.5f, 3.5f, 4f, 3f)),
    ELECTRONIC("electronic", listOf(5f, 4.5f, 2f, 0f, -1.5f, 1f, 2f, 4f, 5f, 4.5f)),
    CLASSICAL("classical", listOf(3f, 2.5f, 1f, 0f, -0.5f, -0.5f, 0f, 2f, 3f, 3.5f)),
    CUSTOM("custom", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    ;

    companion object {
        fun fromId(id: String?): EqPreset =
            entries.firstOrNull { it.id == id } ?: FLAT
    }
}

enum class AutoEqProfile(val id: String, val offsets10: List<Float>) {
    NONE("none", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    IN_EAR_IEM("iem", listOf(1.5f, 1f, 0f, -1f, -0.5f, 1f, 2f, 1.5f, 0.5f, -1f)),
    OPEN_BACK("open_back", listOf(4f, 3f, 1.5f, 0f, 0f, 0.5f, 1f, 0f, -0.5f, 0f)),
    CLOSED_BACK("closed_back", listOf(-1f, -0.5f, 0f, 1f, 2f, 1.5f, 0.5f, 1.5f, 2f, 1f)),
    BLUETOOTH_HEADSET("bluetooth", listOf(1f, 0.5f, -0.5f, 0f, 0.5f, 1f, 2f, 2.5f, 2f, 1.5f)),
    CAR_SPEAKER("car_speaker", listOf(-2f, -1f, 0.5f, 2f, 3f, 3.5f, 2.5f, 1f, 0.5f, 0f)),
    IMPORTED("imported", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    ;

    companion object {
        fun fromId(id: String?): AutoEqProfile =
            entries.firstOrNull { it.id == id } ?: NONE
    }
}

@JsonClass(generateAdapter = true)
data class ParametricBand(
    val id: Int,
    val frequencyHz: Float,
    val gainDb: Float,
    val qFactor: Float = 1.4f,
)

@JsonClass(generateAdapter = true)
data class SavedEqProfile(
    val id: String,
    val name: String,
    val bandMode: String = EqBandMode.BANDS_10.name,
    val gains10: List<Float> = List(10) { 0f },
    val parametricBands: List<ParametricBand> = defaultParametricBands(),
    val bassBoostPercent: Int = 0,
    val virtualizerPercent: Int = 0,
    val preampDb: Float = 0f,
    val limiterEnabled: Boolean = true,
    val autoEqProfileId: String = AutoEqProfile.NONE.id,
    val importedAutoEqName: String? = null,
    val importedAutoEqGains10: List<Float>? = null,
)

@JsonClass(generateAdapter = true)
data class StationAudioOverride(
    val stationUuid: String,
    val stationName: String,
    val channelMode: String = AudioChannelMode.STEREO.name,
    val eqEnabled: Boolean = true,
    val bandMode: String = EqBandMode.BANDS_5.name,
    val activePresetId: String = EqPreset.FLAT.id,
    val gains10: List<Float> = List(10) { 0f },
    val parametricBands: List<ParametricBand> = defaultParametricBands(),
    val bassBoostPercent: Int = 0,
    val virtualizerPercent: Int = 0,
    val preampDb: Float = 0f,
    val limiterEnabled: Boolean = true,
    val autoEqProfileId: String = AutoEqProfile.NONE.id,
    val importedAutoEqName: String? = null,
    val importedAutoEqGains10: List<Float>? = null,
)

@JsonClass(generateAdapter = true)
data class RecentSongEntry(
    val title: String,
    val stationName: String,
    val stationUuid: String,
    val timestampMs: Long = System.currentTimeMillis(),
)

@JsonClass(generateAdapter = true)
data class RecentStationEntry(
    val uuid: String,
    val name: String,
    val streamUrl: String,
    val faviconUrl: String = "",
    val country: String = "",
    val countryCode: String = "ES",
    val state: String = "",
    val tags: String = "",
    val codec: String = "",
    val bitrate: Int = 0,
    val votes: Int = 0,
    val homepage: String = "",
    val fmFrequencyMhz: Float? = null,
    val chainId: String? = null,
    val playedAtMs: Long = System.currentTimeMillis(),
) {
    fun toDomain(activeZone: FmZone): RadioStation {
        val zoneFreq = FmRegionalDirectory.frequencyForChain(chainId, activeZone) ?: fmFrequencyMhz
        return RadioStation(
            uuid = uuid,
            name = name,
            streamUrl = streamUrl,
            faviconUrl = faviconUrl,
            country = country,
            countryCode = countryCode,
            state = state,
            tags = tags,
            codec = codec,
            bitrate = bitrate,
            votes = votes,
            homepage = homepage,
            fmFrequencyMhz = zoneFreq,
            chainId = chainId,
        )
    }

    companion object {
        fun fromDomain(station: RadioStation, nowMs: Long = System.currentTimeMillis()): RecentStationEntry {
            return RecentStationEntry(
                uuid = station.uuid,
                name = station.name,
                streamUrl = station.streamUrl,
                faviconUrl = station.faviconUrl,
                country = station.country,
                countryCode = station.countryCode,
                state = station.state,
                tags = station.tags,
                codec = station.codec,
                bitrate = station.bitrate,
                votes = station.votes,
                homepage = station.homepage,
                fmFrequencyMhz = station.fmFrequencyMhz,
                chainId = station.chainId,
                playedAtMs = nowMs,
            )
        }
    }
}

data class AudioMeterLevels(
    val leftRms: Float = 0f,
    val rightRms: Float = 0f,
    val peakLeft: Float = 0f,
    val peakRight: Float = 0f,
)

@JsonClass(generateAdapter = true)
data class AudioFxConfig(
    val eqEnabled: Boolean = true,
    val channelMode: String = AudioChannelMode.STEREO.name,
    val bandMode: String = EqBandMode.BANDS_5.name,
    val activePresetId: String = EqPreset.FLAT.id,
    val gains10: List<Float> = List(10) { 0f },
    val parametricBands: List<ParametricBand> = defaultParametricBands(),
    val bassBoostPercent: Int = 0,
    val virtualizerPercent: Int = 0,
    val preampDb: Float = 0f,
    val limiterEnabled: Boolean = true,
    val autoEqProfileId: String = AutoEqProfile.NONE.id,
    val importedAutoEqName: String? = null,
    val importedAutoEqGains10: List<Float>? = null,
) {
    val resolvedChannelMode: AudioChannelMode
        get() = AudioChannelMode.entries.firstOrNull { it.name == channelMode } ?: AudioChannelMode.STEREO

    val resolvedBandMode: EqBandMode
        get() = EqBandMode.entries.firstOrNull { it.name == bandMode } ?: EqBandMode.BANDS_5

    val resolvedPreset: EqPreset
        get() = EqPreset.fromId(activePresetId)

    val resolvedAutoEq: AutoEqProfile
        get() = AutoEqProfile.fromId(autoEqProfileId)

    /**
     * Computes the final 10-band EQ dB curve combining the active band mode (5-band, 10-band,
     * or parametric bell evaluation) plus any active AutoEQ compensation curve.
     */
    fun effectiveTenBandDb(): List<Float> {
        if (!eqEnabled) return List(10) { 0f }

        val baseGains = when (resolvedBandMode) {
            EqBandMode.BANDS_5, EqBandMode.BANDS_10 -> {
                List(10) { i -> gains10.getOrElse(i) { 0f }.coerceIn(-12f, 12f) }
            }
            EqBandMode.PARAMETRIC -> {
                EQ_FREQUENCIES_10.map { centerFreq ->
                    evaluateParametricGainDb(centerFreq.toFloat(), parametricBands)
                }
            }
        }

        val autoEqOffsets = if (resolvedAutoEq == AutoEqProfile.IMPORTED && importedAutoEqGains10?.size == 10) {
            importedAutoEqGains10
        } else {
            resolvedAutoEq.offsets10
        }

        return List(10) { i ->
            (baseGains[i] + autoEqOffsets.getOrElse(i) { 0f }).coerceIn(-12f, 12f)
        }
    }
}

fun defaultParametricBands(): List<ParametricBand> = listOf(
    ParametricBand(id = 0, frequencyHz = 100f, gainDb = 0f, qFactor = 1.0f),
    ParametricBand(id = 1, frequencyHz = 1000f, gainDb = 0f, qFactor = 1.4f),
    ParametricBand(id = 2, frequencyHz = 6000f, gainDb = 0f, qFactor = 1.2f),
)

/**
 * Evaluates combined parametric peaking bell filters at a given frequency (Hz).
 */
fun evaluateParametricGainDb(freqHz: Float, bands: List<ParametricBand>): Float {
    var total = 0f
    for (band in bands) {
        if (abs(band.gainDb) < 0.01f) continue
        val f0 = band.frequencyHz.coerceIn(20f, 20000f)
        val q = band.qFactor.coerceIn(0.3f, 8.0f)
        val octaves = ln((freqHz / f0).toDouble()) / ln(2.0)
        val bandwidth = 1.0 / q
        val response = kotlin.math.exp(-0.5 * (octaves / (bandwidth * 0.65)).pow(2.0))
        total += (band.gainDb * response).toFloat()
    }
    return total.coerceIn(-12f, 12f)
}

data class AudioHardwareCapabilities(
    val hasDynamicsProcessing: Boolean = false,
    val hasNativeEqualizer: Boolean = false,
    val hasBassBoost: Boolean = false,
    val hasVirtualizer: Boolean = false,
    val hasLoudnessEnhancer: Boolean = false,
    val hasSpatializer: Boolean = false,
    val audioSessionId: Int = 0,
)

/**
 * Parses real Wavelet / AutoEQ text files into a 10-band dB gain curve.
 * Supports:
 * - Wavelet GraphicEQ format: "GraphicEQ: 25 -2.1; 40 -1.5; ..."
 * - ParametricEQ / Equalizer APO format: "Filter 1: ON PK Fc 120 Hz Gain -2.5 dB Q 1.4"
 */
object AutoEqParser {
    private val graphicPairRegex = Regex("""(\d+(?:\.\d+)?)\s+(-?\d+(?:\.\d+)?)""")
    private val parametricRegex = Regex(
        """Fc\s+(\d+(?:\.\d+)?)\s*Hz\s+Gain\s+(-?\d+(?:\.\d+)?)\s*dB(?:\s+Q\s+(\d+(?:\.\d+)?))?""",
        RegexOption.IGNORE_CASE,
    )

    fun parseToTenBandDb(rawText: String): List<Float>? {
        val text = rawText.trim()
        if (text.isBlank()) return null

        // Format 1: GraphicEQ: f1 g1; f2 g2; ...
        if (text.contains("GraphicEQ", ignoreCase = true)) {
            val afterColon = text.substringAfter(":", text)
            val points = graphicPairRegex.findAll(afterColon)
                .mapNotNull { match ->
                    val f = match.groupValues[1].toFloatOrNull() ?: return@mapNotNull null
                    val g = match.groupValues[2].toFloatOrNull() ?: return@mapNotNull null
                    f to g
                }
                .sortedBy { it.first }
                .toList()
            if (points.size >= 3) {
                return EQ_FREQUENCIES_10.map { target ->
                    interpolateLog(points, target.toFloat()).coerceIn(-12f, 12f)
                }
            }
        }

        // Format 2: Parametric Equalizer APO / AutoEQ filters
        val filters = parametricRegex.findAll(text).mapIndexedNotNull { idx, match ->
            val fc = match.groupValues[1].toFloatOrNull() ?: return@mapIndexedNotNull null
            val gain = match.groupValues[2].toFloatOrNull() ?: return@mapIndexedNotNull null
            val q = match.groupValues.getOrNull(3)?.toFloatOrNull() ?: 1.4f
            ParametricBand(id = idx, frequencyHz = fc, gainDb = gain, qFactor = q)
        }.toList()

        if (filters.isNotEmpty()) {
            return EQ_FREQUENCIES_10.map { target ->
                evaluateParametricGainDb(target.toFloat(), filters).coerceIn(-12f, 12f)
            }
        }

        return null
    }

    private fun interpolateLog(points: List<Pair<Float, Float>>, targetHz: Float): Float {
        if (targetHz <= points.first().first) return points.first().second
        if (targetHz >= points.last().first) return points.last().second
        for (i in 0 until points.lastIndex) {
            val (f1, g1) = points[i]
            val (f2, g2) = points[i + 1]
            if (targetHz in f1..f2) {
                val lf1 = ln(f1.coerceAtLeast(1f))
                val lf2 = ln(f2.coerceAtLeast(1f))
                val lt = ln(targetHz.coerceAtLeast(1f))
                val ratio = if (abs(lf2 - lf1) < 1e-5f) 0f else (lt - lf1) / (lf2 - lf1)
                return g1 + (g2 - g1) * ratio
            }
        }
        return 0f
    }
}
