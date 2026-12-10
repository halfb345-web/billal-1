package com.vaultx.app.vault

import org.junit.Assert.assertEquals
import org.junit.Test

class LockoutPolicyTest {
    @Test
    fun freeAttemptsThenGrowingLockout() {
        assertEquals(0, LockoutPolicy.lockoutMillis(4))
        assertEquals(30_000, LockoutPolicy.lockoutMillis(5))
        assertEquals(60_000, LockoutPolicy.lockoutMillis(6))
        assertEquals(120_000, LockoutPolicy.lockoutMillis(7))
        assertEquals(3_600_000, LockoutPolicy.lockoutMillis(40))
        assertEquals(1, LockoutPolicy.attemptsLeft(4))
        assertEquals(0, LockoutPolicy.attemptsLeft(9))
    }
}
