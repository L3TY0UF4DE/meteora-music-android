package com.thomaswiebe.jellytune.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SemanticVersionTest {
    @Test
    fun parsesReleaseTagsTheWayTheMacAppDoes() {
        assertEquals(SemanticVersion(listOf(1, 4)), SemanticVersion.parse("v1.4-christmas"))
        assertEquals(SemanticVersion(listOf(1, 5, 2)), SemanticVersion.parse("release-1.5.2"))
        assertEquals("1.4", SemanticVersion.parse("v1.4-christmas")!!.displayString)
        assertNull(SemanticVersion.parse("not-a-version"))
    }

    @Test
    fun comparesMissingComponentsAsZero() {
        val current = SemanticVersion.parse("1.4")!!
        val newer = SemanticVersion.parse("1.4.1")
        val future = SemanticVersion.parse("1.5")
        assertNotNull(newer)
        assertTrue(newer!! > current)
        assertTrue(future!! > current)
        assertFalse(current > current)
    }

    @Test
    fun comparesEachComponentNumerically() {
        assertTrue(SemanticVersion.parse("1.10")!! > SemanticVersion.parse("1.9")!!)
        assertTrue(SemanticVersion.parse("2.0")!! > SemanticVersion.parse("1.99")!!)
        assertEquals(
            0,
            SemanticVersion.parse("1.4.0")!!.compareTo(SemanticVersion.parse("1.4")!!)
        )
    }
}
