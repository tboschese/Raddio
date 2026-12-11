package app.raddio

import app.raddio.core.model.CatalogOrigin
import app.raddio.core.model.CatalogPage
import app.raddio.core.model.CountryOption
import app.raddio.core.model.EditorialPicks
import app.raddio.core.model.GenreKey
import app.raddio.core.model.Phase
import app.raddio.core.model.Sort
import app.raddio.core.model.Station
import app.raddio.core.model.StationFilters
import app.raddio.core.model.StationOrigin
import app.raddio.core.model.UiLang
import app.raddio.core.model.systemUiLang
import app.raddio.core.network.parseCountryCounts
import app.raddio.core.network.parseServerHosts
import app.raddio.core.network.parseStations
import app.raddio.core.util.CachePolicy
import app.raddio.core.util.FAVORITES_MAX_BYTES
import app.raddio.core.util.FavoritesDocument
import app.raddio.core.util.commercialFreeStations
import app.raddio.core.util.decodeFavorites
import app.raddio.core.util.encodeFavorites
import app.raddio.core.util.trackCredit
import app.raddio.core.util.PlayEvent
import app.raddio.core.util.SleepTimer
import app.raddio.core.util.Tagged
import app.raddio.core.util.applyPlay
import app.raddio.core.util.countryName
import app.raddio.core.util.fitTransform
import app.raddio.core.util.genresFor
import app.raddio.core.util.hitCountry
import app.raddio.core.util.languageMatches
import app.raddio.core.util.matchPick
import app.raddio.core.util.parseMap
import app.raddio.core.util.parseQuery
import app.raddio.core.util.parseSvgPath
import app.raddio.core.util.reduce
import app.raddio.core.util.regionContains
import app.raddio.core.util.regionSpanOk
import app.raddio.core.util.rejectInsecure
import app.raddio.core.util.screenToMap
import app.raddio.core.util.searchPath
import app.raddio.core.util.secureStreamUrl
import app.raddio.core.util.sortedStations
import app.raddio.core.util.sourceLabel
import app.raddio.core.util.stationMatches
import app.raddio.data.catalog.SnapshotCatalog
import app.raddio.playback.phaseLabel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class RaddioLogicTest {
    @Test fun dropsInsecureAndBlankStations() {
        val body = """
            [
              {"stationuuid":"ok","name":"Jazz BR","url":"https://example.com/a","url_resolved":"https://example.com/a","countrycode":"BR","tags":"jazz","votes":3,"clickcount":9,"bitrate":128,"codec":"MP3"},
              {"stationuuid":"bad","name":"Http","url":"http://example.com/a","countrycode":"BR","tags":"jazz"},
              {"stationuuid":"noname","name":"  ","url":"https://example.com/b","countrycode":"PT"},
              {"name":"sem-id","url":"https://example.com/c"}
            ]
        """.trimIndent()
        val parsed = parseStations(body, 1_000)
        assertEquals(1, parsed.size)
        assertEquals("ok", parsed[0].id)
        assertEquals(128, parsed[0].bitrateKbps)
        assertTrue(GenreKey.JAZZ in parsed[0].genreKeys)
        assertEquals(StationOrigin.RADIO_BROWSER, parsed[0].origin)
    }

    @Test fun genreAliasesDoNotTreatBrazilAsAStyle() {
        assertTrue(GenreKey.ROCK in genresFor("classic-rock, pop"))
        assertTrue(GenreKey.POP in genresFor("classic-rock, pop"))
        assertTrue(GenreKey.BRAZIL in genresFor("samba, forró"))
        assertFalse(GenreKey.BRAZIL in genresFor("brazil"))
        assertTrue(genresFor("news").isEmpty())
        assertTrue(GenreKey.RETRO in genresFor("80s"))
        assertTrue(GenreKey.SOUL in genresFor("R&B"))
    }

    @Test fun jazzBrazilFilterSortsByClicksAndKeepsCountry() {
        val stations = listOf(
            station("a", "BR", "Alpha", setOf(GenreKey.JAZZ), clicks = 2),
            station("b", "PT", "Beta", setOf(GenreKey.JAZZ), clicks = 9),
            station("c", "BR", "Cafe", setOf(GenreKey.JAZZ, GenreKey.BRAZIL), clicks = 5),
            station("d", "BR", "Rock", setOf(GenreKey.ROCK), clicks = 20),
        )
        val filters = StationFilters(countryCode = "BR", genre = GenreKey.JAZZ, sort = Sort.CLICKS)
        val result = sortedStations(stations.filter { stationMatches(it, filters) }, Sort.CLICKS)
        assertEquals(listOf("c", "a"), result.map { it.id })
    }

    @Test fun nameSortDropsRankMeaningAndUsesPortugueseOrder() {
        val stations = listOf(station("2", "BR", "Água", emptySet()), station("1", "BR", "Zebra", emptySet()))
        assertEquals(listOf("Água", "Zebra"), sortedStations(stations, Sort.NAME).map { it.name })
    }

    @Test fun searchUnderstandsJazzBrasilAndMonaco() {
        val countries = listOf(CountryOption("BR", "Brasil", 10), CountryOption("MC", "Mônaco", 1), CountryOption("JP", "Japão", 4))
        val jazz = parseQuery("jazz Brasil", countries)
        assertEquals(GenreKey.JAZZ, jazz.genre)
        assertEquals("BR", jazz.countryCode)
        assertEquals("", jazz.name)
        val monaco = parseQuery("Mônaco", countries)
        assertEquals("MC", monaco.countryCode)
        assertNull(monaco.genre)
        val name = parseQuery("groove salad", countries)
        assertEquals("groove salad", name.name)
        assertNull(name.countryCode)
    }

    @Test fun editorialPrefersSomaFmGrooveSalad() {
        val pick = EditorialPicks.first()
        val stations = listOf(
            station("other", "US", "Groove Salad Cafe", emptySet(), clicks = 50),
            station("soma", "US", "SomaFM Groove Salad", emptySet(), clicks = 4),
            station("jp", "JP", "SomaFM Groove Salad", emptySet(), clicks = 9),
        )
        assertEquals("soma", matchPick(stations, pick)?.id)
    }

    @Test fun cacheFreshnessAndLabels() {
        assertTrue(CachePolicy.fresh(1_000, 1_000 + CachePolicy.QUERY_TTL_MS - 1, CachePolicy.QUERY_TTL_MS))
        assertFalse(CachePolicy.fresh(1_000, 1_000 + CachePolicy.QUERY_TTL_MS, CachePolicy.QUERY_TTL_MS))
        val live = CatalogPage(emptyList(), CatalogOrigin.LIVE, 0, null, false, true, false)
        assertTrue(sourceLabel(live, "26/08/2026").contains("amostra por tags"))
        val snapshot = live.copy(origin = CatalogOrigin.SNAPSHOT, partial = false)
        assertEquals("Ranking do catálogo de 26/08/2026", sourceLabel(snapshot, "26/08/2026"))
    }

    @Test fun rapidSwitchIgnoresTheOldCallback() {
        var machine = app.raddio.core.util.Machine()
        machine = reduce(machine, PlayEvent.Play("a"))
        machine = reduce(machine, PlayEvent.Play("b"))
        machine = applyPlay(machine, Tagged(1, PlayEvent.Ready))
        assertEquals(Phase.Connecting, machine.phase)
        assertEquals("b", machine.stationId)
        machine = applyPlay(machine, Tagged(2, PlayEvent.Ready))
        assertEquals(Phase.Playing, machine.phase)
        machine = applyPlay(machine, Tagged(2, PlayEvent.Timeout))
        assertEquals(Phase.Playing, machine.phase)
        machine = applyPlay(machine, Tagged(2, PlayEvent.Fail))
        assertEquals(Phase.Error, machine.phase)
        machine = applyPlay(machine, Tagged(null, PlayEvent.Retry))
        assertEquals(Phase.Connecting, machine.phase)
    }

    @Test fun timerCancelDoesNotStopPlayback() {
        var fired = false
        var clock = 0L
        val timer = SleepTimer({ clock }) { fired = true }
        timer.setMinutes(5)
        timer.cancel()
        clock += 10 * 60_000
        timer.tick()
        assertFalse(fired)
        timer.setMinutes(5)
        val deadline = timer.deadline
        clock = deadline!!
        timer.tick()
        assertTrue(fired)
        assertNull(timer.deadline)
    }

    @Test fun changingStationDoesNotClearTimerDeadline() {
        var clock = 0L
        val timer = SleepTimer({ clock }) {}
        timer.setMinutes(15)
        val deadline = timer.deadline
        val machine = reduce(reduce(app.raddio.core.util.Machine(), PlayEvent.Play("a")), PlayEvent.Play("b"))
        assertEquals("b", machine.stationId)
        assertEquals(deadline, timer.deadline)
    }

    @Test fun mapHitTestZoomAndAntimeridian() {
        val square = parseSvgPath("M0,0L10,0L10,10L0,10Z")
        val region = app.raddio.core.util.MapRegion("ZZ", "Teste", square)
        assertTrue(regionContains(region, 5f, 5f))
        assertFalse(regionContains(region, 15f, 5f))
        assertEquals("ZZ", hitCountry(listOf(region), 5f, 5f))
        val transform = fitTransform(1000f, 500f, 2f, 10f, -4f)
        val back = screenToMap(transform.originX + 100f * transform.scale, transform.originY, transform)
        assertEquals(100f, back.first, 0.01f)
        assertTrue(regionSpanOk(region))
    }

    @Test fun qualityAndLanguageKeepOnlyKnownMatches() {
        val quiet = station("q", "BR", "Baixa", emptySet(), bitrate = 64, languages = setOf("pt"))
        val loud = station("l", "BR", "Alta", emptySet(), bitrate = 192, languages = setOf("brazilian-portuguese"))
        val unknown = station("u", "BR", "Sem número", emptySet(), bitrate = null, languages = setOf("pt"))
        val english = station("e", "US", "English", emptySet(), bitrate = 192, languages = setOf("en"))
        val filters = StationFilters(minBitrateKbps = 128, language = "pt")
        val ids = listOf(quiet, loud, unknown, english).filter { stationMatches(it, filters) }.map { it.id }
        assertEquals(listOf("l"), ids)
        assertTrue(languageMatches(setOf("pt-BR"), "pt"))
        assertFalse(languageMatches(setOf("en"), "pt"))
    }

    @Test fun searchUrlIsHttpsOnlyAndEncoded() {
        val path = searchPath("jazz", "groove salad", "BR", Sort.CLICKS, 40, 0)
        assertTrue(path.startsWith("/json/stations/search?"))
        assertTrue(path.contains("is_https=true"))
        assertTrue(path.contains("hidebroken=true"))
        assertTrue(path.contains("tag=jazz"))
        assertTrue(path.contains("countrycode=BR"))
        assertTrue(path.contains("groove+salad") || path.contains("groove%20salad"))
        val narrow = searchPath(null, null, "BR", Sort.CLICKS, 40, 0, bitrateMin = 128, language = "pt")
        assertTrue(narrow.contains("bitrateMin=128"))
        assertTrue(narrow.contains("language=portuguese"))
        assertNull(secureStreamUrl("http://radio.example/stream"))
        assertNotNull(secureStreamUrl("https://radio.example/stream"))
    }

    @Test fun mirrorsAndCountriesParse() {
        assertEquals(listOf("de1.api.radio-browser.info"), parseServerHosts("""[{"name":"de1.api.radio-browser.info","ip":"1.2.3.4"}]"""))
        assertEquals("BR" to 8, parseCountryCounts("""[{"name":"BR","stationcount":8}]""").first())
    }

    @Test fun insecureRedirectIsRejected() {
        var threw = false
        try {
            rejectInsecure("http")
        } catch (_: Exception) {
            threw = true
        }
        assertTrue(threw)
    }

    @Test fun bundledSnapshotAndMapStayIntact() {
        val catalog = SnapshotCatalog.fromJson(File("src/main/assets/catalog-snapshot.json").readText())
        assertEquals("2026-08-26", catalog.dateIso)
        assertEquals(7707, catalog.stations.size)
        assertEquals(188, catalog.stations.map { it.countryCode }.toSet().size)
        assertTrue(catalog.stations.all { it.playableUrl() != null })
        assertTrue(catalog.stations.any { it.countryCode == "BR" && GenreKey.JAZZ in it.genreKeys })
        assertNotNull(matchPick(catalog.stations, EditorialPicks.first()))
        val regions = parseMap(File("src/main/assets/map-paths.json").readText())
        assertEquals(177, regions.size)
        assertTrue(regions.any { it.code == "BR" })
        assertTrue(regions.any { it.code == "JP" })
        assertTrue(regions.none { it.code == "MC" })
        for (code in listOf("FJ", "RU")) {
            assertTrue(regionSpanOk(regions.first { it.code == code }))
        }
    }

    @Test fun favoritesFileRoundTripsAndRejectsUnsafeRows() {
        val saved = station("abc-1", "BR", "Rádio Um", setOf(GenreKey.JAZZ))
        val ready = decodeFavorites(encodeFavorites(listOf(saved)).toByteArray())
        assertTrue(ready is FavoritesDocument.Ready)
        val back = (ready as FavoritesDocument.Ready).stations.single()
        assertEquals("Rádio Um", back.name)
        assertEquals("https://example.com/abc-1", back.playableUrl())
        assertTrue(GenreKey.JAZZ in back.genreKeys)
        val http = encodeFavorites(listOf(saved)).replace("https://", "http://")
        assertTrue(decodeFavorites(http.toByteArray()) is FavoritesDocument.Rejected)
        val html = """{"format":"raddio-favorites","version":1,"favorites":[{"id":"a","name":"<b>","url":"https://example.com/a"}]}"""
        assertTrue(decodeFavorites(html.toByteArray()) is FavoritesDocument.Rejected)
        val version = """{"format":"raddio-favorites","version":2,"favorites":[{"id":"a","name":"Ok","url":"https://example.com/a"}]}"""
        assertTrue(decodeFavorites(version.toByteArray()) is FavoritesDocument.Rejected)
        assertTrue(decodeFavorites(ByteArray(FAVORITES_MAX_BYTES + 1)) is FavoritesDocument.Rejected)
    }

    @Test fun trackCreditKeepsOnlyAClearSong() {
        assertNull(trackCredit(null, "SomaFM Groove Salad", "SomaFM Groove Salad"))
        assertNull(trackCredit("unknown", "n/a", "SomaFM"))
        assertNull(trackCredit(null, "ad", "SomaFM"))
        assertEquals("Khruangbin — Maria También", trackCredit(null, "Khruangbin - Maria También", "SomaFM Groove Salad")?.line)
        assertEquals("Portishead — Roads", trackCredit("Portishead", "Roads", "Groove Salad")?.line)
    }

    @Test fun commercialFreeUsesTheStationHomepage() {
        val salad = station("a", "US", "SomaFM Groove Salad (128k MP3)", setOf(GenreKey.AMBIENT), bitrate = 128, homepage = "https://somafm.com/groovesalad/")
        val low = station("b", "US", "SomaFM Groove Salad (32k AAC)", setOf(GenreKey.AMBIENT), bitrate = 32, homepage = "https://somafm.com/groovesalad/", codec = "AAC")
        val jazz = station("c", "BR", "Jazz Livre", setOf(GenreKey.JAZZ), homepage = "https://jazz.example/")
        val impostor = station("d", "BE", "Radio Paradise", setOf(GenreKey.ROCK), homepage = "https://radioparadise.eu/")
        val declared = station("e", "US", "Radio Paradise Mellow Mix", setOf(GenreKey.ROCK), bitrate = 64, homepage = "https://radioparadise.com/")
        assertEquals(listOf("a", "e"), commercialFreeStations(listOf(salad, low, jazz, impostor, declared)).map { it.id })
        val catalog = SnapshotCatalog.fromJson(File("src/main/assets/catalog-snapshot.json").readText())
        val live = commercialFreeStations(catalog.stations)
        assertEquals(1, live.count { val name = app.raddio.core.util.normalize(it.name); "groove salad" in name && "classic" !in name })
        assertTrue(live.none { it.countryCode == "BE" })
        assertTrue(live.all { app.raddio.core.util.homepageHost(it.homepage) in setOf("somafm.com", "radioparadise.com") })
    }

    @Test fun countryNameUsesPortuguese() {
        assertEquals("Brasil", countryName("BR"))
        assertEquals("Japão", countryName("JP"))
    }

    @Test fun englishChromeTranslatesAndStationNamesStay() {
        assertEquals("Brazil", countryName("BR", lang = UiLang.EN))
        assertEquals("Japan", countryName("JP", lang = UiLang.EN))
        assertEquals("Playing now", phaseLabel(Phase.Playing, UiLang.EN))
        assertEquals("Tocando agora", phaseLabel(Phase.Playing))
        val live = CatalogPage(emptyList(), CatalogOrigin.LIVE, 0, null, false, true, false)
        assertTrue(sourceLabel(live, "08/26/2026", UiLang.EN).contains("sample by tags"))
        assertEquals("Catalog ranking from 08/26/2026", sourceLabel(live.copy(origin = CatalogOrigin.SNAPSHOT, partial = false), "08/26/2026", UiLang.EN))
        val jazz = parseQuery("jazz brazil", listOf(CountryOption("BR", "Brasil", 10)))
        assertEquals(GenreKey.JAZZ, jazz.genre)
        assertEquals("BR", jazz.countryCode)
        assertEquals("SomaFM Groove Salad", station("soma", "US", "SomaFM Groove Salad", emptySet()).name)
        assertEquals(UiLang.EN, systemUiLang(java.util.Locale.ENGLISH))
        assertEquals(UiLang.PT, systemUiLang(java.util.Locale.forLanguageTag("pt-BR")))
        assertEquals(UiLang.PT, systemUiLang(java.util.Locale.FRANCE))
    }
}

private fun station(
    id: String,
    country: String,
    name: String,
    genres: Set<GenreKey>,
    clicks: Long = 0,
    bitrate: Int? = 128,
    languages: Set<String> = emptySet(),
    homepage: String? = null,
    codec: String? = "MP3",
) = Station(
    id = id,
    origin = StationOrigin.RADIO_BROWSER,
    name = name,
    streamUrl = "https://example.com/$id",
    resolvedUrl = "https://example.com/$id",
    homepage = homepage,
    countryCode = country,
    region = null,
    rawTags = emptySet(),
    genreKeys = genres,
    languages = languages,
    codec = codec,
    bitrateKbps = bitrate,
    hls = false,
    votes = 1,
    clicks24h = clicks,
    fetchedAt = 1,
    isStale = false,
)
