package com.mimupy.player.ui

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mimupy.player.MimupyApp
import com.mimupy.player.data.RuleKind
import com.mimupy.player.data.RuleItem
import com.mimupy.player.data.RulesUiState
import com.mimupy.player.data.SourceRules
import com.mimupy.player.data.Track
import com.mimupy.player.playback.PlaybackState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

data class LibraryUiState(
    val isLoading: Boolean = true,
    val hasScanned: Boolean = false,
    val tracks: List<Track> = emptyList(),
    val hasAudioPermission: Boolean = false,
    val rules: SourceRules = SourceRules(),
    val rulesUi: RulesUiState = RulesUiState(),
)

class MusicViewModel(application: Application) : AndroidViewModel(application) {
    private val container = (application as MimupyApp).container
    private val settings = container.settings
    private val library = container.library
    private val artwork = container.artwork
    private val player = container.player

    val playback: StateFlow<PlaybackState> = player.state

    private val _library = MutableStateFlow(
        LibraryUiState(hasAudioPermission = library.hasAudioPermission())
    )
    val libraryState: StateFlow<LibraryUiState> = _library.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val refreshTrigger = MutableStateFlow(0)

    init {
        player.connect()

        viewModelScope.launch {
            combine(settings.rules, refreshTrigger) { rules, _ -> rules }
                .collectLatest { rules -> reload(rules) }
        }

        viewModelScope.launch {
            settings.rules.collectLatest { rules ->
                _library.update { it.copy(rules = rules) }
                val described = library.describeRules(rules)
                _library.update { it.copy(rulesUi = described) }
            }
        }
    }

    private suspend fun reload(rules: SourceRules) {
        val hasPermission = library.hasAudioPermission()
        _library.update { it.copy(isLoading = true, hasAudioPermission = hasPermission) }
        val tracks = try {
            library.load(rules, hasPermission)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            _messages.tryEmit("Не удалось прочитать медиатеку")
            emptyList()
        }
        _library.update {
            it.copy(
                isLoading = false,
                hasScanned = true,
                tracks = tracks,
                hasAudioPermission = hasPermission,
            )
        }
    }

    // ---------------------------------------------------------------------------------------
    // Permissions & refresh
    // ---------------------------------------------------------------------------------------

    fun onPermissionsChanged() {
        val hasPermission = library.hasAudioPermission()
        if (hasPermission != _library.value.hasAudioPermission) {
            _library.update { it.copy(hasAudioPermission = hasPermission) }
            refresh()
        }
    }

    fun refresh() {
        refreshTrigger.update { it + 1 }
    }

    // ---------------------------------------------------------------------------------------
    // Import / exclusion rules
    // ---------------------------------------------------------------------------------------

    fun importFiles(uris: List<String>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            uris.forEach(library::takePersistablePermission)
            settings.addImportedFiles(uris)
            _messages.tryEmit(if (uris.size == 1) "Файл добавлен в библиотеку" else "Файлы добавлены в библиотеку")
        }
    }

    fun importFolder(treeUri: String) {
        viewModelScope.launch {
            val canonical = com.mimupy.player.data.canonicalTreeUri(treeUri)
            library.takePersistablePermission(canonical)
            settings.addImportedFolder(canonical)
            _messages.tryEmit("Папка добавлена в библиотеку")
        }
    }

    fun excludeFiles(uris: List<String>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            uris.forEach(library::takePersistablePermission)
            settings.excludeFiles(uris)
            _messages.tryEmit(if (uris.size == 1) "Файл скрыт из поиска" else "Файлы скрыты из поиска")
        }
    }

    fun excludeFolder(treeUri: String) {
        viewModelScope.launch {
            val canonical = com.mimupy.player.data.canonicalTreeUri(treeUri)
            library.takePersistablePermission(canonical)
            settings.excludeFolder(canonical)
            _messages.tryEmit("Папка скрыта из поиска")
        }
    }

    /** One-tap exclusion from a track's overflow menu. */
    fun hideTrack(track: Track) {
        viewModelScope.launch {
            settings.excludeFiles(listOf(track.uri))
            _messages.tryEmit("«${track.title}» скрыт из поиска")
        }
    }

    fun removeRule(item: RuleItem) {
        viewModelScope.launch {
            val current = _library.value.rules
            val remaining = when (item.kind) {
                RuleKind.IMPORTED_FILE -> current.copy(importedFiles = current.importedFiles - item.uri)
                RuleKind.IMPORTED_FOLDER -> current.copy(importedFolders = current.importedFolders - item.uri)
                RuleKind.EXCLUDED_FILE -> current.copy(excludedFiles = current.excludedFiles - item.uri)
                RuleKind.EXCLUDED_FOLDER -> current.copy(excludedFolders = current.excludedFolders - item.uri)
            }
            when (item.kind) {
                RuleKind.IMPORTED_FILE -> settings.removeImportedFile(item.uri)
                RuleKind.IMPORTED_FOLDER -> settings.removeImportedFolder(item.uri)
                RuleKind.EXCLUDED_FILE -> settings.removeExcludedFile(item.uri)
                RuleKind.EXCLUDED_FOLDER -> settings.removeExcludedFolder(item.uri)
            }
            val stillUsed = item.uri in remaining.importedFiles ||
                item.uri in remaining.importedFolders ||
                item.uri in remaining.excludedFiles ||
                item.uri in remaining.excludedFolders
            library.releasePersistablePermissionIfUnused(item.uri, stillUsed)
            _messages.tryEmit(
                when (item.kind) {
                    RuleKind.IMPORTED_FILE, RuleKind.IMPORTED_FOLDER -> "Импорт удалён"
                    RuleKind.EXCLUDED_FILE, RuleKind.EXCLUDED_FOLDER -> "Возвращено в поиск"
                }
            )
        }
    }

    // ---------------------------------------------------------------------------------------
    // Playback commands
    // ---------------------------------------------------------------------------------------

    fun playAll(tracks: List<Track>, shuffle: Boolean = false) {
        if (tracks.isEmpty()) return
        val start = if (shuffle) Random.nextInt(tracks.size) else 0
        player.playQueue(tracks, start, shuffle)
    }

    fun playTrack(tracks: List<Track>, index: Int, shuffle: Boolean = false) {
        if (tracks.isEmpty() || index !in tracks.indices) return
        player.playQueue(tracks, index, shuffle)
    }

    fun togglePlayPause() = player.togglePlayPause()

    fun next() = player.next()

    fun previous() = player.previous()

    fun seekTo(positionMs: Long) = player.seekTo(positionMs)

    fun playQueueIndex(index: Int) = player.playQueueIndex(index)

    fun toggleShuffle() = player.toggleShuffle()

    fun cycleRepeatMode() = player.cycleRepeatMode()

    fun clearPlaybackError() = player.clearError()

    // ---------------------------------------------------------------------------------------
    // Artwork
    // ---------------------------------------------------------------------------------------

    fun artworkPeek(track: Track?): Bitmap? = track?.let(artwork::peek)

    suspend fun loadArtwork(track: Track): Bitmap? = artwork.load(track)
}
