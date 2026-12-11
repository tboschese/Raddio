package app.raddio.core.network

import app.raddio.core.model.GenreKey
import app.raddio.core.model.Sort
import app.raddio.core.model.Station
import app.raddio.core.model.StationOrigin
import app.raddio.core.util.genresFor
import app.raddio.core.util.normalizeTag
import app.raddio.core.util.rejectInsecure
import app.raddio.core.util.searchPath
import app.raddio.core.util.secureStreamUrl
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetAddress
import java.util.concurrent.TimeUnit

data class HttpResponse(val code: Int, val body: String, val retryAfterSeconds: Int?)

fun interface HttpTransport {
    fun get(url: String): HttpResponse
}

fun raddioHttpClient(userAgent: String): OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(5, TimeUnit.SECONDS)
    .readTimeout(10, TimeUnit.SECONDS)
    .callTimeout(12, TimeUnit.SECONDS)
    .addInterceptor { chain ->
        chain.proceed(chain.request().newBuilder().header("User-Agent", userAgent).header("Accept", "application/json").build())
    }
    .addNetworkInterceptor { chain ->
        val response = chain.proceed(chain.request())
        if (response.request.url.scheme != "https") {
            response.close()
            rejectInsecure(response.request.url.scheme)
        }
        response
    }
    .build()

class OkHttpTransport(private val client: OkHttpClient) : HttpTransport {
    override fun get(url: String): HttpResponse {
        client.newCall(Request.Builder().url(url).build()).execute().use { response ->
            return HttpResponse(response.code, response.body?.string().orEmpty(), response.header("Retry-After")?.toIntOrNull())
        }
    }
}

@Serializable
data class StationDto(
    val stationuuid: String = "",
    val name: String = "",
    val url: String = "",
    @SerialName("url_resolved") val urlResolved: String = "",
    val homepage: String = "",
    val tags: String = "",
    val countrycode: String = "",
    val state: String = "",
    val language: String = "",
    val languagecodes: String = "",
    val codec: String = "",
    val bitrate: Int? = null,
    val hls: Int? = null,
    val votes: Long = 0,
    val clickcount: Long = 0,
)

private val json = Json { ignoreUnknownKeys = true; isLenient = true }

fun parseStations(body: String, fetchedAt: Long): List<Station> {
    val element = runCatching { json.parseToJsonElement(body) }.getOrNull() ?: return emptyList()
    val array = runCatching { element.jsonArray }.getOrNull() ?: return emptyList()
    return array.mapNotNull { item ->
        runCatching { json.decodeFromJsonElement(StationDto.serializer(), item).toStation(fetchedAt) }.getOrNull()
    }
}

fun parseServerHosts(body: String): List<String> {
    val element = runCatching { json.parseToJsonElement(body) }.getOrNull() ?: return emptyList()
    val array = runCatching { element.jsonArray }.getOrNull() ?: return emptyList()
    return array.mapNotNull { item ->
        val name = item.jsonObject["name"]?.toString()?.trim('"')?.trim().orEmpty()
        when {
            name.endsWith(".radio-browser.info") -> name
            name.isNotBlank() && !name.contains(' ') -> "$name.api.radio-browser.info"
            else -> null
        }
    }.distinct()
}

fun parseCountryCounts(body: String): List<Pair<String, Int>> {
    val element = runCatching { json.parseToJsonElement(body) }.getOrNull() ?: return emptyList()
    val array = runCatching { element.jsonArray }.getOrNull() ?: return emptyList()
    return array.mapNotNull { item ->
        val obj = item.jsonObject
        val code = obj["name"]?.toString()?.trim('"')?.trim()?.uppercase().orEmpty()
        val count = obj["stationcount"]?.toString()?.trim('"')?.toIntOrNull() ?: 0
        if (code.length == 2 && code.all { it.isLetter() }) code to count else null
    }
}

private fun StationDto.toStation(fetchedAt: Long): Station? {
    val resolved = secureStreamUrl(urlResolved)
    val raw = secureStreamUrl(url)
    val stream = resolved ?: raw ?: return null
    val title = name.trim()
    if (title.isEmpty()) return null
    val code = countrycode.trim().uppercase().takeIf { it.length == 2 && it.all { ch -> ch.isLetter() } }
    val tags = tags.split(',', ';').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    return Station(
        id = stationuuid.trim().ifBlank { return null },
        origin = StationOrigin.RADIO_BROWSER,
        name = title,
        streamUrl = raw ?: stream,
        resolvedUrl = resolved,
        homepage = secureStreamUrl(homepage),
        countryCode = code,
        region = state.trim().ifBlank { null },
        rawTags = tags.map { normalizeTag(it) }.toSet(),
        genreKeys = genresFor(tags.joinToString(",")),
        languages = (languagecodes + "," + language).split(',', ';').map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet(),
        codec = codec.trim().ifBlank { null },
        bitrateKbps = bitrate?.takeIf { it > 0 },
        hls = hls?.let { it == 1 },
        votes = votes,
        clicks24h = clickcount,
        fetchedAt = fetchedAt,
        isStale = false,
    )
}

class RadioBrowserClient(
    private val transport: HttpTransport,
    private val seedHosts: List<String> = listOf("de1.api.radio-browser.info", "de2.api.radio-browser.info"),
    private val lookup: () -> List<String> = ::dnsMirrors,
) {
    @Volatile var hosts: List<String> = seedHosts
        private set

    fun discover(): List<String> {
        val fromDns = runCatching { lookup() }.getOrDefault(emptyList()).filter { it.endsWith(".radio-browser.info") }.distinct()
        if (fromDns.isNotEmpty()) {
            hosts = fromDns
            return hosts
        }
        val seed = hosts.firstOrNull() ?: seedHosts.first()
        val fromApi = runCatching { parseServerHosts(transport.get("https://$seed/json/servers").body) }.getOrDefault(emptyList())
        if (fromApi.isNotEmpty()) hosts = fromApi
        return hosts
    }

    fun search(
        tag: String?,
        name: String?,
        country: String?,
        sort: Sort,
        limit: Int,
        offset: Int,
        now: Long = System.currentTimeMillis(),
        bitrateMin: Int? = null,
        language: String? = null,
    ): List<Station> {
        val path = searchPath(tag, name, country, sort, limit, offset, bitrateMin, language)
        return parseStations(get(path), now)
    }

    fun countryCounts(): List<Pair<String, Int>> = parseCountryCounts(get("/json/countrycodes?hidebroken=true"))

    fun click(uuid: String) {
        if (uuid.isBlank() || uuid.startsWith("snapshot:")) return
        runCatching { get("/json/url/${java.net.URLEncoder.encode(uuid, Charsets.UTF_8.name())}") }
    }

    private fun get(path: String): String {
        if (hosts.isEmpty()) hosts = seedHosts
        var last: Exception = IllegalStateException("Catálogo indisponível")
        val tries = hosts.distinct().take(2)
        for (host in tries) {
            try {
                val response = transport.get("https://$host$path")
                if (response.code == 200) return response.body
                last = IllegalStateException("HTTP ${response.code}")
            } catch (error: Exception) {
                last = error
            }
        }
        throw last
    }
}

fun dnsMirrors(): List<String> {
    val addresses = InetAddress.getAllByName("all.api.radio-browser.info")
    return addresses.mapNotNull { address ->
        val reverse = runCatching { InetAddress.getByName(address.hostAddress).canonicalHostName }.getOrNull()
        reverse?.takeIf { it.endsWith(".radio-browser.info") && it != address.hostAddress }
    }.distinct()
}

fun genreAliases(genre: GenreKey): List<String> = genre.aliases.take(3)
