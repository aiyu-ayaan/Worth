package com.aiyu.worth.ui.lock

import org.junit.Assert.assertEquals
import org.junit.Test

class GateTest {
    @Test
    fun dataOpensOnlyWhenOnboardedAndUnlocked() {
        assertEquals(Gate.WELCOME, gateFor(onboarded = false, unlocked = false))
        assertEquals(Gate.WELCOME, gateFor(onboarded = false, unlocked = true))
        assertEquals(Gate.LOCKED, gateFor(onboarded = true, unlocked = false))
        assertEquals(Gate.OPEN, gateFor(onboarded = true, unlocked = true))
    }
}
