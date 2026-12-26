package com.thomaswiebe.jellytune.player

import com.thomaswiebe.jellytune.data.MediaItem
import kotlinx.serialization.Serializable

/**
 * The queue/index half of a playback snapshot. It is written only when the
 * queue or current index changes because the full list can be large.
 */
@Serializable
data class SavedQueueSnapshot(
    val queue: List<MediaItem>,
    val index: Int,
    val savedAtMillis: Long,
    val userID: String? = null,
    val serverURL: String? = null
)

/**
 * The small record rewritten while playback runs: just the current track's
 * timestamp (0.25–1s cadence) so a sudden process kill loses very little.
 */
@Serializable
data class SavedPositionSnapshot(
    val trackID: String,
    val positionSeconds: Double,
    val savedAtMillis: Long
)

/** A validated playback snapshot used by the Home "Restore queue" card. */
data class PlaybackSnapshot(
    val queue: List<MediaItem>,
    val index: Int,
    val positionSeconds: Double,
    val savedAtMillis: Long,
    val userID: String? = null,
    val serverURL: String? = null
) {
    val currentItem: MediaItem?
        get() = queue.getOrNull(index)
}

object PlaybackSnapshotValidation {
    /** Snapshots older than this are no longer offered for restore. */
    const val MAX_AGE_MILLIS: Long = 30L * 24L * 60L * 60L * 1000L

    /**
     * Combines the two stored records and validates them. Returns null when the
     * queue/index is unusable, belongs to another account/server, is outdated,
     * or the separately stored position belongs to a different queue item.
     */
    fun resolve(
        queue: SavedQueueSnapshot,
        position: SavedPositionSnapshot?,
        nowMillis: Long,
        currentUserID: String?,
        currentServerURL: String?,
        maxAgeMillis: Long = MAX_AGE_MILLIS
    ): PlaybackSnapshot? {
        if (queue.queue.isEmpty()) return null
        if (queue.index !in queue.queue.indices) return null
        if (queue.savedAtMillis <= 0L) return null
        if (queue.userID != null && queue.userID != currentUserID) return null
        if (queue.serverURL != null && queue.serverURL != currentServerURL) return null

        val item = queue.queue[queue.index]

        var positionSeconds = 0.0
        if (position != null) {
            // A position saved for a different queue item would mean jumping
            // to a meaningless timestamp, so treat the snapshot as corrupt.
            if (position.trackID != item.id) return null
            if (!position.positionSeconds.isFinite() || position.positionSeconds < 0.0) {
                return null
            }
            positionSeconds = clampPosition(position.positionSeconds, item)
        }

        val savedAtMillis = maxOf(queue.savedAtMillis, position?.savedAtMillis ?: 0L)
        val age = nowMillis - savedAtMillis
        if (age < 0L || age > maxAgeMillis) return null

        return PlaybackSnapshot(
            queue = queue.queue,
            index = queue.index,
            positionSeconds = positionSeconds,
            savedAtMillis = savedAtMillis,
            userID = queue.userID,
            serverURL = queue.serverURL
        )
    }

    /** Keeps a restored timestamp inside the track that will actually load. */
    fun clampPosition(seconds: Double, item: MediaItem): Double {
        if (!seconds.isFinite() || seconds <= 0.0) return 0.0
        val duration = item.duration
        return if (duration > 0.0 && seconds > duration) duration else seconds
    }
}
