package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.FmRegionalDirectory
import com.example.data.model.FmZone
import com.example.data.model.RadioStation

@Entity(tableName = "favorite_stations")
data class FavoriteStationEntity(
    @PrimaryKey val uuid: String,
    val presetSlot: Int,
    val name: String,
    val streamUrl: String,
    val faviconUrl: String,
    val country: String,
    val countryCode: String,
    val state: String,
    val tags: String,
    val codec: String,
    val bitrate: Int,
    val votes: Int,
    val homepage: String,
    val fmFrequencyMhz: Float?,
    val chainId: String?,
    val savedAtMs: Long = System.currentTimeMillis(),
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
            presetSlot = presetSlot,
            isFavorite = true,
        )
    }

    companion object {
        fun fromDomain(station: RadioStation, slot: Int): FavoriteStationEntity {
            return FavoriteStationEntity(
                uuid = station.uuid,
                presetSlot = slot,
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
    }
}
