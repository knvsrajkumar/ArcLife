package com.arclife.app.data.cloud

import android.app.Activity
import com.arclife.app.domain.AuthErrors
import com.arclife.app.domain.OtpMachine
import com.google.firebase.FirebaseException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.TimeUnit

/**
 * Firebase sign-in: Google (Credential Manager), Email + password, and Mobile number + OTP
 * (the SMS is auto-read by Google Play services when possible). Also account linking and deletion.
 */
class AuthRepository {
    private val auth: FirebaseAuth? = try {
        FirebaseAuth.getInstance()
    } catch (e: Exception) {
        null // google-services.json missing in a local build: the app shows a clear message instead of crashing.
    }

    private val _user = MutableStateFlow(auth?.currentUser)
    val user: StateFlow<FirebaseUser?> = _user.asStateFlow()

    val isConfigured: Boolean get() = auth != null
    val uid: String? get() = auth?.currentUser?.uid
    val phone: String? get() = auth?.currentUser?.phoneNumber?.takeIf { it.isNotBlank() }
    val email: String? get() = auth?.currentUser?.email?.takeIf { it.isNotBlank() }

    /** Linked sign-in methods: "google.com", "password", "phone". */
    val providers: Set<String>
        get() = auth?.currentUser?.providerData.orEmpty().map { it.providerId }.filter { it != "firebase" }.toSet()

    init {
        auth?.addAuthStateListener { _user.value = it.currentUser }
    }

    interface Callbacks {
        fun onCodeSent(verificationId: String)
        /** Code read from the SMS automatically (may be null on instant verification). */
        fun onAutoVerified(smsCode: String?, credential: PhoneAuthCredential)
        fun onFailed(message: String)
    }

    private var resendToken: PhoneAuthProvider.ForceResendingToken? = null

    fun sendCode(activity: Activity, phoneE164: String, resend: Boolean, callbacks: Callbacks) {
        val a = auth ?: return callbacks.onFailed(NOT_CONFIGURED)
        a.useAppLanguage()
        val builder = PhoneAuthOptions.newBuilder(a)
            .setPhoneNumber(phoneE164)
            .setTimeout(OtpMachine.CODE_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .setActivity(activity)
            .setCallbacks(object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
                override fun onVerificationCompleted(credential: PhoneAuthCredential) {
                    callbacks.onAutoVerified(credential.smsCode, credential)
                }

                override fun onVerificationFailed(e: FirebaseException) {
                    callbacks.onFailed(phoneMessageFor(e))
                }

                override fun onCodeSent(verificationId: String, token: PhoneAuthProvider.ForceResendingToken) {
                    resendToken = token
                    callbacks.onCodeSent(verificationId)
                }
            })
        val token = resendToken
        if (resend && token != null) builder.setForceResendingToken(token)
        PhoneAuthProvider.verifyPhoneNumber(builder.build())
    }

    fun credential(verificationId: String, code: String): PhoneAuthCredential =
        PhoneAuthProvider.getCredential(verificationId, code)

    /** Signs in; throws with a friendly message on failure. */
    suspend fun signIn(credential: AuthCredential): FirebaseUser {
        val a = auth ?: throw IllegalStateException(NOT_CONFIGURED)
        val result = try {
            a.signInWithCredential(credential).await()
        } catch (e: Exception) {
            throw IllegalStateException(messageFor(e))
        }
        return result.user ?: throw IllegalStateException("Sign-in failed. Please try again.")
    }

    fun googleCredential(idToken: String): AuthCredential = GoogleAuthProvider.getCredential(idToken, null)

    fun emailCredential(email: String, password: String): AuthCredential = EmailAuthProvider.getCredential(email.trim(), password)

    suspend fun signInWithEmail(email: String, password: String): FirebaseUser = signIn(emailCredential(email, password))

    suspend fun signUpWithEmail(email: String, password: String): FirebaseUser {
        val a = auth ?: throw IllegalStateException(NOT_CONFIGURED)
        val result = guard { a.createUserWithEmailAndPassword(email.trim(), password).await() }
        return result.user ?: throw IllegalStateException("Couldn't create the account. Please try again.")
    }

    suspend fun sendPasswordReset(email: String) {
        val a = auth ?: throw IllegalStateException(NOT_CONFIGURED)
        guard { a.sendPasswordResetEmail(email.trim()).await() }
    }

    /** Adds another sign-in method to the signed-in account. */
    suspend fun link(credential: AuthCredential) {
        val user = auth?.currentUser ?: throw IllegalStateException("Sign in first.")
        guard { user.linkWithCredential(credential).await() }
        _user.value = auth?.currentUser
    }

    /** Confirms it's really the user (needed before deleting the account). */
    suspend fun reauthenticate(credential: AuthCredential) {
        val user = auth?.currentUser ?: throw IllegalStateException("Sign in first.")
        guard { user.reauthenticate(credential).await() }
    }

    /** Deletes the Firebase account itself (call [reauthenticate] first). */
    suspend fun deleteUser() {
        val user = auth?.currentUser ?: throw IllegalStateException("Sign in first.")
        guard { user.delete().await() }
        resendToken = null
    }

    private suspend fun <T> guard(block: suspend () -> T): T = try {
        block()
    } catch (e: Exception) {
        throw IllegalStateException(messageFor(e))
    }

    fun signOut() {
        auth?.signOut()
        resendToken = null
    }

    companion object {
        const val NOT_CONFIGURED = "Sign-in isn't set up in this build (google-services.json is missing)."

        /** Phone-specific: billing, quota and "operation not allowed" all mean SMS can't be sent now. */
        fun phoneMessageFor(e: Exception): String = when (e) {
            is FirebaseAuthException -> OtpMachine.messageFor(e.errorCode, e.message)
            else -> messageFor(e)
        }

        fun messageFor(e: Exception): String = when (e) {
            is FirebaseNetworkException -> OtpMachine.messageFor("NETWORK")
            is FirebaseTooManyRequestsException ->
                if (OtpMachine.isPhoneUnavailable(e.message)) OtpMachine.PHONE_UNAVAILABLE else OtpMachine.messageFor("ERROR_TOO_MANY_REQUESTS")
            is FirebaseAuthException -> AuthErrors.messageFor(e.errorCode, e.message)
            else -> OtpMachine.messageFor(null, e.message)
        }
    }
}
