package app.raddio.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.raddio.AppGraph
import app.raddio.core.model.CatalogPage
import app.raddio.core.model.CountryOption
import app.raddio.core.model.GenreKey
import app.raddio.core.model.Sort
import app.raddio.core.model.Station
import app.raddio.core.model.StationFilters
import app.raddio.core.util.CachePolicy
import app.raddio.core.util.MapRegion
import app.raddio.core.util.ParsedQuery
import app.raddio.core.util.parseMap
import app.raddio.core.util.commercialFreeStations
import app.raddio.core.util.parseQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AppFactory(private val graph: AppGraph) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        @Suppress("UNCHECKED_CAST")
        return when (modelClass) {
            DiscoverViewModel::class.java -> DiscoverViewModel(graph)
            GenresViewModel::class.java -> GenresViewModel(graph)
            MapViewModel::class.java -> MapViewModel(graph)
            SearchViewModel::class.java -> SearchViewModel(graph)
            LibraryViewModel::class.java -> LibraryViewModel(graph)
            else -> error("ViewModel desconhecido: ${modelClass.name}")
        } as T
    }
}

data class DiscoverUi(
    val genre: GenreKey? = null,
    val page: CatalogPage? = null,
    val loading: Boolean = true,
    val editorial: Station? = null,
    val commercial: List<Station> = emptyList(),
    val counts: Map<GenreKey, Int> = emptyMap(),
    val snapshotDate: String = "2026-08-26",
)

class DiscoverViewModel(private val graph: AppGraph) : ViewModel() {
    private val _state = MutableStateFlow(DiscoverUi())
    val state = _state.asStateFlow()
    private var request = 0

    init {
        viewModelScope.launch {
            val snapshot = graph.catalog.ensureSnapshot()
            _state.update {
                it.copy(
                    counts = snapshot.genreCounts(),
                    snapshotDate = snapshot.dateIso,
                    editorial = snapshot.editorial().firstOrNull(),
                    commercial = commercialFreeStations(snapshot.stations),
                )
            }
            val live = runCatching { graph.catalog.editorial() }.getOrNull()
            if (!live.isNullOrEmpty()) _state.update { it.copy(editorial = live.first()) }
            val declared = runCatching { graph.catalog.commercialFree() }.getOrNull()
            if (!declared.isNullOrEmpty()) _state.update { it.copy(commercial = declared) }
        }
        reload()
    }

    fun toggle(genre: GenreKey) {
        _state.update { it.copy(genre = if (it.genre == genre) null else genre) }
        reload()
    }

    fun reload() {
        val mine = ++request
        val genre = _state.value.genre
        viewModelScope.launch {
            val filters = StationFilters(genre = genre)
            val preview = graph.catalog.preview(filters, 0, CachePolicy.PAGE_SIZE)
            if (mine != request) return@launch
            _state.update { it.copy(loading = true, page = preview) }
            val page = graph.catalog.browse(filters, 0, CachePolicy.PAGE_SIZE)
            if (mine == request) _state.update { it.copy(loading = false, page = page) }
        }
    }
}

data class GenresUi(
    val genre: GenreKey? = null,
    val country: String? = null,
    val sort: Sort = Sort.CLICKS,
    val stations: List<Station> = emptyList(),
    val page: CatalogPage? = null,
    val loading: Boolean = true,
    val countries: List<CountryOption> = emptyList(),
    val counts: Map<GenreKey, Int> = emptyMap(),
    val snapshotDate: String = "2026-08-26",
    val minBitrateKbps: Int? = null,
    val language: String? = null,
)

class GenresViewModel(private val graph: AppGraph) : ViewModel() {
    private val _state = MutableStateFlow(GenresUi())
    val state = _state.asStateFlow()
    private var request = 0

    init {
        viewModelScope.launch {
            val snapshot = graph.catalog.ensureSnapshot()
            val countries = graph.catalog.countries()
            _state.update { it.copy(counts = snapshot.genreCounts(), snapshotDate = snapshot.dateIso, countries = countries) }
        }
        reload(append = false)
    }

    fun setGenre(genre: GenreKey?) {
        if (_state.value.genre == genre) return
        _state.update { it.copy(genre = genre) }
        reload(false)
    }

    fun toggleGenre(genre: GenreKey) = setGenre(if (_state.value.genre == genre) null else genre)

    fun setCountry(code: String?) {
        _state.update { it.copy(country = code) }
        reload(false)
    }

    fun setSort(sort: Sort) {
        _state.update { it.copy(sort = sort) }
        reload(false)
    }

    fun setBitrate(kbps: Int?) {
        if (_state.value.minBitrateKbps == kbps) return
        _state.update { it.copy(minBitrateKbps = kbps) }
        reload(false)
    }

    fun setLanguage(code: String?) {
        if (_state.value.language == code) return
        _state.update { it.copy(language = code) }
        reload(false)
    }

    fun clear() {
        _state.update { it.copy(genre = null, country = null, sort = Sort.CLICKS, minBitrateKbps = null, language = null) }
        reload(false)
    }

    fun loadMore() {
        val page = _state.value.page ?: return
        if (page.nextOffset == null || _state.value.loading) return
        reload(true)
    }

    private fun reload(append: Boolean) {
        val mine = ++request
        val current = _state.value
        val offset = if (append) current.stations.size else 0
        viewModelScope.launch {
            val filters = StationFilters(
                countryCode = current.country,
                genre = current.genre,
                sort = current.sort,
                minBitrateKbps = current.minBitrateKbps,
                language = current.language,
            )
            if (!append) {
                val preview = graph.catalog.preview(filters, 0)
                if (mine != request) return@launch
                _state.update { it.copy(loading = true, page = preview, stations = preview.stations) }
            } else {
                _state.update { it.copy(loading = true) }
            }
            val page = graph.catalog.browse(filters, offset)
            if (mine != request) return@launch
            _state.update {
                val merged = if (append) (it.stations + page.stations).distinctBy { station -> station.id } else page.stations
                it.copy(loading = false, page = page, stations = merged)
            }
        }
    }
}

data class MapUi(
    val country: String = "BR",
    val genre: GenreKey? = null,
    val sort: Sort = Sort.CLICKS,
    val zoom: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val regions: List<MapRegion> = emptyList(),
    val stations: List<Station> = emptyList(),
    val page: CatalogPage? = null,
    val loading: Boolean = true,
    val countries: List<CountryOption> = emptyList(),
    val snapshotDate: String = "2026-08-26",
)

class MapViewModel(private val graph: AppGraph) : ViewModel() {
    private val _state = MutableStateFlow(MapUi())
    val state = _state.asStateFlow()
    private var request = 0

    init {
        viewModelScope.launch(Dispatchers.Default) {
            val text = graph.app.assets.open("map-paths.json").bufferedReader().use { it.readText() }
            val regions = parseMap(text)
            _state.update { it.copy(regions = regions) }
        }
        viewModelScope.launch {
            val snapshot = graph.catalog.ensureSnapshot()
            val countries = graph.catalog.countries()
            _state.update { it.copy(countries = countries, snapshotDate = snapshot.dateIso) }
        }
        reload()
    }

    fun selectCountry(code: String) {
        if (code.isBlank() || code == _state.value.country) return
        _state.update { it.copy(country = code) }
        reload()
    }

    fun setGenre(genre: GenreKey?) {
        _state.update { it.copy(genre = genre) }
        reload()
    }

    fun setSort(sort: Sort) {
        _state.update { it.copy(sort = sort) }
        reload()
    }

    fun zoomBy(factor: Float) {
        _state.update {
            val zoom = (it.zoom * factor).coerceIn(1f, 6f)
            if (zoom == 1f) it.copy(zoom = 1f, panX = 0f, panY = 0f) else it.copy(zoom = zoom)
        }
    }

    fun resetView() {
        _state.update { it.copy(zoom = 1f, panX = 0f, panY = 0f) }
    }

    fun pan(dx: Float, dy: Float) {
        if (_state.value.zoom <= 1f) return
        _state.update { it.copy(panX = it.panX + dx, panY = it.panY + dy) }
    }

    private fun reload() {
        val mine = ++request
        val current = _state.value
        viewModelScope.launch {
            val filters = StationFilters(countryCode = current.country, genre = current.genre, sort = current.sort)
            val preview = graph.catalog.preview(filters, 0)
            if (mine != request) return@launch
            _state.update { it.copy(loading = true, page = preview, stations = preview.stations) }
            val page = graph.catalog.browse(filters, 0)
            if (mine == request) _state.update { it.copy(loading = false, page = page, stations = page.stations) }
        }
    }
}

data class SearchUi(
    val query: String = "",
    val suggestions: Boolean = true,
    val loading: Boolean = false,
    val page: CatalogPage? = null,
    val countries: List<CountryOption> = emptyList(),
    val parsed: ParsedQuery = ParsedQuery("", null, null),
    val snapshotDate: String = "2026-08-26",
)

class SearchViewModel(private val graph: AppGraph) : ViewModel() {
    private val _state = MutableStateFlow(SearchUi())
    val state = _state.asStateFlow()
    private var job: Job? = null

    init {
        viewModelScope.launch {
            val snapshot = graph.catalog.ensureSnapshot()
            val countries = graph.catalog.countries()
            _state.update { it.copy(countries = countries, snapshotDate = snapshot.dateIso) }
            if (_state.value.query.isNotBlank()) onQuery(_state.value.query)
        }
    }

    fun onQuery(value: String) {
        _state.update { it.copy(query = value) }
        job?.cancel()
        job = viewModelScope.launch {
            delay(300)
            val current = _state.value
            val parsed = parseQuery(value, current.countries)
            val shouldSearch = value.trim().length >= 2 || parsed.genre != null || parsed.countryCode != null
            if (!shouldSearch) {
                _state.update { it.copy(suggestions = true, loading = false, page = null, parsed = parsed) }
                return@launch
            }
            val filters = StationFilters(query = parsed.name, genre = parsed.genre, countryCode = parsed.countryCode)
            val preview = graph.catalog.preview(filters, 0)
            _state.update { it.copy(loading = true, suggestions = false, parsed = parsed, page = preview) }
            val page = graph.catalog.browse(filters, 0)
            _state.update { it.copy(loading = false, page = page, parsed = parsed) }
        }
    }

    fun clear() = onQuery("")
}

class LibraryViewModel(graph: AppGraph) : ViewModel() {
    val favorites = graph.library.favorites().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val recents = graph.library.recents().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}
