package app.raddio.core.database

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Transaction
import app.raddio.core.model.GenreKey
import app.raddio.core.model.Station
import app.raddio.core.model.StationOrigin
import kotlinx.coroutines.flow.Flow

@Entity(
    tableName = "stations",
    indices = [Index("countryCode"), Index("nameNorm"), Index("fetchedAt")],
)
data class StationEntity(
    @PrimaryKey val stationId: String,
    val origin: String,
    val name: String,
    val nameNorm: String,
    val streamUrl: String,
    val resolvedUrl: String?,
    val homepage: String?,
    val countryCode: String?,
    val region: String?,
    val rawTags: String,
    val genreKeys: String,
    val languages: String,
    val codec: String?,
    val bitrateKbps: Int?,
    val hls: Boolean?,
    val votes: Long?,
    val clicks24h: Long?,
    val fetchedAt: Long?,
)

@Entity(
    tableName = "station_genres",
    primaryKeys = ["stationId", "genre"],
    indices = [Index("genre")],
)
data class StationGenreEntity(val stationId: String, val genre: String)

@Entity(tableName = "query_cache")
data class QueryCacheEntity(
    @PrimaryKey val cacheKey: String,
    val stationIds: String,
    val updatedAt: Long,
    val nextOffset: Int?,
    val partial: Boolean,
)

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val stationId: String,
    val addedAt: Long,
    val name: String,
    val countryCode: String?,
    val streamUrl: String,
    val codec: String?,
    val bitrateKbps: Int?,
    val genreKey: String?,
)

@Entity(tableName = "recents")
data class RecentEntity(
    @PrimaryKey val stationId: String,
    val lastPlayedAt: Long,
    val name: String,
    val countryCode: String?,
    val streamUrl: String,
    val codec: String?,
    val bitrateKbps: Int?,
    val genreKey: String?,
)

@Entity(tableName = "country_cache")
data class CountryCacheEntity(
    @PrimaryKey val countryCode: String,
    val name: String,
    val stationCount: Int?,
    val updatedAt: Long,
)

data class CachedPage(val stations: List<Station>, val updatedAt: Long, val nextOffset: Int?, val partial: Boolean)

@Dao
interface RaddioDao {
    @Query("SELECT * FROM query_cache WHERE cacheKey = :key")
    suspend fun queryCache(key: String): QueryCacheEntity?

    @Query("SELECT * FROM stations WHERE stationId IN (:ids)")
    suspend fun stationsByIds(ids: List<String>): List<StationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertStations(rows: List<StationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGenres(rows: List<StationGenreEntity>)

    @Query("DELETE FROM station_genres WHERE stationId IN (:ids)")
    suspend fun deleteGenres(ids: List<String>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertQuery(row: QueryCacheEntity)

    @Query("SELECT COUNT(*) FROM stations")
    suspend fun stationCount(): Int

    @Query(
        """
        DELETE FROM stations WHERE stationId IN (
            SELECT stationId FROM stations
            WHERE stationId NOT IN (SELECT stationId FROM favorites)
              AND stationId NOT IN (SELECT stationId FROM recents)
            ORDER BY fetchedAt ASC
            LIMIT :count
        )
        """,
    )
    suspend fun evictOldest(count: Int)

    @Query("SELECT * FROM favorites ORDER BY addedAt DESC")
    fun favorites(): Flow<List<FavoriteEntity>>

    @Query("SELECT * FROM favorites WHERE stationId = :id")
    suspend fun favorite(id: String): FavoriteEntity?

    @Query("SELECT * FROM favorites WHERE streamUrl = :url")
    suspend fun favoriteByUrl(url: String): FavoriteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFavorite(row: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE stationId = :id")
    suspend fun deleteFavorite(id: String)

    @Query("SELECT * FROM favorites")
    suspend fun favoriteRows(): List<FavoriteEntity>

    @Query("DELETE FROM favorites")
    suspend fun clearFavorites()

    @Transaction
    suspend fun replaceFavorites(rows: List<FavoriteEntity>) {
        clearFavorites()
        rows.forEach { upsertFavorite(it) }
    }

    @Query("UPDATE favorites SET stationId = :newId WHERE stationId = :oldId")
    suspend fun renameFavorite(oldId: String, newId: String)

    @Query("SELECT * FROM recents ORDER BY lastPlayedAt DESC LIMIT 60")
    fun recents(): Flow<List<RecentEntity>>

    @Query("SELECT * FROM recents WHERE streamUrl = :url")
    suspend fun recentByUrl(url: String): RecentEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecent(row: RecentEntity)

    @Query("UPDATE recents SET stationId = :newId WHERE stationId = :oldId")
    suspend fun renameRecent(oldId: String, newId: String)

    @Query(
        """
        DELETE FROM recents WHERE stationId NOT IN (
            SELECT stationId FROM recents ORDER BY lastPlayedAt DESC LIMIT 60
        )
        """,
    )
    suspend fun trimRecents()

    @Query("SELECT * FROM country_cache")
    suspend fun countries(): List<CountryCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCountries(rows: List<CountryCacheEntity>)

    @Transaction
    suspend fun writeStations(stations: List<StationEntity>, genres: List<StationGenreEntity>) {
        if (stations.isEmpty()) return
        upsertStations(stations)
        deleteGenres(stations.map { it.stationId })
        if (genres.isNotEmpty()) upsertGenres(genres)
    }
}

@Database(
    entities = [
        StationEntity::class,
        StationGenreEntity::class,
        QueryCacheEntity::class,
        FavoriteEntity::class,
        RecentEntity::class,
        CountryCacheEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class RaddioDatabase : RoomDatabase() {
    abstract fun dao(): RaddioDao

    companion object {
        fun open(context: Context): RaddioDatabase = Room.databaseBuilder(
            context.applicationContext,
            RaddioDatabase::class.java,
            "raddio.db",
        ).build()
    }
}

private fun csv(values: Collection<String>) = values.joinToString(",")
private fun uncsv(value: String) = value.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

fun Station.toEntity(): StationEntity = StationEntity(
    stationId = id,
    origin = origin.name,
    name = name,
    nameNorm = app.raddio.core.util.normalize(name),
    streamUrl = streamUrl,
    resolvedUrl = resolvedUrl,
    homepage = homepage,
    countryCode = countryCode,
    region = region,
    rawTags = csv(rawTags),
    genreKeys = csv(genreKeys.map { it.name }),
    languages = csv(languages),
    codec = codec,
    bitrateKbps = bitrateKbps,
    hls = hls,
    votes = votes,
    clicks24h = clicks24h,
    fetchedAt = fetchedAt,
)

fun Station.toGenres(): List<StationGenreEntity> = genreKeys.map { StationGenreEntity(id, it.name) }

fun StationEntity.toStation(): Station = Station(
    id = stationId,
    origin = runCatching { StationOrigin.valueOf(origin) }.getOrDefault(StationOrigin.RADIO_BROWSER),
    name = name,
    streamUrl = streamUrl,
    resolvedUrl = resolvedUrl,
    homepage = homepage,
    countryCode = countryCode,
    region = region,
    rawTags = uncsv(rawTags),
    genreKeys = uncsv(genreKeys).mapNotNull { runCatching { GenreKey.valueOf(it) }.getOrNull() }.toSet(),
    languages = uncsv(languages),
    codec = codec,
    bitrateKbps = bitrateKbps,
    hls = hls,
    votes = votes,
    clicks24h = clicks24h,
    fetchedAt = fetchedAt,
    isStale = false,
)

fun FavoriteEntity.toStation(): Station = pocketStation(stationId, name, countryCode, streamUrl, codec, bitrateKbps, genreKey)

fun RecentEntity.toStation(): Station = pocketStation(stationId, name, countryCode, streamUrl, codec, bitrateKbps, genreKey)

private fun pocketStation(
    id: String,
    name: String,
    country: String?,
    url: String,
    codec: String?,
    bitrate: Int?,
    genre: String?,
) = Station(
    id = id,
    origin = if (id.startsWith("snapshot:")) StationOrigin.SNAPSHOT else StationOrigin.RADIO_BROWSER,
    name = name,
    streamUrl = url,
    resolvedUrl = url,
    homepage = null,
    countryCode = country,
    region = null,
    rawTags = emptySet(),
    genreKeys = genre?.let { runCatching { setOf(GenreKey.valueOf(it)) }.getOrNull() } ?: emptySet(),
    languages = emptySet(),
    codec = codec,
    bitrateKbps = bitrate,
    hls = null,
    votes = null,
    clicks24h = null,
    fetchedAt = null,
    isStale = true,
)

fun Station.toFavorite(now: Long) = FavoriteEntity(
    stationId = id,
    addedAt = now,
    name = name,
    countryCode = countryCode,
    streamUrl = playableUrl() ?: streamUrl,
    codec = codec,
    bitrateKbps = bitrateKbps,
    genreKey = genreKeys.firstOrNull()?.name,
)

fun Station.toRecent(now: Long) = RecentEntity(
    stationId = id,
    lastPlayedAt = now,
    name = name,
    countryCode = countryCode,
    streamUrl = playableUrl() ?: streamUrl,
    codec = codec,
    bitrateKbps = bitrateKbps,
    genreKey = genreKeys.firstOrNull()?.name,
)
