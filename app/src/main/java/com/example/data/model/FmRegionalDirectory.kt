package com.example.data.model

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Reference directory of real Spanish FM coverage zones and major national/regional
 * FM broadcast chain frequencies (MHz). Used to display accurate local FM frequencies
 * on the dial and perform GPS-based AF (Alternative Frequency) tracking while driving.
 */
object FmRegionalDirectory {

    val zones: List<FmZone> = listOf(
        FmZone("madrid", "Madrid", "Comunidad de Madrid", 40.4168, -3.7038),
        FmZone("barcelona", "Barcelona", "Cataluña", 41.3874, 2.1686),
        FmZone("valencia", "Valencia", "Comunidad Valenciana", 39.4699, -0.3763),
        FmZone("sevilla", "Sevilla", "Andalucía", 37.3891, -5.9845),
        FmZone("malaga", "Málaga", "Andalucía", 36.7213, -4.4214),
        FmZone("zaragoza", "Zaragoza", "Aragón", 41.6488, -0.8891),
        FmZone("bilbao", "Bilbao", "País Vasco", 43.2630, -2.9350),
        FmZone("murcia", "Murcia", "Región de Murcia", 37.9922, -1.1307),
        FmZone("palma", "Palma", "Illes Balears", 39.5696, 2.6502),
        FmZone("laspalmas", "Las Palmas", "Canarias", 28.1235, -15.4363),
        FmZone("coruna", "A Coruña", "Galicia", 43.3623, -8.4115),
        FmZone("alicante", "Alicante", "Comunidad Valenciana", 38.3452, -0.4810),
        FmZone("valladolid", "Valladolid", "Castilla y León", 41.6523, -4.7245),
        FmZone("granada", "Granada", "Andalucía", 37.1773, -3.5986),
        FmZone("santander", "Santander", "Cantabria", 43.4623, -3.8099),
    )

    val defaultZone: FmZone = zones.first()

    /**
     * Real FM repeater frequencies per chain and zone (MHz).
     */
    private val chainFrequencies: Map<String, Map<String, Float>> = mapOf(
        "ser" to mapOf(
            "madrid" to 105.4f, "barcelona" to 96.9f, "valencia" to 100.4f, "sevilla" to 103.2f,
            "malaga" to 100.4f, "zaragoza" to 93.5f, "bilbao" to 93.2f, "murcia" to 100.3f,
            "palma" to 103.2f, "laspalmas" to 103.0f, "coruna" to 93.4f, "alicante" to 91.7f,
            "valladolid" to 106.7f, "granada" to 102.5f, "santander" to 98.5f,
        ),
        "los40" to mapOf(
            "madrid" to 93.9f, "barcelona" to 93.9f, "valencia" to 94.2f, "sevilla" to 97.1f,
            "malaga" to 102.8f, "zaragoza" to 95.3f, "bilbao" to 89.5f, "murcia" to 91.3f,
            "palma" to 94.1f, "laspalmas" to 94.4f, "coruna" to 91.0f, "alicante" to 91.0f,
            "valladolid" to 90.9f, "granada" to 92.8f, "santander" to 90.9f,
        ),
        "los40_classic" to mapOf(
            "madrid" to 89.0f, "barcelona" to 90.5f, "valencia" to 96.1f, "sevilla" to 94.8f,
            "malaga" to 88.5f, "zaragoza" to 101.8f, "bilbao" to 98.5f, "murcia" to 96.3f,
            "palma" to 102.3f, "laspalmas" to 98.2f, "coruna" to 97.6f, "alicante" to 90.0f,
            "valladolid" to 97.1f, "granada" to 89.5f, "santander" to 101.1f,
        ),
        "cope" to mapOf(
            "madrid" to 106.3f, "barcelona" to 102.0f, "valencia" to 92.0f, "sevilla" to 99.6f,
            "malaga" to 89.8f, "zaragoza" to 97.9f, "bilbao" to 97.8f, "murcia" to 98.7f,
            "palma" to 97.6f, "laspalmas" to 91.8f, "coruna" to 96.9f, "alicante" to 89.6f,
            "valladolid" to 104.5f, "granada" to 87.6f, "santander" to 95.7f,
        ),
        "onda_cero" to mapOf(
            "madrid" to 98.0f, "barcelona" to 93.5f, "valencia" to 101.2f, "sevilla" to 95.9f,
            "malaga" to 90.8f, "zaragoza" to 99.4f, "bilbao" to 101.5f, "murcia" to 92.9f,
            "palma" to 94.3f, "laspalmas" to 106.8f, "coruna" to 89.2f, "alicante" to 106.5f,
            "valladolid" to 105.2f, "granada" to 92.0f, "santander" to 91.9f,
        ),
        "rne1" to mapOf(
            "madrid" to 88.2f, "barcelona" to 88.3f, "valencia" to 89.8f, "sevilla" to 91.2f,
            "malaga" to 92.5f, "zaragoza" to 94.5f, "bilbao" to 100.7f, "murcia" to 96.0f,
            "palma" to 90.1f, "laspalmas" to 92.8f, "coruna" to 100.4f, "alicante" to 104.2f,
            "valladolid" to 97.3f, "granada" to 103.0f, "santander" to 96.9f,
        ),
        "rne3" to mapOf(
            "madrid" to 93.2f, "barcelona" to 98.7f, "valencia" to 95.1f, "sevilla" to 98.8f,
            "malaga" to 104.0f, "zaragoza" to 106.2f, "bilbao" to 102.1f, "murcia" to 92.1f,
            "palma" to 92.3f, "laspalmas" to 98.5f, "coruna" to 94.5f, "alicante" to 99.7f,
            "valladolid" to 89.3f, "granada" to 94.4f, "santander" to 102.9f,
        ),
        "rne5" to mapOf(
            "madrid" to 90.3f, "barcelona" to 99.0f, "valencia" to 88.2f, "sevilla" to 90.0f,
            "malaga" to 88.0f, "zaragoza" to 100.0f, "bilbao" to 96.3f, "murcia" to 92.1f,
            "palma" to 104.5f, "laspalmas" to 95.8f, "coruna" to 95.8f, "alicante" to 104.2f,
            "valladolid" to 95.1f, "granada" to 98.5f, "santander" to 105.0f,
        ),
        "rne_clasica" to mapOf(
            "madrid" to 96.5f, "barcelona" to 93.0f, "valencia" to 106.6f, "sevilla" to 93.7f,
            "malaga" to 99.2f, "zaragoza" to 92.5f, "bilbao" to 90.6f, "murcia" to 98.2f,
            "palma" to 87.9f, "laspalmas" to 95.1f, "coruna" to 91.6f, "alicante" to 88.6f,
            "valladolid" to 93.1f, "granada" to 96.4f, "santander" to 93.0f,
        ),
        "cadena100" to mapOf(
            "madrid" to 99.5f, "barcelona" to 100.0f, "valencia" to 103.5f, "sevilla" to 106.2f,
            "malaga" to 89.4f, "zaragoza" to 97.1f, "bilbao" to 94.2f, "murcia" to 89.7f,
            "palma" to 97.6f, "laspalmas" to 91.1f, "coruna" to 88.7f, "alicante" to 95.6f,
            "valladolid" to 88.5f, "granada" to 94.2f, "santander" to 98.1f,
        ),
        "europa_fm" to mapOf(
            "madrid" to 91.0f, "barcelona" to 94.9f, "valencia" to 103.2f, "sevilla" to 89.2f,
            "malaga" to 101.6f, "zaragoza" to 96.7f, "bilbao" to 98.1f, "murcia" to 101.0f,
            "palma" to 91.4f, "laspalmas" to 99.4f, "coruna" to 95.0f, "alicante" to 93.9f,
            "valladolid" to 94.4f, "granada" to 91.1f, "santander" to 94.9f,
        ),
        "kiss_fm" to mapOf(
            "madrid" to 102.7f, "barcelona" to 95.5f, "valencia" to 96.9f, "sevilla" to 100.3f,
            "malaga" to 95.3f, "zaragoza" to 104.9f, "bilbao" to 96.7f, "murcia" to 103.9f,
            "palma" to 89.5f, "laspalmas" to 93.4f, "coruna" to 88.1f, "alicante" to 102.3f,
            "valladolid" to 89.9f, "granada" to 95.8f, "santander" to 94.1f,
        ),
        "rock_fm" to mapOf(
            "madrid" to 101.7f, "barcelona" to 89.8f, "valencia" to 102.4f, "sevilla" to 105.8f,
            "malaga" to 96.8f, "zaragoza" to 105.8f, "bilbao" to 91.2f, "murcia" to 104.7f,
            "palma" to 102.8f, "laspalmas" to 92.2f, "coruna" to 103.2f, "alicante" to 97.7f,
            "valladolid" to 99.4f, "granada" to 103.8f, "santander" to 101.9f,
        ),
        "dial" to mapOf(
            "madrid" to 91.7f, "barcelona" to 99.4f, "valencia" to 98.4f, "sevilla" to 102.4f,
            "malaga" to 99.9f, "zaragoza" to 92.0f, "bilbao" to 88.5f, "murcia" to 103.3f,
            "palma" to 98.4f, "laspalmas" to 101.4f, "coruna" to 99.9f, "alicante" to 93.2f,
            "valladolid" to 100.4f, "granada" to 98.0f, "santander" to 97.6f,
        ),
        "radiole" to mapOf(
            "madrid" to 92.4f, "barcelona" to 96.0f, "valencia" to 93.1f, "sevilla" to 101.5f,
            "malaga" to 98.5f, "zaragoza" to 90.0f, "murcia" to 88.2f, "alicante" to 99.2f,
            "granada" to 100.4f,
        ),
        "esradio" to mapOf(
            "madrid" to 99.1f, "valencia" to 90.5f, "sevilla" to 106.9f, "malaga" to 97.9f,
            "zaragoza" to 88.8f, "bilbao" to 93.9f, "murcia" to 99.5f, "palma" to 97.1f,
            "coruna" to 102.7f, "alicante" to 107.4f, "valladolid" to 102.8f, "granada" to 96.8f,
        ),
        "rac1" to mapOf(
            "barcelona" to 87.7f,
        ),
        "catradio" to mapOf(
            "barcelona" to 102.8f,
        ),
        "canalfiesta" to mapOf(
            "sevilla" to 105.1f, "malaga" to 105.5f, "granada" to 104.2f,
        ),
        "melodia_fm" to mapOf(
            "madrid" to 98.4f, "barcelona" to 88.7f, "valencia" to 90.9f, "sevilla" to 98.4f,
            "malaga" to 93.8f, "zaragoza" to 98.6f, "alicante" to 100.8f,
        ),
    )

    private val nameMatchers: List<Pair<String, List<String>>> = listOf(
        "los40_classic" to listOf("los40 classic", "los 40 classic", "40 classic"),
        "los40" to listOf("los40", "los 40"),
        "cadena100" to listOf("cadena 100", "cadena100"),
        "europa_fm" to listOf("europa fm", "europafm"),
        "kiss_fm" to listOf("kiss fm", "kissfm"),
        "rock_fm" to listOf("rock fm", "rockfm"),
        "melodia_fm" to listOf("melodía fm", "melodia fm", "melodiafm"),
        "onda_cero" to listOf("onda cero", "ondacero"),
        "dial" to listOf("cadena dial", "cadenadial"),
        "radiole" to listOf("radiolé", "radiole"),
        "esradio" to listOf("esradio", "es radio"),
        "rne_clasica" to listOf("radio clásica", "radio clasica", "rne clásica", "rne clasica"),
        "rne3" to listOf("radio 3", "rne 3", "rne3"),
        "rne5" to listOf("radio 5", "rne 5", "rne5"),
        "rne1" to listOf("radio nacional", "rne 1", "rne1", "rne "),
        "ser" to listOf("cadena ser", "cadenaser", "ser "),
        "cope" to listOf("cope"),
        "rac1" to listOf("rac1", "rac 1"),
        "catradio" to listOf("catalunya ràdio", "catalunya radio"),
        "canalfiesta" to listOf("canal fiesta", "canalfiesta"),
    )

    private val frequencyInTextRegex = Regex("""\b(8[7-9]|9\d|10[0-8])[.,](\d)\s*(?:mhz|fm)?\b""", RegexOption.IGNORE_CASE)

    fun detectChainId(stationName: String): String? {
        val lower = " ${stationName.lowercase()} "
        for ((chainId, needles) in nameMatchers) {
            if (needles.any { lower.contains(it) }) return chainId
        }
        return null
    }

    fun frequencyForChain(chainId: String?, zone: FmZone): Float? {
        if (chainId == null) return null
        val zoneMap = chainFrequencies[chainId] ?: return null
        return zoneMap[zone.id]
    }

    fun extractFrequencyFromText(text: String): Float? {
        val match = frequencyInTextRegex.find(text) ?: return null
        val parsed = match.value
            .replace(Regex("[^0-9.,]"), "")
            .replace(',', '.')
            .toFloatOrNull() ?: return null
        return if (parsed in 87.5f..108.0f) parsed else null
    }

    fun resolveFrequency(stationName: String, tags: String, zone: FmZone): Pair<String?, Float?> {
        val chainId = detectChainId(stationName)
        val chainFreq = frequencyForChain(chainId, zone)
        if (chainFreq != null) return chainId to chainFreq
        val extracted = extractFrequencyFromText(stationName) ?: extractFrequencyFromText(tags)
        return chainId to extracted
    }

    fun findNearestZone(latitude: Double, longitude: Double): FmZone {
        return zones.minByOrNull { haversineKm(latitude, longitude, it.latitude, it.longitude) }
            ?: defaultZone
    }

    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * r * asin(sqrt(a))
    }

    private val chainDisplayNames: Map<String, String> = mapOf(
        "ser" to "Cadena SER",
        "los40" to "LOS40",
        "los40_classic" to "LOS40 Classic",
        "cope" to "COPE",
        "onda_cero" to "Onda Cero",
        "rne1" to "Radio Nacional",
        "rne3" to "Radio 3",
        "rne5" to "Radio 5",
        "rne_clasica" to "Radio Clásica",
        "cadena100" to "Cadena 100",
        "europa_fm" to "Europa FM",
        "kiss_fm" to "Kiss FM",
        "rock_fm" to "Rock FM",
        "dial" to "Cadena Dial",
        "radiole" to "Radiolé",
        "esradio" to "esRadio",
        "rac1" to "RAC1",
        "catradio" to "Catalunya Ràdio",
        "canalfiesta" to "Canal Fiesta",
        "melodia_fm" to "Melodía FM",
    )

    private val majorCityAliases: Map<String, List<String>> = mapOf(
        "madrid" to listOf("madrid"),
        "barcelona" to listOf("barcelona", "bcn"),
        "valencia" to listOf("valencia", "valència"),
        "sevilla" to listOf("sevilla"),
        "malaga" to listOf("malaga", "málaga"),
        "zaragoza" to listOf("zaragoza"),
        "bilbao" to listOf("bilbao", "bizkaia", "vizcaya"),
        "murcia" to listOf("murcia"),
        "palma" to listOf("palma", "mallorca"),
        "laspalmas" to listOf("las palmas", "gran canaria"),
        "coruna" to listOf("coruna", "coruña", "a coruña"),
        "alicante" to listOf("alicante", "alacant"),
        "valladolid" to listOf("valladolid"),
        "granada" to listOf("granada"),
        "santander" to listOf("santander", "cantabria"),
    )

    fun chainDisplayName(chainId: String?): String? = chainId?.let { chainDisplayNames[it] }

    /**
     * Finds which FM broadcast chain operates on the given frequency inside the active zone.
     */
    fun findChainByFrequency(
        frequencyMhz: Float,
        zone: FmZone,
        toleranceMhz: Float = 0.25f,
    ): Pair<String, Float>? {
        var bestChain: String? = null
        var bestFreq: Float? = null
        var bestDiff = Float.MAX_VALUE
        for ((chainId, zoneMap) in chainFrequencies) {
            val f = zoneMap[zone.id] ?: continue
            val diff = kotlin.math.abs(f - frequencyMhz)
            if (diff <= toleranceMhz && diff < bestDiff) {
                bestDiff = diff
                bestChain = chainId
                bestFreq = f
            }
        }
        return if (bestChain != null && bestFreq != null) bestChain to bestFreq else null
    }

    /**
     * Scores how well a station matches the user's active local zone/province.
     * Positive = local/regional match, negative = explicitly belongs to a different city (e.g. Madrid when in Barcelona).
     */
    fun localPriorityScore(
        station: RadioStation,
        zone: FmZone,
        province: SpanishProvince? = null,
    ): Int {
        val normName = SpanishProvincesDirectory.normalize(station.name)
        val normState = SpanishProvincesDirectory.normalize(station.state)
        val normTags = SpanishProvincesDirectory.normalize(station.tags)
        val combined = "$normName $normState $normTags"

        var score = 0

        // Exact province match (strongest, e.g. Girona when in Girona)
        if (province != null) {
            val provinceTerms = (listOf(province.name) + province.searchTerms)
                .map { SpanishProvincesDirectory.normalize(it) }
                .filter { it.length >= 3 }
            if (provinceTerms.any { normName.contains(it) }) {
                score += 1200
            } else if (provinceTerms.any { normState.contains(it) || normTags.contains(it) }) {
                score += 900
            }

            val communityTerms = (listOf(province.community) + province.stateAliases)
                .map { SpanishProvincesDirectory.normalize(it) }
                .filter { it.length >= 4 }
            if (communityTerms.any { combined.contains(it) }) {
                score += 450
            }
        }

        // Active zone match (e.g. Barcelona)
        val zoneTerms = (majorCityAliases[zone.id] ?: listOf(zone.displayName))
            .map { SpanishProvincesDirectory.normalize(it) }
        val zoneProvNorm = SpanishProvincesDirectory.normalize(zone.province)
        if (zoneTerms.any { normName.contains(it) }) {
            score += 1000
        } else if (zoneTerms.any { normState.contains(it) || normTags.contains(it) }) {
            score += 750
        } else if (zoneProvNorm.length >= 4 && combined.contains(zoneProvNorm)) {
            score += 350
        }

        // Special regional boosts for Catalonia/Basque/Galicia naming conventions
        if (zone.id == "barcelona" || province?.community?.contains("Catalu", ignoreCase = true) == true) {
            if (combined.contains("catalunya") || combined.contains("cataluna")) {
                score += 400
            }
        }

        // Penalize explicit mentions of a DIFFERENT city (e.g., "Cadena SER Madrid" while in Barcelona)
        if (score == 0) {
            for ((otherId, aliases) in majorCityAliases) {
                if (otherId == zone.id) continue
                val isUsersProvince = province != null && aliases.any {
                    SpanishProvincesDirectory.normalize(province.name).contains(SpanishProvincesDirectory.normalize(it))
                }
                if (isUsersProvince) continue
                if (aliases.any { normName.contains(SpanishProvincesDirectory.normalize(it)) }) {
                    score -= 600
                    break
                }
            }
        }

        // Slight penalty for generic national-only feed if we might have a local one
        if (score == 0 && (normName.contains("nacional") || normState == "madrid" && zone.id != "madrid")) {
            score -= 200
        }

        return score
    }

    fun detectExplicitZoneFromStation(station: RadioStation): FmZone? {
        val normName = SpanishProvincesDirectory.normalize(station.name)
        val normState = SpanishProvincesDirectory.normalize(station.state)
        for (candidate in zones) {
            val aliases = majorCityAliases[candidate.id] ?: listOf(candidate.displayName)
            if (aliases.any { normName.contains(SpanishProvincesDirectory.normalize(it)) }) {
                return candidate
            }
        }
        for (candidate in zones) {
            val aliases = majorCityAliases[candidate.id] ?: listOf(candidate.displayName)
            if (aliases.any { normState.contains(SpanishProvincesDirectory.normalize(it)) }) {
                return candidate
            }
        }
        return null
    }

    fun enrichForZone(station: RadioStation, zone: FmZone): RadioStation {
        val explicitZone = detectExplicitZoneFromStation(station) ?: zone
        val (chainId, freq) = resolveFrequency(station.name, station.tags, explicitZone)
        return station.copy(
            chainId = chainId ?: station.chainId,
            fmFrequencyMhz = freq ?: station.fmFrequencyMhz,
        )
    }

    fun hasAlternativeFrequency(chainId: String?, zone: FmZone): Boolean {
        return frequencyForChain(chainId, zone) != null
    }
}
