package com.example.data.repository

import com.example.data.local.FavoriteStationDao
import com.example.data.local.FavoriteStationEntity
import com.example.data.model.FmRegionalDirectory
import com.example.data.model.FmZone
import com.example.data.model.RadioStation
import com.example.data.remote.RadioBrowserClient
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

sealed class FavoriteResult {
    data class Added(val slot: Int) : FavoriteResult()
    data object Removed : FavoriteResult()
    data object LimitReached : FavoriteResult()
}

class RadioRepository(
    private val favoriteDao: FavoriteStationDao,
    private val apiClient: RadioBrowserClient = RadioBrowserClient(),
) {

    companion object {
        const val MAX_FAVORITES = 40
    }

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
