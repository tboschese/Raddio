package app.raddio.core.util

import app.raddio.core.model.CatalogPage
import app.raddio.core.model.CommercialFreePolicies
import app.raddio.core.model.CountryOption
import app.raddio.core.model.EditorialPick
import app.raddio.core.model.GenreKey
import app.raddio.core.model.Sort
import app.raddio.core.model.Station
import app.raddio.core.model.StationFilters
import app.raddio.core.model.UiLang
import app.raddio.core.model.uiLabel
import java.security.MessageDigest
import java.text.Collator
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun normalize(value: String): String {
    val decomposed = Normalizer.normalize(value.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
    val out = StringBuilder()
    for (ch in decomposed) {
        if (ch.code in 0x0300..0x036F) continue
        if (ch.isLetterOrDigit() || ch == '&') out.append(ch)
        else if (out.isNotEmpty() && out.last() != ' ') out.append(' ')
    }
    return out.toString().trim()
}

fun normalizeTag(value: String): String = normalize(value).replace(' ', '-')

fun genresFor(tags: String): Set<GenreKey> {
    val tokens = tags.split(',', ';', '/')
        .map { normalizeTag(it) }
        .filter { it.isNotEmpty() }
    if (tokens.isEmpty()) return emptySet()
    return GenreKey.entries.filter { genre ->
        tokens.any { token ->
            val parts = token.split('-')
            genre.aliases.any { alias -> token == alias || alias in parts }
        }
    }.toSet()
}

fun snapshotId(countryCode: String, streamUrl: String): String {
    val material = "$countryCode|${streamUrl.trim().lowercase(Locale.ROOT)}"
    val digest = MessageDigest.getInstance("SHA-256").digest(material.toByteArray(Charsets.UTF_8))
    val hex = digest.joinToString("") { "%02x".format(it) }
    return "snapshot:$hex"
}

fun secureStreamUrl(value: String?): String? {
    val raw = value?.trim().orEmpty()
    if (raw.isEmpty()) return null
    return try {
        val uri = java.net.URI(raw)
        val authority = uri.authority
        // Hosts with underscores (still used by some stations) leave URI.host null.
        val host = uri.host ?: authority?.substringBefore(':')
        if (!uri.scheme.equals("https", ignoreCase = true)) null
        else if (!uri.userInfo.isNullOrEmpty() || authority?.contains('@') == true) null
        else if (host.isNullOrBlank()) null
        else raw
    } catch (_: Exception) {
        null
    }
}

private val collator: Collator = Collator.getInstance(Locale("pt", "BR")).apply {
    strength = Collator.PRIMARY
}

fun sortedStations(stations: List<Station>, sort: Sort): List<Station> = when (sort) {
    Sort.CLICKS -> stations.sortedWith(
        compareByDescending<Station> { it.clicks24h ?: -1L }
            .thenByDescending { it.votes ?: -1L }
            .thenBy(collator) { it.name }
            .thenBy { it.id },
    )
    Sort.VOTES -> stations.sortedWith(
        compareByDescending<Station> { it.votes ?: -1L }
            .thenByDescending { it.clicks24h ?: -1L }
            .thenBy(collator) { it.name }
            .thenBy { it.id },
    )
    Sort.NAME -> stations.sortedWith(compareBy<Station> { collator.getCollationKey(it.name) }.thenBy { it.id })
}

fun stationMatches(station: Station, filters: StationFilters): Boolean {
    if (filters.countryCode != null && station.countryCode != filters.countryCode) return false
    if (filters.genre != null && filters.genre !in station.genreKeys) return false
    val minimum = filters.minBitrateKbps
    if (minimum != null && (station.bitrateKbps == null || station.bitrateKbps < minimum)) return false
    val language = filters.language
    if (language != null && !languageMatches(station.languages, language)) return false
    val query = normalize(filters.query)
    if (query.isNotBlank()) {
        val hay = normalize(listOfNotNull(station.name, station.region, station.countryCode).joinToString(" "))
        if (query.split(' ').any { it.isNotBlank() && it !in hay }) return false
    }
    return station.playableUrl() != null && station.name.isNotBlank()
}

fun radioBrowserLanguage(code: String?): String? = when (code?.trim()?.lowercase(Locale.ROOT)) {
    "pt" -> "portuguese"
    "en" -> "english"
    "es" -> "spanish"
    null, "" -> null
    else -> code
}

fun languageMatches(languages: Set<String>, code: String): Boolean {
    val want = code.trim().lowercase(Locale.ROOT)
    if (want.isEmpty()) return true
    return languages.any { raw ->
        val token = raw.trim().lowercase(Locale.ROOT)
        token == want || token.startsWith("$want-") || token.startsWith("${want}_") ||
            (want == "pt" && ("portuguese" in token || token == "br"))
    }
}

object CachePolicy {
    const val QUERY_TTL_MS = 15 * 60 * 1000L
    const val COUNTRY_TTL_MS = 24 * 60 * 60 * 1000L
    const val STATION_TTL_MS = 7L * 24 * 60 * 60 * 1000L
    const val PAGE_SIZE = 40
    const val HOME_VISIBLE = 7
    const val RECENTS_LIMIT = 60
    const val STATION_CAP = 30_000
    const val CONNECT_TIMEOUT_MS = 22_000L

    fun fresh(updatedAt: Long, now: Long, ttl: Long): Boolean = updatedAt > 0 && now >= updatedAt && now - updatedAt < ttl
}

fun cacheKey(filters: StationFilters, offset: Int, limit: Int): String = listOf(
    normalize(filters.query),
    filters.countryCode.orEmpty(),
    filters.genre?.name.orEmpty(),
    filters.sort.name,
    filters.minBitrateKbps?.toString().orEmpty(),
    filters.language.orEmpty(),
    offset.toString(),
    limit.toString(),
).joinToString("|")

data class ParsedQuery(val name: String, val genre: GenreKey?, val countryCode: String?)

private val genrePhrases: Map<String, GenreKey> = buildMap {
    GenreKey.entries.forEach { genre ->
        put(normalize(genre.label), genre)
        put(normalize(genre.uiLabel(UiLang.EN)), genre)
        genre.aliases.forEach { put(normalize(it), genre) }
    }
    put("classica", GenreKey.CLASSICAL)
    put("eletronica", GenreKey.ELECTRONIC)
    put("brasileira", GenreKey.BRAZIL)
    put("hip hop", GenreKey.HIPHOP)
    put("anos 80", GenreKey.RETRO)
    put("anos 90", GenreKey.RETRO)
    put("bossa nova", GenreKey.BRAZIL)
    put("r&b", GenreKey.SOUL)
    put("soul", GenreKey.SOUL)
}

fun parseQuery(raw: String, countries: List<CountryOption>): ParsedQuery {
    val words = raw.trim().split(Regex("\\s+")).map { normalize(it) }.filter { it.isNotBlank() }
    if (words.isEmpty()) return ParsedQuery("", null, null)
    val phrases = HashMap<String, String>()
    countries.forEach { country ->
        listOf(
            country.name,
            countryName(country.code, lang = UiLang.PT),
            countryName(country.code, lang = UiLang.EN),
        ).forEach { raw ->
            val name = normalize(raw)
            if (name.isNotBlank()) phrases[name] = country.code
        }
        phrases[country.code.lowercase(Locale.ROOT)] = country.code
    }
    val used = BooleanArray(words.size)
    var genre: GenreKey? = null
    var country: String? = null
    for (size in 3 downTo 1) {
        for (i in 0..words.size - size) {
            if ((0 until size).any { used[i + it] }) continue
            val phrase = (0 until size).joinToString(" ") { words[i + it] }
            if (genre == null && phrase in genrePhrases) {
                genre = genrePhrases.getValue(phrase)
                repeat(size) { used[i + it] = true }
                continue
            }
            if (country == null && phrase in phrases && (size > 1 || phrase.length != 2)) {
                country = phrases.getValue(phrase)
                repeat(size) { used[i + it] = true }
            }
        }
    }
    for (i in words.indices) {
        if (used[i] || country != null) continue
        val code = phrases[words[i]]
        if (code != null && words[i].length == 2) {
            country = code
            used[i] = true
        }
    }
    val name = words.filterIndexed { index, _ -> !used[index] }.joinToString(" ")
    return ParsedQuery(name, genre, country)
}

fun homepageHost(url: String?): String? {
    val secure = secureStreamUrl(url) ?: return null
    return try {
        val uri = java.net.URI(secure)
        val host = (uri.host ?: uri.authority?.substringBefore(':'))?.lowercase(Locale.ROOT)?.removePrefix("www.")
        host?.takeIf { it.isNotBlank() && '.' in it }
    } catch (_: Exception) {
        null
    }
}

private val streamVariant = Regex("\\b\\d+k\\b|\\bmp3\\b|\\baac\\b|\\bflac\\b|\\bogg\\b|\\bhls\\b")

fun commercialFreeStations(stations: List<Station>): List<Station> {
    val grouped = LinkedHashMap<String, MutableList<Station>>()
    for (station in stations) {
        val host = homepageHost(station.homepage) ?: continue
        if (CommercialFreePolicies.none { it.host == host }) continue
        if (station.playableUrl() == null) continue
        val channel = normalize(station.name).replace(streamVariant, " ").replace(Regex("\\s+"), " ").trim()
        if (channel.isBlank()) continue
        grouped.getOrPut("$host|$channel") { mutableListOf() }.add(station)
    }
    return grouped.values.map { preferDeclaredStream(it) }.sortedWith(
        compareByDescending<Station> { val name = normalize(it.name); "groove salad" in name && "classic" !in name }
            .thenByDescending { it.clicks24h ?: 0L }
            .thenBy { it.name },
    ).take(24)
}

private fun preferDeclaredStream(options: List<Station>): Station {
    val usable = options.filter { (it.bitrateKbps ?: 0) in 1..320 }.ifEmpty { options }
    return usable.minWith(
        compareBy<Station> { kotlin.math.abs((it.bitrateKbps ?: 10_000) - 128) }
            .thenBy { if (it.codec.equals("mp3", true)) 0 else 1 }
            .thenByDescending { it.clicks24h ?: 0L },
    )
}

fun matchPick(stations: List<Station>, pick: EditorialPick): Station? {
    val needle = normalize(pick.needle)
    return stations.filter { station ->
        station.countryCode == pick.country &&
            needle in normalize(station.name) &&
            station.playableUrl() != null
    }.maxWithOrNull(
        compareBy<Station> { if ("somafm" in normalize(it.name)) 1 else 0 }
            .thenBy { it.clicks24h ?: 0L },
    )
}

fun countryName(code: String?, fallback: String = "", lang: UiLang = UiLang.PT): String {
    if (code.isNullOrBlank()) return fallback
    val display = if (lang == UiLang.EN) Locale.ENGLISH else Locale.forLanguageTag("pt-BR")
    val name = Locale.Builder().setRegion(code.uppercase(Locale.ROOT)).build().getDisplayCountry(display)
    return name.ifBlank { fallback.ifBlank { code.uppercase(Locale.ROOT) } }
}

fun formatCatalogTime(epochMs: Long, lang: UiLang = UiLang.PT): String {
    val pattern = if (lang == UiLang.EN) "HH:mm MM/dd" else "HH:mm dd/MM"
    val locale = if (lang == UiLang.EN) Locale.US else Locale.forLanguageTag("pt-BR")
    return SimpleDateFormat(pattern, locale).format(Date(epochMs))
}

fun formatSnapshotDate(iso: String, lang: UiLang = UiLang.PT): String {
    val parts = iso.split("-")
    if (parts.size != 3) return iso
    val (year, month, day) = parts
    return if (lang == UiLang.EN) "$month/$day/$year" else "$day/$month/$year"
}

fun sourceLabel(page: CatalogPage, snapshotDate: String, lang: UiLang = UiLang.PT): String =
    InterfaceText(lang).catalogSource(page, snapshotDate)

fun initials(name: String): String {
    val cleaned = name.replace(Regex("^(rádio|radio)\\s+", RegexOption.IGNORE_CASE), "")
    return cleaned.split(Regex("\\s+"))
        .filter { it.isNotBlank() }
        .take(2)
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .joinToString("")
}

fun searchPath(
    tag: String?,
    name: String?,
    country: String?,
    sort: Sort,
    limit: Int,
    offset: Int,
    bitrateMin: Int? = null,
    language: String? = null,
): String {
    val params = linkedMapOf(
        "hidebroken" to "true",
        "is_https" to "true",
        "limit" to limit.coerceIn(1, CachePolicy.PAGE_SIZE).toString(),
        "offset" to offset.coerceAtLeast(0).toString(),
    )
    when (sort) {
        Sort.CLICKS -> {
            params["order"] = "clickcount"
            params["reverse"] = "true"
        }
        Sort.VOTES -> {
            params["order"] = "votes"
            params["reverse"] = "true"
        }
        Sort.NAME -> {
            params["order"] = "name"
            params["reverse"] = "false"
        }
    }
    if (!tag.isNullOrBlank()) params["tag"] = tag
    if (!name.isNullOrBlank()) params["name"] = name
    if (!country.isNullOrBlank()) params["countrycode"] = country
    if (bitrateMin != null && bitrateMin > 0) params["bitrateMin"] = bitrateMin.toString()
    radioBrowserLanguage(language)?.let { params["language"] = it }
    val query = params.entries.joinToString("&") { (key, value) ->
        "$key=${java.net.URLEncoder.encode(value, Charsets.UTF_8.name())}"
    }
    return "/json/stations/search?$query"
}

enum class StreamFailure { NETWORK, OFF_AIR, TIMEOUT, UNSUPPORTED, BAD_URL, GENERIC }

fun failureMessage(failure: StreamFailure, lang: UiLang = UiLang.PT): String = InterfaceText(lang).failure(failure)

fun rejectInsecure(scheme: String) {
    if (!scheme.equals("https", ignoreCase = true)) {
        throw java.io.IOException("Redirecionamento para fora de HTTPS")
    }
}
