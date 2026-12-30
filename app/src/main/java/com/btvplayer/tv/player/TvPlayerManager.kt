package com.btvplayer.tv.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem as ExoMediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.btvplayer.tv.data.BufferPreset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Holds the single ExoPlayer used for Live TV, VOD and Radio.
 *
 * The player (and its track selector) are created on first use instead of at app start: building an
 * ExoPlayer costs a fair amount of CPU and memory, and most launches never play anything before the
 * user picks a channel. Everything else behaves exactly as before.
 */
@OptIn(UnstableApi::class)
class TvPlayerManager(context: Context) {
    private val appContext: Context = context.applicationContext

    private val lock = Any()
    private var _trackSelector: DefaultTrackSelector? = null
    private var _player: ExoPlayer? = null

    val trackSelector: DefaultTrackSelector
        get() = synchronized(lock) {
            _trackSelector ?: DefaultTrackSelector(appContext).also { _trackSelector = it }
        }

    val player: ExoPlayer
        get() = synchronized(lock) { _player ?: buildPlayer().also { _player = it } }

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying = _isPlaying.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering = _isBuffering.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error = _error.asStateFlow()

    private val _activeRadioUrl = MutableStateFlow<String?>(null)
    val activeRadioUrl = _activeRadioUrl.asStateFlow()

    var autoReconnect: Boolean = true
    private var bufferPreset: BufferPreset = BufferPreset.MEDIUM
    private var lastUrl: String? = null
    private var lastStartMs: Long = 0L

    /**
     * Applies the buffer preset from Settings. ExoPlayer takes the buffer sizes when it is built,
     * so an idle player is dropped here and rebuilt with the new sizes on the next play. A player
     * that is playing right now is left alone and picks the preset up next time it is created.
     */
    fun applyBufferPreset(preset: BufferPreset) {
        synchronized(lock) {
            if (preset == bufferPreset) return
            bufferPreset = preset
            val current = _player
            if (current != null && !current.isPlaying) {
                current.release()
                _player = null
            }
        }
    }

    private fun buildPlayer(): ExoPlayer {
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                bufferPreset.minBufferMs,
                bufferPreset.maxBufferMs,
                bufferPreset.playbackMs,
                bufferPreset.afterRebufferMs
            )
            .build()
        val built = ExoPlayer.Builder(appContext)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                true
            )
            .build()
        built.addListener(object : Player.Listener {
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
                    built.prepare()
                    built.playWhenReady = true
                }
            }
        })
        return built
    }

    /** One audio or subtitle track the stream actually carries. */
    data class TrackChoice(
        val key: String,
        val label: String,
        val isText: Boolean,
        val groupIndex: Int,
        val trackIndex: Int
    )

    /**
     * The tracks the current stream really has. Nothing is invented here: an empty list means the
     * stream offers no choice, and the picker stays hidden rather than showing dead buttons.
     */
    fun trackChoices(isText: Boolean): List<TrackChoice> {
        val p = player
        val wantType = if (isText) C.TRACK_TYPE_TEXT else C.TRACK_TYPE_AUDIO
        val out = mutableListOf<TrackChoice>()
        p.currentTracks.groups.forEachIndexed { groupIndex, group ->
            if (group.type == wantType && group.isSupported) {
                for (trackIndex in 0 until group.length) {
                    val format = group.getTrackFormat(trackIndex)
                    val label = format.label?.takeIf { it.isNotBlank() }
                        ?: format.language?.takeIf { it.isNotBlank() }?.uppercase()
                        ?: if (isText) "Subtitle ${out.size + 1}" else "Audio ${out.size + 1}"
                    val selected = group.isTrackSelected(trackIndex)
                    out.add(
                        TrackChoice(
                            key = "${groupIndex}_${trackIndex}",
                            label = if (selected) "● $label" else label,
                            isText = isText,
                            groupIndex = groupIndex,
                            trackIndex = trackIndex
                        )
                    )
                }
            }
        }
        return out
    }

    /**
     * Caps the video rendition the player may pick. 0 means no cap (Auto). This only limits the
     * renditions the stream already carries; it never invents a quality the stream does not have.
     */
    fun setMaxVideoHeight(height: Int) {
        val p = player
        val maxH = if (height <= 0) Int.MAX_VALUE else height
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
            .setMaxVideoSize(Int.MAX_VALUE, maxH)
            .build()
    }

    fun selectTrack(choice: TrackChoice) {
        val p = player
        val groups = p.currentTracks.groups
        val group = groups.getOrNull(choice.groupIndex) ?: return
        val params = p.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, choice.trackIndex))
        if (choice.isText) params.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
        p.trackSelectionParameters = params.build()
    }

    fun disableSubtitles() {
        val p = player
        p.trackSelectionParameters = p.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
    }

    fun playVideo(url: String, startPositionMs: Long = 0L, live: Boolean = false) {
        val p = player
        _activeRadioUrl.value = null
        lastUrl = url
        lastStartMs = startPositionMs
        _error.value = null
        p.setMediaItem(ExoMediaItem.fromUri(url))
        if (live) {
            // Zapping speed: ask for playback before the prepare, so the picture starts the moment the
            // first frames are ready instead of waiting for a full buffer cycle.
            p.playWhenReady = true
        }
        p.prepare()
        if (startPositionMs > 0L) {
            p.seekTo(startPositionMs)
        }
        p.playWhenReady = true
    }

    fun playRadio(url: String) {
        val p = player
        if (_activeRadioUrl.value == url && p.isPlaying) {
            p.pause()
            return
        }
        _activeRadioUrl.value = url
        lastUrl = url
        lastStartMs = 0L
        _error.value = null
        p.setMediaItem(ExoMediaItem.fromUri(url))
        p.prepare()
        p.playWhenReady = true
    }

    /** Applies the quality cap from Settings (SD/HD/4K) to the video track selection. */
    fun setQuality(maxHeight: Int, maxBitrate: Int) {
        val builder = trackSelector.buildUponParameters()
            .setMaxVideoSize(Int.MAX_VALUE, if (maxHeight > 0) maxHeight else Int.MAX_VALUE)
        if (maxBitrate > 0) builder.setMaxVideoBitrate(maxBitrate)
        trackSelector.setParameters(builder.build())
    }

    fun togglePlayPause() {
        val p = _player ?: return
        if (p.isPlaying) p.pause() else p.play()
    }

    fun stop() {
        _activeRadioUrl.value = null
        _player?.stop()
    }

    fun release() {
        synchronized(lock) {
            _player?.release()
            _player = null
        }
    }
}
