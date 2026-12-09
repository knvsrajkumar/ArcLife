package com.arclife.app.data.cloud

import com.arclife.app.domain.LoginFlags
import com.google.firebase.remoteconfig.FirebaseRemoteConfig
import com.google.firebase.remoteconfig.FirebaseRemoteConfigSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Firebase Remote Config flags. Defaults apply when Firebase is missing or offline. */
class RemoteFlags {
    private val rc: FirebaseRemoteConfig? = try {
        FirebaseRemoteConfig.getInstance().also {
            it.setConfigSettingsAsync(FirebaseRemoteConfigSettings.Builder().setMinimumFetchIntervalInSeconds(3600).build())
            it.setDefaultsAsync(mapOf<String, Any>(LoginFlags.PHONE_LOGIN_ENABLED to LoginFlags.PHONE_LOGIN_DEFAULT))
        }
    } catch (e: Exception) {
        null
    }

    private val _phoneLogin = MutableStateFlow(read())
    /** Remote Config "phone_login_enabled" (default true): false hides "Continue with Mobile number". */
    val phoneLoginEnabled: StateFlow<Boolean> = _phoneLogin.asStateFlow()

    private fun read(): Boolean = LoginFlags.phoneLoginEnabled(
        try { rc?.getString(LoginFlags.PHONE_LOGIN_ENABLED) } catch (e: Exception) { null }
    )

    suspend fun refresh() {
        try {
            rc?.fetchAndActivate()?.await()
        } catch (e: Exception) {
            // Offline or not set up: keep the last or default values.
        }
        _phoneLogin.value = read()
    }
}
