package com.mimupy.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mimupy.player.data.AlbumGroup
import com.mimupy.player.data.ArtistGroup
import com.mimupy.player.data.DurationFormat
import com.mimupy.player.data.LibraryGroups
import com.mimupy.player.data.Track
import com.mimupy.player.data.TrackDefaults
import com.mimupy.player.data.albumsLabel
import com.mimupy.player.data.deriveGroups
import com.mimupy.player.data.sortForAllTracks
import com.mimupy.player.data.tracksLabel
import com.mimupy.player.playback.PlaybackState
import java.util.Locale

enum class CollectionKind { ARTIST, ALBUM }

@Composable
fun HomeScreen(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    library: LibraryUiState,
    playback: PlaybackState,
    viewModel: MusicViewModel,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenSources: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    audioRequested: Boolean,
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit,
    onExcludeFiles: () -> Unit,
    onExcludeFolder: () -> Unit,
) {
    // Hoisted above the tab switch so the chosen grouping and search survive a trip to Sources.
    var libraryTab by rememberSaveable { mutableStateOf(LibraryTab.ALL) }
    var query by rememberSaveable { mutableStateOf("") }

    when (selectedTab) {
        0 -> LibraryScreen(
            library = library,
            playback = playback,
            viewModel = viewModel,
            selectedLibraryTab = libraryTab,
            onLibraryTabSelected = { libraryTab = it },
            query = query,
            onQueryChange = { query = it },
            onOpenArtist = onOpenArtist,
            onOpenAlbum = onOpenAlbum,
            onOpenSources = onOpenSources,
            onRequestPermission = onRequestPermission,
            onOpenSettings = onOpenSettings,
            audioRequested = audioRequested,
            onImportFiles = onImportFiles,
            onImportFolder = onImportFolder,
        )
        else -> SourcesScreen(
            library = library,
            viewModel = viewModel,
            onRequestPermission = onRequestPermission,
            onOpenSettings = onOpenSettings,
            audioRequested = audioRequested,
            onImportFiles = onImportFiles,
            onImportFolder = onImportFolder,
            onExcludeFiles = onExcludeFiles,
            onExcludeFolder = onExcludeFolder,
        )
    }
}

@Composable
private fun LibraryScreen(
    library: LibraryUiState,
    playback: PlaybackState,
    viewModel: MusicViewModel,
    selectedLibraryTab: LibraryTab,
    onLibraryTabSelected: (LibraryTab) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onOpenSources: () -> Unit,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    audioRequested: Boolean,
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit,
) {
    when {
        library.tracks.isEmpty() && library.isLoading -> LoadingState()
        library.tracks.isEmpty() && !library.hasAudioPermission -> PermissionOnboarding(
            onRequestPermission = onRequestPermission,
            onOpenSettings = onOpenSettings,
            audioRequested = audioRequested,
            onImportFiles = onImportFiles,
            onImportFolder = onImportFolder,
        )
        library.tracks.isEmpty() -> EmptyLibrary(
            onImportFiles = onImportFiles,
            onImportFolder = onImportFolder,
            onOpenSources = onOpenSources,
            hasAudioPermission = library.hasAudioPermission,
        )
        else -> LibraryContent(
            library = library,
            playback = playback,
            viewModel = viewModel,
            selectedTab = selectedLibraryTab,
            onSelectedTabChange = onLibraryTabSelected,
            query = query,
            onQueryChange = onQueryChange,
            onOpenArtist = onOpenArtist,
            onOpenAlbum = onOpenAlbum,
            onRequestPermission = onRequestPermission,
        )
    }
}

@Composable
private fun LibraryContent(
    library: LibraryUiState,
    playback: PlaybackState,
    viewModel: MusicViewModel,
    selectedTab: LibraryTab,
    onSelectedTabChange: (LibraryTab) -> Unit,
    query: String,
    onQueryChange: (String) -> Unit,
    onOpenArtist: (String) -> Unit,
    onOpenAlbum: (String) -> Unit,
    onRequestPermission: () -> Unit,
) {
    val allTracks = remember(library.tracks) { sortForAllTracks(library.tracks) }
    val groups = remember(library.tracks) { deriveGroups(library.tracks) }
    val trimmedQuery = query.trim()
    val queryActive = trimmedQuery.isNotEmpty()

    val filteredTracks = remember(allTracks, trimmedQuery) {
        if (!queryActive) allTracks else allTracks.filter { it.matches(trimmedQuery) }
    }
    val filteredArtists = remember(groups.artists, trimmedQuery) {
        if (!queryActive) groups.artists else groups.artists.filter { artist ->
            artist.name.contains(trimmedQuery, ignoreCase = true) ||
                artist.tracks.any { it.matches(trimmedQuery) }
        }
    }
    val filteredAlbums = remember(groups.albums, trimmedQuery) {
        if (!queryActive) groups.albums else groups.albums.filter { album ->
            album.title.contains(trimmedQuery, ignoreCase = true) ||
                album.artist.contains(trimmedQuery, ignoreCase = true) ||
                album.tracks.any { it.matches(trimmedQuery) }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 10.dp),
        ) {
            Text(
                text = "Библиотека",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(14.dp))
            SearchField(query = query, onQueryChange = onQueryChange)
            Spacer(Modifier.height(14.dp))
            LibraryTabs(selected = selectedTab, onSelected = onSelectedTabChange)
            Spacer(Modifier.height(6.dp))
        }

        when (selectedTab) {
            LibraryTab.ALL -> AllTracksTab(
                allTracks = allTracks,
                visibleTracks = filteredTracks,
                groups = groups,
                queryActive = queryActive,
                library = library,
                playback = playback,
                viewModel = viewModel,
                onRequestPermission = onRequestPermission,
            )
            LibraryTab.ARTISTS -> ArtistsTab(
                artists = filteredArtists,
                queryActive = queryActive,
                showPermissionBanner = !library.hasAudioPermission,
                playback = playback,
                viewModel = viewModel,
                onOpenArtist = onOpenArtist,
                onRequestPermission = onRequestPermission,
            )
            LibraryTab.ALBUMS -> AlbumsTab(
                albums = filteredAlbums,
                queryActive = queryActive,
                showPermissionBanner = !library.hasAudioPermission,
                playback = playback,
                viewModel = viewModel,
                onOpenAlbum = onOpenAlbum,
                onRequestPermission = onRequestPermission,
            )
        }
    }
}

@Composable
private fun AllTracksTab(
    allTracks: List<Track>,
    visibleTracks: List<Track>,
    groups: LibraryGroups,
    queryActive: Boolean,
    library: LibraryUiState,
    playback: PlaybackState,
    viewModel: MusicViewModel,
    onRequestPermission: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 2.dp, bottom = 20.dp),
    ) {
        if (!library.hasAudioPermission) {
            item(key = "permission-banner") {
                PermissionBanner(
                    onRequestPermission = onRequestPermission,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
        }
        item(key = "hero") {
            HeroCard(
                trackCount = allTracks.size,
                albumCount = groups.albums.size,
                onPlay = { viewModel.playAll(allTracks, shuffle = false) },
                onShuffle = { viewModel.playAll(allTracks, shuffle = true) },
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            )
        }
        if (queryActive) {
            item(key = "result-count") {
                Text(
                    text = "Найдено: ${visibleTracks.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 6.dp, bottom = 4.dp),
                )
            }
        }
        itemsIndexed(
            items = visibleTracks,
            key = { _, track -> track.id },
        ) { index, track ->
            TrackRow(
                track = track,
                viewModel = viewModel,
                playback = playback,
                onClick = { viewModel.playTrack(visibleTracks, index) },
                onHide = { viewModel.hideTrack(track) },
            )
        }
        if (visibleTracks.isEmpty()) {
            item(key = "no-results") { NoResults() }
        }
    }
}

@Composable
private fun ArtistsTab(
    artists: List<ArtistGroup>,
    queryActive: Boolean,
    showPermissionBanner: Boolean,
    playback: PlaybackState,
    viewModel: MusicViewModel,
    onOpenArtist: (String) -> Unit,
    onRequestPermission: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 20.dp),
    ) {
        if (showPermissionBanner) {
            item(key = "permission-banner") {
                PermissionBanner(
                    onRequestPermission = onRequestPermission,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                )
            }
        }
        if (queryActive) {
            item(key = "result-count") {
                Text(
                    text = "Найдено: ${artists.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 22.dp, end = 22.dp, top = 4.dp, bottom = 6.dp),
                )
            }
        }
        items(artists, key = { it.key }) { artist ->
            ArtistRow(
                artist = artist,
                viewModel = viewModel,
                isPlayingArtist = playback.currentTrack?.artistKey == artist.key,
                onClick = { onOpenArtist(artist.key) },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp),
            )
        }
        if (artists.isEmpty()) {
            item(key = "no-results") { NoResults() }
        }
    }
}

@Composable
private fun ArtistRow(
    artist: ArtistGroup,
    viewModel: MusicViewModel,
    isPlayingArtist: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = if (isPlayingArtist) colors.primaryContainer.copy(alpha = 0.5f) else colors.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ArtworkImage(
                track = artist.tracks.firstOrNull(),
                viewModel = viewModel,
                modifier = Modifier.size(56.dp),
                shape = CircleShape,
                fallbackIcon = Icons.Rounded.Person,
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = artist.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isPlayingArtist) colors.primary else colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "${tracksLabel(artist.tracks.size)} · ${albumsLabel(artist.albumCount)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(24.dp),
            )
        }
    }
}

@Composable
private fun AlbumsTab(
    albums: List<AlbumGroup>,
    queryActive: Boolean,
    showPermissionBanner: Boolean,
    playback: PlaybackState,
    viewModel: MusicViewModel,
    onOpenAlbum: (String) -> Unit,
    onRequestPermission: () -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        if (showPermissionBanner) {
            item(key = "permission-banner", span = { GridItemSpan(maxLineSpan) }) {
                PermissionBanner(
                    onRequestPermission = onRequestPermission,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
        }
        if (queryActive) {
            item(key = "result-count", span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = "Найдено: ${albums.size}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
        }
        items(albums, key = { it.key }) { album ->
            AlbumCard(
                album = album,
                viewModel = viewModel,
                isPlayingAlbum = playback.currentTrack?.albumKey == album.key,
                onClick = { onOpenAlbum(album.key) },
            )
        }
        if (albums.isEmpty()) {
            item(key = "no-results", span = { GridItemSpan(maxLineSpan) }) { NoResults() }
        }
    }
}

@Composable
private fun AlbumCard(
    album: AlbumGroup,
    viewModel: MusicViewModel,
    isPlayingAlbum: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(22.dp)
    Surface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        color = Color.Transparent,
    ) {
        // Inset the labels so the surface's rounded corners never clip the first letters.
        Column(modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 8.dp)) {
            Box {
                ArtworkImage(
                    track = album.tracks.firstOrNull(),
                    viewModel = viewModel,
                    modifier = Modifier.fillMaxWidth().aspectRatio(1f),
                    shape = shape,
                    fallbackIcon = Icons.Rounded.Album,
                )
                if (isPlayingAlbum) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.primary),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Играет сейчас",
                            tint = colors.onPrimary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = album.title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isPlayingAlbum) colors.primary else colors.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = album.artist,
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HeroCard(
    trackCount: Int,
    albumCount: Int,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = colors.primaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(start = 20.dp, end = 14.dp, top = 18.dp, bottom = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Вся музыка",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onPrimaryContainer,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${tracksLabel(trackCount)} · ${albumsLabel(albumCount)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onPrimaryContainer.copy(alpha = 0.76f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            FilledIconButton(
                onClick = onPlay,
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = colors.primary,
                    contentColor = colors.onPrimary,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Слушать всё",
                    modifier = Modifier.size(28.dp),
                )
            }
            Spacer(Modifier.width(8.dp))
            FilledIconButton(
                onClick = onShuffle,
                modifier = Modifier.size(48.dp),
                shape = CircleShape,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = colors.primary.copy(alpha = 0.12f),
                    contentColor = colors.onPrimaryContainer,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shuffle,
                    contentDescription = "Перемешать всё",
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }
}

@Composable
private fun PermissionBanner(
    onRequestPermission: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = colors.secondaryContainer,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                tint = colors.onSecondaryContainer,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Доступ к медиатеке закрыт",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSecondaryContainer,
                )
                Text(
                    text = "Показаны только импортированные файлы.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSecondaryContainer.copy(alpha = 0.8f),
                )
            }
            TextButton(onClick = onRequestPermission) {
                Text(
                    text = "Открыть",
                    color = colors.onSecondaryContainer,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun NoResults() {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 28.dp, end = 28.dp, top = 48.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = colors.onSurfaceVariant.copy(alpha = 0.65f),
            modifier = Modifier.size(36.dp),
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Ничего не найдено",
            style = MaterialTheme.typography.titleMedium,
            color = colors.onSurface,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Попробуйте изменить запрос. Скрытые треки можно вернуть в разделе «Источники».",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun LoadingState() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            androidx.compose.material3.CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 3.dp,
                modifier = Modifier.size(34.dp),
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = "Собираем медиатеку…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun CenteredScrollColumn(content: @Composable ColumnScope.() -> Unit) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .heightIn(min = maxHeight)
                .padding(horizontal = 28.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            content = content,
        )
    }
}

@Composable
private fun PermissionOnboarding(
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    audioRequested: Boolean,
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    CenteredScrollColumn {
        Box(
            modifier = Modifier
                .size(104.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(colors.primaryContainer),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.LibraryMusic,
                contentDescription = null,
                tint = colors.onPrimaryContainer,
                modifier = Modifier.size(50.dp),
            )
        }
        Spacer(Modifier.height(26.dp))
        Text(
            text = "Музыка — только ваша",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Mimupy собирает треки прямо на устройстве и не отправляет их в сеть. " +
                "Откройте доступ к аудио, чтобы найти MP3, M4A, FLAC и другие форматы.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(26.dp))
        Button(
            onClick = onRequestPermission,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(50),
        ) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text("Открыть доступ к музыке", style = MaterialTheme.typography.labelLarge)
        }
        if (audioRequested) {
            Spacer(Modifier.height(4.dp))
            TextButton(onClick = onOpenSettings) {
                Text("Открыть настройки приложения")
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "или импортируйте вручную",
            style = MaterialTheme.typography.labelMedium,
            color = colors.onSurfaceVariant,
        )
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = onImportFiles,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(50),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("Файлы", maxLines = 1)
            }
            OutlinedButton(
                onClick = onImportFolder,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(50),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("Папку", maxLines = 1)
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = "Импортированные файлы доступны и без общего доступа к медиатеке.",
            style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun EmptyLibrary(
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit,
    onOpenSources: () -> Unit,
    hasAudioPermission: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    CenteredScrollColumn {
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(RoundedCornerShape(30.dp))
                .background(colors.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = colors.onSurfaceVariant,
                modifier = Modifier.size(44.dp),
            )
        }
        Spacer(Modifier.height(24.dp))
        Text(
            text = "Пока тихо",
            style = MaterialTheme.typography.headlineMedium,
            color = colors.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = if (hasAudioPermission) {
                "На устройстве не нашлось музыки. Импортируйте файлы или папку — Mimupy прочитает из них название, исполнителя, альбом и обложку."
            } else {
                "Откройте доступ к медиатеке или импортируйте файлы вручную — они появятся здесь вместе с обложками и метаданными."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            PillActionButton(
                icon = Icons.Rounded.MusicNote,
                text = "Импортировать файлы",
                onClick = onImportFiles,
                modifier = Modifier.fillMaxWidth(),
            )
            PillActionButton(
                icon = Icons.Rounded.FolderOpen,
                text = "Импортировать папку",
                onClick = onImportFolder,
                filled = false,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(10.dp))
        TextButton(onClick = onOpenSources) {
            Text("Управление источниками")
        }
    }
}

// -------------------------------------------------------------------------------------------
// Artist / album detail
// -------------------------------------------------------------------------------------------

@Composable
fun CollectionScreen(
    kind: CollectionKind,
    groupKey: String,
    library: LibraryUiState,
    playback: PlaybackState,
    viewModel: MusicViewModel,
    onBack: () -> Unit,
) {
    val groups = remember(library.tracks) { deriveGroups(library.tracks) }
    val colors = MaterialTheme.colorScheme
    // Opaque colours on purpose: a translucent gradient would let the outgoing navigation
    // destination show through while the screen transition is running.
    val topTint = lerp(colors.background, colors.primaryContainer, 0.62f)
    val backgroundBrush = Brush.verticalGradient(
        0f to topTint,
        0.42f to colors.background,
        1f to colors.background,
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundBrush),
    ) {
        when (kind) {
            CollectionKind.ARTIST -> {
                val artist = groups.artists.firstOrNull { it.key == groupKey }
                if (artist == null) {
                    MissingCollection(onBack = onBack)
                } else {
                    ArtistDetail(
                        artist = artist,
                        playback = playback,
                        viewModel = viewModel,
                        onBack = onBack,
                    )
                }
            }
            CollectionKind.ALBUM -> {
                val album = groups.albums.firstOrNull { it.key == groupKey }
                if (album == null) {
                    MissingCollection(onBack = onBack)
                } else {
                    AlbumDetail(
                        album = album,
                        playback = playback,
                        viewModel = viewModel,
                        onBack = onBack,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailTopBar(title: String, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = "Назад",
                tint = MaterialTheme.colorScheme.onBackground,
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.size(48.dp))
    }
}

@Composable
private fun MissingCollection(onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize()) {
        DetailTopBar(title = "", onBack = onBack)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = "Подборка больше недоступна",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Возможно, все треки скрыты или удалены из источников.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
            TextButton(onClick = onBack) { Text("Вернуться в библиотеку") }
        }
    }
}

@Composable
private fun ArtistDetail(
    artist: ArtistGroup,
    playback: PlaybackState,
    viewModel: MusicViewModel,
    onBack: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val totalDuration = remember(artist.tracks) { artist.tracks.sumOf { it.durationMs } }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "top-bar") { DetailTopBar(title = "Исполнитель", onBack = onBack) }
        item(key = "header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ArtworkImage(
                    track = artist.tracks.firstOrNull(),
                    viewModel = viewModel,
                    modifier = Modifier.size(168.dp),
                    shape = CircleShape,
                    fallbackIcon = Icons.Rounded.Person,
                )
                Spacer(Modifier.height(18.dp))
                Text(
                    text = artist.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.onBackground,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${tracksLabel(artist.tracks.size)} · ${albumsLabel(artist.albumCount)} · ${DurationFormat.total(totalDuration)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        item(key = "actions") {
            CollectionActions(
                onPlay = { viewModel.playAll(artist.tracks, shuffle = false) },
                onShuffle = { viewModel.playAll(artist.tracks, shuffle = true) },
            )
        }
        itemsIndexed(
            items = artist.tracks,
            key = { _, track -> track.id },
        ) { index, track ->
            TrackRow(
                track = track,
                viewModel = viewModel,
                playback = playback,
                onClick = { viewModel.playTrack(artist.tracks, index) },
                subtitleOverride = track.album,
                onHide = { viewModel.hideTrack(track) },
            )
        }
    }
}

@Composable
private fun AlbumDetail(
    album: AlbumGroup,
    playback: PlaybackState,
    viewModel: MusicViewModel,
    onBack: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val totalDuration = remember(album.tracks) { album.tracks.sumOf { it.durationMs } }
    val artShape = RoundedCornerShape(26.dp)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 24.dp),
    ) {
        item(key = "top-bar") { DetailTopBar(title = "Альбом", onBack = onBack) }
        item(key = "header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, end = 24.dp, top = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ArtworkImage(
                    track = album.tracks.firstOrNull(),
                    viewModel = viewModel,
                    modifier = Modifier
                        .shadow(elevation = 20.dp, shape = artShape, clip = false)
                        .size(228.dp),
                    shape = artShape,
                    fallbackIcon = Icons.Rounded.Album,
                )
                Spacer(Modifier.height(22.dp))
                Text(
                    text = album.title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.onBackground,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = buildString {
                        append(album.artist)
                        album.year?.let { append(" · ").append(it) }
                        append(" · ").append(tracksLabel(album.tracks.size))
                        append(" · ").append(DurationFormat.total(totalDuration))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        item(key = "actions") {
            CollectionActions(
                onPlay = { viewModel.playAll(album.tracks, shuffle = false) },
                onShuffle = { viewModel.playAll(album.tracks, shuffle = true) },
            )
        }
        itemsIndexed(
            items = album.tracks,
            key = { _, track -> track.id },
        ) { index, track ->
            TrackRow(
                track = track,
                viewModel = viewModel,
                playback = playback,
                onClick = { viewModel.playTrack(album.tracks, index) },
                showArtwork = false,
                leadingNumber = track.trackNumber.takeIf { it > 0 } ?: (index + 1),
                subtitleOverride = track.artist,
                onHide = { viewModel.hideTrack(track) },
            )
        }
    }
}

@Composable
private fun CollectionActions(
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Button(
            onClick = onPlay,
            modifier = Modifier.width(190.dp).height(48.dp),
            shape = RoundedCornerShape(50),
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(6.dp))
            Text("Слушать", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.width(10.dp))
        FilledTonalIconButton(
            onClick = onShuffle,
            modifier = Modifier.size(48.dp),
            shape = CircleShape,
        ) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = "Перемешать",
                modifier = Modifier.size(21.dp),
            )
        }
    }
}

private fun Track.matches(query: String): Boolean =
    title.contains(query, ignoreCase = true) ||
        artist.contains(query, ignoreCase = true) ||
        album.contains(query, ignoreCase = true)
