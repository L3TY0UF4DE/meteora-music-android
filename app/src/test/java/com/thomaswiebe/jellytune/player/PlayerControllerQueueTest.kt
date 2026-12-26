package com.thomaswiebe.jellytune.player

import com.thomaswiebe.jellytune.data.MediaItem
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PlayerControllerQueueTest {
    private fun song(id: String, albumId: String, album: String = albumId) =
        MediaItem(id = id, name = id, albumId = albumId, album = album)

    @After
    fun cleanUp() {
        PlayerController.reset()
    }

    @Test
    fun playNextInsertedWholeAlbumIsTheVeryNextThing() {
        PlayerController.setQueue(
            listOf(song("a1", "A"), song("a2", "A"), song("b1", "B")),
            0
        )
        val opened = PlayerController.playNext(
            listOf(song("x1", "X"), song("x2", "X"), song("x3", "X"))
        )

        assertFalse(opened)
        assertEquals(
            listOf("a1", "x1", "x2", "x3", "a2", "b1"),
            PlayerController.queue.value.map { it.id }
        )
        assertEquals(0, PlayerController.index.value)
    }

    @Test
    fun playAfterCurrentAlbumGoesAfterTheRestOfThatAlbum() {
        PlayerController.setQueue(
            listOf(song("a1", "A"), song("a2", "A"), song("a3", "A"), song("b1", "B")),
            1
        )
        PlayerController.playAfterCurrentAlbum(listOf(song("x1", "X"), song("x2", "X")))

        assertEquals(
            listOf("a1", "a2", "a3", "x1", "x2", "b1"),
            PlayerController.queue.value.map { it.id }
        )
        assertEquals(1, PlayerController.index.value)
    }

    @Test
    fun playAfterCurrentAlbumFallsBackToPlayNextWhenNoAlbumBlockFollows() {
        PlayerController.setQueue(
            listOf(song("a1", "A"), song("b1", "B")),
            0
        )
        PlayerController.playAfterCurrentAlbum(listOf(song("x1", "X")))

        assertEquals(
            listOf("a1", "x1", "b1"),
            PlayerController.queue.value.map { it.id }
        )
    }

    @Test
    fun addToQueueGoesAtTheVeryEndWithoutChangingCurrentTrack() {
        PlayerController.setQueue(
            listOf(song("a1", "A"), song("a2", "A")),
            1
        )
        PlayerController.addToQueue(listOf(song("x1", "X"), song("x2", "X")))

        assertEquals(
            listOf("a1", "a2", "x1", "x2"),
            PlayerController.queue.value.map { it.id }
        )
        assertEquals(1, PlayerController.index.value)
    }

    @Test
    fun switchingQueuesResetsTheSavedSnapshotPosition() {
        PlayerController.setQueue(
            listOf(song("a1", "A"), song("a2", "A")),
            0
        )
        PlayerController.setPosition(42.5)

        PlayerController.setQueue(listOf(song("b1", "B")), 0)

        assertEquals(0.0, PlayerController.position.value, 0.0001)
    }

    @Test
    fun addingToQueueKeepsTheCurrentPositionForTheSameTrack() {
        PlayerController.setQueue(
            listOf(song("a1", "A"), song("a2", "A")),
            1
        )
        PlayerController.setPosition(42.5)

        PlayerController.addToQueue(listOf(song("x1", "X")))

        assertEquals(42.5, PlayerController.position.value, 0.0001)
        assertEquals(1, PlayerController.index.value)
        assertEquals(listOf("a1", "a2", "x1"), PlayerController.queue.value.map { it.id })
    }
}
