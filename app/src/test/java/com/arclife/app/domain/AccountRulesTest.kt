package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PhoneRulesTest {
    private val india = PhoneRules.INDIA

    @Test fun indiaIsDefaultAndFirst() {
        assertEquals("IN", PhoneRules.countries.first().iso)
        assertEquals("+91", PhoneRules.byIso(null).dialCode)
    }

    @Test fun validIndianNumbers() {
        assertNull(PhoneRules.validate("9876543210", india))
        assertNull(PhoneRules.validate("98765 43210", india))
        assertEquals("+919876543210", PhoneRules.e164("+91 98765-43210", india))
        assertEquals("+919876543210", PhoneRules.e164("09876543210", india))
        assertEquals("+919876543210", PhoneRules.e164("919876543210", india))
    }

    @Test fun invalidIndianNumbers() {
        assertNotNull(PhoneRules.validate("", india))
        assertNotNull(PhoneRules.validate("98765", india))
        assertNotNull(PhoneRules.validate("98765432101234", india))
        assertNotNull(PhoneRules.validate("5876543210", india)) // must start 6-9
        assertNotNull(PhoneRules.validate("9999999999", india)) // all same digit
        assertNotNull(PhoneRules.validate("98765abcde", india))
        assertNull(PhoneRules.e164("12345", india))
    }

    @Test fun otherCountries() {
        val us = PhoneRules.byIso("US")
        assertEquals("+12025550123", PhoneRules.e164("202 555 0123", us))
        assertNotNull(PhoneRules.validate("202555", us))
    }

    @Test fun displayAndMask() {
        assertEquals("+91 98765 43210", PhoneRules.display("+919876543210"))
        val masked = PhoneRules.display("+919876543210", mask = true)
        assertTrue(masked.startsWith("+91 98"))
        assertTrue(masked.endsWith("10"))
        assertFalse(masked.contains("765"))
    }

    @Test fun otpFormat() {
        assertTrue(PhoneRules.isValidOtp("123456"))
        assertFalse(PhoneRules.isValidOtp("12345"))
        assertFalse(PhoneRules.isValidOtp("12a456"))
    }
}

class OtpMachineTest {
    private val phone = "+919876543210"

    private fun codeState(now: Long = 1_000L): OtpState {
        var s: OtpState = OtpState.EnterPhone()
        s = OtpMachine.reduce(s, OtpEvent.Submit(phone))
        return OtpMachine.reduce(s, OtpEvent.CodeSent("vid-1", now))
    }

    @Test fun happyPath() {
        var s: OtpState = OtpState.EnterPhone()
        s = OtpMachine.reduce(s, OtpEvent.Submit(phone))
        assertTrue(s is OtpState.Sending)
        s = OtpMachine.reduce(s, OtpEvent.CodeSent("vid-1", 0L))
        assertTrue(s is OtpState.EnterCode)
        s = OtpMachine.reduce(s, OtpEvent.EnterCode("123456"))
        assertTrue((s as OtpState.EnterCode).verifying)
        s = OtpMachine.reduce(s, OtpEvent.Success)
        assertEquals(OtpState.SignedIn, s)
    }

    @Test fun resendTimerIs60Seconds() {
        val s = codeState(now = 0L)
        assertEquals(60, OtpMachine.secondsUntilResend(s, 0L))
        assertEquals(1, OtpMachine.secondsUntilResend(s, 59_500L))
        assertFalse(OtpMachine.canResend(s, 59_999L))
        assertTrue(OtpMachine.canResend(s, 60_000L))
        // Too early: nothing happens.
        assertEquals(s, OtpMachine.reduce(s, OtpEvent.Resend(10_000L)))
        // After 60 s: back to Sending; a new CodeSent restarts the timer.
        val sending = OtpMachine.reduce(s, OtpEvent.Resend(60_000L))
        assertTrue(sending is OtpState.Sending)
        val again = OtpMachine.reduce(sending, OtpEvent.CodeSent("vid-2", 60_000L)) as OtpState.EnterCode
        assertEquals("vid-2", again.verificationId)
        assertEquals(120_000L, again.resendAt)
        assertEquals(1, again.resends)
    }

    @Test fun atMostThreeResends() {
        var s = codeState(now = 0L)
        var now = 0L
        repeat(OtpMachine.MAX_RESENDS) {
            now += 60_000L
            s = OtpMachine.reduce(s, OtpEvent.Resend(now))
            s = OtpMachine.reduce(s, OtpEvent.CodeSent("vid", now))
        }
        assertEquals(3, (s as OtpState.EnterCode).resends)
        assertFalse(OtpMachine.canResend(s, now + 600_000L))
        assertEquals(s, OtpMachine.reduce(s, OtpEvent.Resend(now + 600_000L)))
    }

    @Test fun badCodeShowsErrorAndKeepsScreen() {
        val s = OtpMachine.reduce(codeState(), OtpEvent.EnterCode("12")) as OtpState.EnterCode
        assertNotNull(s.error)
        assertFalse(s.verifying)
        val failed = OtpMachine.reduce(
            OtpMachine.reduce(s, OtpEvent.EnterCode("123456")),
            OtpEvent.Failed(OtpMachine.messageFor("ERROR_INVALID_VERIFICATION_CODE"))
        ) as OtpState.EnterCode
        assertTrue(failed.error!!.contains("wrong"))
        assertFalse(failed.verifying)
    }

    @Test fun sendFailureReturnsToPhoneWithMessage() {
        val s = OtpMachine.reduce(OtpMachine.reduce(OtpState.EnterPhone(), OtpEvent.Submit(phone)), OtpEvent.Failed("No internet"))
        assertEquals(OtpState.EnterPhone("No internet"), s)
    }

    @Test fun autoReadSignsInWithoutTyping() {
        val sending = OtpMachine.reduce(OtpState.EnterPhone(), OtpEvent.Submit(phone))
        assertTrue(OtpMachine.reduce(sending, OtpEvent.AutoVerified) is OtpState.Verifying)
        val code = OtpMachine.reduce(codeState(), OtpEvent.AutoVerified) as OtpState.EnterCode
        assertTrue(code.verifying)
    }

    @Test fun changeNumber() {
        assertEquals(OtpState.EnterPhone(), OtpMachine.reduce(codeState(), OtpEvent.ChangeNumber))
    }

    @Test fun friendlyMessages() {
        assertTrue(OtpMachine.messageFor("ERROR_TOO_MANY_REQUESTS").contains("Too many"))
        assertTrue(OtpMachine.messageFor("NETWORK").contains("internet"))
        assertEquals("x", OtpMachine.messageFor("UNKNOWN", "x"))
    }
}

class SyncPlannerTest {
    @Test fun firstSyncUploadsLocalAndDownloadsRemoteNeverDeletes() {
        val p = SyncPlanner.plan(mapOf("a" to "1"), mapOf("b" to "2"), emptyMap())
        assertEquals(setOf("a"), p.upload)
        assertEquals(setOf("b"), p.download)
        assertTrue(p.deleteLocal.isEmpty() && p.deleteRemote.isEmpty())
    }

    @Test fun deletionsTravelBothWays() {
        val base = mapOf("a" to "1", "b" to "2")
        // "a" deleted here -> delete in cloud; "b" deleted in the cloud -> delete here.
        val p = SyncPlanner.plan(local = mapOf("b" to "2"), remote = mapOf("a" to "1"), base = base)
        assertEquals(setOf("a"), p.deleteRemote)
        assertEquals(setOf("b"), p.deleteLocal)
    }

    @Test fun editsWinFromTheSideThatChanged() {
        val base = mapOf("a" to "1", "b" to "1")
        val p = SyncPlanner.plan(mapOf("a" to "2", "b" to "1"), mapOf("a" to "1", "b" to "3"), base)
        assertEquals(setOf("a"), p.upload)
        assertEquals(setOf("b"), p.download)
    }

    @Test fun bothChangedPhoneWins() {
        val p = SyncPlanner.plan(mapOf("a" to "2"), mapOf("a" to "3"), mapOf("a" to "1"))
        assertEquals(setOf("a"), p.upload)
    }

    @Test fun nothingToDo() {
        assertTrue(SyncPlanner.plan(mapOf("a" to "1"), mapOf("a" to "1"), emptyMap()).isEmpty)
    }

    @Test fun hashIgnoresNumberTypesAndKeyOrder() {
        val local = linkedMapOf<String, Any?>("kcal" to 250, "g" to 70.0f, "name" to "Dal")
        val remote = linkedMapOf<String, Any?>("name" to "Dal", "g" to 70.0, "kcal" to 250L)
        assertEquals(SyncPlanner.hash(local), SyncPlanner.hash(remote))
        assertFalse(SyncPlanner.hash(local) == SyncPlanner.hash(local + ("kcal" to 251)))
    }
}
