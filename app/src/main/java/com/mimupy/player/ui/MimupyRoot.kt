package com.mimupy.player.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import kotlinx.coroutines.flow.collectLatest

private const val ROUTE_HOME = "home"
private const val ROUTE_PLAYER = "player"
private const val ROUTE_COLLECTION = "collection/{kind}/{key}"
private const val ARG_KIND = "kind"
private const val ARG_KEY = "key"

private fun collectionRoute(kind: CollectionKind, key: String): String {
    val encoded = Base64.encodeToString(
        key.toByteArray(Charsets.UTF_8),
        Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING,
    )
    return "collection/${kind.name.lowercase()}/$encoded"
}

private fun decodeGroupKey(encoded: String): String? = runCatching {
    String(
        Base64.decode(encoded, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING),
        Charsets.UTF_8,
    )
}.getOrNull()

@Composable
fun MimupyRoot(viewModel: MusicViewModel = viewModel()) {
    val library by viewModel.libraryState.collectAsStateWithLifecycle()
    val playback by viewModel.playback.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val colors = MaterialTheme.colorScheme

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var audioRequested by rememberSaveable { mutableStateOf(false) }
    var notificationAsked by rememberSaveable { mutableStateOf(false) }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        audioRequested = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) notificationAsked = true
        viewModel.onPermissionsChanged()
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        notificationAsked = true
    }

    val importFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris -> viewModel.importFiles(uris.map { it.toString() }) }

    val excludeFilesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris -> viewModel.excludeFiles(uris.map { it.toString() }) }

    val importFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri -> if (uri != null) viewModel.importFolder(uri.toString()) }

    val excludeFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri -> if (uri != null) viewModel.excludeFolder(uri.toString()) }

    val requestAudioAccess: () -> Unit = {
        val permissions = buildList {
            add(
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Manifest.permission.READ_MEDIA_AUDIO
                } else {
                    Manifest.permission.READ_EXTERNAL_STORAGE
                }
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        audioPermissionLauncher.launch(permissions)
    }

    val launchImportFiles: () -> Unit = { importFilesLauncher.launch(arrayOf("audio/*")) }
    val launchImportFolder: () -> Unit = { importFolderLauncher.launch(null) }
    val launchExcludeFiles: () -> Unit = { excludeFilesLauncher.launch(arrayOf("audio/*")) }
    val launchExcludeFolder: () -> Unit = { excludeFolderLauncher.launch(null) }

    // Toast-like feedback for rule changes and import results.
    LaunchedEffect(Unit) {
        viewModel.messages.collectLatest { message ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Short)
        }
    }

    // Playback errors (missing permission, unsupported file) are shown once and cleared.
    LaunchedEffect(playback.error) {
        val message = playback.error ?: return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        snackbarHostState.showSnackbar(message = message, duration = SnackbarDuration.Long)
        viewModel.clearPlaybackError()
    }

    // Ask for notification permission when the first track starts playing (Android 13+).
    LaunchedEffect(playback.isPlaying) {
        if (!playback.isPlaying || notificationAsked || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return@LaunchedEffect
        }
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS,
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) {
            notificationAsked = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME
    val isHome = currentRoute == ROUTE_HOME
    val isPlayer = currentRoute == ROUTE_PLAYER

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .imePadding(),
        containerColor = colors.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (!isPlayer) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(colors.background),
                ) {
                    AnimatedVisibility(
                        visible = playback.currentTrack != null,
                        enter = slideInVertically { it / 2 } + fadeIn(),
                        exit = slideOutVertically { it / 2 } + fadeOut(),
                    ) {
                        MiniPlayer(
                            playback = playback,
                            viewModel = viewModel,
                            onOpen = {
                                navController.navigate(ROUTE_PLAYER) { launchSingleTop = true }
                            },
                        )
                    }
                    if (isHome) {
                        NavigationBar(
                            containerColor = colors.background,
                            tonalElevation = androidx.compose.ui.unit.Dp.Hairline,
                        ) {
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Rounded.LibraryMusic,
                                        contentDescription = null,
                                    )
                                },
                                label = { Text("Библиотека") },
                                colors = bottomNavColors(),
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                icon = {
                                    Icon(
                                        imageVector = Icons.Rounded.FolderOpen,
                                        contentDescription = null,
                                    )
                                },
                                label = { Text("Источники") },
                                colors = bottomNavColors(),
                            )
                        }
                    } else {
                        Spacer(Modifier.navigationBarsPadding())
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = ROUTE_HOME,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            composable(ROUTE_HOME) {
                HomeScreen(
                    selectedTab = selectedTab,
                    onTabSelected = { selectedTab = it },
                    library = library,
                    playback = playback,
                    viewModel = viewModel,
                    onOpenArtist = { key ->
                        navController.navigate(collectionRoute(CollectionKind.ARTIST, key))
                    },
                    onOpenAlbum = { key ->
                        navController.navigate(collectionRoute(CollectionKind.ALBUM, key))
                    },
                    onOpenSources = { selectedTab = 1 },
                    onRequestPermission = requestAudioAccess,
                    onOpenSettings = { openAppSettings(context) },
                    audioRequested = audioRequested,
                    onImportFiles = launchImportFiles,
                    onImportFolder = launchImportFolder,
                    onExcludeFiles = launchExcludeFiles,
                    onExcludeFolder = launchExcludeFolder,
                )
            }

            composable(
                route = ROUTE_COLLECTION,
                arguments = listOf(
                    navArgument(ARG_KIND) { type = NavType.StringType },
                    navArgument(ARG_KEY) { type = NavType.StringType },
                ),
            ) { entry ->
                val kind = when (entry.arguments?.getString(ARG_KIND)) {
                    "artist" -> CollectionKind.ARTIST
                    "album" -> CollectionKind.ALBUM
                    else -> null
                }
                val groupKey = entry.arguments?.getString(ARG_KEY)?.let(::decodeGroupKey)
                if (kind != null && groupKey != null) {
                    CollectionScreen(
                        kind = kind,
                        groupKey = groupKey,
                        library = library,
                        playback = playback,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                } else {
                    LaunchedEffect(Unit) { navController.popBackStack() }
                }
            }

            composable(ROUTE_PLAYER) {
                PlayerScreen(
                    playback = playback,
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }
}

@Composable
private fun bottomNavColors() = NavigationBarItemDefaults.colors(
    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
    selectedTextColor = MaterialTheme.colorScheme.onSurface,
    indicatorColor = MaterialTheme.colorScheme.primary,
    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
)

private fun openAppSettings(context: Context) {
    runCatching {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", context.packageName, null),
        ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
        context.startActivity(intent)
    }
}
