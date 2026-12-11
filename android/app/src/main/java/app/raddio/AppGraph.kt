package app.raddio

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import app.raddio.core.database.RaddioDatabase
import app.raddio.data.catalog.RoomCatalogStore
import app.raddio.core.model.Phase
import app.raddio.core.network.OkHttpTransport
import app.raddio.core.network.RadioBrowserClient
import app.raddio.core.network.raddioHttpClient
import app.raddio.data.catalog.CatalogRepository
import app.raddio.data.catalog.OnlineCheck
import app.raddio.data.catalog.SnapshotCatalog
import app.raddio.data.library.LibraryRepository
import app.raddio.core.util.UiLanguage
import app.raddio.playback.PlaybackHub
import app.raddio.playback.PlaybackStarter
import app.raddio.ui.AppFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class RaddioApp : Application() {
    lateinit var graph: AppGraph
        private set

    override fun onCreate() {
        super.onCreate()
        graph = AppGraph(this)
    }
}

class AndroidOnline(private val context: Context) : OnlineCheck {
    override fun online(): Boolean {
        val capabilities = capabilities() ?: return true
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    fun cellular(): Boolean {
        val capabilities = capabilities() ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) &&
            !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    private fun capabilities(): NetworkCapabilities? {
        val manager = context.getSystemService(ConnectivityManager::class.java) ?: return null
        val network = manager.activeNetwork ?: return null
        return manager.getNetworkCapabilities(network)
    }
}

class AppGraph(val app: Application) {
    val userAgent = "Raddio/${BuildConfig.VERSION_NAME}"
    val http = raddioHttpClient(userAgent)
    val api = RadioBrowserClient(OkHttpTransport(http))
    val database = RaddioDatabase.open(app)
    val store = RoomCatalogStore(database.dao())
    val online = AndroidOnline(app)
    val catalog = CatalogRepository(api, store, { SnapshotCatalog.load(app) }, online)
    val library = LibraryRepository(app, store)
    val playback = PlaybackStarter(app)
    val factory = AppFactory(this)

    init {
        CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            library.uiLang().collect { UiLanguage.update(it) }
        }
        CoroutineScope(SupervisorJob() + Dispatchers.Main).launch {
            val last = runCatching { library.lastStation() }.getOrNull() ?: return@launch
            PlaybackHub.state.update { current ->
                if (current.station == null && current.phase == Phase.Idle) {
                    current.copy(station = last, phase = Phase.Paused)
                } else current
            }
        }
    }
}
