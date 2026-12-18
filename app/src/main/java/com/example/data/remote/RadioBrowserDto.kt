package com.example.data.remote

import com.example.data.model.FmRegionalDirectory
import com.example.data.model.FmZone
import com.example.data.model.RadioStation
import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class RadioBrowserDto(
    @Json(name = "stationuuid") val stationUuid: String = "",
    @Json(name = "name") val name: String = "",
    @Json(name = "url") val url: String = "",
    @Json(name = "url_resolved") val urlResolved: String = "",
    @Json(name = "homepage") val homepage: String = "",
    @Json(name = "favicon") val favicon: String = "",
    @Json(name = "tags") val tags: String = "",
    @Json(name = "country") val country: String = "",
    @Json(name = "countrycode") val countryCode: String = "",
    @Json(name = "state") val state: String = "",
    @Json(name = "codec") val codec: String = "",
    @Json(name = "bitrate") val bitrate: Int = 0,
    @Json(name = "votes") val votes: Int = 0,
    @Json(name = "lastcheckok") val lastCheckOk: Int = 0,
    @Json(name = "hls") val hls: Int = 0,
) {
    fun toDomain(zone: FmZone): RadioStation? {
        val stream = urlResolved.ifBlank { url }.trim()
        val cleanName = name.replace(Regex("\\s+"), " ").trim()
        if (stationUuid.isBlank() || stream.isBlank() || cleanName.isBlank()) return null
        val (chainId, freq) = FmRegionalDirectory.resolveFrequency(cleanName, tags, zone)
        return RadioStation(
            uuid = stationUuid,
            name = cleanName,
            streamUrl = stream,
            faviconUrl = favicon.trim(),
            country = country.ifBlank { "España" },
            countryCode = countryCode.ifBlank { "ES" },
            state = state.trim(),
            tags = tags.trim(),
            codec = codec.ifBlank { if (hls == 1) "HLS" else "MP3" },
            bitrate = bitrate,
            votes = votes,
            homepage = homepage.trim(),
            fmFrequencyMhz = freq,
            chainId = chainId,
        )
    }
}
