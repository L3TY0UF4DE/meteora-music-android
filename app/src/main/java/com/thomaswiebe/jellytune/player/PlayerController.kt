package com.thomaswiebe.jellytune.player

import com.thomaswiebe.jellytune.core.AppSettings
import com.thomaswiebe.jellytune.data.MediaItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Single source of truth for playback state, observed by the mini player, the
 * Now Playing screen and the media notification. Commands delegate to the
 * bound [PlayerService], so state survives the UI being recreated.
 */
object PlayerController {
    private val _queue = MutableStateFlow<List<MediaItem>>(emptyList())
    val queue: StateFlow<List<MediaItem>> = _queue.asStateFlow()

    private val _index = MutableStateFlow(0)
    val index: StateFlow<Int> = _index.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    private val _position = MutableStateFlow(0.0)
    val position: StateFlow<Double> = _position.asStateFlow()

    private val _duration = MutableStateFlow(0.0)
    val duration: StateFlow<Double> = _duration.asStateFlow()

    private val _volume = MutableStateFlow(1f)
    val volume: StateFlow<Float> = _volume.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    @Volatile
    var service: PlayerService? = null
        private set

    val currentItem: MediaItem?
        get() = _queue.value.getOrNull(_index.value)

    val hasNext: Boolean
        get() = _index.value + 1 < _queue.value.size

    val hasPrevious: Boolean
        get() = _index.value > 0

    val progress: Float
        get() {
            val d = _duration.value
            if (d <= 0) return 0f
            return (_position.value / d).toFloat().coerceIn(0f, 1f)
        }

    fun attach(service: PlayerService) {
        this.service = service
    }

    fun detach(service: PlayerService) {
        if (this.service === service) this.service = null
    }

    /**
     * Replaces the queue and current index. [snapshotPositionSeconds] is the
     * position written to the restore snapshot for the new current item; it is
     * 0 when the current track changes and the caller passes the live position
     * for queue-only edits that keep the current track.
     */
    fun setQueue(
        items: List<MediaItem>,
        index: Int,
        snapshotPositionSeconds: Double = 0.0
    ) {
        _queue.value = items
        _index.value = index
        _position.value = snapshotPositionSeconds
        PlaybackSnapshotStore.saveQueue(items, index, snapshotPositionSeconds)
    }

    fun setPlayback(isPlaying: Boolean, isBuffering: Boolean) {
        _isPlaying.value = isPlaying
        _isBuffering.value = isBuffering
    }

    fun setPosition(seconds: Double) {
        _position.value = seconds
    }

    fun setDuration(seconds: Double) {
        _duration.value = seconds
    }

    fun setVolumeState(value: Float) {
        _volume.value = value.coerceIn(0f, 1f)
    }

    fun setError(message: String?) {
        _errorMessage.value = message
    }

    fun reset() {
        _queue.value = emptyList()
        _index.value = 0
        _isPlaying.value = false
        _isBuffering.value = false
        _position.value = 0.0
        _duration.value = 0.0
        _errorMessage.value = null
        PlaybackSnapshotStore.clear()
    }

    // MARK: - Commands (mirror the iOS AudioPlayer API)

    /** Starts user-selected items; returns whether the UI should open the
     *  full player: only when playback was idle and the preference is on. */
    fun playFromUser(items: List<MediaItem>, startingAt: Int): Boolean {
        if (items.isEmpty()) return false
        val wasIdle = currentItem == null
        service?.play(items, startingAt)
        return wasIdle && AppSettings.shouldAutoOpenPlayer(service?.applicationContext ?: return false)
    }

    /**
     * Start playback of a shuffled copy of [items]. Returns true when the
     * caller should open Now Playing, matching [playFromUser].
     */
    fun playShuffled(items: List<MediaItem>): Boolean {
        if (items.isEmpty()) return false
        return playFromUser(items.shuffled(), 0)
    }

    /**
     * Insert [items] immediately after the current track. If playback is idle,
     * start them instead. Returns true when the UI should open Now Playing
     * (only the first, idle case can trigger the auto-open setting).
     */
    fun playNext(items: List<MediaItem>): Boolean {
        if (items.isEmpty()) return false
        val queue = _queue.value
        val current = _index.value
        if (current !in queue.indices) return playFromUser(items, 0)
        val insertion = current + 1
        setQueue(
            queue.take(insertion) + items + queue.drop(insertion),
            current,
            snapshotPositionSeconds = _position.value
        )
        return false
    }

    /**
     * Insert [items] after the rest of the current album in the queue. If this
     * queue hasn't got further tracks from that album, that means right after
     * the current track (the same as Play Next). Returns true only if idle
     * playback was started.
     */
    fun playAfterCurrentAlbum(items: List<MediaItem>): Boolean {
        if (items.isEmpty()) return false
        val queue = _queue.value
        val current = _index.value
        if (current !in queue.indices) return playFromUser(items, 0)

        val playing = queue[current]
        val albumId = playing.albumId
        val albumName = playing.album
        var insertion = current + 1
        while (insertion < queue.size) {
            val candidate = queue[insertion]
            val sameAlbum = if (!albumId.isNullOrEmpty()) {
                candidate.albumId == albumId
            } else {
                !albumName.isNullOrEmpty() && candidate.album == albumName
            }
            if (!sameAlbum) break
            insertion++
        }
        setQueue(
            queue.take(insertion) + items + queue.drop(insertion),
            current,
            snapshotPositionSeconds = _position.value
        )
        return false
    }

    /** Append [items] to the very end of the queue, or start them if idle. */
    fun addToQueue(items: List<MediaItem>): Boolean {
        if (items.isEmpty()) return false
        val queue = _queue.value
        val current = _index.value
        if (current !in queue.indices) return playFromUser(items, 0)
        setQueue(queue + items, current, snapshotPositionSeconds = _position.value)
        return false
    }

    /**
     * Restores the persisted queue in full, selects its saved index and pauses
     * at the saved timestamp. The caller (Home) opens Now Playing on success.
     */
    fun restoreSavedQueue(): Boolean {
        val snapshot = PlaybackSnapshotStore.revalidate() ?: return false
        val currentService = service ?: return false
        return currentService.restore(
            queue = snapshot.queue,
            index = snapshot.index,
            positionSeconds = snapshot.positionSeconds
        )
    }

    fun togglePlayPause() = service?.togglePlayPause()

    /** Live player volume, 0..1. The service applies it to ExoPlayer and persists it. */
    fun setVolume(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        _volume.value = clamped
        service?.setVolume(clamped)
    }

    fun next() = service?.next()

    fun previous() = service?.previous()

    fun seek(to: Double) = service?.seek(to)

    fun jumpToQueueIndex(target: Int) = service?.jumpToQueueIndex(target)

    fun retryCurrentTrack() = service?.retryCurrentTrack()

    fun stop() = service?.stop()

    fun dismissError() {
        _errorMessage.value = null
    }
}
