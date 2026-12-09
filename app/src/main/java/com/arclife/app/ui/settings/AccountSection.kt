package com.arclife.app.ui.settings

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.arclife.app.data.cloud.AuthRepository
import com.arclife.app.data.cloud.CloudSync
import com.arclife.app.data.cloud.GoogleSignIn
import com.arclife.app.data.cloud.SignInCancelled
import com.arclife.app.data.cloud.SyncStatus
import com.arclife.app.domain.EmailRules
import com.arclife.app.domain.PhoneRules
import com.arclife.app.ui.AppViewModelProvider
import com.arclife.app.ui.auth.CountryPicker
import com.arclife.app.ui.auth.findActivity
import com.arclife.app.ui.common.ConfirmDialog
import com.arclife.app.ui.common.arcFieldColors
import com.arclife.app.ui.common.errorText
import com.arclife.app.ui.design.ArcButton
import com.arclife.app.ui.design.ArcButtonStyle
import com.arclife.app.ui.design.ArcSwitchRow
import com.arclife.app.ui.design.GlassCard
import com.arclife.app.ui.design.Hint
import com.arclife.app.ui.design.SectionHeader
import com.arclife.app.ui.theme.Arc
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.PhoneAuthCredential
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

/** Account info shown in Settings. */
data class AccountUi(
    val signedIn: Boolean = false,
    val phone: String? = null,
    val email: String? = null,
    val providers: Set<String> = emptySet(),
    val busy: Boolean = false,
    val message: String? = null,
    val isError: Boolean = false
)

class AccountViewModel(
    private val auth: AuthRepository,
    private val sync: CloudSync,
    private val appScope: CoroutineScope
) : ViewModel() {
    val status: StateFlow<SyncStatus> = sync.status
    val syncCycle: StateFlow<Boolean> = sync.syncCycle
    val phone: String? get() = auth.phone

    private val _ui = MutableStateFlow(read())
    val ui: StateFlow<AccountUi> = _ui.asStateFlow()

    init {
        viewModelScope.launch { auth.user.collect { refresh() } }
    }

    private fun read(message: String? = null, isError: Boolean = false) = AccountUi(
        signedIn = auth.uid != null, phone = auth.phone, email = auth.email, providers = auth.providers,
        busy = false, message = message, isError = isError
    )

    private fun refresh(message: String? = _ui.value.message, isError: Boolean = _ui.value.isError) {
        _ui.value = read(message, isError)
    }

    fun syncNow() {
        appScope.launch { sync.sync() }
    }

    fun setSyncCycle(on: Boolean) {
        sync.setSyncCycle(on)
        if (on) syncNow()
    }

    fun adoptAccount() {
        appScope.launch { sync.adoptSignedInAccount() }
    }

    fun signOut() {
        viewModelScope.launch {
            // One last upload so nothing typed just now is left behind.
            try { sync.sync() } catch (e: Exception) { /* signed out anyway */ }
            auth.signOut()
            sync.onSignedOut()
        }
    }

    private fun task(done: String, block: suspend () -> Unit) {
        if (_ui.value.busy) return
        _ui.value = _ui.value.copy(busy = true, message = null)
        viewModelScope.launch {
            try {
                block()
                refresh(message = done, isError = false)
            } catch (e: SignInCancelled) {
                refresh(message = null)
            } catch (e: Exception) {
                refresh(message = e.message ?: "That didn't work. Please try again.", isError = true)
            }
        }
    }

    // ---- Linking: one account, several ways to sign in ----

    fun linkGoogle(activity: Activity) = task("Google is now linked to your account.") {
        auth.link(auth.googleCredential(GoogleSignIn.idToken(activity)))
    }

    fun linkEmail(email: String, password: String) = task("Email sign-in is now linked to your account.") {
        auth.link(auth.emailCredential(email, password))
    }

    fun linkPhone(credential: AuthCredential) = task("Your mobile number is now linked to your account.") {
        auth.link(credential)
    }

    fun sendCode(activity: Activity, e164: String, callbacks: AuthRepository.Callbacks) =
        auth.sendCode(activity, e164, resend = false, callbacks = callbacks)

    fun phoneCredential(verificationId: String, code: String): AuthCredential = auth.credential(verificationId, code)

    fun emailCredential(email: String, password: String): AuthCredential = auth.emailCredential(email, password)

    // ---- Delete account: confirm it's you, delete cloud data, then the account ----

    fun deleteWith(credential: AuthCredential) = task(DELETED) {
        auth.reauthenticate(credential)
        deleteNow()
    }

    fun deleteWithGoogle(activity: Activity) = task(DELETED) {
        auth.reauthenticate(auth.googleCredential(GoogleSignIn.idToken(activity)))
        deleteNow()
    }

    private suspend fun deleteNow() {
        sync.deleteCloudData()
        auth.deleteUser()
        sync.onSignedOut()
    }

    private companion object {
        const val DELETED = "Your account and its cloud data were deleted. Data on this phone is kept."
    }
}

fun syncStatusText(s: SyncStatus): String = when (s) {
    SyncStatus.SignedOut -> "Not signed in. Your data is only on this phone."
    SyncStatus.Idle -> "Ready to sync."
    SyncStatus.Syncing -> "Syncing…"
    is SyncStatus.Done -> "Synced " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(s.at)) +
        if (s.changes > 0) " (${s.changes} changes)." else "."
    is SyncStatus.Offline -> "Offline. Changes are saved on this phone and sync when you're back online." +
        if (s.lastAt > 0) " Last sync " + DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(s.lastAt)) + "." else ""
    is SyncStatus.Failed -> s.message
    SyncStatus.OtherAccount -> "The data on this phone belongs to a different account, so it isn't synced."
}

private fun signedInAs(ui: AccountUi): String = when {
    !ui.signedIn -> "Not signed in"
    ui.email != null -> "Signed in as " + ui.email
    ui.phone != null -> "Signed in as " + PhoneRules.display(ui.phone, mask = true)
    else -> "Signed in"
}

private const val GOOGLE = "google.com"
private const val PASSWORD = "password"
private const val PHONE = "phone"

/** Which dialog is open in the account card. */
private enum class AccountDialog { NONE, SIGN_OUT, CYCLE, ADOPT, LINK_EMAIL, LINK_PHONE, DELETE, DELETE_PASSWORD, DELETE_PHONE }

/** Settings > Account & cloud sync: who is signed in, linked methods, sync, sign out, delete account. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountGroup(showCycleOption: Boolean, vm: AccountViewModel = viewModel(factory = AppViewModelProvider.Factory)) {
    val status by vm.status.collectAsStateWithLifecycle()
    val cycle by vm.syncCycle.collectAsStateWithLifecycle()
    val ui by vm.ui.collectAsStateWithLifecycle()
    val activity = LocalContext.current.findActivity()
    var dialog by remember { mutableStateOf(AccountDialog.NONE) }
    val close = { dialog = AccountDialog.NONE }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionHeader("Account & cloud sync", Modifier.padding(start = 6.dp))
        GlassCard(contentPadding = 14.dp) {
            Text(signedInAs(ui), style = MaterialTheme.typography.bodyLarge, color = Arc.colors.heading)
            Hint("Cloud-synced, works offline too.")
            Text(syncStatusText(status), style = MaterialTheme.typography.bodyMedium)
            if (status == SyncStatus.OtherAccount) {
                ArcButton("Use this account's cloud data", onClick = { dialog = AccountDialog.ADOPT }, style = ArcButtonStyle.SECONDARY, compact = true)
            }
            if (showCycleOption) {
                ArcSwitchRow(
                    "Sync cycle data",
                    "Off by default: period and cycle logs stay only on this phone. Turn on to keep them in your private cloud account too.",
                    cycle
                ) { on -> if (on) dialog = AccountDialog.CYCLE else vm.setSyncCycle(false) }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ArcButton("Sync now", onClick = vm::syncNow, style = ArcButtonStyle.SECONDARY, icon = Icons.Default.Refresh, compact = true, enabled = status != SyncStatus.Syncing && ui.signedIn)
                if (ui.signedIn) ArcButton("Sign out", onClick = { dialog = AccountDialog.SIGN_OUT }, style = ArcButtonStyle.GHOST, compact = true)
            }
            if (ui.signedIn) {
                Text("Sign-in methods", style = MaterialTheme.typography.titleSmall, color = Arc.colors.heading)
                Hint(
                    listOfNotNull(
                        "Google".takeIf { GOOGLE in ui.providers },
                        "Email".takeIf { PASSWORD in ui.providers },
                        "Mobile number".takeIf { PHONE in ui.providers }
                    ).joinToString(", ").ifBlank { "None" } + ". Link more so you can sign in either way."
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (GOOGLE !in ui.providers) {
                        ArcButton("Link Google", onClick = { activity?.let { vm.linkGoogle(it) } }, style = ArcButtonStyle.SECONDARY, compact = true, enabled = !ui.busy)
                    }
                    if (PASSWORD !in ui.providers) {
                        ArcButton("Link Email", onClick = { dialog = AccountDialog.LINK_EMAIL }, style = ArcButtonStyle.SECONDARY, compact = true, enabled = !ui.busy)
                    }
                    if (PHONE !in ui.providers) {
                        ArcButton("Link Phone", onClick = { dialog = AccountDialog.LINK_PHONE }, style = ArcButtonStyle.SECONDARY, compact = true, enabled = !ui.busy)
                    }
                }
                ArcButton("Delete account", onClick = { dialog = AccountDialog.DELETE }, style = ArcButtonStyle.DANGER, compact = true, enabled = !ui.busy)
            }
            if (ui.busy) Hint("Please wait…")
            ui.message?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = if (ui.isError) MaterialTheme.colorScheme.error else Arc.colors.muted)
            }
        }
    }
    when (dialog) {
        AccountDialog.NONE -> Unit
        AccountDialog.SIGN_OUT -> ConfirmDialog(
            "Sign out?", "Your data stays on this phone and in your cloud account. Sign in again with Google, Email or your mobile number.", "Sign out",
            onConfirm = { vm.signOut(); close() }, onDismiss = close
        )
        AccountDialog.CYCLE -> ConfirmDialog(
            "Sync cycle data?", "Period and symptom logs will be stored in your private cloud account (only you can read them). They are never sent to ARC AI.", "Turn on",
            onConfirm = { vm.setSyncCycle(true); close() }, onDismiss = close
        )
        AccountDialog.ADOPT -> ConfirmDialog(
            "Replace this phone's data?", "A private safety copy of the current data is saved first, then this account's cloud data is downloaded.", "Replace",
            onConfirm = { vm.adoptAccount(); close() }, onDismiss = close
        )
        AccountDialog.LINK_EMAIL -> EmailPasswordDialog(
            title = "Link Email", fixedEmail = null, signUp = true, confirmLabel = "Link",
            onConfirm = { email, pw -> vm.linkEmail(email, pw); close() }, onDismiss = close
        )
        AccountDialog.LINK_PHONE -> PhoneVerifyDialog(
            title = "Link mobile number", fixedPhone = null, vm = vm, activity = activity,
            onCredential = { vm.linkPhone(it); close() }, onDismiss = close
        )
        AccountDialog.DELETE -> ConfirmDialog(
            "Delete your account?",
            "This permanently deletes your ARC LIFE account and all its cloud data (synced logs, themes, settings). " +
                "Data on this phone is kept until you erase it. You'll confirm it's you first.",
            "Delete",
            onConfirm = {
                dialog = when {
                    PASSWORD in ui.providers -> AccountDialog.DELETE_PASSWORD
                    GOOGLE in ui.providers -> {
                        activity?.let { vm.deleteWithGoogle(it) }
                        AccountDialog.NONE
                    }
                    PHONE in ui.providers && ui.phone != null -> AccountDialog.DELETE_PHONE
                    else -> AccountDialog.NONE
                }
            },
            onDismiss = close
        )
        AccountDialog.DELETE_PASSWORD -> EmailPasswordDialog(
            title = "Confirm it's you", fixedEmail = ui.email, signUp = false, confirmLabel = "Delete account",
            onConfirm = { email, pw -> vm.deleteWith(vm.emailCredential(email, pw)); close() },
            onDismiss = close
        )
        AccountDialog.DELETE_PHONE -> PhoneVerifyDialog(
            title = "Confirm it's you", fixedPhone = ui.phone, vm = vm, activity = activity,
            onCredential = { vm.deleteWith(it); close() }, onDismiss = close
        )
    }
}

@Composable
private fun EmailPasswordDialog(
    title: String,
    fixedEmail: String?,
    signUp: Boolean,
    confirmLabel: String,
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val t = Arc.tokens
    var email by remember { mutableStateOf(fixedEmail.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var emailError by remember { mutableStateOf<String?>(null) }
    var passwordError by remember { mutableStateOf<String?>(null) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = email, onValueChange = { email = it.take(254) }, enabled = fixedEmail == null,
                    label = { Text("Email") }, singleLine = true, isError = emailError != null, supportingText = errorText(emailError),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    colors = arcFieldColors(), shape = t.shapeSmall, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = password, onValueChange = { password = it.take(128) },
                    label = { Text("Password") }, singleLine = true, isError = passwordError != null, supportingText = errorText(passwordError),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = arcFieldColors(), shape = t.shapeSmall, modifier = Modifier.fillMaxWidth()
                )
            }
        },
        shape = t.shape,
        containerColor = t.colors.surfaceHigh,
        titleContentColor = t.colors.heading,
        textContentColor = t.colors.onBackground,
        confirmButton = {
            TextButton(onClick = {
                emailError = EmailRules.emailError(email)
                passwordError = EmailRules.passwordError(password, signUp)
                if (emailError == null && passwordError == null) onConfirm(email, password)
            }) { Text(confirmLabel, color = t.colors.primary) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = t.colors.muted) } }
    )
}

/** Sends an SMS code and returns the phone credential (for linking, or to confirm it's you). */
@Composable
private fun PhoneVerifyDialog(
    title: String,
    fixedPhone: String?,
    vm: AccountViewModel,
    activity: Activity?,
    onCredential: (AuthCredential) -> Unit,
    onDismiss: () -> Unit
) {
    val t = Arc.tokens
    var country by remember { mutableStateOf(PhoneRules.INDIA) }
    var number by remember { mutableStateOf("") }
    var vid by remember { mutableStateOf<String?>(null) }
    var code by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var sending by remember { mutableStateOf(false) }
    val callbacks = remember {
        object : AuthRepository.Callbacks {
            override fun onCodeSent(verificationId: String) {
                sending = false
                error = null
                vid = verificationId
            }

            override fun onAutoVerified(smsCode: String?, credential: PhoneAuthCredential) {
                sending = false
                onCredential(credential)
            }

            override fun onFailed(message: String) {
                sending = false
                error = message
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (vid == null) {
                    if (fixedPhone != null) {
                        Text("We'll send a code to " + PhoneRules.display(fixedPhone, mask = true) + ".")
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CountryPicker(country) { country = it }
                            Spacer(Modifier.width(8.dp))
                            OutlinedTextField(
                                value = number,
                                onValueChange = { v -> number = v.filter { it.isDigit() || it == ' ' || it == '+' || it == '-' }.take(16) },
                                label = { Text("Mobile number") }, singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                colors = arcFieldColors(), shape = t.shapeSmall, modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = code, onValueChange = { v -> code = v.filter { it.isDigit() }.take(6) },
                        label = { Text("6-digit code") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        colors = arcFieldColors(), shape = t.shapeSmall, modifier = Modifier.fillMaxWidth()
                    )
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            }
        },
        shape = t.shape,
        containerColor = t.colors.surfaceHigh,
        titleContentColor = t.colors.heading,
        textContentColor = t.colors.onBackground,
        confirmButton = {
            val id = vid
            if (id == null) {
                TextButton(enabled = !sending && activity != null, onClick = {
                    val problem = if (fixedPhone == null) PhoneRules.validate(number, country) else null
                    val e164 = fixedPhone ?: PhoneRules.e164(number, country)
                    if (problem != null || e164 == null) {
                        error = problem ?: "That mobile number isn't valid."
                    } else if (activity != null) {
                        sending = true
                        vm.sendCode(activity, e164, callbacks)
                    }
                }) { Text(if (sending) "Sending…" else "Send code", color = t.colors.primary) }
            } else {
                TextButton(enabled = code.length == 6, onClick = { onCredential(vm.phoneCredential(id, code)) }) {
                    Text("Verify", color = t.colors.primary)
                }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = t.colors.muted) } }
    )
}

/** Settings > Morning briefing: ARC's 2-line plan for today at the time you choose. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BriefingGroup() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var minutes by remember { mutableStateOf(com.arclife.app.widget.MorningBriefing.timeMinutes(context)) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SectionHeader("Morning briefing", Modifier.padding(start = 6.dp))
        GlassCard(contentPadding = 14.dp) {
            Hint("ARC's 2-line plan for your day as a notification.")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val options = listOf<Int?>(null, 6 * 60, 6 * 60 + 30, 7 * 60, 7 * 60 + 30, 8 * 60, 9 * 60)
                options.forEach { m ->
                    val label = m?.let { com.arclife.app.domain.TimeParser.format(it) } ?: "Off"
                    com.arclife.app.ui.design.ArcChip(label, minutes == m, {
                        minutes = m
                        com.arclife.app.widget.MorningBriefing.schedule(context, m)
                    })
                }
            }
        }
    }
}
