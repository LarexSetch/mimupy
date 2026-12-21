package com.mimupy.player

import android.app.Application
import android.content.Context
import com.mimupy.player.data.ArtworkRepository
import com.mimupy.player.data.LibraryRepository
import com.mimupy.player.data.LibrarySettings
import com.mimupy.player.playback.PlayerConnection

class MimupyApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}

/** Manual dependency container: the app is small enough not to need a DI framework. */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val settings = LibrarySettings(appContext)
    val library = LibraryRepository(appContext)
    val artwork = ArtworkRepository(appContext)
    val player = PlayerConnection(appContext)
}
