package com.btvplayer.tv.player

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The single place the activity and the Compose tree agree on picture-in-picture: the activity needs
 * to know whether something is playing when the user leaves the app, and the tree needs to know when
 * it is in the small window so it can drop the overlays that would cover the video.
 */
object PipBridge {
    val inPip = MutableStateFlow(false)

    @Volatile
    var hasPlayback: Boolean = false
}
