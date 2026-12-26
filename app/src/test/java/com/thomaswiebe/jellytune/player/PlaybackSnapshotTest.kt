package com.thomaswiebe.jellytune.player

import com.thomaswiebe.jellytune.data.MediaItem
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackSnapshotTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val now = 1_800_000_000_000L
    private val user = "user-1"
    private val server = "https://music.example.com"

    private fun song(id: String, name: String = id, durationSeconds: Long = 180L) =
        MediaItem(
            id = id,
            name = name,
            album = "Album $id",
            albumId = "album-$id",
            artists = listOf("Artist"),
            runTimeTicks = durationSeconds * 10_000_000L
        )

    private fun savedQueue(
        queue: List<MediaItem> = listOf(song("a"), song("b"), song("c")),
        index: Int = 1,
        savedAtMillis: Long = now,
        userID: String? = user,
        serverURL: String? = server
    ) = SavedQueueSnapshot(queue, index, savedAtMillis, userID, serverURL)

    private fun position(
        trackID: String = "b",
        seconds: Double = 42.5,
        savedAtMillis: Long = now
    ) = SavedPositionSnapshot(trackID, seconds, savedAtMillis)

    private fun resolve(
        queue: SavedQueueSnapshot = savedQueue(),
        pos: SavedPositionSnapshot? = position(),
        nowMillis: Long = now
    ) = PlaybackSnapshotValidation.resolve(queue, pos, nowMillis, user, server)

    @Test
    fun queueSnapshotRoundTripsJsonWithEveryUpcomingSongInOrder() {
        val snapshot = savedQueue()
        val decoded = json.decodeFromString<SavedQueueSnapshot>(json.encodeToString(snapshot))

        assertEquals(snapshot, decoded)
        assertEquals(listOf("a", "b", "c"), decoded.queue.map { it.id })
        assertEquals(1, decoded.index)
        assertEquals(user, decoded.userID)
        assertEquals(server, decoded.serverURL)
        // Per-item fields survive too, not just the id used by the queue.
        assertEquals(180L * 10_000_000L, decoded.queue[0].runTimeTicks)
        assertEquals(listOf("Artist"), decoded.queue[0].artists)
    }

    @Test
    fun positionSnapshotRoundTripsJson() {
        val decoded =
            json.decodeFromString<SavedPositionSnapshot>(json.encodeToString(position()))
        assertEquals(position(), decoded)
    }

    @Test
    fun validSnapshotResolvesWithSavedIndexAndTimestamp() {
        val result = resolve()
        assertNotNull(result)
        assertEquals("b", result!!.currentItem?.id)
        assertEquals(1, result.index)
        assertEquals(42.5, result.positionSeconds, 0.0001)
        assertEquals(3, result.queue.size)
    }

    @Test
    fun emptyQueueIsInvalid() {
        assertNull(resolve(queue = savedQueue(queue = emptyList(), index = 0)))
    }

    @Test
    fun indexOutsideTheQueueIsInvalid() {
        assertNull(resolve(queue = savedQueue(index = -1)))
        assertNull(resolve(queue = savedQueue(index = 3)))
        // The first and last indices are valid.
        assertNotNull(resolve(queue = savedQueue(index = 0), pos = position(trackID = "a")))
        assertNotNull(resolve(queue = savedQueue(index = 2), pos = position(trackID = "c")))
    }

    @Test
    fun positionSavedForAnotherQueueItemInvalidatesTheSnapshot() {
        assertNull(resolve(pos = position(trackID = "a")))
        assertNull(resolve(pos = position(trackID = "not-in-queue")))
    }

    @Test
    fun missingPositionRecordIsAllowedAndStartsAtZero() {
        val result = resolve(pos = null)
        assertNotNull(result)
        assertEquals(0.0, result!!.positionSeconds, 0.0001)
    }

    @Test
    fun positionBeyondTheTrackDurationIsClamped() {
        val result = resolve(pos = position(seconds = 999.0))
        assertNotNull(result)
        assertEquals(180.0, result!!.positionSeconds, 0.0001)
    }

    @Test
    fun negativeOrNotANumberPositionIsInvalid() {
        assertNull(resolve(pos = position(seconds = -1.0)))
        assertNull(resolve(pos = position(seconds = Double.NaN)))
        assertNull(resolve(pos = position(seconds = Double.POSITIVE_INFINITY)))
    }

    @Test
    fun snapshotFromAnotherUserOrServerIsInvalid() {
        assertNull(
            PlaybackSnapshotValidation.resolve(
                savedQueue(userID = "someone-else"), position(), now, user, server
            )
        )
        assertNull(
            PlaybackSnapshotValidation.resolve(
                savedQueue(serverURL = "https://other.example.com"), position(), now, user, server
            )
        )
        // Signed out: an owned snapshot cannot be used.
        assertNull(PlaybackSnapshotValidation.resolve(savedQueue(), position(), now, null, null))
        // Legacy snapshots without owner fields are still trusted.
        assertNotNull(
            PlaybackSnapshotValidation.resolve(
                savedQueue(userID = null, serverURL = null), position(), now, user, server
            )
        )
    }

    @Test
    fun snapshotOlderThanTheMaxAgeIsInvalid() {
        assertNotNull(
            PlaybackSnapshotValidation.resolve(
                savedQueue(),
                position(),
                now + PlaybackSnapshotValidation.MAX_AGE_MILLIS,
                user,
                server
            )
        )
        assertNull(resolve(nowMillis = now + PlaybackSnapshotValidation.MAX_AGE_MILLIS + 1))
    }

    @Test
    fun fresherPositionTimestampKeepsTheSnapshotFresh() {
        val oldQueue =
            savedQueue(savedAtMillis = now - PlaybackSnapshotValidation.MAX_AGE_MILLIS - 1000L)
        assertNotNull(resolve(queue = oldQueue, pos = position(savedAtMillis = now)))
    }

    @Test
    fun futureTimestampOrZeroSavedAtIsInvalid() {
        assertNull(resolve(nowMillis = now - 1))
        assertNull(resolve(queue = savedQueue(savedAtMillis = 0L)))
    }

    @Test
    fun clampPositionHandlesDurationsAndBadValues() {
        val item = song("a", durationSeconds = 100L)
        assertEquals(100.0, PlaybackSnapshotValidation.clampPosition(200.0, item), 0.0001)
        assertEquals(42.5, PlaybackSnapshotValidation.clampPosition(42.5, item), 0.0001)
        assertEquals(0.0, PlaybackSnapshotValidation.clampPosition(-5.0, item), 0.0001)
        assertEquals(0.0, PlaybackSnapshotValidation.clampPosition(Double.NaN, item), 0.0001)
    }
}
