package com.mimupy.player.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mimupy.player.data.RuleItem
import com.mimupy.player.data.RuleKind

@Composable
fun SourcesScreen(
    library: LibraryUiState,
    viewModel: MusicViewModel,
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    audioRequested: Boolean,
    onImportFiles: () -> Unit,
    onImportFolder: () -> Unit,
    onExcludeFiles: () -> Unit,
    onExcludeFolder: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val importedItems = library.rulesUi.importedFiles + library.rulesUi.importedFolders
    val excludedItems = library.rulesUi.excludedFiles + library.rulesUi.excludedFolders

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 10.dp, bottom = 28.dp),
    ) {
        item(key = "header") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Источники",
                    style = MaterialTheme.typography.headlineLarge,
                    color = colors.onBackground,
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = { viewModel.refresh() }) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Обновить медиатеку",
                        tint = colors.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = "Что попадает в библиотеку и что скрыто из поиска.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 16.dp),
            )
        }

        item(key = "access") {
            if (library.hasAudioPermission) {
                AccessGrantedCard()
            } else {
                AccessNeededCard(
                    onRequestPermission = onRequestPermission,
                    onOpenSettings = onOpenSettings,
                    audioRequested = audioRequested,
                )
            }
            Spacer(Modifier.height(22.dp))
        }

        item(key = "import-section") {
            SectionTitle(
                title = "Импорт",
                subtitle = "Добавьте отдельные треки или целую папку с устройства.",
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SourceActionTile(
                    icon = Icons.Rounded.MusicNote,
                    title = "Файлы",
                    subtitle = "Выбрать аудио",
                    onClick = onImportFiles,
                    containerColor = colors.primaryContainer,
                    contentColor = colors.onPrimaryContainer,
                    modifier = Modifier.weight(1f),
                )
                SourceActionTile(
                    icon = Icons.Rounded.FolderOpen,
                    title = "Папка",
                    subtitle = "Импортировать всё",
                    onClick = onImportFolder,
                    containerColor = colors.surfaceContainerHigh,
                    contentColor = colors.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        if (importedItems.isEmpty()) {
            item(key = "import-empty") {
                RulesHint("Пока ничего не импортировано. Импортированные файлы доступны даже без общего доступа к медиатеке.")
            }
        } else {
            items(
                items = importedItems,
                key = { "import:${it.kind}:${it.uri}" },
            ) { item ->
                RuleRow(
                    item = item,
                    excluded = false,
                    onRemove = { viewModel.removeRule(item) },
                    modifier = Modifier.padding(vertical = 3.dp),
                )
            }
        }

        item(key = "exclude-section") {
            Spacer(Modifier.height(24.dp))
            SectionTitle(
                title = "Скрыто из поиска",
                subtitle = "Файлы и папки, которые не показываются в библиотеке.",
            )
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SourceActionTile(
                    icon = Icons.Rounded.VisibilityOff,
                    title = "Файлы",
                    subtitle = "Скрыть из поиска",
                    onClick = onExcludeFiles,
                    containerColor = colors.secondaryContainer,
                    contentColor = colors.onSecondaryContainer,
                    modifier = Modifier.weight(1f),
                )
                SourceActionTile(
                    icon = Icons.Rounded.Folder,
                    title = "Папка",
                    subtitle = "Скрыть из поиска",
                    onClick = onExcludeFolder,
                    containerColor = colors.surfaceContainerHigh,
                    contentColor = colors.onSurface,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
        }

        if (excludedItems.isEmpty()) {
            item(key = "exclude-empty") {
                RulesHint("Ничего не скрыто — в поиске участвует вся библиотека.")
            }
        } else {
            items(
                items = excludedItems,
                key = { "exclude:${it.kind}:${it.uri}" },
            ) { item ->
                RuleRow(
                    item = item,
                    excluded = true,
                    onRemove = { viewModel.removeRule(item) },
                    modifier = Modifier.padding(vertical = 3.dp),
                )
            }
        }

        item(key = "footer") {
            Spacer(Modifier.height(26.dp))
            Text(
                text = "Mimupy работает локально: метаданные и обложки читаются на устройстве. " +
                    "Воспроизведение продолжается в фоне, даже когда экран выключен.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant.copy(alpha = 0.85f),
            )
        }
    }
}

@Composable
private fun AccessGrantedCard() {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = colors.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = colors.primary,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Медиатека устройства подключена",
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSurface,
                )
                Text(
                    text = "Аудиофайлы с устройства участвуют в поиске.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun AccessNeededCard(
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    audioRequested: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.secondaryContainer,
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = colors.onSecondaryContainer,
                    modifier = Modifier.size(24.dp),
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Доступ к медиатеке закрыт",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.onSecondaryContainer,
                    )
                    Text(
                        text = "Файлы на устройстве не попадут в поиск, пока вы не разрешите доступ к аудио.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSecondaryContainer.copy(alpha = 0.8f),
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Button(
                    onClick = onRequestPermission,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Text("Разрешить доступ")
                }
                if (audioRequested) {
                    TextButton(onClick = onOpenSettings) {
                        Text(
                            text = "Настройки",
                            color = colors.onSecondaryContainer,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SourceActionTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.width(9.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.72f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RuleRow(
    item: RuleItem,
    excluded: Boolean,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val isFolder = item.kind == RuleKind.IMPORTED_FOLDER || item.kind == RuleKind.EXCLUDED_FOLDER
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = colors.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (excluded) colors.secondaryContainer else colors.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isFolder) Icons.Rounded.Folder else Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = if (excluded) colors.onSecondaryContainer else colors.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isFolder) "Папка" else "Файл",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant,
                )
            }
            if (excluded) {
                TextButton(onClick = onRemove) {
                    Text(
                        text = "Вернуть",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            } else {
                IconButton(onClick = onRemove) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Убрать из импорта",
                        tint = colors.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun RulesHint(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
        )
    }
}
