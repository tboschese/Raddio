package app.raddio.ui

import androidx.compose.material3.ExperimentalMaterial3Api

import android.Manifest
import android.media.AudioManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.raddio.AppGraph
import app.raddio.R
import app.raddio.core.model.CatalogPage
import app.raddio.core.model.CountryOption
import app.raddio.core.model.GenreKey
import app.raddio.core.model.MobileData
import app.raddio.core.model.Phase
import app.raddio.core.model.Sort
import app.raddio.core.model.Station
import app.raddio.core.model.UiLang
import app.raddio.core.model.uiLabel
import app.raddio.core.util.FAVORITES_MAX_BYTES
import app.raddio.core.util.FavoritesDocument
import app.raddio.core.util.InterfaceText
import app.raddio.core.util.UiLanguage
import app.raddio.core.util.countryName
import app.raddio.core.util.decodeFavorites
import app.raddio.core.util.encodeFavorites
import app.raddio.core.util.fitTransform
import app.raddio.core.util.hitCountry
import app.raddio.core.util.normalize
import app.raddio.core.util.screenToMap
import app.raddio.playback.PlaybackHub
import app.raddio.playback.PlaybackUi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RaddioRoot(graph: AppGraph, showIntro: Boolean = false) {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route.orEmpty()
    val playback by PlaybackHub.state.collectAsState()
    val saved by graph.library.favoriteIds().collectAsState(emptySet())
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    var focused by remember { mutableStateOf<Station?>(null) }
    var about by remember { mutableStateOf(false) }
    var askedNotification by remember { mutableStateOf(false) }
    var intro by remember { mutableStateOf(showIntro) }
    var mobile by remember { mutableStateOf(MobileData.ALLOW) }
    var askMobile by remember { mutableStateOf<Pair<Station, List<Station>>?>(null) }
    val lang by graph.library.uiLang().collectAsState(UiLanguage.current())
    LaunchedEffect(graph) { graph.library.mobileData().collect { mobile = it } }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val focus = remember { FocusRequester() }

    fun askNotification() {
        if (Build.VERSION.SDK_INT < 33 || askedNotification) return
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (!granted) {
            askedNotification = true
            permission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun begin(station: Station, queue: List<Station>) {
        askNotification()
        graph.playback.play(station, queue)
    }

    fun play(station: Station, queue: List<Station>) {
        val same = playback.station?.id == station.id
        when {
            same && (playback.phase == Phase.Playing || playback.phase == Phase.Buffering || playback.phase == Phase.Connecting) ->
                graph.playback.pause()
            same && playback.phase == Phase.Error -> {
                askNotification()
                graph.playback.retry()
            }
            else -> {
                val cellular = graph.online.cellular()
                if (cellular && mobile == MobileData.WIFI_ONLY) {
                    scope.launch { snackbar.showSnackbar(InterfaceText(lang).wifiOnlySnack) }
                } else if (cellular && mobile == MobileData.ASK) {
                    askMobile = station to queue
                } else {
                    begin(station, queue)
                }
            }
        }
    }

    fun heart(station: Station) {
        val isSaved = station.id in saved
        scope.launch {
            if (isSaved) {
                graph.library.setFavorite(station, false)
                val text = InterfaceText(lang)
                val result = snackbar.showSnackbar(text.removedSaved, actionLabel = text.undo, duration = SnackbarDuration.Long)
                if (result == SnackbarResult.ActionPerformed) graph.library.setFavorite(station, true)
            } else {
                graph.library.setFavorite(station, true)
            }
        }
    }

    BackHandler(enabled = focused != null || about) {
        if (focused != null) focused = null else about = false
    }

    val selected = when {
        route.startsWith("map") -> "map"
        route.startsWith("genres") -> "genres"
        route.startsWith("favorites") -> "favorites"
        else -> if (route.startsWith("search")) "" else "discover"
    }

    CompositionLocalProvider(LocalText provides InterfaceText(lang)) {
    Column(Modifier.fillMaxSize().background(Ink).imePadding()) {
        TopBar(
            showBack = route.startsWith("search"),
            onBack = { nav.popBackStack() },
            onSearch = { nav.navigate("search") { launchSingleTop = true } },
            onAbout = { about = true },
            modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars),
        )
        NavHost(nav, startDestination = "discover", modifier = Modifier.weight(1f)) {
            composable("discover") {
                val model: DiscoverViewModel = viewModel(factory = graph.factory)
                DiscoverScreen(model, playback, saved, onOpen = { focused = it }, onPlay = ::play, onHeart = ::heart, onMap = {
                    nav.navigate("map") { popUpTo(nav.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true }
                }, onGenres = { genre ->
                    nav.navigate("genres?genre=${genre?.name.orEmpty()}") {
                        popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                })
            }
            composable("map") {
                val model: MapViewModel = viewModel(factory = graph.factory)
                MapScreen(model, playback, saved, onOpen = { focused = it }, onPlay = ::play, onHeart = ::heart)
            }
            composable(
                "genres?genre={genre}",
                arguments = listOf(navArgument("genre") { type = NavType.StringType; defaultValue = "" }),
            ) { entry ->
                val model: GenresViewModel = viewModel(factory = graph.factory)
                GenresScreen(model, entry.arguments?.getString("genre").orEmpty(), playback, saved, onOpen = { focused = it }, onPlay = ::play, onHeart = ::heart)
            }
            composable("favorites") {
                val model: LibraryViewModel = viewModel(factory = graph.factory)
                LibraryScreen(
                    model,
                    playback,
                    saved,
                    mobile,
                    onOpen = { focused = it },
                    onPlay = ::play,
                    onHeart = ::heart,
                    onAbout = { about = true },
                    onMobile = { value -> scope.launch { graph.library.setMobileData(value) } },
                    onMessage = { text -> scope.launch { snackbar.showSnackbar(text) } },
                    onImport = { stations, replace -> graph.library.importFavorites(stations, replace) },
                )
            }
            composable("search") {
                val model: SearchViewModel = viewModel(factory = graph.factory)
                SearchScreen(model, playback, saved, onOpen = { focused = it }, onPlay = ::play, onHeart = ::heart)
            }
        }
        Column(Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
            if (playback.station != null && playback.phase != Phase.Idle) {
                MiniPlayer(playback, playback.station?.id in saved, onOpen = { playback.station?.let { focused = it } }, onPlay = {
                    playback.station?.let { play(it, playback.queue) }
                }, onHeart = { playback.station?.let(::heart) })
            }
            BottomNav(selected) { dest ->
                val target = if (dest == "genres") "genres?genre=" else dest
                nav.navigate(target) {
                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
        SnackbarHost(snackbar, modifier = Modifier.padding(bottom = 96.dp))
    }
    if (focused != null) {
        val station = focused!!
        ModalBottomSheet(
            onDismissRequest = { focused = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = Color(0xFF1A1B1C),
        ) {
            PlayerSheet(
                station = station,
                playback = playback,
                saved = station.id in saved,
                focus = focus,
                onPlay = { play(station, playback.queue.ifEmpty { listOf(station) }) },
                onHeart = { heart(station) },
                onClose = { focused = null },
                onNext = { graph.playback.next() },
                onRandom = { graph.playback.random() },
                onTimer = { graph.playback.setTimer(it) },
            )
        }
        LaunchedEffect(station.id) { runCatching { focus.requestFocus() } }
    }
    if (about) {
        ModalBottomSheet(onDismissRequest = { about = false }, containerColor = Color(0xFF1A1B1C)) {
            AboutSheet(
                onClose = { about = false },
                focus = focus,
                onLang = { value -> scope.launch { graph.library.setUiLang(value) } },
            )
        }
    }
    if (intro) BrandIntro(onFinished = { intro = false })
    askMobile?.let { (station, queue) ->
        val text = LocalText.current
        ChoiceDialog(
            text.mobileQuestion,
            listOf("yes" to text.continueListen, "no" to text.notNow),
            onPick = { id ->
                if (id == "yes") begin(station, queue)
                askMobile = null
            },
            onDismiss = { askMobile = null },
        )
    }
    }
}

@Composable
private fun TopBar(showBack: Boolean, onBack: () -> Unit, onSearch: () -> Unit, onAbout: () -> Unit, modifier: Modifier = Modifier) {
    val t = LocalText.current
    Row(modifier.fillMaxWidth().height(64.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (showBack) {
            IconButton(onClick = onBack, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Rounded.ArrowBack, contentDescription = t.back, tint = Cream)
            }
        }
        Icon(painterResource(R.drawable.ic_logo), contentDescription = null, tint = Color.Unspecified, modifier = Modifier.size(32.dp))
        Text("raddio", fontWeight = FontWeight.ExtraBold, fontStyle = FontStyle.Italic, fontSize = 28.sp, letterSpacing = (-1).sp)
        Text(".", color = Lime, fontWeight = FontWeight.ExtraBold, fontSize = 28.sp)
        Spacer(Modifier.weight(1f))
        IconButton(onClick = onSearch, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Search, contentDescription = t.searchStations, tint = Cream)
        }
        IconButton(onClick = onAbout, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Rounded.Info, contentDescription = t.aboutTitle, tint = Cream)
        }
    }
}

@Composable
private fun BottomNav(selected: String, onSelect: (String) -> Unit) {
    val t = LocalText.current
    val items = listOf("discover" to t.discover, "map" to t.map, "genres" to t.styles, "favorites" to t.favorites)
    Row(Modifier.fillMaxWidth().height(64.dp).background(Color(0xF2141516))) {
        items.forEach { (id, label) ->
            val on = selected == id
            val icon = when (id) {
                "map" -> Icons.Outlined.Public
                "genres" -> Icons.Outlined.GraphicEq
                "favorites" -> Icons.Outlined.FavoriteBorder
                else -> Icons.Outlined.Explore
            }
            Column(
                Modifier.weight(1f).fillMaxSize().clickable(role = Role.Tab) { onSelect(id) }.semantics { contentDescription = label },
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (on) Box(Modifier.width(20.dp).height(2.dp).background(Lime))
                Icon(icon, contentDescription = null, tint = if (on) Lime else Muted)
                Text(label, color = if (on) Lime else Muted, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun MiniPlayer(playback: PlaybackUi, saved: Boolean, onOpen: () -> Unit, onPlay: () -> Unit, onHeart: () -> Unit) {
    val t = LocalText.current
    val station = playback.station ?: return
    Row(
        Modifier.padding(horizontal = 10.dp, vertical = 6.dp).clip(RoundedCornerShape(13.dp)).background(Color(0xF2292C26)).border(1.dp, Color(0xFF545E44), RoundedCornerShape(13.dp)).clickable(onClick = onOpen).padding(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StationCover(station, Modifier.size(42.dp))
        Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
            Text(station.name, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
            val status = if (playback.phase == Phase.Playing && !playback.track.isNullOrBlank()) playback.track.orEmpty() else t.phase(playback.phase)
            Text(status, color = Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        IconButton(onClick = onHeart, modifier = Modifier.size(48.dp)) {
            Icon(if (saved) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, contentDescription = if (saved) t.removeFavorite else t.addFavorite, tint = if (saved) Lime else Cream)
        }
        IconButton(onClick = onPlay, modifier = Modifier.size(48.dp).clip(CircleShape).background(Lime)) {
            Icon(
                if (playback.phase == Phase.Playing || playback.phase == Phase.Buffering) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (playback.phase == Phase.Playing) t.pause else t.play,
                tint = Ink,
            )
        }
    }
}

@Composable
private fun DiscoverScreen(
    model: DiscoverViewModel,
    playback: PlaybackUi,
    saved: Set<String>,
    onOpen: (Station) -> Unit,
    onPlay: (Station, List<Station>) -> Unit,
    onHeart: (Station) -> Unit,
    onMap: () -> Unit,
    onGenres: (GenreKey?) -> Unit,
) {
    val t = LocalText.current
    val state by model.state.collectAsState()
    val visible = state.page?.stations?.take(CachePolicyVisible) ?: emptyList()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        Hero(state.editorial, playback, onPlay = { station -> onPlay(station, listOf(station)) }, onMap = onMap)
        Row(Modifier.padding(top = 22.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(t.exploreByStyle, fontWeight = FontWeight.Bold, fontSize = 22.sp, modifier = Modifier.weight(1f))
            Text(t.seeAll, color = Lime, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { onGenres(state.genre) }.padding(8.dp))
        }
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GenreKey.entries.forEachIndexed { index, genre ->
                GenreCard(genre, state.counts[genre], genre == state.genre, compact = true) { model.toggle(genre) }
            }
        }
        Row(Modifier.padding(top = 22.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(t.trending(state.genre?.uiLabel(t.lang)), fontWeight = FontWeight.Bold, fontSize = 22.sp, modifier = Modifier.weight(1f))
            if (state.genre != null) Text(t.clearFilter, color = Lime, modifier = Modifier.clickable { state.genre?.let(model::toggle) }.padding(8.dp))
        }
        state.page?.let { OfflineBanner(it.offline) }
        if (state.loading && visible.isEmpty()) Text(t.updatingCatalog, color = Muted)
        visible.forEachIndexed { index, station ->
            StationRow(station, true, index + 1, state.genre, playback, station.id in saved, { onOpen(station) }, { onPlay(station, visible) }, { onHeart(station) })
        }
        state.page?.let { SourceFoot(it, state.snapshotDate) }
        if (state.commercial.isNotEmpty()) {
            Text(t.commercialFree, fontWeight = FontWeight.Bold, fontSize = 22.sp, modifier = Modifier.padding(top = 22.dp))
            Text(t.commercialFreeBody, color = Muted, modifier = Modifier.padding(top = 4.dp, bottom = 10.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                state.commercial.forEach { station ->
                    Column(
                        Modifier.width(156.dp).clip(RoundedCornerShape(12.dp)).background(Panel).clickable { onPlay(station, state.commercial) }.padding(10.dp).semantics { contentDescription = t.commercialPlay(station.name) },
                    ) {
                        StationCover(station, Modifier.size(48.dp))
                        Text(station.name, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
                    }
                }
            }
        }
        if (state.page != null && visible.isEmpty() && !state.loading) {
            EmptyBlock(t.noStations, t.filterEmptyBody, t.clearFilter) { state.genre?.let(model::toggle) }
        }
        Spacer(Modifier.height(18.dp))
        Column(Modifier.clip(RoundedCornerShape(16.dp)).background(Panel).clickable(onClick = onMap).padding(16.dp).fillMaxWidth()) {
            Text(t.worldOnMap, color = Lime, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            Text(t.chooseCountry, fontWeight = FontWeight.Bold, fontSize = 20.sp, modifier = Modifier.padding(top = 6.dp))
            Text(t.mapHint, color = Muted, modifier = Modifier.padding(top = 4.dp))
        }
        Spacer(Modifier.height(24.dp))
    }
}

private const val CachePolicyVisible = 7

@Composable
private fun Hero(editorial: Station?, playback: PlaybackUi, onPlay: (Station) -> Unit, onMap: () -> Unit) {
    val t = LocalText.current
    val same = editorial != null && playback.station?.id == editorial.id
    val label = when {
        same && (playback.phase == Phase.Playing || playback.phase == Phase.Buffering) -> t.pause
        same && playback.phase == Phase.Connecting -> t.cancel
        same && playback.phase == Phase.Error -> t.tryAgain
        else -> t.playPick
    }
    Box(Modifier.fillMaxWidth().heightIn(min = 250.dp).clip(RoundedCornerShape(18.dp)).background(Purple)) {
        androidx.compose.foundation.Image(
            painterResource(R.drawable.globe),
            contentDescription = null,
            modifier = Modifier.align(Alignment.CenterEnd).width(220.dp),
            contentScale = ContentScale.Fit,
        )
        Column(Modifier.padding(20.dp).fillMaxWidth(0.62f)) {
            Text(t.pickKicker, color = PurpleInk, fontFamily = FontFamily.Monospace, fontSize = 11.sp)
            Text(t.heroLine1, color = PurpleInk, fontWeight = FontWeight.ExtraBold, fontSize = 40.sp, lineHeight = 38.sp, letterSpacing = (-1.4).sp, modifier = Modifier.padding(top = 10.dp))
            Text(t.heroLine2, color = PurpleInk, fontWeight = FontWeight.Medium, fontStyle = FontStyle.Italic, fontSize = 40.sp, lineHeight = 38.sp, letterSpacing = (-1.2).sp)
            Text(t.heroBody, color = PurpleInk, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
            Text(
                label,
                color = Color(0xFFFFF9FF),
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 16.dp).clip(CircleShape).background(Color(0xFF19151D)).clickable(enabled = editorial != null) { editorial?.let(onPlay) }.padding(horizontal = 16.dp, vertical = 10.dp).semantics { contentDescription = label },
            )
        }
        Text(
            t.map,
            color = PurpleInk,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp).clip(CircleShape).background(Color(0x66FFFFFF)).clickable(onClick = onMap).padding(horizontal = 12.dp, vertical = 8.dp).semantics { contentDescription = t.exploreMap },
        )
    }
}

@Composable
private fun GenreCard(genre: GenreKey, count: Int?, selected: Boolean, compact: Boolean, onClick: () -> Unit) {
    val t = LocalText.current
    val index = GenreKey.entries.indexOf(genre)
    val countLabel = count?.let { t.stationCount(formatCount(it, t.lang)) } ?: " "
    Column(
        Modifier
            .then(if (compact) Modifier.width(118.dp) else Modifier.fillMaxWidth())
            .height(if (compact) 88.dp else 112.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(TileColors[index])
            .border(if (selected) 2.dp else 0.dp, if (selected) Color.White else Color.Transparent, RoundedCornerShape(13.dp))
            .clickable(onClick = onClick)
            .padding(12.dp)
            .semantics {
                contentDescription = listOf(genre.uiLabel(t.lang), countLabel.trim(), if (selected) t.selected else t.notSelected)
                    .filter { it.isNotEmpty() }
                    .joinToString(", ")
            },
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(genre.uiLabel(t.lang), color = Color(0xFF161616), fontWeight = FontWeight.ExtraBold, fontSize = if (compact) 16.sp else 20.sp, lineHeight = 18.sp)
        Text(countLabel, color = Color(0xFF161616), fontFamily = FontFamily.Monospace, fontSize = 10.sp)
    }
}

@Composable
private fun MapScreen(
    model: MapViewModel,
    playback: PlaybackUi,
    saved: Set<String>,
    onOpen: (Station) -> Unit,
    onPlay: (Station, List<Station>) -> Unit,
    onHeart: (Station) -> Unit,
) {
    val t = LocalText.current
    val state by model.state.collectAsState()
    var picking by remember { mutableStateOf(false) }
    var genreMenu by remember { mutableStateOf(false) }
    val countryLabel = countryName(state.country, state.regions.firstOrNull { it.code == state.country }?.name ?: state.country, t.lang)
    Column(Modifier.fillMaxSize()) {
        MapCanvas(
            state,
            countryLabel,
            onSelect = { model.selectCountry(it) },
            onPan = model::pan,
            onZoom = model::zoomBy,
            onReset = model::resetView,
        )
        Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterButton(t.country, countryLabel) { picking = true }
            FilterButton(t.style, state.genre?.uiLabel(t.lang) ?: t.all) { genreMenu = true }
            FilterButton(t.sort, t.sortLabel(state.sort)) { model.setSort(if (state.sort == Sort.CLICKS) Sort.VOTES else if (state.sort == Sort.VOTES) Sort.NAME else Sort.CLICKS) }
        }
        state.page?.let { OfflineBanner(it.offline) }
        Text("$countryLabel", fontWeight = FontWeight.Bold, fontSize = 22.sp, modifier = Modifier.padding(horizontal = 16.dp))
        if (state.stations.isEmpty() && !state.loading) {
            EmptyBlock(t.noBroadcasters, t.countryEmptyBody, t.clearStyle) { model.setGenre(null) }
        }
        LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp), modifier = Modifier.weight(1f)) {
            itemsIndexed(state.stations, key = { _, station -> station.id }) { index, station ->
                StationRow(station, state.sort != Sort.NAME, index + 1, state.genre, playback, station.id in saved, { onOpen(station) }, { onPlay(station, state.stations) }, { onHeart(station) })
            }
            item { state.page?.let { SourceFoot(it, state.snapshotDate) } }
            item { Text(t.mapCredit, color = Muted, fontSize = 11.sp, modifier = Modifier.padding(vertical = 8.dp)) }
        }
    }
    if (picking) CountryPicker(state.countries, allowAll = false, onPick = { code -> code?.let(model::selectCountry); picking = false }, onDismiss = { picking = false })
    if (genreMenu) {
        ChoiceDialog(t.style, listOf("" to t.allStyles) + GenreKey.entries.map { it.name to it.uiLabel(t.lang) }, onPick = { id ->
            model.setGenre(id.takeIf { it.isNotBlank() }?.let { runCatching { GenreKey.valueOf(it) }.getOrNull() })
            genreMenu = false
        }, onDismiss = { genreMenu = false })
    }
}

@Composable
private fun MapCanvas(
    state: MapUi,
    countryLabel: String,
    onSelect: (String) -> Unit,
    onPan: (Float, Float) -> Unit,
    onZoom: (Float) -> Unit,
    onReset: () -> Unit,
) {
    val t = LocalText.current
    val known = remember(state.countries) { state.countries.map { it.code }.toSet() }
    BoxWithConstraints(
        Modifier.padding(horizontal = 12.dp).fillMaxWidth().height(260.dp).clip(RoundedCornerShape(16.dp)).background(Color(0xFF161B19))
            .semantics { contentDescription = t.mapDescription(countryLabel) },
    ) {
        val widthPx = constraints.maxWidth.toFloat()
        val heightPx = constraints.maxHeight.toFloat()
        val latest by rememberUpdatedState(state)
        Canvas(
            Modifier.fillMaxSize().pointerInput(state.regions) {
                awaitPointerEventScope {
                    while (true) {
                        val down = awaitPointerEvent().changes.firstOrNull { it.pressed } ?: continue
                        val start = down.position
                        var moved = false
                        var last = start
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val delta = change.position - last
                            if ((change.position - start).getDistance() > 12f) moved = true
                            if (moved) onPan(delta.x, delta.y)
                            last = change.position
                            if (!change.pressed) {
                                if (!moved) {
                                    val map = screenToMap(start.x, start.y, fitTransform(widthPx, heightPx, latest.zoom, latest.panX, latest.panY))
                                    hitCountry(state.regions, map.first, map.second)?.let(onSelect)
                                }
                                break
                            }
                        }
                    }
                }
            },
        ) {
            val transform = fitTransform(size.width, size.height, state.zoom, state.panX, state.panY)
            withTransform({
                translate(transform.originX, transform.originY)
                scale(transform.scale, transform.scale, Offset.Zero)
            }) {
                state.regions.forEach { region ->
                    val path = Path()
                    region.rings.forEach { ring ->
                        if (ring.xs.isEmpty()) return@forEach
                        path.moveTo(ring.xs[0], ring.ys[0])
                        for (i in 1 until ring.xs.size) path.lineTo(ring.xs[i], ring.ys[i])
                        path.close()
                    }
                    val color = when {
                        region.code == state.country -> Lime
                        known.isNotEmpty() && region.code !in known -> MapEmpty
                        else -> MapLand
                    }
                    drawPath(path, color)
                }
            }
        }
        Row(Modifier.align(Alignment.BottomEnd).padding(8.dp)) {
            MapButton(t.zoomOut, "–") { onZoom(0.8f) }
            MapButton(t.zoomIn, "+") { onZoom(1.25f) }
            MapButton(t.resetMap, "•") { onReset() }
        }
    }
}

@Composable
private fun MapButton(description: String, label: String, onClick: () -> Unit) {
    Box(
        Modifier.padding(2.dp).size(48.dp).clip(RoundedCornerShape(8.dp)).background(Color(0xE6101511)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Cream, modifier = Modifier.semantics { contentDescription = description })
    }
}

@Composable
private fun GenresScreen(
    model: GenresViewModel,
    initialGenre: String,
    playback: PlaybackUi,
    saved: Set<String>,
    onOpen: (Station) -> Unit,
    onPlay: (Station, List<Station>) -> Unit,
    onHeart: (Station) -> Unit,
) {
    val t = LocalText.current
    val state by model.state.collectAsState()
    LaunchedEffect(initialGenre) {
        if (initialGenre.isNotBlank()) runCatching { GenreKey.valueOf(initialGenre) }.getOrNull()?.let(model::setGenre)
    }
    var picking by remember { mutableStateOf(false) }
    var genreMenu by remember { mutableStateOf(false) }
    var qualityMenu by remember { mutableStateOf(false) }
    var languageMenu by remember { mutableStateOf(false) }
    val countryLabel = state.country?.let { code ->
        countryName(code, state.countries.firstOrNull { it.code == code }?.name.orEmpty(), t.lang)
    } ?: t.all
    val qualityLabel = when (state.minBitrateKbps) {
        null -> t.any
        else -> "${state.minBitrateKbps} kbps+"
    }
    val languageLabel = if (state.language == null) t.all else t.contentLanguage(state.language)
    val filtersActive = state.genre != null || state.country != null || state.sort != Sort.CLICKS ||
        state.minBitrateKbps != null || state.language != null
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Text(t.styles, fontWeight = FontWeight.ExtraBold, fontSize = 36.sp, letterSpacing = (-1).sp) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GenreKey.entries.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { genre ->
                            Box(Modifier.weight(1f)) {
                                GenreCard(genre, state.counts[genre], genre == state.genre, compact = false) { model.toggleGenre(genre) }
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterButton(t.style, state.genre?.uiLabel(t.lang) ?: t.all) { genreMenu = true }
                    FilterButton(t.country, countryLabel) { picking = true }
                    FilterButton(t.sort, t.sortLabel(state.sort)) { model.setSort(nextSort(state.sort)) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterButton(t.quality, qualityLabel) { qualityMenu = true }
                    FilterButton(t.language, languageLabel) { languageMenu = true }
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t.stationCount(formatCount(state.stations.size, t.lang)), color = Muted, modifier = Modifier.weight(1f))
                if (filtersActive) {
                    Text(t.clearFilters, color = Lime, modifier = Modifier.clickable(onClick = model::clear).padding(8.dp))
                }
            }
        }
        item { state.page?.let { OfflineBanner(it.offline) } }
        if (state.stations.isEmpty() && !state.loading) {
            item {
                EmptyBlock(
                    t.noneFound,
                    if (state.minBitrateKbps != null) t.bitrateMissing else t.tryAnother,
                    t.clearFilters,
                    model::clear,
                )
            }
        }
        itemsIndexed(state.stations, key = { _, station -> station.id }) { index, station ->
            StationRow(station, state.sort != Sort.NAME, index + 1, state.genre, playback, station.id in saved, { onOpen(station) }, { onPlay(station, state.stations) }, { onHeart(station) })
        }
        item {
            val page = state.page
            if (page?.nextOffset != null) {
                Text(t.showMore, modifier = Modifier.padding(vertical = 12.dp).clip(CircleShape).border(1.dp, Line, CircleShape).clickable(onClick = model::loadMore).padding(horizontal = 16.dp, vertical = 10.dp))
            }
            page?.let { SourceFoot(it, state.snapshotDate) }
        }
    }
    if (picking) CountryPicker(state.countries, allowAll = true, onPick = { model.setCountry(it); picking = false }, onDismiss = { picking = false })
    if (genreMenu) {
        ChoiceDialog(t.style, listOf("" to t.allStyles) + GenreKey.entries.map { it.name to it.uiLabel(t.lang) }, onPick = { id ->
            model.setGenre(id.takeIf { it.isNotBlank() }?.let { runCatching { GenreKey.valueOf(it) }.getOrNull() })
            genreMenu = false
        }, onDismiss = { genreMenu = false })
    }
    if (qualityMenu) {
        ChoiceDialog(
            t.quality,
            listOf("" to t.any, "64" to t.orMore64, "128" to t.orMore128, "192" to t.orMore192),
            onPick = { id ->
                model.setBitrate(id.toIntOrNull())
                qualityMenu = false
            },
            onDismiss = { qualityMenu = false },
        )
    }
    if (languageMenu) {
        ChoiceDialog(
            t.language,
            listOf("" to t.allLanguages, "pt" to t.portuguese, "en" to t.english, "es" to t.spanish),
            onPick = { id ->
                model.setLanguage(id.takeIf { it.isNotBlank() })
                languageMenu = false
            },
            onDismiss = { languageMenu = false },
        )
    }
}

@Composable
private fun SearchScreen(
    model: SearchViewModel,
    playback: PlaybackUi,
    saved: Set<String>,
    onOpen: (Station) -> Unit,
    onPlay: (Station, List<Station>) -> Unit,
    onHeart: (Station) -> Unit,
) {
    val t = LocalText.current
    val state by model.state.collectAsState()
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Panel).border(1.dp, Line, RoundedCornerShape(12.dp)).padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = Lime)
            BasicTextField(
                value = state.query,
                onValueChange = model::onQuery,
                textStyle = TextStyle(color = Cream, fontSize = 16.sp),
                modifier = Modifier.weight(1f).padding(12.dp).semantics { contentDescription = t.searchField },
                decorationBox = { inner ->
                    if (state.query.isEmpty()) Text(t.searchHint, color = Muted)
                    inner()
                },
            )
            if (state.query.isNotEmpty()) {
                IconButton(onClick = model::clear, modifier = Modifier.size(48.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = t.clearSearch, tint = Cream)
                }
            }
        }
        when {
            state.suggestions -> {
                Text(t.styles, color = Muted, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GenreKey.entries.forEach { genre ->
                        val label = genre.uiLabel(t.lang)
                        Text(label, modifier = Modifier.clip(CircleShape).border(1.dp, Line, CircleShape).clickable { model.onQuery(label) }.padding(horizontal = 12.dp, vertical = 8.dp))
                    }
                }
                Text(t.countries, color = Muted, modifier = Modifier.padding(top = 16.dp, bottom = 8.dp))
                Column {
                    listOf("BR", "PT", "US", "JP", "FR", "DE", "GB").forEach { code ->
                        val name = countryName(code, state.countries.firstOrNull { it.code == code }?.name.orEmpty(), t.lang)
                        Text(name, modifier = Modifier.fillMaxWidth().clickable { model.onQuery(name) }.padding(vertical = 10.dp))
                    }
                }
            }
            state.loading -> Text(t.searching, color = Muted, modifier = Modifier.padding(top = 16.dp))
            state.page != null && state.page?.stations.isNullOrEmpty() -> EmptyBlock(
                if (state.page?.failed == true) t.couldNotRefresh else t.noneFound,
                t.tryName,
                t.clear,
                model::clear,
            )
            else -> {
                state.page?.let { OfflineBanner(it.offline) }
                LazyColumn(modifier = Modifier.weight(1f)) {
                    val stations = state.page?.stations.orEmpty()
                    itemsIndexed(stations, key = { _, station -> station.id }) { _, station ->
                        StationRow(station, false, 0, state.parsed.genre, playback, station.id in saved, { onOpen(station) }, { onPlay(station, stations) }, { onHeart(station) })
                    }
                    item { state.page?.let { SourceFoot(it, state.snapshotDate) } }
                }
            }
        }
    }
}

@Composable
private fun LibraryScreen(
    model: LibraryViewModel,
    playback: PlaybackUi,
    saved: Set<String>,
    mobile: MobileData,
    onOpen: (Station) -> Unit,
    onPlay: (Station, List<Station>) -> Unit,
    onHeart: (Station) -> Unit,
    onAbout: () -> Unit,
    onMobile: (MobileData) -> Unit,
    onMessage: (String) -> Unit,
    onImport: suspend (List<Station>, Boolean) -> Int,
) {
    val t = LocalText.current
    val favorites by model.favorites.collectAsState()
    val recents by model.recents.collectAsState()
    var tab by remember { mutableStateOf("saved") }
    var mobileMenu by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<List<Station>?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentFavorites by rememberUpdatedState(favorites)
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val payload = encodeFavorites(currentFavorites).toByteArray(Charsets.UTF_8)
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching { context.contentResolver.openOutputStream(uri)?.use { stream -> stream.write(payload) } }.isSuccess
            }
            onMessage(if (ok) t.exported else t.couldNotSave)
        }
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val document = withContext(Dispatchers.IO) {
                val bytes = readLimited(context, uri)
                when {
                    bytes == null -> FavoritesDocument.Rejected(t.couldNotRead)
                    bytes.size > FAVORITES_MAX_BYTES -> FavoritesDocument.Rejected(t.fileTooBig)
                    else -> decodeFavorites(bytes, t.lang)
                }
            }
            when (document) {
                is FavoritesDocument.Rejected -> onMessage(document.message)
                is FavoritesDocument.Ready -> pending = document.stations
            }
        }
    }
    val rows = if (tab == "saved") favorites else recents
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Text(t.favorites, fontWeight = FontWeight.ExtraBold, fontSize = 36.sp)
        Row(Modifier.padding(vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TabChip(t.saved, tab == "saved") { tab = "saved" }
            TabChip(t.recent, tab == "recent") { tab = "recent" }
        }
        if (rows.isEmpty()) {
            EmptyBlock(
                if (tab == "saved") t.noSaved else t.nothingYet,
                if (tab == "saved") t.savedBody else t.recentBody,
            )
        } else {
            LazyColumn(modifier = Modifier.weight(1f)) {
                itemsIndexed(rows, key = { _, station -> station.id }) { _, station ->
                    StationRow(station, false, 0, null, playback, station.id in saved, { onOpen(station) }, { onPlay(station, rows) }, { onHeart(station) })
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(
                t.export,
                color = Lime,
                modifier = Modifier.clickable {
                    if (favorites.isEmpty()) onMessage(t.nothingToExport)
                    else exportLauncher.launch("raddio-favoritas.json")
                }.padding(vertical = 8.dp).semantics { contentDescription = t.exportFavorites },
            )
            Text(
                t.import,
                color = Lime,
                modifier = Modifier.clickable { importLauncher.launch(arrayOf("application/json", "text/*")) }.padding(vertical = 8.dp).semantics { contentDescription = t.importFavorites },
            )
        }
        Text(t.mobile(mobile), color = Cream, modifier = Modifier.clickable { mobileMenu = true }.padding(vertical = 8.dp).semantics { contentDescription = t.mobileSummary(t.mobile(mobile)) })
        Text(t.aboutTitle, color = Lime, modifier = Modifier.clickable(onClick = onAbout).padding(vertical = 8.dp))
    }
    pending?.let { stations ->
        ChoiceDialog(
            t.importTitle(stations.size),
            listOf("merge" to t.mergeSaved, "replace" to t.replaceSaved),
            onPick = { id ->
                val replace = id == "replace"
                pending = null
                scope.launch {
                    val count = onImport(stations, replace)
                    onMessage(t.importDone(replace, count))
                }
            },
            onDismiss = { pending = null },
        )
    }
    if (mobileMenu) {
        ChoiceDialog(
            t.mobileData,
            MobileData.entries.map { it.name to t.mobile(it) },
            onPick = { id ->
                runCatching { MobileData.valueOf(id) }.getOrNull()?.let(onMobile)
                mobileMenu = false
            },
            onDismiss = { mobileMenu = false },
        )
    }
}

@Composable
private fun TabChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        color = if (selected) Ink else Cream,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.clip(CircleShape).background(if (selected) Lime else Panel).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp).semantics { contentDescription = label },
    )
}

@Composable
private fun PlayerSheet(
    station: Station,
    playback: PlaybackUi,
    saved: Boolean,
    focus: FocusRequester,
    onPlay: () -> Unit,
    onHeart: () -> Unit,
    onClose: () -> Unit,
    onNext: () -> Unit,
    onRandom: () -> Unit,
    onTimer: (Int?) -> Unit,
) {
    val t = LocalText.current
    val context = LocalContext.current
    val audio = remember { context.getSystemService(AudioManager::class.java) }
    var volume by remember { mutableStateOf(audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)) }
    val active = playback.station?.id == station.id
    val phase = if (active) playback.phase else Phase.Idle
    var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(playback.timerDeadlineElapsed) {
        while (playback.timerDeadlineElapsed != null) {
            now = SystemClock.elapsedRealtime()
            kotlinx.coroutines.delay(1_000)
        }
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.phase(phase), modifier = Modifier.weight(1f).focusRequester(focus), color = Muted, fontFamily = FontFamily.Monospace)
            IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, contentDescription = t.close, tint = Cream) }
        }
        Box(Modifier.padding(vertical = 12.dp).size(160.dp).align(Alignment.CenterHorizontally)) { StationCover(station, Modifier.fillMaxSize()) }
        Text(station.name, fontWeight = FontWeight.Bold, fontSize = 26.sp)
        Text(station.subtitle(station.genreKeys.firstOrNull(), countryName(station.countryCode, lang = t.lang), t.lang), color = Muted)
        if (active && (phase == Phase.Playing || phase == Phase.Buffering) && !playback.track.isNullOrBlank()) {
            Text(playback.track.orEmpty(), color = Lime, modifier = Modifier.padding(top = 6.dp))
        }
        if (active && playback.phase == Phase.Error) Text(playback.error ?: t.playbackFailed, color = Color(0xFFFFB4A8), modifier = Modifier.padding(top = 8.dp))
        val playingElsewhere = playback.station
        if (!active && playingElsewhere != null) Text(t.playingElsewhere(playingElsewhere.name), color = Lime, modifier = Modifier.padding(top = 8.dp))
        Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onRandom, modifier = Modifier.size(48.dp)) { Icon(Icons.Rounded.Shuffle, contentDescription = t.shuffle, tint = Cream) }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onPlay, modifier = Modifier.size(64.dp).clip(CircleShape).background(Lime)) {
                Icon(if (phase == Phase.Playing || phase == Phase.Buffering) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = if (phase == Phase.Playing) t.pauseNamed(station.name) else t.playNamed(station.name), tint = Ink)
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onNext, modifier = Modifier.size(48.dp)) { Icon(Icons.Rounded.SkipNext, contentDescription = t.next, tint = Cream) }
            IconButton(onClick = onHeart, modifier = Modifier.size(48.dp)) {
                Icon(if (saved) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder, contentDescription = if (saved) t.removeFavorite else t.addFavorite, tint = if (saved) Lime else Cream)
            }
        }
        Text(t.mediaVolume, color = Muted, modifier = Modifier.padding(top = 8.dp))
        Slider(value = volume, onValueChange = { fraction ->
            volume = fraction
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, (fraction * max).roundToInt().coerceIn(0, max), 0)
        })
        val remain = playback.timerDeadlineElapsed?.let { (it - now).coerceAtLeast(0) }
        Text(t.timer(remain), color = Muted)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(null to t.timerOff, 5 to "5", 15 to "15", 30 to "30", 45 to "45", 60 to "60").forEach { (minutes, label) ->
                val on = playback.timerMinutes == minutes
                Text(label, color = if (on) Ink else Cream, modifier = Modifier.clip(CircleShape).background(if (on) Lime else Panel).clickable { onTimer(minutes) }.padding(horizontal = 12.dp, vertical = 8.dp))
            }
        }
        val tech = listOfNotNull(station.codec?.uppercase(), station.bitrateKbps?.let { "$it kbps" }).joinToString(" · ")
        if (tech.isNotBlank()) Text(tech, color = Muted, fontFamily = FontFamily.Monospace, modifier = Modifier.padding(top = 8.dp))
        playback.hint?.let { Text(it, color = Muted, modifier = Modifier.padding(top = 6.dp)) }
    }
}

@Composable
private fun AboutSheet(onClose: () -> Unit, focus: FocusRequester, onLang: (UiLang) -> Unit) {
    val t = LocalText.current
    Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp).padding(bottom = 28.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(t.aboutTitle, fontWeight = FontWeight.Bold, fontSize = 24.sp, modifier = Modifier.weight(1f).focusRequester(focus))
            IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, contentDescription = t.close, tint = Cream) }
        }
        Text(t.interfaceLanguage, color = Muted, modifier = Modifier.padding(top = 16.dp))
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(UiLang.PT to "Português", UiLang.EN to "English").forEach { (option, label) ->
                val on = t.lang == option
                Text(
                    label,
                    color = if (on) Ink else Cream,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(if (on) Lime else Panel)
                        .clickable { onLang(option) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .semantics { contentDescription = "${t.interfaceLanguage}: $label" },
                )
            }
        }
        Text(t.aboutBody, color = Muted, modifier = Modifier.padding(top = 16.dp))
        Text(t.aboutCatalog, color = Muted, modifier = Modifier.padding(top = 10.dp))
        Text(t.aboutPrivacy, color = Muted, modifier = Modifier.padding(top = 10.dp))
        Text(t.aboutMap, color = Muted, modifier = Modifier.padding(top = 10.dp))
    }
}

@Composable
private fun CountryPicker(countries: List<CountryOption>, allowAll: Boolean, onPick: (String?) -> Unit, onDismiss: () -> Unit) {
    val t = LocalText.current
    var query by remember { mutableStateOf("") }
    val needle = normalize(query)
    val filtered = countries.map { country -> country to countryName(country.code, country.name, t.lang) }
        .filter { (country, name) ->
            needle.isEmpty() || needle in normalize(name) || needle in normalize(country.name) || country.code.contains(query.trim(), ignoreCase = true)
        }
        .sortedBy { (_, name) -> name }
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Column(Modifier.clip(RoundedCornerShape(16.dp)).background(Panel).padding(16.dp).heightIn(max = 520.dp)) {
            Text(t.chooseCountryTitle, fontWeight = FontWeight.Bold, fontSize = 20.sp)
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                textStyle = TextStyle(color = Cream),
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).semantics { contentDescription = t.searchCountry },
                decorationBox = { inner ->
                    Box(Modifier.fillMaxWidth().border(1.dp, Line, RoundedCornerShape(10.dp)).padding(12.dp)) {
                        if (query.isEmpty()) Text(t.countryNameHint, color = Muted)
                        inner()
                    }
                },
            )
            LazyColumn(Modifier.height(360.dp)) {
                if (allowAll) item { Text(t.allCountries, modifier = Modifier.fillMaxWidth().clickable { onPick(null) }.padding(vertical = 10.dp)) }
                itemsIndexed(filtered, key = { _, row -> row.first.code }) { _, row ->
                    val (country, name) = row
                    Text("$name${country.count?.let { " · $it" } ?: ""}", modifier = Modifier.fillMaxWidth().clickable { onPick(country.code) }.padding(vertical = 10.dp))
                }
            }
        }
    }
}

private fun readLimited(context: android.content.Context, uri: android.net.Uri): ByteArray? {
    return runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(8192)
            var total = 0
            while (true) {
                val read = input.read(chunk)
                if (read < 0) break
                total += read
                if (total > FAVORITES_MAX_BYTES) return ByteArray(FAVORITES_MAX_BYTES + 1)
                out.write(chunk, 0, read)
            }
            out.toByteArray()
        }
    }.getOrNull()
}

private fun nextSort(sort: Sort) = when (sort) {
    Sort.CLICKS -> Sort.VOTES
    Sort.VOTES -> Sort.NAME
    Sort.NAME -> Sort.CLICKS
}
