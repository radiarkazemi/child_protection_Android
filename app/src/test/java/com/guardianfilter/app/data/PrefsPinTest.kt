package com.guardianfilter.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PrefsPinTest {
    @Test
    fun pinAndRecoveryRoundTrip() {
        val prefs = Prefs(RuntimeEnvironment.getApplication())
        val recovery = prefs.setPin("2468")
        assertTrue(prefs.isPinSet())
        assertTrue(prefs.verifyPin("2468"))
        assertFalse(prefs.verifyPin("0000"))
        assertTrue(prefs.verifyRecovery(recovery))
        assertTrue(prefs.resetPinWithRecovery(recovery, "1357"))
        assertTrue(prefs.verifyPin("1357"))
        assertFalse(prefs.verifyPin("2468"))
    }
}
