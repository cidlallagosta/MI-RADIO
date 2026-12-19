package com.example.data.model

import java.text.Normalizer

data class SpanishProvince(
    val id: String,
    val name: String,
    val community: String,
    val latitude: Double,
    val longitude: Double,
    val searchTerms: List<String>,
    val stateAliases: List<String> = emptyList(),
)

/**
 * Complete directory of all 50 Spanish provinces plus the 2 autonomous cities (Ceuta & Melilla).
 * Coordinates enable mapping each province to the nearest FM repeater zone and accurate search
 * matching against the RadioBrowser live directory.
 */
object SpanishProvincesDirectory {

    val allProvinces: List<SpanishProvince> = listOf(
        SpanishProvince("alava", "Álava", "País Vasco", 42.8467, -2.6716, listOf("Vitoria", "Gasteiz", "Álava", "Alava"), listOf("País Vasco", "Basque Country", "Euskadi")),
        SpanishProvince("albacete", "Albacete", "Castilla-La Mancha", 38.9943, -1.8585, listOf("Albacete"), listOf("Castilla-La Mancha")),
        SpanishProvince("alicante", "Alicante", "Comunidad Valenciana", 38.3452, -0.4810, listOf("Alicante", "Alacant", "Elche", "Benidorm"), listOf("Comunidad Valenciana", "Valencia", "Alicante")),
        SpanishProvince("almeria", "Almería", "Andalucía", 36.8340, -2.4637, listOf("Almería", "Almeria"), listOf("Andalucía", "Andalusia")),
        SpanishProvince("asturias", "Asturias", "Principado de Asturias", 43.3619, -5.8494, listOf("Asturias", "Oviedo", "Gijón", "Gijon", "Avilés"), listOf("Asturias")),
        SpanishProvince("avila", "Ávila", "Castilla y León", 40.6567, -4.6812, listOf("Ávila", "Avila"), listOf("Castilla y León")),
        SpanishProvince("badajoz", "Badajoz", "Extremadura", 38.8794, -6.9707, listOf("Badajoz", "Mérida", "Merida"), listOf("Extremadura")),
        SpanishProvince("barcelona", "Barcelona", "Cataluña", 41.3874, 2.1686, listOf("Barcelona", "Catalunya", "Cataluña", "Sabadell", "Terrassa"), listOf("Cataluña", "Catalonia", "Catalunya", "Barcelona")),
        SpanishProvince("burgos", "Burgos", "Castilla y León", 42.3439, -3.6969, listOf("Burgos"), listOf("Castilla y León")),
        SpanishProvince("caceres", "Cáceres", "Extremadura", 39.4753, -6.3724, listOf("Cáceres", "Caceres", "Plasencia"), listOf("Extremadura")),
        SpanishProvince("cadiz", "Cádiz", "Andalucía", 36.5271, -6.2886, listOf("Cádiz", "Cadiz", "Jerez", "Algeciras"), listOf("Andalucía", "Andalusia")),
        SpanishProvince("cantabria", "Cantabria", "Cantabria", 43.4623, -3.8099, listOf("Cantabria", "Santander", "Torrelavega"), listOf("Cantabria")),
        SpanishProvince("castellon", "Castellón", "Comunidad Valenciana", 39.9864, -0.0513, listOf("Castellón", "Castellon", "Castelló", "Vila-real"), listOf("Comunidad Valenciana", "Valencia")),
        SpanishProvince("ceuta", "Ceuta", "Ceuta", 35.8894, -5.3198, listOf("Ceuta"), listOf("Ceuta")),
        SpanishProvince("ciudad_real", "Ciudad Real", "Castilla-La Mancha", 38.9848, -3.9274, listOf("Ciudad Real", "Puertollano", "Tomelloso"), listOf("Castilla-La Mancha")),
        SpanishProvince("cordoba", "Córdoba", "Andalucía", 37.8882, -4.7794, listOf("Córdoba", "Cordoba"), listOf("Andalucía", "Andalusia")),
        SpanishProvince("coruna", "A Coruña", "Galicia", 43.3623, -8.4115, listOf("Coruña", "Coruna", "Santiago", "Ferrol"), listOf("Galicia")),
        SpanishProvince("cuenca", "Cuenca", "Castilla-La Mancha", 40.0704, -2.1374, listOf("Cuenca"), listOf("Castilla-La Mancha")),
        SpanishProvince("girona", "Girona", "Cataluña", 41.9794, 2.8214, listOf("Girona", "Gerona"), listOf("Cataluña", "Catalonia", "Catalunya")),
        SpanishProvince("granada", "Granada", "Andalucía", 37.1773, -3.5986, listOf("Granada", "Motril"), listOf("Andalucía", "Andalusia")),
        SpanishProvince("guadalajara", "Guadalajara", "Castilla-La Mancha", 40.6337, -3.1674, listOf("Guadalajara"), listOf("Castilla-La Mancha")),
        SpanishProvince("guipuzcoa", "Gipuzkoa", "País Vasco", 43.3183, -1.9812, listOf("Donostia", "San Sebastián", "San Sebastian", "Gipuzkoa", "Guipúzcoa"), listOf("País Vasco", "Basque Country", "Euskadi")),
        SpanishProvince("huelva", "Huelva", "Andalucía", 37.2614, -6.9447, listOf("Huelva"), listOf("Andalucía", "Andalusia")),
        SpanishProvince("huesca", "Huesca", "Aragón", 42.1401, -0.4089, listOf("Huesca"), listOf("Aragón", "Aragon")),
        SpanishProvince("baleares", "Illes Balears", "Illes Balears", 39.5696, 2.6502, listOf("Mallorca", "Palma", "Menorca", "Ibiza", "Eivissa", "Balears", "Baleares"), listOf("Balears", "Balearic Islands", "Baleares")),
        SpanishProvince("jaen", "Jaén", "Andalucía", 37.7796, -3.7849, listOf("Jaén", "Jaen", "Linares"), listOf("Andalucía", "Andalusia")),
        SpanishProvince("rioja", "La Rioja", "La Rioja", 42.4627, -2.4449, listOf("La Rioja", "Logroño", "Logrono"), listOf("La Rioja")),
        SpanishProvince("las_palmas", "Las Palmas", "Canarias", 28.1235, -15.4363, listOf("Las Palmas", "Gran Canaria", "Lanzarote", "Fuerteventura"), listOf("Canarias", "Canary Islands")),
        SpanishProvince("leon", "León", "Castilla y León", 42.5987, -5.5671, listOf("León", "Leon", "Ponferrada"), listOf("Castilla y León")),
        SpanishProvince("lleida", "Lleida", "Cataluña", 41.6176, 0.6200, listOf("Lleida", "Lérida", "Lerida"), listOf("Cataluña", "Catalonia", "Catalunya")),
        SpanishProvince("lugo", "Lugo", "Galicia", 43.0097, -7.5568, listOf("Lugo"), listOf("Galicia")),
        SpanishProvince("madrid", "Madrid", "Comunidad de Madrid", 40.4168, -3.7038, listOf("Madrid"), listOf("Madrid", "Comunidad de Madrid")),
        SpanishProvince("malaga", "Málaga", "Andalucía", 36.7213, -4.4214, listOf("Málaga", "Malaga", "Marbella", "Fuengirola"), listOf("Andalucía", "Andalusia")),
        SpanishProvince("melilla", "Melilla", "Melilla", 35.2923, -2.9381, listOf("Melilla"), listOf("Melilla")),
        SpanishProvince("murcia", "Murcia", "Región de Murcia", 37.9922, -1.1307, listOf("Murcia", "Cartagena", "Lorca"), listOf("Murcia")),
        SpanishProvince("navarra", "Navarra", "Comunidad Foral de Navarra", 42.8125, -1.6458, listOf("Navarra", "Pamplona", "Iruña"), listOf("Navarra")),
        SpanishProvince("ourense", "Ourense", "Galicia", 42.3358, -7.8639, listOf("Ourense", "Orense"), listOf("Galicia")),
        SpanishProvince("palencia", "Palencia", "Castilla y León", 42.0096, -4.5288, listOf("Palencia"), listOf("Castilla y León")),
        SpanishProvince("pontevedra", "Pontevedra", "Galicia", 42.4310, -8.6444, listOf("Pontevedra", "Vigo"), listOf("Galicia")),
        SpanishProvince("salamanca", "Salamanca", "Castilla y León", 40.9701, -5.6635, listOf("Salamanca"), listOf("Castilla y León")),
        SpanishProvince("tenerife", "Santa Cruz de Tenerife", "Canarias", 28.4636, -16.2518, listOf("Tenerife", "La Palma", "La Gomera", "El Hierro", "Canarias"), listOf("Canarias", "Canary Islands")),
        SpanishProvince("segovia", "Segovia", "Castilla y León", 40.9429, -4.1088, listOf("Segovia"), listOf("Castilla y León")),
        SpanishProvince("sevilla", "Sevilla", "Andalucía", 37.3891, -5.9845, listOf("Sevilla", "Seville"), listOf("Andalucía", "Andalusia")),
        SpanishProvince("soria", "Soria", "Castilla y León", 41.7665, -2.4790, listOf("Soria"), listOf("Castilla y León")),
        SpanishProvince("tarragona", "Tarragona", "Cataluña", 41.1189, 1.2445, listOf("Tarragona", "Reus"), listOf("Cataluña", "Catalonia", "Catalunya")),
        SpanishProvince("teruel", "Teruel", "Aragón", 40.3457, -1.1065, listOf("Teruel"), listOf("Aragón", "Aragon")),
        SpanishProvince("toledo", "Toledo", "Castilla-La Mancha", 39.8628, -4.0273, listOf("Toledo", "Talavera"), listOf("Castilla-La Mancha")),
        SpanishProvince("valencia", "Valencia", "Comunidad Valenciana", 39.4699, -0.3763, listOf("Valencia", "València"), listOf("Comunidad Valenciana", "Valencia")),
        SpanishProvince("valladolid", "Valladolid", "Castilla y León", 41.6523, -4.7245, listOf("Valladolid"), listOf("Castilla y León")),
        SpanishProvince("vizcaya", "Bizkaia", "País Vasco", 43.2630, -2.9350, listOf("Bilbao", "Bizkaia", "Vizcaya", "Bilbo"), listOf("País Vasco", "Basque Country", "Euskadi")),
        SpanishProvince("zamora", "Zamora", "Castilla y León", 41.5035, -5.7468, listOf("Zamora"), listOf("Castilla y León")),
        SpanishProvince("zaragoza", "Zaragoza", "Aragón", 41.6488, -0.8891, listOf("Zaragoza"), listOf("Aragón", "Aragon")),
    )

    val communities: List<String> = allProvinces.map { it.community }.distinct().sorted()

    fun filter(query: String = "", community: String = ""): List<SpanishProvince> {
        val normQuery = normalize(query)
        return allProvinces.filter { province ->
            val matchesCommunity = community.isBlank() || province.community == community
            if (!matchesCommunity) return@filter false
            if (normQuery.isBlank()) return@filter true
            normalize(province.name).contains(normQuery) ||
                normalize(province.community).contains(normQuery) ||
                province.searchTerms.any { normalize(it).contains(normQuery) }
        }
    }

    fun findNearest(latitude: Double, longitude: Double): SpanishProvince {
        return allProvinces.minByOrNull { province ->
            haversineKm(latitude, longitude, province.latitude, province.longitude)
        } ?: allProvinces.first { it.id == "madrid" }
    }

    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = kotlin.math.sin(dLat / 2) * kotlin.math.sin(dLat / 2) +
            kotlin.math.cos(Math.toRadians(lat1)) * kotlin.math.cos(Math.toRadians(lat2)) *
            kotlin.math.sin(dLon / 2) * kotlin.math.sin(dLon / 2)
        val c = 2 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(1 - a))
        return r * c
    }

    fun normalize(value: String): String {
        val decomposed = Normalizer.normalize(value.lowercase(), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "").trim()
    }
}
