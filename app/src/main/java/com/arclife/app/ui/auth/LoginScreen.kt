package com.arclife.app.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.data.cloud.AuthRepository
import com.arclife.app.data.cloud.CloudSync
import com.arclife.app.data.cloud.GoogleSignIn
import com.arclife.app.data.cloud.RemoteFlags
import com.arclife.app.data.cloud.SignInCancelled
import com.arclife.app.domain.EmailRules
import com.arclife.app.domain.OtpEvent
import com.arclife.app.domain.OtpMachine
import com.arclife.app.domain.OtpState
import com.arclife.app.domain.PhoneCountry
import com.arclife.app.domain.PhoneRules
import com.arclife.app.domain.RestoreMode
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.backup.BackupViewModel
import com.arclife.app.ui.backup.RestorePreviewDialog
import com.arclife.app.ui.common.arcFieldColors
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.BrandLogo
import com.arclife.app.ui.design.CardTitle
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.LocalBranding
import com.arclife.app.ui.theme.Arc
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.PhoneAuthCredential
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Which login option is open. */
enum class LoginMode { CHOOSE, EMAIL, PHONE }

/** Email form state: errors per field, a general message, busy flag. */
data class EmailUi(
    val signUp: Boolean = false,
    val busy: Boolean = false,
    val emailError: String? = null,
    val passwordError: String? = null,
    val message: String? = null,
    val messageIsError: Boolean = true
)

class LoginViewModel(
    private val auth: AuthRepository,
    private val sync: CloudSync,
    flags: RemoteFlags,
    private val appScope: CoroutineScope
) : ViewModel() {
    private val _state = MutableStateFlow<OtpState>(OtpState.EnterPhone())
    val state: StateFlow<OtpState> = _state.asStateFlow()

    /** Filled when Android reads the SMS for us. */
    private val _autoCode = MutableStateFlow<String?>(null)
    val autoCode: StateFlow<String?> = _autoCode.asStateFlow()

    private val _email = MutableStateFlow(EmailUi())
    val email: StateFlow<EmailUi> = _email.asStateFlow()

    private val _googleBusy = MutableStateFlow(false)
    val googleBusy: StateFlow<Boolean> = _googleBusy.asStateFlow()
    private val _googleError = MutableStateFlow<String?>(null)
    val googleError: StateFlow<String?> = _googleError.asStateFlow()

    /** Remote Config phone_login_enabled (default true). */
    val phoneEnabled: StateFlow<Boolean> = flags.phoneLoginEnabled

    val configured: Boolean get() = auth.isConfigured

    init {
        viewModelScope.launch { flags.refresh() }
    }

    // ---- Google ----

    fun signInWithGoogle(activity: Activity) {
        if (_googleBusy.value) return
        _googleError.value = null
        _googleBusy.value = true
        viewModelScope.launch {
            try {
                val token = GoogleSignIn.idToken(activity)
                auth.signIn(auth.googleCredential(token))
                afterSignIn()
            } catch (e: SignInCancelled) {
                // Picker closed: stay on the screen quietly.
            } catch (e: Exception) {
                _googleError.value = e.message ?: "Google sign-in failed. Please try again."
            } finally {
                _googleBusy.value = false
            }
        }
    }

    // ---- Email ----

    fun setSignUp(signUp: Boolean) {
        _email.value = EmailUi(signUp = signUp)
    }

    fun submitEmail(email: String, password: String, confirm: String) {
        val s = _email.value
        if (s.busy) return
        val emailError = EmailRules.emailError(email)
        val passwordError = EmailRules.passwordError(password, s.signUp)
            ?: if (s.signUp) EmailRules.confirmError(password, confirm) else null
        if (emailError != null || passwordError != null) {
            _email.value = s.copy(emailError = emailError, passwordError = passwordError, message = null)
            return
        }
        _email.value = s.copy(busy = true, emailError = null, passwordError = null, message = null)
        viewModelScope.launch {
            try {
                if (s.signUp) auth.signUpWithEmail(email, password) else auth.signInWithEmail(email, password)
                afterSignIn()
            } catch (e: Exception) {
                _email.value = _email.value.copy(busy = false, message = e.message ?: "Sign-in failed. Please try again.", messageIsError = true)
            }
        }
    }

    fun forgotPassword(email: String) {
        val error = EmailRules.emailError(email)
        if (error != null) {
            _email.value = _email.value.copy(emailError = error, message = "Enter your email above, then tap Forgot password.")
            return
        }
        _email.value = _email.value.copy(busy = true, emailError = null, message = null)
        viewModelScope.launch {
            _email.value = try {
                auth.sendPasswordReset(email)
                _email.value.copy(busy = false, message = "If an account uses ${email.trim()}, a reset link is on its way. Check your inbox and spam.", messageIsError = false)
            } catch (e: Exception) {
                _email.value.copy(busy = false, message = e.message, messageIsError = true)
            }
        }
    }

    // ---- Mobile number ----

    private fun send(e: OtpEvent) {
        _state.value = OtpMachine.reduce(_state.value, e)
    }

    private val callbacks = object : AuthRepository.Callbacks {
        override fun onCodeSent(verificationId: String) = send(OtpEvent.CodeSent(verificationId, System.currentTimeMillis()))
        override fun onAutoVerified(smsCode: String?, credential: PhoneAuthCredential) {
            _autoCode.value = smsCode
            send(OtpEvent.AutoVerified)
            signInPhone(credential)
        }
        override fun onFailed(message: String) = send(OtpEvent.Failed(message))
    }

    fun submitPhone(activity: Activity, raw: String, country: PhoneCountry) {
        val error = PhoneRules.validate(raw, country)
        if (error != null) {
            _state.value = OtpState.EnterPhone(error)
            return
        }
        val e164 = PhoneRules.e164(raw, country) ?: return
        send(OtpEvent.Submit(e164))
        auth.sendCode(activity, e164, resend = false, callbacks = callbacks)
    }

    fun resend(activity: Activity) {
        val s = _state.value as? OtpState.EnterCode ?: return
        send(OtpEvent.Resend(System.currentTimeMillis()))
        if (_state.value is OtpState.Sending) auth.sendCode(activity, s.phone, resend = true, callbacks = callbacks)
    }

    fun submitCode(code: String) {
        val s = _state.value as? OtpState.EnterCode ?: return
        send(OtpEvent.EnterCode(code))
        val now = _state.value
        if (now is OtpState.EnterCode && now.verifying) signInPhone(auth.credential(s.verificationId, code))
    }

    fun changeNumber() {
        _autoCode.value = null
        send(OtpEvent.ChangeNumber)
    }

    private fun signInPhone(credential: AuthCredential) {
        viewModelScope.launch {
            try {
                auth.signIn(credential)
                send(OtpEvent.Success)
                afterSignIn()
            } catch (e: Exception) {
                send(OtpEvent.Failed(e.message ?: "Sign-in failed. Please try again."))
            }
        }
    }

    /** First sign-in attaches this phone's existing data to the account (runs on after the screen closes). */
    private fun afterSignIn() {
        appScope.launch { sync.sync() }
    }
}

internal fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/**
 * Sign-in shown after the splash until the user is signed in: Continue with Google, Email or
 * Mobile number (hidden by the Remote Config flag phone_login_enabled), plus Restore from backup.
 * [onContinueOffline] is offered only to people who already have data on this phone (updating
 * from a local-only version) so nobody is locked out of their own data without a connection.
 */
@Composable
fun LoginScreen(
    onContinueOffline: (() -> Unit)?,
    vm: LoginViewModel = viewModel(factory = AppViewModelProvider.Factory),
    backupVm: BackupViewModel = viewModel(factory = AppViewModelProvider.Factory)
) {
    val activity = LocalContext.current.findActivity()
    val brand = LocalBranding.current
    val phoneEnabled by vm.phoneEnabled.collectAsStateWithLifecycle()
    val googleBusy by vm.googleBusy.collectAsStateWithLifecycle()
    val googleError by vm.googleError.collectAsStateWithLifecycle()
    val backupState by backupVm.state.collectAsStateWithLifecycle()
    var mode by rememberSaveable { mutableStateOf(LoginMode.CHOOSE) }
    var confirmReplace by remember { mutableStateOf(false) }
    // Remote Config can hide the mobile option while it is open: fall back to the chooser.
    val shown = if (mode == LoginMode.PHONE && !phoneEnabled) LoginMode.CHOOSE else mode

    val openBackup = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) backupVm.readFile(uri)
    }

    Box(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            BrandLogo(84.dp)
            Text(brand.displayName, style = MaterialTheme.typography.headlineMedium, color = Arc.colors.heading)
            Hint("Cloud-synced, works offline too.", textAlign = TextAlign.Center)
            if (!vm.configured) {
                Text(AuthRepository.NOT_CONFIGURED, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
            GlassCard(Modifier.fillMaxWidth(), highlight = true) {
                when (shown) {
                    LoginMode.CHOOSE -> {
                        CardTitle("Sign in")
                        ArcButton(
                            if (googleBusy) "Opening Google…" else "Continue with Google",
                            onClick = { activity?.let { vm.signInWithGoogle(it) } },
                            icon = Icons.Default.AccountCircle,
                            enabled = !googleBusy && activity != null,
                            modifier = Modifier.fillMaxWidth()
                        )
                        googleError?.let { ErrorText(it) }
                        ArcButton(
                            "Continue with Email", onClick = { mode = LoginMode.EMAIL },
                            style = ArcButtonStyle.SECONDARY, icon = Icons.Default.Email, modifier = Modifier.fillMaxWidth()
                        )
                        if (phoneEnabled) {
                            ArcButton(
                                "Continue with Mobile number", onClick = { mode = LoginMode.PHONE },
                                style = ArcButtonStyle.SECONDARY, icon = Icons.Default.Phone, modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                    LoginMode.EMAIL -> EmailCard(vm, onBack = { mode = LoginMode.CHOOSE })
                    LoginMode.PHONE -> PhoneCard(vm, activity, onBack = { mode = LoginMode.CHOOSE })
                }
            }
            ArcButton(
                if (backupState.busy) "Reading backup…" else "Restore from backup",
                onClick = { openBackup.launch(arrayOf("application/json", "application/octet-stream", "*/*")) },
                style = ArcButtonStyle.GHOST, compact = true, enabled = !backupState.busy
            )
            backupState.message?.let {
                Text(
                    it, style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center,
                    color = if (backupState.isError) MaterialTheme.colorScheme.error else Arc.colors.muted
                )
            }
            if (onContinueOffline != null) {
                ArcButton("Use offline for now", onClick = onContinueOffline, style = ArcButtonStyle.GHOST, compact = true)
                Hint("Your data stays on this phone; sign in later to back it up to the cloud.", textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    backupState.pending?.let { p ->
        RestorePreviewDialog(
            backup = p,
            onMerge = { backupVm.restorePending(RestoreMode.MERGE) },
            onReplace = { confirmReplace = true },
            onCancel = backupVm::cancelPending
        )
    }
    if (confirmReplace) {
        com.arclife.app.ui.common.ConfirmDialog(
            title = "Replace your current data?",
            text = "Everything in the tables contained in this backup will be replaced. A copy of the current data is saved first.",
            confirmLabel = "Replace",
            onConfirm = {
                confirmReplace = false
                backupVm.restorePending(RestoreMode.REPLACE)
            },
            onDismiss = { confirmReplace = false }
        )
    }
}

/** supportingText for a field: a composable lambda, or null for none (same pattern as common.errorText). */
private fun supporting(text: String?): @Composable (() -> Unit)? =
    if (text == null) null else { { Text(text) } }

@Composable
private fun ErrorText(text: String) {
    Text(text, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
}

@Composable
private fun EmailCard(vm: LoginViewModel, onBack: () -> Unit) {
    val s by vm.email.collectAsStateWithLifecycle()
    var email by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    CardTitle(if (s.signUp) "Create an account" else "Sign in with Email")
    OutlinedTextField(
        value = email, onValueChange = { email = it.take(254) },
        label = { Text("Email") }, singleLine = true, isError = s.emailError != null,
        supportingText = supporting(s.emailError),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
        colors = arcFieldColors(), shape = Arc.tokens.shapeSmall, modifier = Modifier.fillMaxWidth()
    )
    OutlinedTextField(
        value = password, onValueChange = { password = it.take(128) },
        label = { Text("Password") }, singleLine = true, isError = s.passwordError != null,
        supportingText = supporting(s.passwordError ?: if (s.signUp) "At least ${EmailRules.MIN_PASSWORD} characters, with a letter and a number." else null),
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = if (s.signUp) ImeAction.Next else ImeAction.Done),
        colors = arcFieldColors(), shape = Arc.tokens.shapeSmall, modifier = Modifier.fillMaxWidth()
    )
    if (s.signUp) {
        OutlinedTextField(
            value = confirm, onValueChange = { confirm = it.take(128) },
            label = { Text("Confirm password") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            colors = arcFieldColors(), shape = Arc.tokens.shapeSmall, modifier = Modifier.fillMaxWidth()
        )
    }
    s.message?.let {
        Text(it, style = MaterialTheme.typography.bodySmall, color = if (s.messageIsError) MaterialTheme.colorScheme.error else Arc.colors.muted)
    }
    ArcButton(
        when {
            s.busy -> "Please wait…"
            s.signUp -> "Create account"
            else -> "Sign in"
        },
        onClick = { vm.submitEmail(email, password, confirm) },
        enabled = !s.busy, modifier = Modifier.fillMaxWidth()
    )
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ArcButton(
            if (s.signUp) "I have an account" else "Create account",
            onClick = { confirm = ""; vm.setSignUp(!s.signUp) }, style = ArcButtonStyle.SECONDARY, compact = true, enabled = !s.busy
        )
        if (!s.signUp) ArcButton("Forgot password", onClick = { vm.forgotPassword(email) }, style = ArcButtonStyle.GHOST, compact = true, enabled = !s.busy)
    }
    ArcButton("Other options", onClick = onBack, style = ArcButtonStyle.GHOST, compact = true)
}

@Composable
private fun PhoneCard(vm: LoginViewModel, activity: Activity?, onBack: () -> Unit) {
    val state by vm.state.collectAsStateWithLifecycle()
    val autoCode by vm.autoCode.collectAsStateWithLifecycle()
    var country by remember { mutableStateOf(PhoneRules.INDIA) }
    var number by rememberSaveable { mutableStateOf("") }
    var code by remember { mutableStateOf("") }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(state) {
        while (state is OtpState.EnterCode) {
            now = System.currentTimeMillis()
            delay(500)
        }
    }
    LaunchedEffect(autoCode) { autoCode?.let { code = it } }

    when (val s = state) {
        is OtpState.EnterPhone, is OtpState.Sending -> {
            CardTitle("Sign in with your mobile number")
            Hint("We'll send a 6-digit code by SMS. Standard SMS rates may apply.")
            Row(verticalAlignment = Alignment.CenterVertically) {
                CountryPicker(country) { country = it }
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(
                    value = number,
                    onValueChange = { v -> number = v.filter { it.isDigit() || it == ' ' || it == '+' || it == '-' }.take(16) },
                    label = { Text("Mobile number") },
                    singleLine = true,
                    isError = s is OtpState.EnterPhone && s.error != null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Done),
                    colors = arcFieldColors(),
                    shape = Arc.tokens.shapeSmall,
                    modifier = Modifier.weight(1f)
                )
            }
            (s as? OtpState.EnterPhone)?.error?.let { ErrorText(it) }
            val sending = s is OtpState.Sending
            ArcButton(
                if (sending) "Sending code…" else "Send code",
                onClick = { activity?.let { vm.submitPhone(it, number, country) } },
                enabled = !sending && number.isNotBlank() && activity != null,
                modifier = Modifier.fillMaxWidth()
            )
            ArcButton("Other options", onClick = onBack, style = ArcButtonStyle.GHOST, compact = true, enabled = !sending)
        }
        is OtpState.EnterCode -> {
            CardTitle("Enter the code")
            Hint("Sent to ${PhoneRules.display(s.phone)}. It's read automatically when possible.")
            OutlinedTextField(
                value = code,
                onValueChange = { v ->
                    code = v.filter { it.isDigit() }.take(6)
                    if (code.length == 6 && !s.verifying) vm.submitCode(code)
                },
                label = { Text("6-digit code") },
                singleLine = true,
                isError = s.error != null,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Done),
                colors = arcFieldColors(),
                shape = Arc.tokens.shapeSmall,
                modifier = Modifier.fillMaxWidth()
            )
            s.error?.let { ErrorText(it) }
            ArcButton(
                if (s.verifying) "Verifying…" else "Verify",
                onClick = { vm.submitCode(code) },
                enabled = !s.verifying && code.length == 6,
                modifier = Modifier.fillMaxWidth()
            )
            val wait = OtpMachine.secondsUntilResend(s, now)
            val left = OtpMachine.MAX_RESENDS - s.resends
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ArcButton(
                    when {
                        left <= 0 -> "No resends left"
                        wait > 0 -> "Resend in ${wait}s"
                        else -> "Resend code ($left left)"
                    },
                    onClick = { activity?.let { vm.resend(it) } },
                    style = ArcButtonStyle.SECONDARY,
                    enabled = OtpMachine.canResend(s, now),
                    compact = true
                )
                ArcButton("Change number", onClick = { code = ""; vm.changeNumber() }, style = ArcButtonStyle.GHOST, compact = true)
            }
            if (left <= 0) Hint("Didn't get it? Use Google or Email instead.")
        }
        is OtpState.Verifying, OtpState.SignedIn -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.heightIn(max = 28.dp))
                Spacer(Modifier.width(12.dp))
                Text("Signing you in…")
            }
        }
    }
}

@Composable
internal fun CountryPicker(selected: PhoneCountry, onPick: (PhoneCountry) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        ArcButton("${selected.iso} ${selected.dialCode}", onClick = { open = true }, style = ArcButtonStyle.SECONDARY, compact = true)
        DropdownMenu(expanded = open, onDismissRequest = { open = false }, modifier = Modifier.heightIn(max = 360.dp)) {
            PhoneRules.countries.forEach { c ->
                DropdownMenuItem(text = { Text("${c.name} (${c.dialCode})") }, onClick = { onPick(c); open = false })
            }
        }
    }
}
