package com.thomaswiebe.jellytune.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WhatsNewDigestTest {
    private val macStyleRelease = """
        **Meteora Music 1.4 — Performance Update**

        This update is all about making things quicker.

        What's new:
        - A focused rendering optimization pass.
        - Animation loops pause while the app is inactive.
        - Built-in GitHub update checking.

        There's a Christmas easter egg hidden in this release. Hint: hold the snowflake button. 🎄

        - Version 1.4 (build 5)
        - Universal build (Apple silicon + Intel), macOS 26 or newer
        - Signed with an Apple Development certificate (not notarized).
        - DMG SHA-256: `a3441ff5`

        **Install:** open the DMG and drag Meteora Music to Applications.
    """.trimIndent()

    private val androidChristmasRelease = """
        🎄 **Meteora Music 1.4 — Christmas 2026 Edition** 🎄

        **Christmas message**

        > **Merry Christmas**
        > **and Happy New Year!**

        What's new in the Christmas release:
        - Snowfall on the launch splash, plus a snowflake button.
        - A one-time Christmas thank-you card.
        - The longer 3.62-second launch splash.
        - A new Joy to the World startup chime.

        - Android 8.0+
        - Version 1.4 (build 5)
        - Debug-signed sideload APK
        - SHA-256: `c74d5a3f`
    """.trimIndent()

    @Test
    fun keepsWhatsNewBulletsAndTheEasterEggAsItsOwnBullet() {
        val bullets = WhatsNewDigest.bullets(macStyleRelease)
        assertEquals(4, bullets.size)
        assertEquals("A focused rendering optimization pass.", bullets[0])
        assertEquals("Animation loops pause while the app is inactive.", bullets[1])
        assertEquals("Built-in GitHub update checking.", bullets[2])
        assertTrue(bullets[3].contains("easter egg"))
        assertTrue(bullets[3].contains("hold the snowflake button"))
    }

    @Test
    fun androidChristmasReleaseDropsInstallNotesAndChecksums() {
        val bullets = WhatsNewDigest.bullets(androidChristmasRelease)
        assertEquals(4, bullets.size)
        assertTrue(bullets.all { it.startsWith("S") || it.startsWith("A") || it.startsWith("The") })
        assertFalse(bullets.any { it.contains("SHA-256") })
        assertFalse(bullets.any { it.contains("Android 8.0+") })
        assertFalse(bullets.any { it.contains("Version 1.4") })
        assertFalse(bullets.any { it.contains("Debug-signed") })
    }

    @Test
    fun fallsBackToBulletsWithoutMetadataWhenThereIsNoWhatsNewHeading() {
        val notes = """
            Meteora Music 1.5

            - A new lyrics view.
            - Faster album loading.
            - Version 1.5 (build 6)
            - SHA-256: abcdef
        """.trimIndent()
        assertEquals(
            listOf("A new lyrics view.", "Faster album loading."),
            WhatsNewDigest.bullets(notes)
        )
    }

    @Test
    fun emptyNotesProduceNoBullets() {
        assertTrue(WhatsNewDigest.bullets("").isEmpty())
    }

    @Test
    fun christmasReleaseWithoutItsOwnHintStillGetsTheHintBullet() {
        val info = WhatsNewInfo("1.4", androidChristmasRelease, null)
        assertEquals(5, info.bullets.size)
        assertEquals(WhatsNewDigest.CHRISTMAS_EGG_HINT, info.bullets.last())
        assertEquals(1, info.bullets.count { it.contains("easter egg") })
    }

    @Test
    fun aHintInTheReleaseBodyIsNotDuplicated() {
        val info = WhatsNewInfo("1.4", macStyleRelease, null)
        assertEquals(4, info.bullets.size)
        assertEquals(1, info.bullets.count { it.contains("easter egg") })
    }
}
