package com.thomaswiebe.jellytune.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioOutputSwitcherTest {
    @Test
    fun systemSwitcherIsOnlyUsedWhereTheApiExists() {
        assertFalse(AudioOutputSwitcher.usesSystemSwitcher(26))
        assertFalse(AudioOutputSwitcher.usesSystemSwitcher(29))
        assertFalse(AudioOutputSwitcher.usesSystemSwitcher(33))
        assertTrue(AudioOutputSwitcher.usesSystemSwitcher(34))
        assertTrue(AudioOutputSwitcher.usesSystemSwitcher(36))
    }
}
