package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SecurityRulesTest {

    @Test fun pinValidation() {
        assertNull(SecurityRules.validateNewPin("2580"))
        assertNull(SecurityRules.validateNewPin("90817263"))
        assertNotNull(SecurityRules.validateNewPin("123"))       // too short
        assertNotNull(SecurityRules.validateNewPin("123456789")) // too long
        assertNotNull(SecurityRules.validateNewPin("12a4"))      // not digits
        assertNotNull(SecurityRules.validateNewPin("0000"))      // repeated
        assertNotNull(SecurityRules.validateNewPin("1234"))      // ascending
        assertNotNull(SecurityRules.validateNewPin("8765"))      // descending
        assertNotNull(SecurityRules.validateNewPin("7890"))      // wraps 9 -> 0
    }

    @Test fun hashVerifiesOnlyTheRightPin() {
        val salt = SecurityRules.newSalt()
        val h = SecurityRules.hash("2580", salt, iterations = 1000)
        assertTrue(SecurityRules.verify("2580", h))
        assertFalse(SecurityRules.verify("2581", h))
        assertFalse(h.hashB64.contains("2580"))
    }

    @Test fun saltMakesHashesDifferent() {
        val a = SecurityRules.hash("2580", SecurityRules.newSalt(), 1000)
        val b = SecurityRules.hash("2580", SecurityRules.newSalt(), 1000)
        assertNotEquals(a.hashB64, b.hashB64)
    }

    @Test fun lockoutGrowsAndIsCapped() {
        assertEquals(0L, SecurityRules.lockoutMillis(4))
        assertEquals(30_000L, SecurityRules.lockoutMillis(5))
        assertEquals(30_000L, SecurityRules.lockoutMillis(9))
        assertEquals(60_000L, SecurityRules.lockoutMillis(10))
        assertEquals(120_000L, SecurityRules.lockoutMillis(15))
        assertEquals(15 * 60_000L, SecurityRules.lockoutMillis(500))
    }

    @Test fun relockTiming() {
        assertFalse(SecurityRules.shouldRelock(null, 100_000, LockTimeout.IMMEDIATE))
        assertTrue(SecurityRules.shouldRelock(100_000, 100_000, LockTimeout.IMMEDIATE))
        assertFalse(SecurityRules.shouldRelock(100_000, 159_999, LockTimeout.ONE_MINUTE))
        assertTrue(SecurityRules.shouldRelock(100_000, 160_000, LockTimeout.ONE_MINUTE))
        assertEquals(LockTimeout.ONE_MINUTE, LockTimeout.from("bogus"))
    }
}
