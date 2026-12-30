package com.btvplayer.tv.player

/**
 * The fullscreen player registers here so the Activity can route remote keys that never reach
 * Compose on a TV box (the player surface and the window can take them first).
 */
object FullscreenKeyRouter {
    @Volatile
    var handler: ((Int) -> Boolean)? = null
}
