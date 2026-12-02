package com.example.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.data.supabase.MomiSupabaseClient
import com.example.data.supabase.MomiSupabaseSchema
import com.example.data.supabase.SupabaseAuthSession
import com.example.ui.theme.AppearancePrefs
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val TAG = "SupabaseAuth"

sealed interface AuthUiState {
    data object Initializing : AuthUiState
    data object Unauthenticated : AuthUiState
    data class Authenticated(val session: SupabaseAuthSession) : AuthUiState
}

object MomiAuthStateManager {
    private val managerScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val initMutex = Mutex()

    @Volatile
    private var initialized = false

    @Volatile
    private var observerStarted = false

    @Volatile
    private var autoSignInTriedForCurrentCycle = false

    private val _authState = MutableStateFlow<AuthUiState>(AuthUiState.Initializing)
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    fun installSessionPersister(context: Context) {
        val appCtx = context.applicationContext ?: context
        MomiSupabaseClient.sessionPersister = { session ->
            managerScope.launch {
                if (session == null) {
                    AppearancePrefs.clearSupabaseSession(appCtx)
                } else {
                    persistSessionBlocking(appCtx, session)
                }
            }
        }
    }

    suspend fun initialize(context: Context) {
        val appCtx = context.applicationContext ?: context
        installSessionPersister(appCtx)
        initMutex.withLock {
            if (!initialized) {
                withContext(Dispatchers.IO) {
                    val restored = runCatching {
                        AppearancePrefs.loadSavedSupabaseSession(appCtx)
                    }.getOrNull()

                    if (restored != null) {
                        AppearancePrefs.setAutoSignInEnabled(appCtx, true)
                        if (!MomiSupabaseSchema.isJwtExpiredOrExpiringSoon(restored.accessToken)) {
                            MomiSupabaseClient.activeSession = restored
                            _authState.value = AuthUiState.Authenticated(restored)
                        } else if (restored.refreshToken.isNotBlank()) {
                            val refreshRes = runCatching {
                                MomiSupabaseClient().refreshSession(restored.refreshToken)
                            }.getOrElse { Result.failure(it) }
                            refreshRes.onSuccess { refreshed ->
                                persistSessionBlocking(appCtx, refreshed)
                                MomiSupabaseClient.activeSession = refreshed
                                _authState.value = AuthUiState.Authenticated(refreshed)
                            }.onFailure { err ->
                                if (err.message?.startsWith("AUTH_EXPIRED:") == true) {
                                    AppearancePrefs.clearSupabaseSession(appCtx)
                                    MomiSupabaseClient.activeSession = null
                                    _authState.value = AuthUiState.Unauthenticated
                                } else {
                                    MomiSupabaseClient.activeSession = restored
                                    _authState.value = AuthUiState.Authenticated(restored)
                                }
                            }
                        } else {
                            AppearancePrefs.clearSupabaseSession(appCtx)
                            MomiSupabaseClient.activeSession = null
                            _authState.value = AuthUiState.Unauthenticated
                        }
                    } else {
                        MomiSupabaseClient.activeSession = null
                        _authState.value = AuthUiState.Unauthenticated
                    }
                }
                initialized = true
            }
            if (!observerStarted) {
                observerStarted = true
                managerScope.launch {
                    MomiSupabaseClient.sessionFlow.collectLatest { session ->
                        if (initialized) {
                            _authState.value = if (session != null) {
                                AuthUiState.Authenticated(session)
                            } else {
                                AuthUiState.Unauthenticated
                            }
                        }
                    }
                }
            }
        }
    }

    fun markAuthenticated(appContext: Context, session: SupabaseAuthSession) {
        val appCtx = appContext.applicationContext ?: appContext
        MomiSupabaseClient.activeSession = session
        _authState.value = AuthUiState.Authenticated(session)
        managerScope.launch {
            persistSessionBlocking(appCtx, session)
        }
    }

    fun markUnauthenticated(appContext: Context) {
        val appCtx = appContext.applicationContext ?: appContext
        autoSignInTriedForCurrentCycle = false
        MomiSupabaseClient.activeSession = null
        _authState.value = AuthUiState.Unauthenticated
        managerScope.launch {
            AppearancePrefs.clearSupabaseSession(appCtx)
        }
    }

    suspend fun tryGoogleAutoSignInIfEnabled(
        context: Context,
        credentialManager: CredentialManager?
    ) {
        if (_authState.value !is AuthUiState.Unauthenticated) return
        if (autoSignInTriedForCurrentCycle || credentialManager == null) return
        val appCtx = context.applicationContext ?: context
        val enabled = withContext(Dispatchers.IO) {
            runCatching { AppearancePrefs.isAutoSignInEnabled(appCtx) }.getOrDefault(false)
        }
        if (!enabled) return
        val clientId = runCatching { appCtx.getString(R.string.default_web_client_id) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
            ?: return

        autoSignInTriedForCurrentCycle = true
        val activityContext = context as? Activity ?: context
        val supabaseClient = MomiSupabaseClient()

        suspend fun tryGoogleId(filterAuthorizedOnly: Boolean): Boolean {
            return try {
                val option = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(filterAuthorizedOnly)
                    .setServerClientId(clientId)
                    .setAutoSelectEnabled(true)
                    .build()
                val req = GetCredentialRequest.Builder()
                    .addCredentialOption(option)
                    .build()
                val result = credentialManager.getCredential(activityContext, req)
                val credential = result.credential
                if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                    val sess = withContext(Dispatchers.IO) {
                        supabaseClient.signInWithGoogleIdToken(
                            idToken = googleCred.idToken,
                            displayNameHint = googleCred.displayName,
                            avatarUrlHint = googleCred.profilePictureUri?.toString()
                        ).getOrThrow()
                    }
                    markAuthenticated(appCtx, sess)
                    true
                } else {
                    false
                }
            } catch (_: Throwable) {
                false
            }
        }

        if (!tryGoogleId(filterAuthorizedOnly = true)) {
            tryGoogleId(filterAuthorizedOnly = false)
        }
    }
}

private fun persistSessionBlocking(context: Context, sess: SupabaseAuthSession) {
    val appCtx = context.applicationContext ?: context
    AppearancePrefs.setAutoSignInEnabled(appCtx, true)
    AppearancePrefs.saveSupabaseSession(
        context = appCtx,
        accessToken = sess.accessToken,
        refreshToken = sess.refreshToken,
        userId = sess.userId,
        email = sess.email,
        displayName = sess.displayName,
        avatarUrl = sess.avatarUrl,
        phone = sess.phone
    )
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager?,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    if (credentialManager == null) {
        onAuthError("Google Sign-In is unavailable on this device.")
        return
    }
    val appCtx = context.applicationContext ?: context
    val clientId = try {
        appCtx.getString(R.string.default_web_client_id)
    } catch (_: Throwable) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }

    val signInOption = try {
        GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    } catch (e: Throwable) {
        onAuthError("Google Sign-In option unavailable: ${e.message}")
        return
    }
    val request = try {
        GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()
    } catch (e: Throwable) {
        onAuthError("Google Sign-In request failed: ${e.message}")
        return
    }

    scope.launch {
        try {
            val activityContext = context as? Activity ?: context
            val result = credentialManager.getCredential(activityContext, request)
            val credential = result.credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val authRes = withContext(Dispatchers.IO) {
                    MomiSupabaseClient().signInWithGoogleIdToken(
                        idToken = googleCred.idToken,
                        displayNameHint = googleCred.displayName,
                        avatarUrlHint = googleCred.profilePictureUri?.toString()
                    )
                }
                val sess = authRes.getOrElse { err ->
                    onAuthError(err.localizedMessage ?: "Supabase Google Sign-In failed.")
                    return@launch
                }
                MomiAuthStateManager.markAuthenticated(appCtx, sess)
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type returned.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Throwable) {
            Log.e(TAG, "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed. Please try again.")
        }
    }
}

fun onEmailPasswordAuthClicked(
    context: Context,
    email: String,
    password: String,
    displayName: String,
    isSignUp: Boolean,
    onAuthSuccess: () -> Unit,
    onConfirmationSent: (String) -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope
) {
    val appCtx = context.applicationContext ?: context
    val client = MomiSupabaseClient()
    scope.launch {
        if (isSignUp) {
            val res = withContext(Dispatchers.IO) {
                client.signUpWithEmailPassword(
                    email = email,
                    password = password,
                    displayName = displayName
                )
            }
            res.onSuccess { signUpRes ->
                val sess = signUpRes.session
                if (sess != null) {
                    MomiAuthStateManager.markAuthenticated(appCtx, sess)
                    onAuthSuccess()
                } else {
                    onConfirmationSent(signUpRes.email)
                }
            }.onFailure { err ->
                onAuthError(err.localizedMessage ?: "Could not create account.")
            }
        } else {
            val res = withContext(Dispatchers.IO) {
                client.signInWithEmailPassword(email = email, password = password)
            }
            res.onSuccess { sess ->
                MomiAuthStateManager.markAuthenticated(appCtx, sess)
                onAuthSuccess()
            }.onFailure { err ->
                onAuthError(err.localizedMessage ?: "Sign in failed. Check email and password.")
            }
        }
    }
}

fun onVerifyEmailOtpClicked(
    context: Context,
    email: String,
    otpCode: String,
    displayName: String,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope
) {
    val appCtx = context.applicationContext ?: context
    val client = MomiSupabaseClient()
    scope.launch {
        val res = withContext(Dispatchers.IO) {
            client.verifyEmailSignupOtp(email = email, otpCode = otpCode, displayName = displayName)
        }
        res.onSuccess { sess ->
            MomiAuthStateManager.markAuthenticated(appCtx, sess)
            onAuthSuccess()
        }.onFailure { err ->
            onAuthError(err.localizedMessage ?: "Invalid or expired verification code.")
        }
    }
}

fun onResendEmailOtpClicked(
    email: String,
    onSent: (String) -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope
) {
    val client = MomiSupabaseClient()
    scope.launch {
        val res = withContext(Dispatchers.IO) {
            client.resendEmailSignupOtp(email = email)
        }
        res.onSuccess {
            onSent("Verification code resent to ${email.trim()}. Check your inbox and spam folder.")
        }.onFailure { err ->
            onAuthError(err.localizedMessage ?: "Could not resend verification code.")
        }
    }
}

fun onSendWhatsAppOtpClicked(
    phone: String,
    displayName: String,
    email: String,
    onOtpSent: (String) -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope
) {
    val client = MomiSupabaseClient()
    scope.launch {
        val res = withContext(Dispatchers.IO) {
            client.sendWhatsAppOtp(
                phone = phone,
                displayName = displayName,
                email = email
            )
        }
        res.onSuccess { normalizedPhone ->
            onOtpSent(normalizedPhone)
        }.onFailure { err ->
            onAuthError(err.localizedMessage ?: "Could not send WhatsApp verification code.")
        }
    }
}

fun onVerifyWhatsAppOtpClicked(
    context: Context,
    phone: String,
    otpCode: String,
    displayName: String,
    email: String,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope
) {
    val appCtx = context.applicationContext ?: context
    val client = MomiSupabaseClient()
    scope.launch {
        val res = withContext(Dispatchers.IO) {
            client.verifyWhatsAppOtp(
                phone = phone,
                otpCode = otpCode,
                displayName = displayName,
                email = email
            )
        }
        res.onSuccess { sess ->
            MomiAuthStateManager.markAuthenticated(appCtx, sess)
            onAuthSuccess()
        }.onFailure { err ->
            onAuthError(err.localizedMessage ?: "Invalid or expired WhatsApp verification code.")
        }
    }
}

fun signOut(
    context: Context,
    credentialManager: CredentialManager?,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    val appCtx = context.applicationContext ?: context
    scope.launch {
        withContext(NonCancellable) {
            withContext(Dispatchers.IO) {
                runCatching { AppearancePrefs.setAutoSignInEnabled(appCtx, false) }
            }
            try {
                credentialManager?.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            }
            val activeToken = MomiSupabaseClient.activeSession?.accessToken
            withContext(Dispatchers.IO) {
                runCatching { AppearancePrefs.clearSupabaseSession(appCtx) }
                runCatching { MomiSupabaseClient().signOutSession(activeToken) }
            }
            MomiAuthStateManager.markUnauthenticated(appCtx)
            onSignOutComplete()
        }
    }
}

fun onForgotPasswordClicked(
    email: String,
    onSuccess: (String) -> Unit,
    onError: (String) -> Unit,
    scope: CoroutineScope
) {
    val client = MomiSupabaseClient()
    scope.launch {
        val res = withContext(Dispatchers.IO) {
            client.resetPasswordForEmail(email)
        }
        res.onSuccess {
            onSuccess("Password reset instructions sent to $email. Please check your inbox.")
        }.onFailure { err ->
            onError(err.localizedMessage ?: "Could not send password reset email.")
        }
    }
}
