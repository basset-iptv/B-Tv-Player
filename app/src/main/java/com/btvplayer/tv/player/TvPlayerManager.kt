package com.btvplayer.tv.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

@OptIn(UnstableApi::class)
class TvPlayerManager(context: Context) {
    val trackSelector = DefaultTrackSelector(context)

    val player: ExoPlayer = ExoPlayer.Builder(context)
        .setTrackSelector(trackSelector)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            true
        )
        .build()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying = _isPlaying.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering = _isBuffering.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    private val _activeRadioUrl = MutableStateFlow<String?>(null)
    val activeRadioUrl = _activeRadioUrl.asStateFlow()

    var autoReconnect: Boolean = true
    private var lastUrl: String? = null
    private var lastStartMs: Long = 0L

    init {
        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isPlaying.value = isPlaying
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                _isBuffering.value = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    _error.value = null
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                _error.value = error.localizedMessage ?: "Stream error"
                if (autoReconnect && lastUrl != null) {
                    player.prepare()
                    player.playWhenReady = true
                }
            }
        })
    }

    fun playVideo(url: String, startPositionMs: Long = 0L) {
        _activeRadioUrl.value = null
        lastUrl = url
        lastStartMs = startPositionMs
        _error.value = null
        player.setMediaItem(ExoMediaItem.fromUri(url))
        player.prepare()
        if (startPositionMs > 0L) {
            player.seekTo(startPositionMs)
        }
        player.playWhenReady = true
    }

    fun playRadio(url: String) {
        if (_activeRadioUrl.value == url && player.isPlaying) {
            player.pause()
            return
        }
        _activeRadioUrl.value = url
        lastUrl = url
        lastStartMs = 0L
        _error.value = null
        player.setMediaItem(ExoMediaItem.fromUri(url))
        player.prepare()
        player.playWhenReady = true
    }

    fun togglePlayPause() {
        if (player.isPlaying) player.pause() else player.play()
    }

    fun stop() {
        _activeRadioUrl.value = null
        player.stop()
    }

    fun release() {
        player.release()
    }
}
