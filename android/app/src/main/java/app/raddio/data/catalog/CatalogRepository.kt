package app.raddio.data.catalog

import android.content.Context
import app.raddio.core.database.CachedPage
import app.raddio.core.database.CountryCacheEntity
import app.raddio.core.database.RaddioDao
import app.raddio.core.database.toEntity
import app.raddio.core.database.toFavorite
import app.raddio.core.database.toGenres
import app.raddio.core.database.toRecent
import app.raddio.core.database.toStation
import app.raddio.core.model.CatalogOrigin
import app.raddio.core.model.CommercialFreePolicies
import app.raddio.core.model.CatalogPage
import app.raddio.core.model.CountryOption
import app.raddio.core.model.EditorialPicks
import app.raddio.core.model.GenreKey
import app.raddio.core.model.Sort
import app.raddio.core.model.Station
import app.raddio.core.model.StationFilters
import app.raddio.core.model.StationOrigin
import app.raddio.core.network.RadioBrowserClient
import app.raddio.core.network.genreAliases
import app.raddio.core.util.CachePolicy
import app.raddio.core.util.cacheKey
import app.raddio.core.util.commercialFreeStations
import app.raddio.core.util.countryName
import app.raddio.core.util.genresFor
import app.raddio.core.util.matchPick
import app.raddio.core.util.normalizeTag
import app.raddio.core.util.secureStreamUrl
import app.raddio.core.util.snapshotId
import app.raddio.core.util.sortedStations
import app.raddio.core.util.stationMatches
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

fun interface OnlineCheck {
    fun online(): Boolean
}

@Serializable
data class SnapshotStation(
    val c: String = "",
    val n: String = "",
    val u: String = "",
    val h: String = "",
    val codec: String = "",
    val br: Int = 0,
    val tags: String = "",
    val votes: Long = 0,
    val clicks: Long = 0,
    val region: String = "",
    val lang: String = "",
    val checked: String = "",
)

@Serializable
data class SnapshotFile(val date: String = "", val stations: List<SnapshotStation> = emptyList())

class SnapshotCatalog internal constructor(
    val dateIso: String,
    val stations: List<Station>,
) {
    val dateLabel: String = app.raddio.core.util.formatSnapshotDate(dateIso)

    fun query(filters: StationFilters, offset: Int, limit: Int): List<Station> {
        val matched = stations.filter { stationMatches(it, filters) }
        return sortedStations(matched, filters.sort).drop(offset).take(limit)
    }

    fun genreCounts(): Map<GenreKey, Int> = GenreKey.entries.associateWith { genre ->
        stations.count { genre in it.genreKeys }
    }

    fun countries(): List<CountryOption> = stations.groupBy { it.countryCode }
        .mapNotNull { (code, rows) ->
            if (code.isNullOrBlank()) null
            else CountryOption(code, countryName(code), rows.size)
        }
        .sortedBy { it.name }

    fun editorial(): List<Station> = EditorialPicks.mapNotNull { matchPick(stations, it) }

    fun random(excluding: String?): Station? = stations.filter { it.id != excluding && it.playableUrl() != null }.randomOrNull()

    companion object {
        private val json = Json { ignoreUnknownKeys = true }
        private val lock = Mutex()
        @Volatile private var cached: SnapshotCatalog? = null

        fun fromJson(text: String): SnapshotCatalog {
            val file = json.decodeFromString(SnapshotFile.serializer(), text)
            val stations = file.stations.mapNotNull { it.toStation() }
            return SnapshotCatalog(file.date.ifBlank { "2026-08-26" }, stations)
        }

        suspend fun load(context: Context): SnapshotCatalog {
            cached?.let { return it }
            return lock.withLock {
                cached ?: withContext(Dispatchers.IO) {
                    val text = context.assets.open("catalog-snapshot.json").bufferedReader().use { it.readText() }
                    fromJson(text)
                }.also { cached = it }
            }
        }
    }
}

private fun SnapshotStation.toStation(): Station? {
    val url = secureStreamUrl(u) ?: return null
    val title = n.trim()
    if (title.isEmpty()) return null
    val code = c.trim().uppercase().takeIf { it.length == 2 }
    return Station(
        id = snapshotId(code.orEmpty(), url),
        origin = StationOrigin.SNAPSHOT,
        name = title,
        streamUrl = url,
        resolvedUrl = url,
        homepage = secureStreamUrl(h),
        countryCode = code,
        region = region.trim().ifBlank { null },
        rawTags = tags.split(',').map { normalizeTag(it) }.filter { it.isNotEmpty() }.toSet(),
        genreKeys = genresFor(tags),
        languages = lang.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet(),
        codec = codec.trim().ifBlank { null },
        bitrateKbps = br.takeIf { it > 0 },
        hls = null,
        votes = votes,
        clicks24h = clicks,
        fetchedAt = null,
        isStale = true,
    )
}

interface CatalogStore {
    suspend fun readCache(key: String): CachedPage?
    suspend fun writeCache(key: String, page: CachedPage)
    suspend fun upsert(stations: List<Station>)
    suspend fun reconcile(stations: List<Station>)
    fun favorites(): Flow<List<Station>>
    fun recents(): Flow<List<Station>>
    suspend fun setFavorite(station: Station, saved: Boolean, now: Long)
    suspend fun replaceFavorites(stations: List<Station>, now: Long)
    suspend fun mergeFavorites(stations: List<Station>, now: Long): Int
    suspend fun isFavorite(id: String): Boolean
    suspend fun markRecent(station: Station, now: Long)
    suspend fun readCountries(): Pair<Long, List<CountryOption>>?
    suspend fun writeCountries(countries: List<CountryOption>, updatedAt: Long)
}

class RoomCatalogStore(private val dao: RaddioDao) : CatalogStore {
    override suspend fun readCache(key: String): CachedPage? {
        val row = dao.queryCache(key) ?: return null
        val ids = row.stationIds.split('\n').filter { it.isNotBlank() }
        if (ids.isEmpty()) return CachedPage(emptyList(), row.updatedAt, row.nextOffset, row.partial)
        val byId = dao.stationsByIds(ids).associate { it.stationId to it.toStation() }
        val ordered = ids.mapNotNull { byId[it] }
        if (ordered.isEmpty()) return null
        return CachedPage(ordered, row.updatedAt, row.nextOffset, row.partial)
    }

    override suspend fun writeCache(key: String, page: CachedPage) {
        upsert(page.stations)
        dao.upsertQuery(
            app.raddio.core.database.QueryCacheEntity(
                cacheKey = key,
                stationIds = page.stations.joinToString("\n") { it.id },
                updatedAt = page.updatedAt,
                nextOffset = page.nextOffset,
                partial = page.partial,
            ),
        )
        val count = dao.stationCount()
        if (count > CachePolicy.STATION_CAP) dao.evictOldest(count - CachePolicy.STATION_CAP)
    }

    override suspend fun upsert(stations: List<Station>) {
        dao.writeStations(stations.map { it.toEntity() }, stations.flatMap { it.toGenres() })
    }

    override suspend fun reconcile(stations: List<Station>) {
        for (station in stations) {
            val url = station.playableUrl() ?: continue
            dao.favoriteByUrl(url)?.let { existing ->
                if (existing.stationId != station.id) {
                    if (dao.favorite(station.id) == null) dao.renameFavorite(existing.stationId, station.id)
                    else dao.deleteFavorite(existing.stationId)
                }
            }
            dao.recentByUrl(url)?.let { existing ->
                if (existing.stationId != station.id && existing.stationId.startsWith("snapshot:")) {
                    dao.renameRecent(existing.stationId, station.id)
                }
            }
        }
    }

    override fun favorites(): Flow<List<Station>> = dao.favorites().map { rows -> rows.map { it.toStation() } }

    override fun recents(): Flow<List<Station>> = dao.recents().map { rows -> rows.map { it.toStation() } }

    override suspend fun setFavorite(station: Station, saved: Boolean, now: Long) {
        if (saved) dao.upsertFavorite(station.toFavorite(now)) else dao.deleteFavorite(station.id)
    }

    override suspend fun replaceFavorites(stations: List<Station>, now: Long) {
        dao.replaceFavorites(stations.mapIndexed { index, station -> station.toFavorite(now + (stations.size - index)) })
    }

    override suspend fun mergeFavorites(stations: List<Station>, now: Long): Int {
        val existing = dao.favoriteRows()
        val ids = existing.map { it.stationId }.toMutableSet()
        val urls = existing.map { it.streamUrl }.toMutableSet()
        var added = 0
        stations.forEachIndexed { index, station ->
            val url = station.playableUrl() ?: return@forEachIndexed
            if (station.id in ids || url in urls) return@forEachIndexed
            dao.upsertFavorite(station.toFavorite(now + (stations.size - index)))
            ids += station.id
            urls += url
            added++
        }
        return added
    }

    override suspend fun isFavorite(id: String): Boolean = dao.favorite(id) != null

    override suspend fun markRecent(station: Station, now: Long) {
        dao.upsertRecent(station.toRecent(now))
        dao.trimRecents()
    }

    override suspend fun readCountries(): Pair<Long, List<CountryOption>>? {
        val rows = dao.countries()
        if (rows.isEmpty()) return null
        return rows.maxOf { it.updatedAt } to rows.map { CountryOption(it.countryCode, it.name, it.stationCount) }
    }

    override suspend fun writeCountries(countries: List<CountryOption>, updatedAt: Long) {
        dao.upsertCountries(countries.map { CountryCacheEntity(it.code, it.name, it.count, updatedAt) })
    }
}

class CatalogRepository(
    private val api: RadioBrowserClient,
    private val store: CatalogStore,
    private val snapshots: suspend () -> SnapshotCatalog,
    private val online: OnlineCheck,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    @Volatile private var editorialCache: List<Station>? = null
    @Volatile private var commercialCache: List<Station>? = null
    private var snapshotRef: SnapshotCatalog? = null

    private suspend fun snapshot(): SnapshotCatalog {
        snapshotRef?.let { return it }
        return snapshots().also { snapshotRef = it }
    }

    suspend fun ensureSnapshot(): SnapshotCatalog = snapshot()

    suspend fun preview(filters: StationFilters, offset: Int, limit: Int = CachePolicy.PAGE_SIZE): CatalogPage = withContext(Dispatchers.IO) {
        val snapshot = snapshot()
        val cached = store.readCache(cacheKey(filters, offset, limit))
        val now = clock()
        when {
            cached != null && CachePolicy.fresh(cached.updatedAt, now, CachePolicy.QUERY_TTL_MS) ->
                page(cached.stations, CatalogOrigin.LIVE, cached.updatedAt, cached.nextOffset, offline = false, cached.partial, failed = false)
            cached != null ->
                page(cached.stations, CatalogOrigin.CACHE, cached.updatedAt, cached.nextOffset, offline = false, cached.partial, failed = false)
            else -> {
                val local = snapshot.query(filters, offset, limit)
                val next = if (local.size >= limit) offset + local.size else null
                page(local, CatalogOrigin.SNAPSHOT, null, next, offline = false, partial = false, failed = false)
            }
        }
    }

    suspend fun browse(filters: StationFilters, offset: Int, limit: Int = CachePolicy.PAGE_SIZE): CatalogPage = withContext(Dispatchers.IO) {
        val key = cacheKey(filters, offset, limit)
        val snapshot = snapshot()
        val cached = store.readCache(key)
        val now = clock()
        if (cached != null && CachePolicy.fresh(cached.updatedAt, now, CachePolicy.QUERY_TTL_MS)) {
            return@withContext page(cached.stations, CatalogOrigin.LIVE, cached.updatedAt, cached.nextOffset, offline = false, cached.partial, failed = false)
        }
        if (!online.online()) {
            return@withContext fallback(snapshot, cached, filters, offset, limit, offline = true)
        }
        try {
            api.discover()
            val (stations, partial) = fetch(filters, offset, limit, now)
            val next = if (stations.size >= limit) offset + stations.size else null
            store.writeCache(key, CachedPage(stations, now, next, partial))
            store.reconcile(stations)
            page(stations, CatalogOrigin.LIVE, now, next, offline = false, partial, failed = false)
        } catch (_: Exception) {
            fallback(snapshot, cached, filters, offset, limit, offline = false)
        }
    }

    suspend fun countries(): List<CountryOption> = withContext(Dispatchers.IO) {
        val snapshot = snapshot()
        val now = clock()
        val cached = store.readCountries()
        val local = snapshot.countries()
        if (cached != null && CachePolicy.fresh(cached.first, now, CachePolicy.COUNTRY_TTL_MS)) {
            return@withContext mergeCountries(cached.second, local)
        }
        if (!online.online()) return@withContext cached?.second ?: local
        try {
            api.discover()
            val live = api.countryCounts().map { (code, count) ->
                CountryOption(code, countryName(code), count)
            }
            store.writeCountries(live, now)
            mergeCountries(live, local)
        } catch (_: Exception) {
            cached?.second ?: local
        }
    }

    suspend fun editorial(): List<Station> = withContext(Dispatchers.IO) {
        editorialCache?.let { return@withContext it }
        val snapshot = snapshot()
        val quick = snapshot.editorial()
        if (!online.online()) {
            editorialCache = quick
            return@withContext quick
        }
        val resolved = ArrayList<Station>(EditorialPicks.size)
        for (pick in EditorialPicks) {
            val live = runCatching {
                api.search(tag = null, name = pick.needle, country = pick.country, sort = Sort.CLICKS, limit = 12, offset = 0, now = clock())
            }.getOrDefault(emptyList())
            val found = matchPick(live, pick) ?: matchPick(snapshot.stations, pick)
            if (found != null) resolved += found
        }
        val list = resolved.ifEmpty { quick }
        editorialCache = list
        list
    }

    suspend fun commercialFree(): List<Station> = withContext(Dispatchers.IO) {
        commercialCache?.let { return@withContext it }
        val snapshot = snapshot()
        val local = commercialFreeStations(snapshot.stations)
        if (!online.online()) {
            commercialCache = local
            return@withContext local
        }
        val live = ArrayList<Station>()
        for (policy in CommercialFreePolicies) {
            val found = runCatching {
                api.search(tag = null, name = policy.query, country = null, sort = Sort.CLICKS, limit = 40, offset = 0, now = clock())
            }.getOrDefault(emptyList())
            live += found
        }
        val merged = commercialFreeStations(live + snapshot.stations).ifEmpty { local }
        commercialCache = merged
        merged
    }

    suspend fun randomStation(excluding: String?): Station? = withContext(Dispatchers.IO) {
        snapshot().random(excluding)
    }

    suspend fun genreCounts(): Map<GenreKey, Int> = withContext(Dispatchers.IO) { snapshot().genreCounts() }

    private fun fetch(filters: StationFilters, offset: Int, limit: Int, now: Long): Pair<List<Station>, Boolean> {
        val name = filters.query.ifBlank { null }
        val genre = filters.genre
        if (genre == null) {
            val rows = api.search(null, name, filters.countryCode, filters.sort, limit, offset, now, filters.minBitrateKbps, filters.language)
                .filter { stationMatches(it, filters) }
            return rows to false
        }
        val merged = LinkedHashMap<String, Station>()
        for (alias in genreAliases(genre)) {
            api.search(alias, name, filters.countryCode, filters.sort, limit, offset, now, filters.minBitrateKbps, filters.language)
                .filter { stationMatches(it, filters) }
                .forEach { merged.putIfAbsent(it.id, it) }
        }
        return sortedStations(merged.values.toList(), filters.sort).take(limit) to true
    }

    private fun fallback(snapshot: SnapshotCatalog, cached: CachedPage?, filters: StationFilters, offset: Int, limit: Int, offline: Boolean): CatalogPage {
        if (cached != null) {
            return page(cached.stations, CatalogOrigin.CACHE, cached.updatedAt, cached.nextOffset, offline, cached.partial, failed = false)
        }
        val local = snapshot.query(filters, offset, limit)
        val next = if (local.size >= limit) offset + local.size else null
        return page(local, CatalogOrigin.SNAPSHOT, null, next, offline, partial = false, failed = false)
    }

    private fun page(
        stations: List<Station>,
        origin: CatalogOrigin,
        updatedAt: Long?,
        nextOffset: Int?,
        offline: Boolean,
        partial: Boolean,
        failed: Boolean,
    ) = CatalogPage(stations, origin, updatedAt, nextOffset, offline, partial, failed)
}

private fun mergeCountries(primary: List<CountryOption>, extra: List<CountryOption>): List<CountryOption> {
    val byCode = LinkedHashMap<String, CountryOption>()
    extra.forEach { byCode[it.code] = it }
    primary.forEach { byCode[it.code] = it }
    return byCode.values.sortedBy { it.name }
}
