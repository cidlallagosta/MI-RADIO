package com.example.data.repository

import com.example.data.local.FavoriteStationDao
import com.example.data.local.FavoriteStationEntity
import com.example.data.model.FmRegionalDirectory
import com.example.data.model.FmZone
import com.example.data.model.RadioStation
import com.example.data.model.SpanishProvince
import com.example.data.model.SpanishProvincesDirectory
import com.example.data.remote.RadioBrowserClient
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

@JsonClass(generateAdapter = true)
data class FavoriteBackupItem(
    val uuid: String,
    val presetSlot: Int,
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
)

@JsonClass(generateAdapter = true)
data class FavoritesBackupPayload(
    val version: Int = 1,
    val app: String = "Mi RADIO",
    val exportedAtMs: Long = System.currentTimeMillis(),
    val favorites: List<FavoriteBackupItem> = emptyList(),
)

sealed class FavoriteResult {
    data class Added(val slot: Int) : FavoriteResult()
    data object Removed : FavoriteResult()
    data object LimitReached : FavoriteResult()
}

data class ProvinceStationsResult(
    val localStations: List<RadioStation>,
    val regionalStations: List<RadioStation>,
)

class RadioRepository(
    private val favoriteDao: FavoriteStationDao,
    private val apiClient: RadioBrowserClient = RadioBrowserClient(),
) {

    companion object {
        const val MAX_FAVORITES = 40
    }

    private val backupMoshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }
    private val backupAdapter by lazy { backupMoshi.adapter(FavoritesBackupPayload::class.java) }

    fun observeFavorites(activeZone: FmZone): Flow<List<RadioStation>> {
        return favoriteDao.observeAll().map { entities ->
            entities.map { it.toDomain(activeZone) }
        }
    }

    fun observeFavoriteEntities(): Flow<List<FavoriteStationEntity>> = favoriteDao.observeAll()

    suspend fun toggleFavorite(station: RadioStation): FavoriteResult {
        val existing = favoriteDao.getByUuid(station.uuid)
        if (existing != null) {
            favoriteDao.deleteByUuid(station.uuid)
            return FavoriteResult.Removed
        }
        val usedSlots = favoriteDao.getUsedSlots().toSet()
        if (usedSlots.size >= MAX_FAVORITES) {
            return FavoriteResult.LimitReached
        }
        val nextSlot = (1..MAX_FAVORITES).firstOrNull { it !in usedSlots }
            ?: return FavoriteResult.LimitReached
        favoriteDao.insert(FavoriteStationEntity.fromDomain(station, nextSlot))
        return FavoriteResult.Added(nextSlot)
    }

    suspend fun saveToSpecificSlot(station: RadioStation, slot: Int): FavoriteResult {
        if (slot !in 1..MAX_FAVORITES) return FavoriteResult.LimitReached
        val existingSameStation = favoriteDao.getByUuid(station.uuid)
        val occupant = favoriteDao.getBySlot(slot)
        if (occupant != null && occupant.uuid != station.uuid) {
            favoriteDao.deleteByUuid(occupant.uuid)
        }
        if (existingSameStation != null) {
            favoriteDao.updateSlot(station.uuid, slot)
        } else {
            val count = favoriteDao.getCount()
            if (count >= MAX_FAVORITES) return FavoriteResult.LimitReached
            favoriteDao.insert(FavoriteStationEntity.fromDomain(station, slot))
        }
        return FavoriteResult.Added(slot)
    }

    suspend fun removeFavorite(uuid: String) {
        favoriteDao.deleteByUuid(uuid)
    }

    suspend fun moveFavoriteToSlot(uuid: String, targetSlot: Int) {
        if (targetSlot !in 1..MAX_FAVORITES) return
        val moving = favoriteDao.getByUuid(uuid) ?: return
        val occupant = favoriteDao.getBySlot(targetSlot)
        if (occupant != null && occupant.uuid != uuid) {
            favoriteDao.updateSlot(occupant.uuid, moving.presetSlot)
        }
        favoriteDao.updateSlot(uuid, targetSlot)
    }

    fun exportFavoritesToJson(favorites: List<RadioStation>): String {
        val items = favorites
            .sortedBy { it.presetSlot ?: Int.MAX_VALUE }
            .take(MAX_FAVORITES)
            .mapIndexed { idx, station ->
                FavoriteBackupItem(
                    uuid = station.uuid,
                    presetSlot = station.presetSlot?.takeIf { it in 1..MAX_FAVORITES } ?: (idx + 1),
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
                )
            }
        val payload = FavoritesBackupPayload(favorites = items)
        return backupAdapter.indent("  ").toJson(payload)
    }

    suspend fun importFavoritesFromJson(json: String): Int {
        val payload = runCatching { backupAdapter.fromJson(json) }.getOrNull() ?: return -1
        if (payload.favorites.isEmpty()) return 0

        val usedSlots = favoriteDao.getUsedSlots().toMutableSet()
        var importedCount = 0
        for (item in payload.favorites.sortedBy { it.presetSlot }) {
            val cleanUrl = item.streamUrl.trim()
            val cleanName = item.name.trim()
            val cleanUuid = item.uuid.trim()
            if (cleanUuid.isBlank() || cleanName.isBlank()) continue
            if (!cleanUrl.startsWith("https://", ignoreCase = true) &&
                !cleanUrl.startsWith("http://", ignoreCase = true)
            ) {
                continue
            }

            val existing = favoriteDao.getByUuid(cleanUuid)
            if (existing != null) continue

            if (usedSlots.size >= MAX_FAVORITES) break

            val targetSlot = if (item.presetSlot in 1..MAX_FAVORITES && item.presetSlot !in usedSlots) {
                item.presetSlot
            } else {
                (1..MAX_FAVORITES).firstOrNull { it !in usedSlots } ?: break
            }

            val entity = FavoriteStationEntity(
                uuid = cleanUuid,
                presetSlot = targetSlot,
                name = cleanName.take(120),
                streamUrl = cleanUrl,
                faviconUrl = item.faviconUrl.take(500),
                country = item.country.take(80),
                countryCode = item.countryCode.take(8),
                state = item.state.take(80),
                tags = item.tags.take(200),
                codec = item.codec.take(24),
                bitrate = item.bitrate.coerceAtLeast(0),
                votes = item.votes.coerceAtLeast(0),
                homepage = item.homepage.take(500),
                fmFrequencyMhz = item.fmFrequencyMhz?.takeIf { it in 76.0f..108.5f },
                chainId = item.chainId?.take(40),
            )
            favoriteDao.insert(entity)
            usedSlots.add(targetSlot)
            importedCount++
        }
        return importedCount
    }

    suspend fun fetchTopStations(
        countryCode: String = "ES",
        zone: FmZone = FmRegionalDirectory.defaultZone,
        province: SpanishProvince? = null,
        limit: Int = 80,
    ): List<RadioStation> = coroutineScope {
        val topDeferred = async {
            apiClient.searchWithFallback(
                countryCode = countryCode.ifBlank { null },
                limit = limit,
            )
        }
        val localDeferred = if (countryCode.equals("ES", ignoreCase = true) && zone.id != "madrid") {
            val localName = province?.searchTerms?.firstOrNull() ?: zone.displayName
            async {
                runCatching {
                    apiClient.searchWithFallback(
                        name = localName,
                        countryCode = "ES",
                        limit = 30,
                    )
                }.getOrDefault(emptyList())
            }
        } else {
            null
        }

        val topDtos = topDeferred.await()
        val localDtos = localDeferred?.await().orEmpty()
        deduplicateAndSort(
            stations = (localDtos + topDtos).mapNotNull { it.toDomain(zone) },
            zone = zone,
            province = province,
        )
    }

    suspend fun searchStations(
        query: String,
        countryCode: String? = null,
        tag: String? = null,
        zone: FmZone = FmRegionalDirectory.defaultZone,
        province: SpanishProvince? = null,
        limit: Int = 60,
    ): List<RadioStation> {
        val dtos = apiClient.searchWithFallback(
            name = query.ifBlank { null },
            countryCode = countryCode?.takeIf { it.isNotBlank() },
            tag = tag?.takeIf { it.isNotBlank() },
            limit = limit,
        )
        return deduplicateAndSort(
            stations = dtos.mapNotNull { it.toDomain(zone) },
            zone = zone,
            province = province,
        )
    }

    /**
     * Fetches real live Spanish radio stations for a specific province.
     * Combines name-based provincial queries with state/autonomous-community matches
     * and enriches frequencies using the closest FM repeater zone.
     */
    suspend fun fetchStationsByProvince(
        province: SpanishProvince,
        zone: FmZone = FmRegionalDirectory.findNearestZone(province.latitude, province.longitude),
    ): ProvinceStationsResult = coroutineScope {
        val primaryName = province.searchTerms.firstOrNull() ?: province.name
        val primaryState = province.stateAliases.firstOrNull() ?: province.community

        val byNameDeferred = async {
            runCatching {
                apiClient.searchWithFallback(
                    name = primaryName,
                    countryCode = "ES",
                    limit = 60,
                )
            }.getOrDefault(emptyList())
        }
        val byStateDeferred = async {
            runCatching {
                apiClient.searchWithFallback(
                    state = primaryState,
                    countryCode = "ES",
                    limit = 80,
                )
            }.getOrDefault(emptyList())
        }
        val nationalDeferred = async {
            runCatching {
                apiClient.searchWithFallback(
                    countryCode = "ES",
                    limit = 40,
                )
            }.getOrDefault(emptyList())
        }

        val normTerms = (listOf(province.name) + province.searchTerms)
            .map { SpanishProvincesDirectory.normalize(it) }
            .filter { it.isNotBlank() }
        val normStates = (listOf(province.community) + province.stateAliases)
            .map { SpanishProvincesDirectory.normalize(it) }
            .filter { it.isNotBlank() }

        val byNameStations = byNameDeferred.await().mapNotNull { it.toDomain(zone) }
        val byStateStations = byStateDeferred.await().mapNotNull { it.toDomain(zone) }
        val nationalFallback = nationalDeferred.await().mapNotNull { it.toDomain(zone) }

        if (byNameStations.isEmpty() && byStateStations.isEmpty() && nationalFallback.isEmpty()) {
            throw IllegalStateException("No se pudo conectar al directorio de emisoras.")
        }

        val allCombined = deduplicateAndSort(byNameStations + byStateStations, zone, province)

        val localMatches = allCombined.filter { station ->
            val normName = SpanishProvincesDirectory.normalize(station.name)
            val normState = SpanishProvincesDirectory.normalize(station.state)
            val normTags = SpanishProvincesDirectory.normalize(station.tags)
            normTerms.any { term ->
                normName.contains(term) || normState.contains(term) || normTags.contains(term)
            }
        }

        val localUrls = localMatches.map { it.streamUrl.lowercase() }.toSet()

        val stateExtras = allCombined.filter { station ->
            val key = station.streamUrl.lowercase()
            if (key in localUrls) return@filter false
            val normState = SpanishProvincesDirectory.normalize(station.state)
            normState.isNotBlank() && normStates.any { normState.contains(it) }
        }

        val usedUrls = localUrls + stateExtras.map { it.streamUrl.lowercase() }.toSet()
        val nationalChains = deduplicateAndSort(nationalFallback, zone, province).filter { station ->
            station.streamUrl.lowercase() !in usedUrls
        }.take(24)

        val regionalList = (stateExtras.take(20) + nationalChains)
            .distinctBy { it.streamUrl.lowercase() }

        ProvinceStationsResult(
            localStations = localMatches,
            regionalStations = regionalList,
        )
    }

    /**
     * Searches for the strongest active regional stream matching a station chain when
     * driving into a new province/zone or tuning a local FM frequency (AF-style handover).
     * Strictly prioritizes broadcasts matching the user's zone/province over Madrid/national.
     */
    suspend fun findStrongestRegionalMatch(
        station: RadioStation,
        newZone: FmZone,
        province: SpanishProvince? = null,
    ): RadioStation? {
        return findLocalChainBroadcast(
            chainId = station.chainId,
            fallbackName = station.name,
            countryCode = station.countryCode,
            zone = newZone,
            province = province,
        )
    }

    suspend fun findLocalChainBroadcast(
        chainId: String?,
        fallbackName: String,
        countryCode: String = "ES",
        zone: FmZone,
        province: SpanishProvince? = null,
    ): RadioStation? = coroutineScope {
        val baseQuery = FmRegionalDirectory.chainDisplayName(chainId) ?: fallbackName
        val shortChainToken = when (chainId) {
            "ser" -> "SER"
            "cope" -> "COPE"
            "onda_cero" -> "Onda Cero"
            "los40" -> "LOS40"
            "dial" -> "Dial"
            else -> baseQuery
        }

        val locationCandidates = buildList {
            if (province != null) add(province.name)
            if (zone.displayName.lowercase() != province?.name?.lowercase()) {
                add(zone.displayName)
            }
        }

        val primaryQuery = locationCandidates.firstOrNull()?.let { "$shortChainToken $it" } ?: baseQuery
        val zoneQuery = if (locationCandidates.size > 1) "$shortChainToken ${locationCandidates[1]}" else null

        val primaryDeferred = async {
            runCatching {
                apiClient.searchWithFallback(
                    name = primaryQuery,
                    countryCode = countryCode,
                    limit = 20,
                )
            }.getOrDefault(emptyList())
        }
        val secondaryDeferred = if (zoneQuery != null) {
            async {
                runCatching {
                    apiClient.searchWithFallback(
                        name = zoneQuery,
                        countryCode = countryCode,
                        limit = 16,
                    )
                }.getOrDefault(emptyList())
            }
        } else null

        val raw = (primaryDeferred.await() + secondaryDeferred?.await().orEmpty())
            .mapNotNull { it.toDomain(zone) }
            .filter { it.streamUrl.isNotBlank() }

        val chainFiltered = if (chainId != null) {
            val exactChain = raw.filter { it.chainId == chainId }
            if (exactChain.isNotEmpty()) exactChain else raw
        } else {
            raw
        }

        val results = if (chainFiltered.isNotEmpty()) {
            chainFiltered
        } else {
            // Fallback search by generic chain name within the user's autonomous community state
            val stateHint = province?.stateAliases?.firstOrNull() ?: zone.province
            runCatching {
                apiClient.searchWithFallback(
                    name = shortChainToken,
                    countryCode = countryCode,
                    state = stateHint,
                    limit = 20,
                ).mapNotNull { it.toDomain(zone) }
                    .filter { it.streamUrl.isNotBlank() && (chainId == null || it.chainId == chainId) }
            }.getOrDefault(emptyList())
        }

        val best = results.maxByOrNull { candidate ->
            val localScore = FmRegionalDirectory.localPriorityScore(candidate, zone, province)
            localScore * 10 + candidate.bitrate + (candidate.votes / 10)
        } ?: return@coroutineScope null

        best.copy(
            fmFrequencyMhz = FmRegionalDirectory.frequencyForChain(chainId ?: best.chainId, zone)
                ?: best.fmFrequencyMhz,
            chainId = chainId ?: best.chainId,
        )
    }

    /**
     * Resolves the best local station for an exact FM frequency in the active zone.
     * Example: typing 96.9 in Barcelona resolves Cadena SER Barcelona instead of Madrid.
     */
    suspend fun resolveStationForFrequency(
        freqMhz: Float,
        zone: FmZone,
        province: SpanishProvince?,
        candidatePool: List<RadioStation>,
    ): RadioStation? {
        val matchedChain = FmRegionalDirectory.findChainByFrequency(freqMhz, zone, toleranceMhz = 0.25f)
        if (matchedChain != null) {
            val (chainId, exactFreq) = matchedChain
            val localCandidates = candidatePool
                .filter { it.chainId == chainId }
                .sortedWith(
                    compareByDescending<RadioStation> {
                        FmRegionalDirectory.localPriorityScore(it, zone, province)
                    }.thenByDescending { it.bitrate }
                        .thenByDescending { it.votes }
                )

            val bestLocalInMemory = localCandidates.firstOrNull {
                FmRegionalDirectory.localPriorityScore(it, zone, province) > 0
            }
            if (bestLocalInMemory != null) {
                return bestLocalInMemory.copy(fmFrequencyMhz = exactFreq)
            }

            // Query RadioBrowser for the genuine local/provincial stream (e.g. SER Radio Barcelona)
            val remoteLocal = findLocalChainBroadcast(
                chainId = chainId,
                fallbackName = FmRegionalDirectory.chainDisplayName(chainId) ?: chainId,
                countryCode = "ES",
                zone = zone,
                province = province,
            )
            if (remoteLocal != null) {
                return remoteLocal.copy(fmFrequencyMhz = exactFreq)
            }

            localCandidates.firstOrNull()?.let { return it.copy(fmFrequencyMhz = exactFreq) }
        }

        // General dial proximity fallback preferring local stations first
        return candidatePool
            .filter { it.fmFrequencyMhz != null }
            .filter { kotlin.math.abs((it.fmFrequencyMhz ?: 0f) - freqMhz) <= 0.6f }
            .minWithOrNull(
                compareBy<RadioStation> {
                    val diffBucket = (kotlin.math.abs((it.fmFrequencyMhz ?: 0f) - freqMhz) * 10f).toInt()
                    diffBucket
                }.thenByDescending {
                    FmRegionalDirectory.localPriorityScore(it, zone, province)
                }.thenByDescending { it.votes }
            )
    }

    private fun deduplicateAndSort(
        stations: List<RadioStation>,
        zone: FmZone = FmRegionalDirectory.defaultZone,
        province: SpanishProvince? = null,
    ): List<RadioStation> {
        val seenUrls = mutableSetOf<String>()
        return stations
            .filter { station ->
                val key = station.streamUrl.lowercase()
                seenUrls.add(key)
            }
            .sortedWith(
                compareByDescending<RadioStation> {
                    val score = FmRegionalDirectory.localPriorityScore(it, zone, province)
                    when {
                        score >= 900 -> 3
                        score >= 300 -> 2
                        score >= 0 -> 1
                        else -> 0
                    }
                }.thenByDescending { it.fmFrequencyMhz != null }
                    .thenByDescending { it.votes }
                    .thenByDescending { it.bitrate }
            )
    }
}
