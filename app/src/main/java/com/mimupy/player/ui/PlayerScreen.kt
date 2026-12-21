package com.mimupy.player.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mimupy.player.data.DurationFormat
import com.mimupy.player.data.Track
import com.mimupy.player.data.TrackDefaults
import com.mimupy.player.data.tracksLabel
import com.mimupy.player.playback.PlaybackState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlayerScreen(
    playback: PlaybackState,
    viewModel: MusicViewModel,
    onBack: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val track = playback.currentTrack
    var queueOpen by rememberSaveable { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val topTint = androidx.compose.ui.graphics.lerp(colors.background, colors.primaryContainer, 0.62f)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0f to topTint,
                    0.46f to colors.background,
                    1f to colors.background,
                )
            ),
    ) {
        if (track == null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = "Ничего не играет",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.onBackground,
                )
                Spacer(Modifier.height(16.dp))
                PillActionButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    text = "К библиотеке",
                    onClick = onBack,
                )
            }
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val artSide = minOf(maxWidth - 48.dp, (maxHeight * 0.43f).coerceIn(144.dp, 380.dp))
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CircularIconButton(
                            icon = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Свернуть плеер",
                            onClick = onBack,
                            containerColor = colors.surfaceContainerHigh.copy(alpha = 0.86f),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = "Сейчас играет",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.onSurfaceVariant,
                            )
                            Text(
                                text = track.album.takeIf { it != TrackDefaults.UNKNOWN_ALBUM } ?: "Mimupy",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.onSurfaceVariant.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        CircularIconButton(
                            icon = Icons.AutoMirrored.Rounded.QueueMusic,
                            contentDescription = "Очередь воспроизведения",
                            onClick = { queueOpen = true },
                            containerColor = colors.surfaceContainerHigh.copy(alpha = 0.86f),
                            contentColor = if (playback.queue.size > 1) colors.primary else colors.onSurface,
                        )
                    }

                    Spacer(Modifier.height(18.dp))

                    val artShape = RoundedCornerShape(30.dp)
                    ArtworkImage(
                        track = track,
                        viewModel = viewModel,
                        modifier = Modifier
                            .shadow(elevation = 22.dp, shape = artShape, clip = false)
                            .size(artSide),
                        shape = artShape,
                        fallbackIcon = Icons.Rounded.MusicNote,
                    )

                    Spacer(Modifier.height(26.dp))

                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.onBackground,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Spacer(Modifier.height(10.dp))
                    SeekBar(playback = playback, onSeek = { viewModel.seekTo(it) })
                    Spacer(Modifier.height(2.dp))

                    PlayerControls(playback = playback, viewModel = viewModel)
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }

    if (queueOpen) {
        ModalBottomSheet(
            onDismissRequest = { queueOpen = false },
            sheetState = sheetState,
            containerColor = colors.surfaceContainerLow,
        ) {
            QueueSheetContent(
                playback = playback,
                viewModel = viewModel,
            )
        }
    }
}

@Composable
private fun SeekBar(
    playback: PlaybackState,
    onSeek: (Long) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val duration = playback.durationMs.coerceAtLeast(0L)
    var dragging by remember { mutableStateOf(false) }
    var dragValue by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(playback.currentTrack?.id) {
        dragging = false
        dragValue = 0f
    }

    val rangeEnd = duration.coerceAtLeast(1L).toFloat()
    val displayPosition = if (dragging) dragValue else playback.positionMs.toFloat()

    Column(modifier = Modifier.fillMaxWidth()) {
        Slider(
            value = displayPosition.coerceIn(0f, rangeEnd),
            onValueChange = { value ->
                if (duration > 0L) {
                    dragging = true
                    dragValue = value
                }
            },
            onValueChangeFinished = {
                if (dragging) {
                    dragging = false
                    onSeek(dragValue.toLong())
                }
            },
            valueRange = 0f..rangeEnd,
            enabled = duration > 0L,
            colors = SliderDefaults.colors(
                thumbColor = colors.primary,
                activeTrackColor = colors.primary,
                inactiveTrackColor = colors.outlineVariant.copy(alpha = 0.65f),
                disabledThumbColor = colors.outline,
                disabledActiveTrackColor = colors.outlineVariant,
                disabledInactiveTrackColor = colors.outlineVariant.copy(alpha = 0.5f),
            ),
            modifier = Modifier.fillMaxWidth(),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = DurationFormat.clock(displayPosition.toLong()),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
            Text(
                text = DurationFormat.clock(duration),
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PlayerControls(
    playback: PlaybackState,
    viewModel: MusicViewModel,
) {
    val colors = MaterialTheme.colorScheme
    val canGoPrevious = playback.hasPrevious || playback.positionMs > 3000L
    val canGoNext = playback.hasNext

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PlayerToggleButton(
            icon = Icons.Rounded.Shuffle,
            contentDescription = if (playback.shuffle) "Перемешивание включено" else "Перемешивание выключено",
            active = playback.shuffle,
            onClick = { viewModel.toggleShuffle() },
        )

        IconButton(
            onClick = { viewModel.previous() },
            enabled = canGoPrevious,
            modifier = Modifier.size(54.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "Предыдущий трек",
                tint = if (canGoPrevious) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier.size(38.dp),
            )
        }

        FilledIconButton(
            onClick = { viewModel.togglePlayPause() },
            modifier = Modifier.size(72.dp),
            shape = CircleShape,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = colors.primary,
                contentColor = colors.onPrimary,
            ),
        ) {
            if (playback.isBuffering) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    strokeWidth = 2.5.dp,
                    color = colors.onPrimary,
                )
            } else {
                Icon(
                    imageVector = if (playback.isActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playback.isActive) "Пауза" else "Воспроизвести",
                    modifier = Modifier.size(36.dp),
                )
            }
        }

        IconButton(
            onClick = { viewModel.next() },
            enabled = canGoNext,
            modifier = Modifier.size(54.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Следующий трек",
                tint = if (canGoNext) colors.onSurface else colors.onSurfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier.size(38.dp),
            )
        }

        val repeatActive = playback.repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF
        val repeatOne = playback.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE
        PlayerToggleButton(
            icon = if (repeatOne) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
            contentDescription = when {
                repeatOne -> "Повтор одного трека"
                repeatActive -> "Повтор очереди"
                else -> "Повтор выключен"
            },
            active = repeatActive,
            onClick = { viewModel.cycleRepeatMode() },
        )
    }
}

@Composable
private fun PlayerToggleButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    IconButton(
        onClick = onClick,
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (active) colors.primaryContainer else Color.Transparent),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) colors.primary else colors.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
private fun QueueSheetContent(
    playback: PlaybackState,
    viewModel: MusicViewModel,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Очередь",
                style = MaterialTheme.typography.titleLarge,
                color = colors.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = tracksLabel(playback.queue.size),
                style = MaterialTheme.typography.labelMedium,
                color = colors.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(8.dp))
        if (playback.queue.isEmpty()) {
            Text(
                text = "Очередь пуста",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(24.dp),
            )
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, bottom = 20.dp),
            ) {
                itemsIndexed(
                    items = playback.queue,
                    key = { index, track -> "${track.id}:$index" },
                ) { index, track ->
                    QueueRow(
                        track = track,
                        index = index,
                        isCurrent = index == playback.currentIndex,
                        viewModel = viewModel,
                        onClick = { viewModel.playQueueIndex(index) },
                    )
                }
            }
        }
    }
}

@Composable
private fun QueueRow(
    track: Track,
    index: Int,
    isCurrent: Boolean,
    viewModel: MusicViewModel,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        shape = RoundedCornerShape(16.dp),
        color = if (isCurrent) colors.primaryContainer.copy(alpha = 0.65f) else Color.Transparent,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier.size(28.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (isCurrent) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = "Играет сейчас",
                        tint = colors.primary,
                        modifier = Modifier.size(19.dp),
                    )
                } else {
                    Text(
                        text = (index + 1).toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            ArtworkImage(
                track = track,
                viewModel = viewModel,
                modifier = Modifier.size(42.dp),
                shape = RoundedCornerShape(12.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isCurrent) colors.primary else colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = track.artist,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = if (track.durationMs > 0L) DurationFormat.clock(track.durationMs) else "—",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }
    }
}
