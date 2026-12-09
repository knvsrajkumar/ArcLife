package com.arclife.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EmailRulesTest {
    @Test fun validEmails() {
        listOf("a@b.co", "ravi.kumar+arc@gmail.com", "  user@mail.example.in ", "o'neil@x.org").forEach {
            assertNull(it, EmailRules.emailError(it))
        }
    }

    @Test fun invalidEmails() {
        listOf("", "   ", "plain", "a@b", "a@b.c", "@b.com", "a@.com", "a b@c.com", "a..b@c.com", "a@b..com").forEach {
            assertNotNull(it, EmailRules.emailError(it))
        }
    }

    @Test fun passwordRules() {
        assertNotNull(EmailRules.passwordError("", signUp = false))
        assertNull(EmailRules.passwordError("x", signUp = false)) // sign-in: Firebase decides
        assertNotNull(EmailRules.passwordError("abc12", signUp = true)) // too short
        assertNotNull(EmailRules.passwordError("abcdefgh", signUp = true)) // no digit
        assertNotNull(EmailRules.passwordError("12345678", signUp = true)) // no letter
        assertNull(EmailRules.passwordError("arclife24", signUp = true))
        assertNotNull(EmailRules.confirmError("arclife24", "arclife25"))
        assertNull(EmailRules.confirmError("arclife24", "arclife24"))
    }

    @Test fun emailAuthErrors() {
        assertTrue(AuthErrors.messageFor("ERROR_WRONG_PASSWORD").contains("Wrong"))
        assertTrue(AuthErrors.messageFor("ERROR_INVALID_CREDENTIAL").contains("Wrong"))
        assertTrue(AuthErrors.messageFor("ERROR_EMAIL_ALREADY_IN_USE").contains("already exists"))
        assertEquals(AuthErrors.DIFFERENT_METHOD, AuthErrors.messageFor("ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL"))
        assertTrue(AuthErrors.messageFor("ERROR_CREDENTIAL_ALREADY_IN_USE").contains("different"))
        // Unknown email codes fall through to the shared phone/network messages.
        assertTrue(AuthErrors.messageFor("ERROR_NETWORK_REQUEST_FAILED").contains("internet"))
    }
}

class PhoneErrorMappingTest {
    @Test fun billingQuotaAndNotAllowedSayUseGoogleOrEmail() {
        listOf("ERROR_QUOTA_EXCEEDED", "ERROR_OPERATION_NOT_ALLOWED", "BILLING_NOT_ENABLED").forEach {
            assertEquals(it, OtpMachine.PHONE_UNAVAILABLE, OtpMachine.messageFor(it))
        }
        assertEquals("Mobile OTP isn't available right now. Please use Google or Email.", OtpMachine.PHONE_UNAVAILABLE)
    }

    @Test fun rawFirebaseMessagesAreRecognised() {
        assertEquals(OtpMachine.PHONE_UNAVAILABLE, OtpMachine.messageFor(null, "An internal error has occurred. [ BILLING_NOT_ENABLED ]"))
        assertEquals(OtpMachine.PHONE_UNAVAILABLE, OtpMachine.messageFor(null, "Exceeded quota for verifying phone numbers"))
        assertEquals(OtpMachine.PHONE_UNAVAILABLE, OtpMachine.messageFor(null, "This operation is not allowed. OPERATION_NOT_ALLOWED"))
        assertFalse(OtpMachine.isPhoneUnavailable("Network error"))
        assertFalse(OtpMachine.isPhoneUnavailable(null))
    }

    @Test fun otherPhoneErrorsAreClear() {
        assertTrue(OtpMachine.messageFor("ERROR_INVALID_PHONE_NUMBER").contains("isn't valid"))
        assertTrue(OtpMachine.messageFor("ERROR_INVALID_VERIFICATION_CODE").contains("wrong"))
        assertTrue(OtpMachine.messageFor("ERROR_TOO_MANY_REQUESTS").contains("Too many"))
        assertTrue(OtpMachine.messageFor("ERROR_SESSION_EXPIRED").contains("expired"))
    }
}

class RemoteConfigFlagTest {
    @Test fun phoneLoginDefaultsToOn() {
        assertTrue(LoginFlags.PHONE_LOGIN_DEFAULT)
        assertTrue(LoginFlags.phoneLoginEnabled(null))
        assertTrue(LoginFlags.phoneLoginEnabled(""))
        assertTrue(LoginFlags.phoneLoginEnabled("garbage"))
        assertTrue(LoginFlags.phoneLoginEnabled("true"))
    }

    @Test fun phoneLoginCanBeTurnedOff() {
        listOf("false", "FALSE", " false ", "0", "off", "no").forEach { assertFalse(it, LoginFlags.phoneLoginEnabled(it)) }
        assertEquals("phone_login_enabled", LoginFlags.PHONE_LOGIN_ENABLED)
    }
}

class CloudAiFallbackTest {
    @Test fun notDeployedOrUnreachableFallsBack() {
        assertTrue(CloudAiFallback.isNotDeployed("NOT_FOUND", hasDetails = false, message = "NOT_FOUND"))
        assertTrue(CloudAiFallback.isNotDeployed("UNAVAILABLE", hasDetails = false, message = null))
        assertTrue(CloudAiFallback.isNotDeployed("INTERNAL", hasDetails = false, message = "INTERNAL"))
        assertTrue(CloudAiFallback.isNotDeployed("INTERNAL", hasDetails = false, message = ""))
    }

    @Test fun realServerErrorsDoNotFallBack() {
        assertFalse(CloudAiFallback.isNotDeployed("INTERNAL", hasDetails = true, message = "INTERNAL"))
        assertFalse(CloudAiFallback.isNotDeployed("INTERNAL", hasDetails = false, message = "Groq failed: model overloaded"))
        assertFalse(CloudAiFallback.isNotDeployed("RESOURCE_EXHAUSTED", hasDetails = false, message = null))
        assertFalse(CloudAiFallback.isNotDeployed("UNAUTHENTICATED", hasDetails = false, message = null))
    }

    @Test fun message() {
        assertEquals("Cloud AI isn't set up yet. Try again later.", CloudAiFallback.NOT_READY)
    }
}
