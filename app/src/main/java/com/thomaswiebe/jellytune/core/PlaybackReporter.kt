package com.thomaswiebe.jellytune.core

import com.thomaswiebe.jellytune.data.JellyfinClient
import com.thomaswiebe.jellytune.data.JellyfinPlaybackProgressInfo
import com.thomaswiebe.jellytune.data.JellyfinPlaybackStartInfo
import com.thomaswiebe.jellytune.data.JellyfinPlaybackStopInfo
import com.thomaswiebe.jellytune.data.MediaItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.Date
import java.util.UUID

/**
 * Jellyfin Sessions reporting, matching the iOS `PlaybackReporter`:
 * start on play, throttled progress (8s heartbeats plus immediate reports on
 * pause/resume/seek), stop on track change or end. Reports are serialized so a
 * late stop can't overwrite the next track's start.
 */
class PlaybackReporter {
    private data class ActivePlayback(
        val itemId: String,
        val mediaSourceId: String?,
        val audioStreamIndex: Int?,
        val playSessionId: String,
        var lastReportedPosition: Double,
        var lastSent: Date,
        var wasPaused: Boolean
    )

    private var client: JellyfinClient? = null
    private var active: ActivePlayback? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pendingCount = 0

    fun configure(client: JellyfinClient?) {
        this.client = client
    }

    fun start(item: MediaItem, position: Double, previousPosition: Double) {
        active?.let { stop(position = previousPosition) }
        val client = client ?: return

        val mediaSourceId = item.audioSource?.id ?: item.id
        val audioIndex = item.audioStream?.index ?: 0
        val sessionId = UUID.randomUUID().toString().lowercase()
        val now = Date()

        active = ActivePlayback(
            itemId = item.id,
            mediaSourceId = mediaSourceId,
            audioStreamIndex = audioIndex,
            playSessionId = sessionId,
            lastReportedPosition = position,
            lastSent = now,
            wasPaused = false
        )

        val payload = JellyfinPlaybackStartInfo(
            canSeek = true,
            itemId = item.id,
            mediaSourceId = mediaSourceId,
            playSessionId = sessionId,
            audioStreamIndex = audioIndex,
            isPaused = false,
            isMuted = false,
            positionTicks = ticks(position),
            playMethod = "DirectPlay",
            repeatMode = "RepeatNone",
            playbackOrder = "Default"
        )
        enqueue { runCatching { client.reportPlaybackStart(payload) } }
    }

    fun resumeOrStart(item: MediaItem, position: Double) {
        val current = active
        if (current != null && current.itemId == item.id) {
            progress(position, isPaused = false, force = true)
        } else {
            start(item, position, position)
        }
    }

    fun progress(position: Double, isPaused: Boolean, force: Boolean = false) {
        val current = active ?: return
        val client = client ?: return
        val now = Date()
        val elapsed = (now.time - current.lastSent.time) / 1000.0
        val pausedChanged = current.wasPaused != isPaused
        val delta = position - current.lastReportedPosition
        val expected = if (isPaused) 0.0 else elapsed
        val jumped = kotlin.math.abs(delta - expected) > 3

        if (!force && !pausedChanged && !jumped && elapsed < HEARTBEAT) return
        if (pendingCount >= 3) return

        current.lastReportedPosition = position
        current.lastSent = now
        current.wasPaused = isPaused

        val payload = JellyfinPlaybackProgressInfo(
            canSeek = true,
            itemId = current.itemId,
            mediaSourceId = current.mediaSourceId,
            playSessionId = current.playSessionId,
            audioStreamIndex = current.audioStreamIndex,
            isPaused = isPaused,
            isMuted = false,
            positionTicks = ticks(position),
            playMethod = "DirectPlay",
            repeatMode = "RepeatNone",
            playbackOrder = "Default"
        )
        enqueue { runCatching { client.reportPlaybackProgress(payload) } }
    }

    fun stop(position: Double, failed: Boolean = false) {
        val current = active ?: return
        val client = client ?: return
        active = null

        val payload = JellyfinPlaybackStopInfo(
            itemId = current.itemId,
            mediaSourceId = current.mediaSourceId,
            playSessionId = current.playSessionId,
            positionTicks = ticks(position),
            failed = if (failed) true else null
        )
        enqueue { runCatching { client.reportPlaybackStopped(payload) } }
    }

    private fun enqueue(operation: suspend () -> Unit) {
        pendingCount++
        scope.launch {
            operation()
            pendingCount--
        }
    }

    private fun ticks(seconds: Double): Long =
        if (seconds.isFinite() && seconds > 0) (seconds * 10_000_000).toLong() else 0L

    companion object {
        private const val HEARTBEAT = 8.0
    }
}
