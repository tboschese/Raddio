package app.raddio.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import app.raddio.RaddioApp
import app.raddio.core.model.Phase
import app.raddio.core.model.Station
import app.raddio.core.model.UiLang
import app.raddio.core.util.CachePolicy
import app.raddio.core.util.PlayEvent
import app.raddio.core.util.SleepTimer
import app.raddio.core.util.StreamFailure
import app.raddio.core.util.Tagged
import app.raddio.core.util.applyPlay
import app.raddio.core.util.countryName
import app.raddio.core.util.failureMessage
import app.raddio.core.util.reduce
import app.raddio.core.util.InterfaceText
import app.raddio.core.util.UiLanguage
import app.raddio.core.util.trackCredit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.net.SocketTimeoutException
import java.net.UnknownHostException

data class PlaybackUi(
    val station: Station? = null,
    val phase: Phase = Phase.Idle,
    val error: String? = null,
    val queue: List<Station> = emptyList(),
    val timerMinutes: Int? = null,
    val timerDeadlineElapsed: Long? = null,
    val hint: String? = null,
    val track: String? = null,
)

interface PlaybackCommands {
    fun play(station: Station, queue: List<Station>)
    fun pause()
    fun retry()
    fun next()
    fun random()
    fun setTimer(minutes: Int?)
}

object PlaybackHub {
    val state = MutableStateFlow(PlaybackUi())
    private val pending = ArrayDeque<(PlaybackCommands) -> Unit>()
    private var commands: PlaybackCommands? = null

    fun enqueue(block: (PlaybackCommands) -> Unit) {
        val current = commands
        if (current != null) block(current) else pending.addLast(block)
    }

    fun attach(commands: PlaybackCommands) {
        this.commands = commands
        while (pending.isNotEmpty()) pending.removeFirst().invoke(commands)
    }

    fun detach(commands: PlaybackCommands) {
        if (this.commands === commands) this.commands = null
    }
}

class PlaybackStarter(private val app: android.content.Context) {
    private fun ensure() {
        ContextCompat.startForegroundService(app, Intent(app, RadioPlaybackService::class.java))
    }

    fun play(station: Station, queue: List<Station>) {
        ensure()
        PlaybackHub.enqueue { it.play(station, queue) }
    }

    fun pause() {
        PlaybackHub.enqueue { it.pause() }
    }

    fun retry() {
        ensure()
        PlaybackHub.enqueue { it.retry() }
    }

    fun next() {
        ensure()
        PlaybackHub.enqueue { it.next() }
    }

    fun random() {
        ensure()
        PlaybackHub.enqueue { it.random() }
    }

    fun setTimer(minutes: Int?) {
        val current = PlaybackHub.state.value
        if (current.phase == Phase.Idle && current.station == null) return
        ensure()
        PlaybackHub.enqueue { it.setTimer(minutes) }
    }
}

class RadioPlaybackService : MediaSessionService(), PlaybackCommands {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var mediaSession: MediaSession? = null
    private var player: ExoPlayer? = null
    private var machine = app.raddio.core.util.Machine()
    private var current: Station? = null
    private var queue: List<Station> = emptyList()
    private var failure: StreamFailure? = null
    private var hintKind: HintKind? = null
    private var track: String? = null
    private var plantedTitle: String? = null
    private var plantedArtist: String? = null
    private var timerMinutes: Int? = null
    private var suppress = false
    private var starting = false
    private var timeoutJob: Job? = null
    private var timerJob: Job? = null
    private val counted = HashSet<Long>()
    private val sleep = SleepTimer({ SystemClock.elapsedRealtime() }) { pause(fromTimer = true) }

    override fun onCreate() {
        super.onCreate()
        createChannel()
        val graph = (application as RaddioApp).graph
        val dataSource = OkHttpDataSource.Factory(graph.http).setUserAgent(graph.userAgent)
        val exo = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(this).setDataSourceFactory(dataSource))
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .build()
        exo.addListener(listener)
        player = exo
        mediaSession = MediaSession.Builder(this, exo).build()
        PlaybackHub.attach(this)
        scope.launch {
            graph.library.uiLang().collect { lang ->
                UiLanguage.update(lang)
                createChannel()
                if (current != null) {
                    plantedArtist = current?.let { station ->
                        station.subtitle(station.genreKeys.firstOrNull(), countryName(station.countryCode, lang = lang), lang)
                    }
                    publish()
                }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val result = super.onStartCommand(intent, flags, startId)
        // Media3 only promotes the service once the player leaves idle. A station
        // change stops the player first, and the system still expects startForeground
        // within a few seconds of startForegroundService.
        holdForeground(current?.name)
        return result
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        pause()
        stopSelf()
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        timeoutJob?.cancel()
        timerJob?.cancel()
        PlaybackHub.detach(this)
        mediaSession?.release()
        mediaSession = null
        player?.release()
        player = null
        scope.cancel()
        super.onDestroy()
    }

    override fun play(station: Station, queue: List<Station>) {
        if (starting) return
        val exo = player ?: return
        starting = true
        machine = reduce(machine, PlayEvent.Play(station.id))
        val token = machine.requestId
        current = station
        this.queue = if (queue.any { it.id == station.id }) queue else listOf(station) + queue
        failure = null
        hintKind = null
        track = null
        val lang = UiLanguage.current()
        plantedTitle = station.name
        plantedArtist = station.subtitle(station.genreKeys.firstOrNull(), countryName(station.countryCode, lang = lang), lang)
        publish()
        holdForeground(station.name)
        val url = station.playableUrl()
        if (url == null) {
            starting = false
            fail(token, StreamFailure.BAD_URL)
            return
        }
        suppress = true
        exo.stop()
        exo.clearMediaItems()
        suppress = false
        exo.setMediaItem(
            MediaItem.Builder()
                .setMediaId(station.id)
                .setUri(url)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(plantedTitle)
                        .setArtist(plantedArtist)
                        .setIsBrowsable(false)
                        .setIsPlayable(true)
                        .build(),
                )
                .build(),
        )
        exo.prepare()
        exo.play()
        arm(token)
        starting = false
    }

    override fun pause() {
        pause(fromTimer = false)
    }

    private fun pause(fromTimer: Boolean) {
        if (fromTimer) {
            timerMinutes = null
            timerJob?.cancel()
        }
        machine = applyPlay(machine, Tagged(null, PlayEvent.Pause))
        timeoutJob?.cancel()
        val exo = player
        suppress = true
        exo?.pause()
        exo?.stop()
        exo?.clearMediaItems()
        suppress = false
        publish()
    }

    override fun retry() {
        val station = current ?: return
        play(station, queue)
    }

    override fun next() {
        val station = current
        if (station == null || queue.size < 2) {
            hintKind = HintKind.QUEUE
            publish()
            return
        }
        val index = queue.indexOfFirst { it.id == station.id }
        val nextStation = queue[(if (index < 0) 0 else index + 1) % queue.size]
        play(nextStation, queue)
    }

    override fun random() {
        val station = current
        val pool = queue.filter { it.id != station?.id && it.playableUrl() != null }
        if (queue.size >= 2 && pool.isNotEmpty()) {
            play(pool.random(), queue)
            return
        }
        scope.launch {
            val pick = (application as RaddioApp).graph.catalog.randomStation(station?.id)
            if (pick != null) play(pick, listOfNotNull(station, pick))
            else {
                hintKind = HintKind.CATALOG
                publish()
            }
        }
    }

    override fun setTimer(minutes: Int?) {
        timerJob?.cancel()
        timerMinutes = minutes
        sleep.setMinutes(minutes)
        publish()
        val deadline = sleep.deadline ?: return
        timerJob = scope.launch {
            while (isActive) {
                val remaining = deadline - SystemClock.elapsedRealtime()
                if (remaining <= 0L) {
                    sleep.tick()
                    break
                }
                delay(remaining.coerceAtMost(1_000L))
                sleep.tick()
                publish()
            }
        }
    }

    private fun ready(token: Long) {
        if (token != machine.requestId || machine.phase == Phase.Playing) return
        machine = applyPlay(machine, Tagged(token, PlayEvent.Ready))
        timeoutJob?.cancel()
        publish()
        if (!counted.add(token)) return
        val station = current ?: return
        val graph = (application as RaddioApp).graph
        scope.launch(Dispatchers.IO) {
            runCatching { graph.library.markPlayed(station) }
            runCatching { graph.api.click(station.id) }
        }
    }

    private fun fail(token: Long, failure: StreamFailure) {
        if (token != machine.requestId) return
        machine = applyPlay(machine, Tagged(token, PlayEvent.Fail))
        timeoutJob?.cancel()
        suppress = true
        player?.stop()
        player?.clearMediaItems()
        suppress = false
        this.failure = failure
        publish()
    }

    private fun arm(token: Long) {
        timeoutJob?.cancel()
        timeoutJob = scope.launch {
            delay(CachePolicy.CONNECT_TIMEOUT_MS)
            if (token == machine.requestId && (machine.phase == Phase.Connecting || machine.phase == Phase.Buffering)) {
                fail(token, StreamFailure.TIMEOUT)
            }
        }
    }

    private fun publish() {
        val lang = UiLanguage.current()
        val text = InterfaceText(lang)
        PlaybackHub.state.value = PlaybackUi(
            station = current,
            phase = machine.phase,
            error = if (machine.phase == Phase.Error) failure?.let { failureMessage(it, lang) } else null,
            queue = queue,
            timerMinutes = timerMinutes,
            timerDeadlineElapsed = sleep.deadline,
            hint = when (hintKind) {
                HintKind.QUEUE -> text.noOtherInSelection
                HintKind.CATALOG -> text.noOtherToPlay
                null -> null
            },
            track = track,
        )
    }

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (suppress || starting) return
            if (isPlaying) ready(machine.requestId)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (suppress || starting) return
            if (playbackState == Player.STATE_BUFFERING &&
                (machine.phase == Phase.Connecting || machine.phase == Phase.Playing)
            ) {
                machine = applyPlay(machine, Tagged(machine.requestId, PlayEvent.Buffering))
                arm(machine.requestId)
                publish()
            }
            if (playbackState == Player.STATE_READY && player?.isPlaying == true) ready(machine.requestId)
        }

        override fun onPlayerError(error: PlaybackException) {
            if (suppress || starting) return
            fail(machine.requestId, mapFailure(error))
        }

        override fun onMediaMetadataChanged(metadata: MediaMetadata) {
            if (suppress || starting) return
            val station = current ?: return
            val title = metadata.title?.toString()
            val artist = metadata.artist?.toString()
            if (title == plantedTitle && artist == plantedArtist) return
            val credit = trackCredit(
                artist = artist.takeUnless { it == plantedArtist },
                title = title.takeUnless { it == plantedTitle },
                stationName = station.name,
            ) ?: return
            if (credit.line == track) return
            track = credit.line
            publish()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (suppress || starting) return
            val lost = reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS ||
                reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY
            if (!playWhenReady && lost) {
                machine = applyPlay(machine, Tagged(null, PlayEvent.FocusLost))
                timeoutJob?.cancel()
                suppress = true
                player?.stop()
                player?.clearMediaItems()
                suppress = false
                publish()
            } else if (!playWhenReady &&
                reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST &&
                machine.phase != Phase.Paused && machine.phase != Phase.Idle && machine.phase != Phase.Error
            ) {
                pause()
            } else if (playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST && machine.phase == Phase.Paused) {
                current?.let { play(it, queue) }
            }
        }
    }

    private fun holdForeground(title: String?) {
        val notification = Notification.Builder(this, "default_channel_id")
            .setSmallIcon(app.raddio.R.drawable.ic_stat)
            .setContentTitle(title ?: "Raddio")
            .setContentText(InterfaceText(UiLanguage.current()).connecting)
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_TRANSPORT)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1001, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(1001, notification)
        }
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT < 26) return
        val manager = getSystemService(NotificationManager::class.java)
        val text = InterfaceText(UiLanguage.current())
        val channel = NotificationChannel("default_channel_id", text.playbackChannel, NotificationManager.IMPORTANCE_LOW)
        channel.description = text.playbackChannelBody
        manager.createNotificationChannel(channel)
    }
}

private enum class HintKind { QUEUE, CATALOG }

private fun mapFailure(error: PlaybackException): StreamFailure = when (error.errorCode) {
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
    PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
    -> StreamFailure.NETWORK
    PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
    PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
    -> StreamFailure.OFF_AIR
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
    PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
    PlaybackException.ERROR_CODE_DECODING_FAILED,
    PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
    PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
    -> StreamFailure.UNSUPPORTED
    PlaybackException.ERROR_CODE_TIMEOUT -> StreamFailure.TIMEOUT
    else -> when (error.cause) {
        is UnknownHostException, is SocketTimeoutException -> StreamFailure.NETWORK
        else -> StreamFailure.GENERIC
    }
}

fun phaseLabel(phase: Phase, lang: UiLang = UiLang.PT): String = InterfaceText(lang).phase(phase)
