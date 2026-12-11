package app.raddio.core.util

import app.raddio.core.model.GenreKey
import app.raddio.core.model.Station
import app.raddio.core.model.StationOrigin
import app.raddio.core.model.UiLang
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

const val FAVORITES_FORMAT = "raddio-favorites"
const val FAVORITES_VERSION = 1
const val FAVORITES_MAX_BYTES = 512 * 1024
const val FAVORITES_MAX_COUNT = 500

sealed class FavoritesDocument {
    data class Ready(val stations: List<Station>) : FavoritesDocument()
    data class Rejected(val message: String) : FavoritesDocument()
}

@Serializable
private data class FavoritesFile(
    val format: String,
    val version: Int,
    val favorites: List<FavoriteRecord>,
)

@Serializable
private data class FavoriteRecord(
    val id: String,
    val name: String,
    val url: String,
    val country: String? = null,
    val genre: String? = null,
    val codec: String? = null,
    val bitrate: Int? = null,
)

private val transferJson = Json { ignoreUnknownKeys = true }
private val recordId = Regex("^[A-Za-z0-9:._-]{1,120}$")

fun encodeFavorites(stations: List<Station>): String {
    val records = stations.mapNotNull { station ->
        val url = station.playableUrl() ?: return@mapNotNull null
        FavoriteRecord(
            id = station.id,
            name = station.name,
            url = url,
            country = station.countryCode,
            genre = station.genreKeys.firstOrNull()?.name,
            codec = station.codec,
            bitrate = station.bitrateKbps,
        )
    }
    return transferJson.encodeToString(
        FavoritesFile.serializer(),
        FavoritesFile(FAVORITES_FORMAT, FAVORITES_VERSION, records),
    )
}

fun decodeFavorites(bytes: ByteArray, lang: UiLang = UiLang.PT): FavoritesDocument {
    val copy = InterfaceText(lang)
    if (bytes.isEmpty()) return FavoritesDocument.Rejected(copy.emptyFile)
    if (bytes.size > FAVORITES_MAX_BYTES) return FavoritesDocument.Rejected(copy.fileTooBig)
    val text = runCatching { bytes.toString(Charsets.UTF_8) }.getOrNull()
        ?: return FavoritesDocument.Rejected(copy.notText)
    val root = runCatching { transferJson.parseToJsonElement(text) }.getOrNull() as? JsonObject
        ?: return FavoritesDocument.Rejected(copy.notJson)
    val format = root["format"]?.jsonPrimitive?.contentOrNull
    if (format != FAVORITES_FORMAT) return FavoritesDocument.Rejected(copy.notCollection)
    val version = root["version"]?.jsonPrimitive?.intOrNull
    if (version != FAVORITES_VERSION) return FavoritesDocument.Rejected(copy.badVersion)
    val list = root["favorites"] as? JsonArray ?: return FavoritesDocument.Rejected(copy.noList)
    if (list.size > FAVORITES_MAX_COUNT) return FavoritesDocument.Rejected(copy.tooMany(FAVORITES_MAX_COUNT))
    if (list.isEmpty()) return FavoritesDocument.Rejected(copy.noFavorites)
    val seen = HashSet<String>()
    val stations = ArrayList<Station>(list.size)
    for (item in list) {
        val obj = item as? JsonObject ?: return FavoritesDocument.Rejected(copy.badItem)
        val record = runCatching { transferJson.decodeFromJsonElement(FavoriteRecord.serializer(), obj) }.getOrNull()
            ?: return FavoritesDocument.Rejected(copy.badItem)
        val station = record.toStation() ?: return FavoritesDocument.Rejected(copy.failedValidation)
        val url = station.playableUrl() ?: return FavoritesDocument.Rejected(copy.insecureAddress)
        if (!seen.add(url)) continue
        stations += station
    }
    if (stations.isEmpty()) return FavoritesDocument.Rejected(copy.noUsable)
    return FavoritesDocument.Ready(stations)
}

private fun FavoriteRecord.toStation(): Station? {
    val url = secureStreamUrl(this.url) ?: return null
    val id = this.id.trim()
    val name = this.name.trim()
    if (!recordId.matches(id)) return null
    if (name.isEmpty() || name.length > 180 || '<' in name || '>' in name) return null
    val country = country?.trim()?.uppercase()?.takeIf { it.length == 2 && it.all { ch -> ch.isLetter() } }
    if (this.country != null && country == null) return null
    val genre = genre?.let { raw -> runCatching { GenreKey.valueOf(raw) }.getOrNull() }
    if (this.genre != null && genre == null) return null
    val codec = codec?.trim()?.takeIf { it.length in 1..16 && it.all { ch -> ch.isLetterOrDigit() } }
    if (this.codec != null && codec == null) return null
    if (bitrate != null && bitrate !in 8..2048) return null
    return Station(
        id = id,
        origin = if (id.startsWith("snapshot:")) StationOrigin.SNAPSHOT else StationOrigin.RADIO_BROWSER,
        name = name,
        streamUrl = url,
        resolvedUrl = url,
        homepage = null,
        countryCode = country,
        region = null,
        rawTags = emptySet(),
        genreKeys = genre?.let { setOf(it) } ?: emptySet(),
        languages = emptySet(),
        codec = codec,
        bitrateKbps = bitrate,
        hls = null,
        votes = null,
        clicks24h = null,
        fetchedAt = null,
        isStale = true,
    )
}
