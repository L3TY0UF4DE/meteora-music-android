package com.thomaswiebe.jellytune.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SantaGameEngineTest {
    @Test
    fun santaStartsOnTheGroundAtTheStart() {
        val snapshot = SantaGameEngine().snapshot
        assertEquals(SantaGameLevel.START_X, snapshot.santaX, 0.01f)
        assertEquals(SantaGameLevel.GROUND_TOP, snapshot.santaY, 0.01f)
        assertTrue(snapshot.grounded)
        assertTrue(snapshot.rescued.isEmpty())
        assertFalse(snapshot.won)
        assertEquals(6, SantaGameLevel.presents.size)
        assertEquals(6, SantaGameLevel.TOTAL_PRESENTS)
    }

    @Test
    fun jumpRisesThenLandsBackOnTheGround() {
        val engine = SantaGameEngine()
        engine.pressJump()
        var peak = engine.snapshot.santaY
        repeat(90) {
            engine.tick()
            peak = maxOf(peak, engine.snapshot.santaY)
        }
        assertTrue("jump should rise close to the macOS arc", peak > SantaGameLevel.GROUND_TOP + 100f)
        assertEquals(SantaGameLevel.GROUND_TOP, engine.snapshot.santaY, 0.6f)
        assertTrue(engine.snapshot.grounded)
    }

    @Test
    fun rightAndLeftMoveAndTurnSanta() {
        val engine = SantaGameEngine()
        engine.setRight(true)
        repeat(30) { engine.tick() }
        val afterRight = engine.snapshot.santaX
        assertTrue(afterRight > SantaGameLevel.START_X + 50f)
        assertTrue(engine.snapshot.facingRight)

        engine.setRight(false)
        engine.setLeft(true)
        repeat(120) { engine.tick() }
        assertFalse(engine.snapshot.facingRight)
        assertTrue(engine.snapshot.santaX >= 12f)
        assertTrue(engine.snapshot.santaX < afterRight)
    }

    @Test
    fun firstLedgePresentIsRescuedOnContact() {
        val engine = SantaGameEngine(
            SantaGameSnapshot(santaX = 320f, santaY = 140f)
        )
        engine.tick()
        assertTrue(engine.snapshot.rescued.contains(0))
        assertEquals(1, engine.snapshot.rescued.size)
    }

    @Test
    fun snowmanRespawnsSantaAtTheCheckpoint() {
        val engine = SantaGameEngine(
            SantaGameSnapshot(santaX = 1065f, santaY = 70f)
        )
        engine.setRight(true)
        var respawned: SantaGameSnapshot? = null
        repeat(60) {
            engine.tick()
            if (respawned == null && engine.snapshot.invincibleUntil > engine.snapshot.time) {
                respawned = engine.snapshot
            }
        }
        assertNotNull("Santa should have hit the first snowman", respawned)
        assertEquals(910f, respawned!!.santaX, 0.01f)
        assertEquals(SantaGameLevel.GROUND_TOP, respawned.santaY, 0.01f)
        assertTrue(respawned.grounded)
        assertTrue(respawned.hint.contains("snowman"))
        assertTrue(respawned.invincibleUntil > respawned.time)
    }

    @Test
    fun fallingIntoAGapRespawnsAtTheLastSnowbank() {
        val engine = SantaGameEngine(
            SantaGameSnapshot(santaX = 780f, santaY = 70f)
        )
        var respawned: SantaGameSnapshot? = null
        repeat(180) {
            engine.tick()
            if (respawned == null && engine.snapshot.invincibleUntil > engine.snapshot.time) {
                respawned = engine.snapshot
            }
        }
        assertNotNull("Santa should fall through the gap", respawned)
        assertTrue(respawned!!.grounded)
        assertTrue(respawned.hint.contains("snowbank"))
        assertTrue(respawned.santaY < 100f)
    }

    @Test
    fun sleighAsksForAllPresentsFirst() {
        val engine = SantaGameEngine(
            SantaGameSnapshot(santaX = 2790f, santaY = 70f)
        )
        engine.tick()
        assertFalse(engine.snapshot.won)
        assertEquals("Rescue all 6 presents first!", engine.snapshot.hint)
    }

    @Test
    fun allPresentsPlusTheSleighWinsAndStopsTheClock() {
        val allPresents = SantaGameLevel.presents.map { it.id }.toSet()
        val engine = SantaGameEngine(
            SantaGameSnapshot(santaX = 2790f, santaY = 70f, rescued = allPresents)
        )
        engine.tick()
        assertTrue(engine.snapshot.won)
        val wonAt = engine.snapshot.time
        engine.tick()
        assertEquals(wonAt, engine.snapshot.time, 0.0001f)
    }

    @Test
    fun restartClearsTheRunAndTheWin() {
        val allPresents = SantaGameLevel.presents.map { it.id }.toSet()
        val engine = SantaGameEngine(
            SantaGameSnapshot(santaX = 2790f, santaY = 70f, rescued = allPresents)
        )
        engine.tick()
        assertTrue(engine.snapshot.won)
        engine.restart()
        assertFalse(engine.snapshot.won)
        assertEquals(SantaGameLevel.START_X, engine.snapshot.santaX, 0.01f)
        assertTrue(engine.snapshot.rescued.isEmpty())
    }
}
