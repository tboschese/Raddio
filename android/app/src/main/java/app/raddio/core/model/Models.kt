package app.raddio.core.model

import app.raddio.core.util.InterfaceText
import app.raddio.core.util.secureStreamUrl

enum class GenreKey(val label: String, val aliases: List<String>) {
    POP("Pop", listOf("pop", "top-40", "top40", "pop-music", "hits")),
    ROCK("Rock", listOf("rock", "classic-rock", "hard-rock", "alternative-rock", "metal")),
    ELECTRONIC("Eletrônica", listOf("electronic", "dance", "house", "techno", "trance", "edm")),
    JAZZ("Jazz", listOf("jazz", "smooth-jazz", "bebop", "swing")),
    BRAZIL("Brasileira", listOf("mpb", "bossa-nova", "samba", "sertanejo", "forro", "pagode", "axe")),
    CLASSICAL("Clássica", listOf("classical", "classical-music", "opera", "baroque", "orchestral")),
    HIPHOP("Hip-hop", listOf("hip-hop", "rap", "trap")),
    SOUL("Soul e R&B", listOf("soul", "rnb", "r&b", "funk", "motown")),
    INDIE("Indie", listOf("indie", "alternative", "shoegaze")),
    AMBIENT("Ambient", listOf("ambient", "chillout", "lounge", "downtempo")),
    RETRO("Anos 80/90", listOf("80s", "90s", "1980s", "1990s")),
    REGGAE("Reggae", listOf("reggae", "dub", "ska", "dancehall")),
}

enum class Sort { CLICKS, VOTES, NAME }

enum class StationOrigin { RADIO_BROWSER, SNAPSHOT }

enum class CatalogOrigin { LIVE, CACHE, SNAPSHOT }

enum class Phase { Idle, Connecting, Playing, Buffering, Paused, Error }

data class Station(
    val id: String,
    val origin: StationOrigin,
    val name: String,
    val streamUrl: String,
    val resolvedUrl: String?,
    val homepage: String?,
    val countryCode: String?,
    val region: String?,
    val rawTags: Set<String>,
    val genreKeys: Set<GenreKey>,
    val languages: Set<String>,
    val codec: String?,
    val bitrateKbps: Int?,
    val hls: Boolean?,
    val votes: Long?,
    val clicks24h: Long?,
    val fetchedAt: Long?,
    val isStale: Boolean,
) {
    fun playableUrl(): String? = secureStreamUrl(resolvedUrl) ?: secureStreamUrl(streamUrl)

    fun subtitle(preferred: GenreKey?, country: String, lang: UiLang = UiLang.PT): String {
        val genre = when {
            preferred != null && preferred in genreKeys -> preferred.uiLabel(lang)
            else -> genreKeys.firstOrNull()?.uiLabel(lang) ?: InterfaceText(lang).genreUnknown
        }
        return listOf(country, genre).filter { it.isNotBlank() }.joinToString(" · ")
    }
}

enum class MobileData { ALLOW, ASK, WIFI_ONLY }

data class StationFilters(
    val query: String = "",
    val countryCode: String? = null,
    val genre: GenreKey? = null,
    val sort: Sort = Sort.CLICKS,
    val minBitrateKbps: Int? = null,
    val language: String? = null,
)

data class CatalogPage(
    val stations: List<Station>,
    val origin: CatalogOrigin,
    val updatedAt: Long?,
    val nextOffset: Int?,
    val offline: Boolean,
    val partial: Boolean,
    val failed: Boolean,
) {
    val empty: Boolean get() = stations.isEmpty()
}

data class CountryOption(val code: String, val name: String, val count: Int?)

data class EditorialPick(val country: String, val needle: String, val label: String)

data class CommercialFreePolicy(val host: String, val query: String)

val CommercialFreePolicies = listOf(
    CommercialFreePolicy("somafm.com", "SomaFM"),
    CommercialFreePolicy("radioparadise.com", "Radio Paradise"),
)

val EditorialPicks = listOf(
    EditorialPick("US", "groove salad", "SomaFM Groove Salad"),
    EditorialPick("BR", "bossa jazz brasil", "Bossa Jazz Brasil"),
    EditorialPick("FR", "radio nova", "Radio Nova"),
    EditorialPick("CH", "radio swiss jazz", "Radio Swiss Jazz"),
    EditorialPick("HU", "dance wave", "Dance Wave!"),
    EditorialPick("JP", "j-pop powerplay", "J-Pop Powerplay"),
)
