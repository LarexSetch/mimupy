package com.mimupy.player.playback

import android.content.ComponentName
import android.content.Context
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.mimupy.player.data.ArtworkProvider
import com.mimupy.player.data.ArtworkRepository
import com.mimupy.player.data.Track
import com.mimupy.player.data.TrackSource
import com.mimupy.player.data.buildTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

data class PlaybackState(
    val connected: Boolean = false,
    val currentTrack: Track? = null,
    val playWhenReady: Boolean = false,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val error: String? = null,
) {
    val isActive: Boolean get() = playWhenReady || isPlaying
    val progress: Float
        get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f) else 0f
}

/**
 * UI-side proxy for the MediaSessionService. It owns a MediaController, mirrors the player
 * state into a StateFlow and never touches audio directly.
 */
class PlayerConnection(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val trackLookup = ConcurrentHashMap<String, Track>()
    private val pendingActions = mutableListOf<(MediaController) -> Unit>()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var tickerJob: Job? = null

    private val _state = MutableStateFlow(PlaybackState())
    val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val listener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) = syncState()

        override fun onPlaybackStateChanged(playbackState: Int) = syncState()

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = syncState()

        override fun onTimelineChanged(timeline: Timeline, reason: Int) = syncState()

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = syncState()

        override fun onRepeatModeChanged(repeatMode: Int) = syncState()

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int,
        ) = syncState()

        override fun onPlayerError(error: PlaybackException) {
            _state.update { it.copy(error = friendlyError(error)) }
            syncState()
        }
    }

    fun connect() {
        if (controller != null || controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, PlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener({
            try {
                val connected = future.get()
                controller = connected
                connected.addListener(listener)
                _state.update { it.copy(connected = true) }
                syncState()
                val actions = pendingActions.toList()
                pendingActions.clear()
                actions.forEach { it(connected) }
            } catch (error: Exception) {
                controllerFuture = null
                controller = null
                _state.update {
                    it.copy(connected = false, error = "Не удалось подключиться к плееру")
                }
            }
        }, MoreExecutors.directExecutor())
    }

    fun release() {
        tickerJob?.cancel()
        tickerJob = null
        pendingActions.clear()
        controllerFuture?.let { runCatching { MediaController.releaseFuture(it) } }
        controllerFuture = null
        controller = null
        scope.cancel()
    }

    private fun withController(action: (MediaController) -> Unit) {
        val current = controller
        if (current != null) {
            action(current)
        } else {
            pendingActions += action
            controllerFuture?.let { future ->
                if (future.isDone && controller == null) {
                    controllerFuture = null
                }
            }
            connect()
        }
    }

    fun playQueue(tracks: List<Track>, startIndex: Int, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        val index = startIndex.coerceIn(tracks.indices)
        tracks.forEach { trackLookup[it.id] = it }
        val items = tracks.map { it.toMediaItem(context) }
        _state.update { it.copy(error = null) }
        withController { controller ->
            controller.setMediaItems(items, index, 0L)
            controller.shuffleModeEnabled = shuffle
            controller.prepare()
            controller.play()
        }
    }

    fun togglePlayPause() {
        withController { controller ->
            _state.update { it.copy(error = null) }
            if (controller.playWhenReady) {
                controller.pause()
            } else {
                if (controller.playbackState == Player.STATE_ENDED) {
                    controller.seekTo(0, 0L)
                    controller.prepare()
                } else if (controller.playbackState == Player.STATE_IDLE) {
                    controller.prepare()
                }
                controller.play()
            }
        }
    }

    fun next() {
        withController { controller ->
            if (controller.hasNextMediaItem()) controller.seekToNextMediaItem()
        }
    }

    fun previous() {
        withController { controller -> controller.seekToPrevious() }
    }

    fun seekTo(positionMs: Long) {
        withController { controller ->
            val duration = _state.value.durationMs
            val target = positionMs.coerceAtLeast(0L).let { if (duration > 0L) it.coerceAtMost(duration) else it }
            controller.seekTo(target)
            _state.update { it.copy(positionMs = target) }
        }
    }

    fun playQueueIndex(index: Int) {
        withController { controller ->
            if (index in 0 until controller.mediaItemCount) {
                controller.seekTo(index, 0L)
                controller.prepare()
                controller.play()
            }
        }
    }

    fun toggleShuffle() {
        withController { controller -> controller.shuffleModeEnabled = !controller.shuffleModeEnabled }
    }

    fun cycleRepeatMode() {
        withController { controller ->
            controller.repeatMode = when (controller.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }

    fun clearError() {
        _state.update { it.copy(error = null) }
    }

    private fun syncState() {
        val current = controller ?: return
        val itemCount = current.mediaItemCount
        val queue = if (itemCount > 0) {
            (0 until itemCount).map { index ->
                val item = current.getMediaItemAt(index)
                trackLookup[item.mediaId] ?: item.toFallbackTrack()
            }
        } else {
            emptyList()
        }
        val currentTrack = current.currentMediaItem?.let { item ->
            trackLookup[item.mediaId] ?: item.toFallbackTrack()
        }?.takeIf { itemCount > 0 }
        val rawDuration = current.duration
        val durationMs = if (rawDuration != C.TIME_UNSET && rawDuration > 0L) {
            rawDuration
        } else {
            currentTrack?.durationMs ?: 0L
        }
        val positionMs = current.currentPosition.coerceAtLeast(0L).let {
            if (durationMs > 0L) it.coerceAtMost(durationMs) else it
        }

        _state.update { previous ->
            previous.copy(
                connected = true,
                currentTrack = currentTrack,
                playWhenReady = current.playWhenReady,
                isPlaying = current.isPlaying,
                isBuffering = current.playbackState == Player.STATE_BUFFERING,
                positionMs = if (currentTrack == null) 0L else positionMs,
                durationMs = if (currentTrack == null) 0L else durationMs,
                shuffle = current.shuffleModeEnabled,
                repeatMode = current.repeatMode,
                hasNext = currentTrack != null && current.hasNextMediaItem(),
                hasPrevious = currentTrack != null && current.hasPreviousMediaItem(),
                queue = queue,
                currentIndex = if (currentTrack != null) current.currentMediaItemIndex else -1,
            )
        }
        updateTicker()
    }

    private fun updateTicker() {
        val shouldTick = controller?.isPlaying == true
        if (!shouldTick) {
            tickerJob?.cancel()
            tickerJob = null
            return
        }
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive) {
                val current = controller ?: break
                if (!current.isPlaying) break
                val duration = _state.value.durationMs
                val position = current.currentPosition.coerceAtLeast(0L).let {
                    if (duration > 0L) it.coerceAtMost(duration) else it
                }
                _state.update { it.copy(positionMs = position) }
                delay(250L)
            }
        }
    }

    private fun friendlyError(error: PlaybackException): String = when (error.errorCode) {
        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND ->
            "Файл не найден или доступ к нему потерян"
        PlaybackException.ERROR_CODE_IO_NO_PERMISSION ->
            "Нет доступа к файлу"
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        -> "Этот формат не поддерживается"
        else -> "Не удалось воспроизвести файл"
    }
}

/** Builds a MediaItem carrying everything the notification and lock screen need. */
fun Track.toMediaItem(context: Context): MediaItem {
    val authority = context.packageName + ".artwork"
    val artworkUri = ArtworkProvider.artworkUri(
        authority = authority,
        key = ArtworkRepository.sha1("$id|$uri"),
        trackUri = uri,
        albumId = mediaAlbumId,
    )
    val metadata = MediaMetadata.Builder()
        .setTitle(title)
        .setArtist(artist)
        .setAlbumTitle(album)
        .setArtworkUri(artworkUri)
        .build()
    return MediaItem.Builder()
        .setMediaId(id)
        .setUri(uri)
        .setMediaMetadata(metadata)
        .build()
}

/** Used only if the controller reconnects to a queue created before the library was loaded. */
private fun MediaItem.toFallbackTrack(): Track {
    val metadata = mediaMetadata
    val title = metadata.title?.toString().orEmpty().ifBlank { "Аудио" }
    return buildTrack(
        id = mediaId,
        uri = localConfiguration?.uri?.toString().orEmpty(),
        rawTitle = metadata.title?.toString(),
        rawArtist = metadata.artist?.toString(),
        rawAlbum = metadata.albumTitle?.toString(),
        durationMs = 0L,
        trackNumber = 0,
        year = null,
        relativePath = "",
        fileName = title,
        source = TrackSource.DEVICE,
    )
}
