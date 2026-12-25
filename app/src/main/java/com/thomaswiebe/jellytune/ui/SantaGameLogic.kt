package com.thomaswiebe.jellytune.ui

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Santa's Present Rescue — the pure game model, ported from the macOS build.
 * World units match MacSantaGameView.swift so the level layout, jump arc and
 * timings stay identical. No Android or Compose types live here, which keeps
 * the gameplay testable on the JVM.
 */

enum class SantaPlatformKind { GROUND, LEDGE }

data class SantaPlatform(
    val x: Float,
    val top: Float,
    val width: Float,
    val height: Float,
    val kind: SantaPlatformKind
)

data class SantaPresent(val id: Int, val x: Float, val y: Float)

data class SantaHazard(val x: Float)

object SantaGameLevel {
    const val WIDTH = 3000f
    const val HEIGHT = 540f
    const val SANTA_WIDTH = 34f
    const val SANTA_HEIGHT = 58f
    const val GROUND_TOP = 70f
    const val START_X = 90f
    const val SLEIGH_X = 2810f
    const val TOTAL_PRESENTS = 6

    val SLEIGH_LEFT = SLEIGH_X - 52f
    const val SLEIGH_WIDTH = 104f
    const val SLEIGH_HEIGHT = 90f

    val surfaces = listOf(
        SantaPlatform(0f, 70f, 760f, 70f, SantaPlatformKind.GROUND),
        SantaPlatform(850f, 70f, 930f, 70f, SantaPlatformKind.GROUND),
        SantaPlatform(1870f, 70f, 1130f, 70f, SantaPlatformKind.GROUND),
        SantaPlatform(245f, 140f, 150f, 22f, SantaPlatformKind.LEDGE),
        SantaPlatform(470f, 235f, 130f, 22f, SantaPlatformKind.LEDGE),
        SantaPlatform(650f, 330f, 120f, 22f, SantaPlatformKind.LEDGE),
        SantaPlatform(930f, 140f, 150f, 22f, SantaPlatformKind.LEDGE),
        SantaPlatform(1160f, 235f, 130f, 22f, SantaPlatformKind.LEDGE),
        SantaPlatform(1380f, 150f, 140f, 22f, SantaPlatformKind.LEDGE),
        SantaPlatform(1590f, 260f, 120f, 22f, SantaPlatformKind.LEDGE),
        SantaPlatform(1940f, 140f, 150f, 22f, SantaPlatformKind.LEDGE),
        SantaPlatform(2160f, 235f, 130f, 22f, SantaPlatformKind.LEDGE),
        SantaPlatform(2400f, 150f, 140f, 22f, SantaPlatformKind.LEDGE),
        SantaPlatform(2600f, 250f, 120f, 22f, SantaPlatformKind.LEDGE)
    )

    val presents = listOf(
        SantaPresent(id = 0, x = 320f, y = 158f),
        SantaPresent(id = 1, x = 535f, y = 253f),
        SantaPresent(id = 2, x = 710f, y = 348f),
        SantaPresent(id = 3, x = 1225f, y = 253f),
        SantaPresent(id = 4, x = 1650f, y = 278f),
        SantaPresent(id = 5, x = 2225f, y = 253f)
    )

    val hazards = listOf(
        SantaHazard(1120f),
        SantaHazard(1460f),
        SantaHazard(2350f)
    )

    /** The snowbank to return to after a snowman or a fall. */
    fun checkpointFor(x: Float): Pair<Float, Float> = when {
        x < 850f -> START_X to GROUND_TOP
        x < 1870f -> 910f to GROUND_TOP
        else -> 1930f to GROUND_TOP
    }
}

data class SantaGameSnapshot(
    val santaX: Float = SantaGameLevel.START_X,
    val santaY: Float = SantaGameLevel.GROUND_TOP,
    val velocityX: Float = 0f,
    val velocityY: Float = 0f,
    val grounded: Boolean = true,
    val facingRight: Boolean = true,
    val rescued: Set<Int> = emptySet(),
    val won: Boolean = false,
    val time: Float = 0f,
    val lastGroundedTime: Float = 0f,
    val invincibleUntil: Float = 0f,
    val hint: String = "",
    val hintUntil: Float = 0f
)

class SantaGameEngine(initial: SantaGameSnapshot = SantaGameSnapshot()) {
    var snapshot: SantaGameSnapshot = initial
        private set

    private var leftHeld = false
    private var rightHeld = false
    private var jumpBufferedUntil = -1f
    private var leftNudgeUntil = -1f
    private var rightNudgeUntil = -1f

    fun restart() {
        leftHeld = false
        rightHeld = false
        jumpBufferedUntil = -1f
        leftNudgeUntil = -1f
        rightNudgeUntil = -1f
        snapshot = SantaGameSnapshot()
    }

    fun setLeft(held: Boolean) {
        if (held && !leftHeld) leftNudgeUntil = snapshot.time + 0.18f
        leftHeld = held
    }

    fun setRight(held: Boolean) {
        if (held && !rightHeld) rightNudgeUntil = snapshot.time + 0.18f
        rightHeld = held
    }

    fun pressJump() {
        jumpBufferedUntil = snapshot.time + 0.14f
    }

    fun clearInputs() {
        leftHeld = false
        rightHeld = false
        jumpBufferedUntil = -1f
        leftNudgeUntil = -1f
        rightNudgeUntil = -1f
    }

    fun tick(dt: Float = 1f / 60f) {
        var s = snapshot
        if (s.won) return

        s = s.copy(time = s.time + dt)

        val leftActive = leftHeld || s.time < leftNudgeUntil
        val rightActive = rightHeld || s.time < rightNudgeUntil
        val direction = (if (rightActive) 1 else 0) - (if (leftActive) 1 else 0)
        if (direction != 0) s = s.copy(facingRight = direction > 0)

        val targetSpeed = direction * 285f
        val responsiveness = if (direction == 0) 17f else 12f
        var velocityX = s.velocityX + (targetSpeed - s.velocityX) * min(1f, dt * responsiveness)
        if (direction == 0 && abs(velocityX) < 0.8f) velocityX = 0f

        var santaX = s.santaX + velocityX * dt
        if (santaX < 12f) {
            santaX = 12f
            velocityX = max(0f, velocityX)
        } else if (santaX > SantaGameLevel.WIDTH - SantaGameLevel.SANTA_WIDTH - 12f) {
            santaX = SantaGameLevel.WIDTH - SantaGameLevel.SANTA_WIDTH - 12f
            velocityX = min(0f, velocityX)
        }

        var velocityY = s.velocityY
        var grounded = s.grounded
        var lastGroundedTime = s.lastGroundedTime
        if (jumpBufferedUntil >= s.time &&
            (s.grounded || s.time - s.lastGroundedTime < 0.10f)
        ) {
            velocityY = 730f
            grounded = false
            lastGroundedTime = -100f
            jumpBufferedUntil = -1f
        }

        val previousY = s.santaY
        velocityY -= 1900f * dt
        val nextY = s.santaY + velocityY * dt
        var landingTop: Float? = null
        if (velocityY <= 0f) {
            for (platform in SantaGameLevel.surfaces) {
                val overlapsHorizontally =
                    santaX + SantaGameLevel.SANTA_WIDTH - 2f > platform.x &&
                        santaX + 2f < platform.x + platform.width
                val crossesTop = previousY >= platform.top - 0.5f && nextY <= platform.top
                if (overlapsHorizontally && crossesTop) {
                    if (landingTop == null || platform.top > landingTop) landingTop = platform.top
                }
            }
        }

        var santaY: Float
        if (landingTop != null) {
            santaY = landingTop
            velocityY = 0f
            grounded = true
            lastGroundedTime = s.time
        } else {
            santaY = nextY
            grounded = false
        }

        s = s.copy(
            santaX = santaX,
            santaY = santaY,
            velocityX = velocityX,
            velocityY = velocityY,
            grounded = grounded,
            lastGroundedTime = lastGroundedTime
        )

        val bodyX = s.santaX + 3f
        val bodyY = s.santaY + 2f
        val bodyWidth = SantaGameLevel.SANTA_WIDTH - 6f
        val bodyHeight = SantaGameLevel.SANTA_HEIGHT - 2f

        val rescuedBefore = s.rescued.size
        var rescued = s.rescued
        for (present in SantaGameLevel.presents) {
            if (present.id in rescued) continue
            if (overlaps(
                    bodyX, bodyY, bodyWidth, bodyHeight,
                    present.x - 16f, present.y - 16f, 32f, 32f
                )
            ) {
                rescued = rescued + present.id
            }
        }
        if (rescued.size != s.rescued.size) s = s.copy(rescued = rescued)
        if (rescuedBefore < SantaGameLevel.TOTAL_PRESENTS &&
            s.rescued.size == SantaGameLevel.TOTAL_PRESENTS
        ) {
            s = s.copy(hint = "All presents rescued — get to the sleigh!", hintUntil = s.time + 3.2f)
        }

        if (s.santaY < -110f) {
            snapshot = respawn(s, "Whoops! Back to the last snowbank.")
            return
        }

        if (s.time >= s.invincibleUntil) {
            for (hazard in SantaGameLevel.hazards) {
                if (overlaps(
                        bodyX, bodyY, bodyWidth, bodyHeight,
                        hazard.x - 16f, SantaGameLevel.GROUND_TOP, 32f, 54f
                    )
                ) {
                    snapshot = respawn(s, "Whoops! Watch out for the snowman.")
                    return
                }
            }
        }

        if (s.rescued.size == SantaGameLevel.TOTAL_PRESENTS) {
            if (overlaps(
                    bodyX, bodyY, bodyWidth, bodyHeight,
                    SantaGameLevel.SLEIGH_LEFT,
                    SantaGameLevel.GROUND_TOP,
                    SantaGameLevel.SLEIGH_WIDTH,
                    SantaGameLevel.SLEIGH_HEIGHT
                )
            ) {
                s = s.copy(won = true, hint = "", hintUntil = 0f)
            }
        } else if (s.time > s.hintUntil && overlaps(
                bodyX, bodyY, bodyWidth, bodyHeight,
                SantaGameLevel.SLEIGH_LEFT - 18f,
                SantaGameLevel.GROUND_TOP - 18f,
                SantaGameLevel.SLEIGH_WIDTH + 36f,
                SantaGameLevel.SLEIGH_HEIGHT + 36f
            )
        ) {
            s = s.copy(
                hint = "Rescue all ${SantaGameLevel.TOTAL_PRESENTS} presents first!",
                hintUntil = s.time + 2f
            )
        }

        snapshot = s
    }

    private fun respawn(s: SantaGameSnapshot, reason: String): SantaGameSnapshot {
        val checkpoint = SantaGameLevel.checkpointFor(s.santaX)
        return s.copy(
            santaX = checkpoint.first,
            santaY = checkpoint.second,
            velocityX = 0f,
            velocityY = 0f,
            grounded = true,
            lastGroundedTime = s.time,
            invincibleUntil = s.time + 1.5f,
            hint = reason,
            hintUntil = s.time + 2.2f
        )
    }
}

private fun overlaps(
    ax: Float, ay: Float, aw: Float, ah: Float,
    bx: Float, by: Float, bw: Float, bh: Float
): Boolean = ax < bx + bw && ax + aw > bx && ay < by + bh && ay + ah > by
