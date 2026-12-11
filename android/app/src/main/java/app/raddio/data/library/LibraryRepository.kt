package app.raddio.data.library

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import app.raddio.core.model.GenreKey
import app.raddio.core.model.MobileData
import app.raddio.core.model.Station
import app.raddio.core.model.UiLang
import app.raddio.core.model.systemUiLang
import app.raddio.core.util.UiLanguage
import app.raddio.core.model.StationOrigin
import app.raddio.data.catalog.CatalogStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private val Context.raddioStore by preferencesDataStore(name = "raddio_prefs")

@Serializable
data class StationPocket(
    val id: String,
    val name: String,
    val url: String,
    val country: String? = null,
    val genre: String? = null,
    val codec: String? = null,
    val bitrate: Int? = null,
)

class LibraryRepository(
    private val context: Context,
    private val store: CatalogStore,
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val lastKey = stringPreferencesKey("last_station")
    private val mobileKey = stringPreferencesKey("mobile_data")
    private val langKey = stringPreferencesKey("ui_lang")

    fun mobileData(): Flow<MobileData> = context.raddioStore.data.map { prefs ->
        prefs[mobileKey]?.let { raw -> runCatching { MobileData.valueOf(raw) }.getOrNull() } ?: MobileData.ALLOW
    }

    suspend fun setMobileData(value: MobileData) {
        context.raddioStore.edit { prefs -> prefs[mobileKey] = value.name }
    }

    fun uiLang(): Flow<UiLang> = context.raddioStore.data.map { prefs ->
        prefs[langKey]?.let { raw -> runCatching { UiLang.valueOf(raw) }.getOrNull() } ?: systemUiLang()
    }

    suspend fun setUiLang(value: UiLang) {
        UiLanguage.update(value)
        context.raddioStore.edit { prefs -> prefs[langKey] = value.name }
    }

    fun favorites(): Flow<List<Station>> = store.favorites()

    fun favoriteIds(): Flow<Set<String>> = store.favorites().map { rows -> rows.map { it.id }.toSet() }

    fun recents(): Flow<List<Station>> = store.recents()

    suspend fun setFavorite(station: Station, saved: Boolean) {
        store.setFavorite(station, saved, System.currentTimeMillis())
    }

    suspend fun importFavorites(stations: List<Station>, replace: Boolean): Int {
        val now = System.currentTimeMillis()
        return if (replace) {
            store.replaceFavorites(stations, now)
            stations.size
        } else {
            store.mergeFavorites(stations, now)
        }
    }

    suspend fun markPlayed(station: Station) {
        val now = System.currentTimeMillis()
        store.markRecent(station, now)
        context.raddioStore.edit { prefs ->
            prefs[lastKey] = json.encodeToString(StationPocket.serializer(), station.toPocket())
        }
    }

    suspend fun lastStation(): Station? {
        val raw = context.raddioStore.data.first()[lastKey] ?: return null
        return runCatching { json.decodeFromString(StationPocket.serializer(), raw).toStation() }.getOrNull()
    }
}

private fun Station.toPocket() = StationPocket(
    id = id,
    name = name,
    url = playableUrl() ?: streamUrl,
    country = countryCode,
    genre = genreKeys.firstOrNull()?.name,
    codec = codec,
    bitrate = bitrateKbps,
)

private fun StationPocket.toStation() = Station(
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
