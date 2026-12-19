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
    val app: String = "RADIO LIBRE",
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
        limit: Int = 80,
    ): List<RadioStation> {
        val dtos = apiClient.searchWithFallback(
            countryCode = countryCode.ifBlank { null },
            limit = limit,
        )
        return deduplicateAndSort(
            dtos.mapNotNull { it.toDomain(zone) }
        )
    }

    suspend fun searchStations(
        query: String,
        countryCode: String? = null,
        tag: String? = null,
        zone: FmZone = FmRegionalDirectory.defaultZone,
        limit: Int = 60,
    ): List<RadioStation> {
        val dtos = apiClient.searchWithFallback(
            name = query.ifBlank { null },
            countryCode = countryCode?.takeIf { it.isNotBlank() },
            tag = tag?.takeIf { it.isNotBlank() },
            limit = limit,
        )
        return deduplicateAndSort(
            dtos.mapNotNull { it.toDomain(zone) }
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

        val allCombined = deduplicateAndSort(byNameStations + byStateStations)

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
        val nationalChains = deduplicateAndSort(nationalFallback).filter { station ->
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
     * driving into a new province/zone (AF-style handover).
     */
    suspend fun findStrongestRegionalMatch(
        station: RadioStation,
        newZone: FmZone,
    ): RadioStation? {
        val queryName = station.chainId?.let { chain ->
            when (chain) {
                "ser" -> "Cadena SER"
                "los40" -> "LOS40"
                "los40_classic" -> "LOS40 Classic"
                "cope" -> "COPE"
                "onda_cero" -> "Onda Cero"
                "rne1" -> "Radio Nacional"
                "rne3" -> "Radio 3"
                "rne5" -> "Radio 5"
                "rne_clasica" -> "Radio Clásica"
                "cadena100" -> "Cadena 100"
                "europa_fm" -> "Europa FM"
                "kiss_fm" -> "Kiss FM"
                "rock_fm" -> "Rock FM"
                "dial" -> "Cadena Dial"
                "radiole" -> "Radiolé"
                "esradio" -> "esRadio"
                else -> station.name
            }
        } ?: station.name

        return runCatching {
            val zoneMatches = apiClient.searchWithFallback(
                name = "$queryName ${newZone.displayName}",
                countryCode = station.countryCode,
                limit = 10,
            ).mapNotNull { it.toDomain(newZone) }

            val best = zoneMatches
                .filter { it.streamUrl.isNotBlank() }
                .maxByOrNull { it.bitrate + (it.votes / 5) }

            best?.copy(
                fmFrequencyMhz = FmRegionalDirectory.frequencyForChain(station.chainId, newZone)
                    ?: best.fmFrequencyMhz,
                chainId = station.chainId ?: best.chainId,
            )
        }.getOrNull()
    }

    private fun deduplicateAndSort(stations: List<RadioStation>): List<RadioStation> {
        val seenUrls = mutableSetOf<String>()
        return stations
            .filter { station ->
                val key = station.streamUrl.lowercase()
                seenUrls.add(key)
            }
            .sortedWith(
                compareByDescending<RadioStation> { it.fmFrequencyMhz != null }
                    .thenByDescending { it.votes }
                    .thenByDescending { it.bitrate }
            )
    }
}
