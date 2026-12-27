package com.example.backup

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Unwraps [ContextWrapper] safely (e.g., Compose dialogs/themed wrappers) to obtain a host [Activity].
 */
tailrec fun Context?.findActivity(): Activity? = when (this) {
  is Activity -> this
  is ContextWrapper -> baseContext.findActivity()
  else -> null
}

/**
 * Manages optional Google Sign-In via Firebase Auth + Jetpack Credential Manager,
 * and separately authorizes Google Drive API access using the narrow `drive.file` scope
 * via Google Identity Services [AuthorizationClient].
 *
 * Security invariants:
 * - Never persists Google passwords or OAuth access tokens to disk.
 * - Never logs access tokens, ID tokens, or secrets.
 * - Uses one credential option per [GetCredentialRequest] for Android API 36 compatibility.
 * - Resolves Web Client ID exclusively from generated `R.string.default_web_client_id`.
 */
class GoogleAuthManager(context: Context) {
  private val appContext = context.applicationContext
  private val credentialManager: CredentialManager = CredentialManager.create(appContext)
  private val firebaseAuth: FirebaseAuth? = runCatching { Firebase.auth }.getOrNull()

  @Volatile private var cachedDriveAccessToken: String? = null
  @Volatile private var cachedTokenAccountEmail: String? = null
  @Volatile private var cachedTokenExpiresAtMs: Long = 0L

  private val _accountState = MutableStateFlow(readCurrentAccountState())
  val accountState: StateFlow<CloudAccountState> = _accountState.asStateFlow()

  private val authListener = FirebaseAuth.AuthStateListener { auth ->
    val user = auth.currentUser
    if (user == null) {
      clearInMemoryDriveToken()
      _accountState.value = CloudAccountState.SignedOut
    } else {
      val sameEmail = cachedTokenAccountEmail != null &&
        cachedTokenAccountEmail.equals(user.email, ignoreCase = true)
      val hasValidToken = sameEmail && hasFreshDriveToken()
      if (!sameEmail) {
        clearInMemoryDriveToken()
      }
      _accountState.value = user.toSignedInState(isDriveAuthorized = hasValidToken)
    }
  }

  init {
    firebaseAuth?.addAuthStateListener(authListener)
  }

  fun release() {
    firebaseAuth?.removeAuthStateListener(authListener)
    clearInMemoryDriveToken()
  }

  fun currentUser(): FirebaseUser? = firebaseAuth?.currentUser

  fun refreshState() {
    val user = firebaseAuth?.currentUser
    _accountState.value =
      if (user == null) {
        clearInMemoryDriveToken()
        CloudAccountState.SignedOut
      } else {
        user.toSignedInState(isDriveAuthorized = hasFreshDriveTokenFor(user.email))
      }
  }

  /**
   * Launches interactive Google Sign-In via Credential Manager (`GetSignInWithGoogleOption`).
   * Strictly passes a single credential option per [GetCredentialRequest].
   */
  suspend fun signInWithGoogle(context: Context): GoogleSignInOutcome {
    val activity = context.findActivity()
      ?: return GoogleSignInOutcome.Error("Unable to open Google Sign-In without an active screen.")
    val auth = firebaseAuth
      ?: return GoogleSignInOutcome.Error("Firebase Authentication is not configured in this build.")
    val webClientId = resolveWebClientId()
      ?: return GoogleSignInOutcome.Error(
        "Google Sign-In configuration is missing (default_web_client_id not generated from google-services.json)."
      )

    _accountState.value = CloudAccountState.SigningIn
    return try {
      val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = webClientId).build()
      val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
      val credential = credentialManager.getCredential(activity, request).credential
      if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        val firebaseCred = GoogleAuthProvider.getCredential(idToken, null)
        val result = auth.signInWithCredential(firebaseCred).await()
        val user = result.user
          ?: run {
            _accountState.value = CloudAccountState.SignedOut
            return GoogleSignInOutcome.Error("Google sign-in completed without an account profile.")
          }
        clearInMemoryDriveToken()
        val signedIn = user.toSignedInState(isDriveAuthorized = false)
        _accountState.value = signedIn
        GoogleSignInOutcome.Success(signedIn)
      } else {
        refreshState()
        GoogleSignInOutcome.Error("Unexpected sign-in credential type returned by Android.")
      }
    } catch (e: GetCredentialCancellationException) {
      Log.w(TAG, "Google Sign-In cancelled or dismissed: ${e.message}")
      refreshState()
      GoogleSignInOutcome.Cancelled
    } catch (e: NoCredentialException) {
      Log.w(TAG, "No Google account credentials available: ${e.message}")
      refreshState()
      GoogleSignInOutcome.Error("No Google account is available on this device. Add one in Android Settings and try again.")
    } catch (e: GetCredentialException) {
      Log.w(TAG, "Credential Manager error: ${e.type}")
      refreshState()
      GoogleSignInOutcome.Error(e.errorMessage?.toString()?.takeIf { it.isNotBlank() } ?: "Google Sign-In could not be completed.")
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e(TAG, "Google Sign-In failed: ${e.javaClass.simpleName}")
      refreshState()
      GoogleSignInOutcome.Error(friendlyAuthError(e))
    }
  }

  /**
   * Optional silent startup check using `GetGoogleIdOption` in a separate single-option request.
   */
  suspend fun attemptSilentSignIn(context: Context): Boolean {
    val auth = firebaseAuth ?: return false
    if (auth.currentUser != null) {
      refreshState()
      return true
    }
    val activity = context.findActivity() ?: return false
    val webClientId = resolveWebClientId() ?: return false
    return try {
      val option =
        GetGoogleIdOption.Builder()
          .setFilterByAuthorizedAccounts(true)
          .setServerClientId(webClientId)
          .setAutoSelectEnabled(true)
          .build()
      val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
      val credential = credentialManager.getCredential(activity, request).credential
      if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null)).await()
        refreshState()
        auth.currentUser != null
      } else {
        false
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      false
    }
  }

  /**
   * Clears Credential Manager state and signs out cleanly before launching account selection again.
   */
  suspend fun switchGoogleAccount(context: Context): GoogleSignInOutcome {
    signOut()
    return signInWithGoogle(context)
  }

  /**
   * Signs out of Firebase Auth, clears in-memory Drive OAuth token, and clears Credential Manager state.
   */
  suspend fun signOut() {
    withContext(NonCancellable) {
      clearInMemoryDriveToken()
      try {
        credentialManager.clearCredentialState(ClearCredentialStateRequest())
      } catch (e: Exception) {
        Log.w(TAG, "Unable to clear Credential Manager state: ${e.javaClass.simpleName}")
      } finally {
        firebaseAuth?.signOut()
        _accountState.value = CloudAccountState.SignedOut
      }
    }
  }

  /**
   * Requests least-privilege Google Drive `drive.file` authorization via Google Identity Services.
   *
   * Note: Firebase Authentication does NOT automatically grant Google Drive API access.
   */
  suspend fun authorizeDriveAccess(
    context: Context = appContext,
    forceRefresh: Boolean = false,
  ): DriveAuthResult {
    val user = firebaseAuth?.currentUser
      ?: return DriveAuthResult.Denied("Sign in with Google first to connect Google Drive.")
    val email = user.email?.takeIf { it.isNotBlank() }

    if (!forceRefresh && hasFreshDriveTokenFor(email)) {
      cachedDriveAccessToken?.let { return DriveAuthResult.Authorized(it) }
    }

    val targetContext = context.findActivity() ?: appContext
    return try {
      val requestBuilder =
        AuthorizationRequest.builder()
          .setRequestedScopes(listOf(Scope(CloudBackupConstants.DRIVE_FILE_SCOPE)))
      if (email != null) {
        requestBuilder.setAccount(android.accounts.Account(email, "com.google"))
      }
      val authResult = Identity.getAuthorizationClient(targetContext)
        .authorize(requestBuilder.build())
        .await()

      if (authResult.hasResolution()) {
        val pendingIntent = authResult.pendingIntent
        if (pendingIntent != null) {
          DriveAuthResult.ResolutionRequired(pendingIntent)
        } else {
          DriveAuthResult.Error("Google Drive permission dialog could not be prepared.")
        }
      } else {
        val token = authResult.accessToken?.takeIf { it.isNotBlank() }
        if (token != null) {
          cacheDriveToken(token = token, accountEmail = email)
          DriveAuthResult.Authorized(token)
        } else {
          DriveAuthResult.Denied("Google Drive access was not granted.")
        }
      }
    } catch (e: ApiException) {
      Log.w(TAG, "Drive AuthorizationClient ApiException status=${e.statusCode}")
      clearInMemoryDriveToken()
      refreshState()
      when (e.statusCode) {
        16, 12501 -> DriveAuthResult.Cancelled
        7 -> DriveAuthResult.Error("Network unavailable. Connect to the internet to authorize Google Drive.")
        10 -> DriveAuthResult.Error(
          "Google Drive OAuth is not configured for this app signature yet (DEVELOPER_ERROR). Verify SHA-1 and Drive API in Google Cloud Console."
        )
        else -> DriveAuthResult.Error("Google Drive authorization failed (code ${e.statusCode}).")
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.w(TAG, "Drive authorization error: ${e.javaClass.simpleName}")
      clearInMemoryDriveToken()
      refreshState()
      DriveAuthResult.Error("Unable to authorize Google Drive right now.")
    }
  }

  /**
   * Handles the result intent returned by launching [DriveAuthResult.ResolutionRequired.pendingIntent].
   */
  fun handleDriveAuthorizationIntent(context: Context, data: Intent?): DriveAuthResult {
    val user = firebaseAuth?.currentUser
      ?: return DriveAuthResult.Denied("You must stay signed in to connect Google Drive.")
    if (data == null) {
      return DriveAuthResult.Cancelled
    }
    return try {
      val result = Identity.getAuthorizationClient(context.findActivity() ?: appContext)
        .getAuthorizationResultFromIntent(data)
      val token = result.accessToken?.takeIf { it.isNotBlank() }
      if (token != null) {
        cacheDriveToken(token = token, accountEmail = user.email)
        DriveAuthResult.Authorized(token)
      } else {
        DriveAuthResult.Denied("Google Drive access was declined.")
      }
    } catch (e: ApiException) {
      Log.w(TAG, "Drive resolution intent failed status=${e.statusCode}")
      clearInMemoryDriveToken()
      refreshState()
      if (e.statusCode == 16 || e.statusCode == 12501) {
        DriveAuthResult.Cancelled
      } else {
        DriveAuthResult.Error("Google Drive authorization could not be completed (code ${e.statusCode}).")
      }
    } catch (e: Exception) {
      Log.w(TAG, "Drive resolution parsing failed: ${e.javaClass.simpleName}")
      DriveAuthResult.Error("Could not confirm Google Drive permission.")
    }
  }

  /**
   * Invalidates any cached in-memory Drive OAuth token (for example after HTTP 401 or revoked permission).
   */
  fun invalidateDriveToken() {
    clearInMemoryDriveToken()
    refreshState()
  }

  fun hasFreshDriveToken(): Boolean = hasFreshDriveTokenFor(firebaseAuth?.currentUser?.email)

  private fun hasFreshDriveTokenFor(email: String?): Boolean {
    val token = cachedDriveAccessToken ?: return false
    if (token.isBlank()) return false
    if (System.currentTimeMillis() >= cachedTokenExpiresAtMs) return false
    if (email != null && cachedTokenAccountEmail != null &&
      !email.equals(cachedTokenAccountEmail, ignoreCase = true)
    ) {
      return false
    }
    return true
  }

  private fun cacheDriveToken(token: String, accountEmail: String?) {
    cachedDriveAccessToken = token
    cachedTokenAccountEmail = accountEmail
    cachedTokenExpiresAtMs = System.currentTimeMillis() + DRIVE_TOKEN_TTL_MS
    firebaseAuth?.currentUser?.let { user ->
      _accountState.value = user.toSignedInState(isDriveAuthorized = true)
    }
  }

  private fun clearInMemoryDriveToken() {
    cachedDriveAccessToken = null
    cachedTokenAccountEmail = null
    cachedTokenExpiresAtMs = 0L
  }

  private fun readCurrentAccountState(): CloudAccountState {
    val user = firebaseAuth?.currentUser ?: return CloudAccountState.SignedOut
    return user.toSignedInState(isDriveAuthorized = hasFreshDriveTokenFor(user.email))
  }

  private fun FirebaseUser.toSignedInState(isDriveAuthorized: Boolean): CloudAccountState.SignedIn =
    CloudAccountState.SignedIn(
      uid = uid,
      email = email.orEmpty().ifBlank { "Google Account" },
      displayName = displayName?.takeIf { it.isNotBlank() },
      photoUrl = photoUrl?.toString()?.takeIf { it.startsWith("https://") },
      isDriveAuthorized = isDriveAuthorized,
    )

  private fun resolveWebClientId(): String? =
    runCatching { appContext.getString(R.string.default_web_client_id).trim() }
      .getOrNull()
      ?.takeIf { it.isNotBlank() }

  private fun friendlyAuthError(e: Exception): String {
    val msg = e.message.orEmpty()
    return when {
      msg.contains("network", ignoreCase = true) ->
        "Network error while signing in. Check your internet connection and try again."
      msg.contains("disabled", ignoreCase = true) ->
        "Google Sign-In is disabled in Firebase Console. Enable Google under Authentication → Sign-in method."
      else -> "Sign-in failed. Verify Google Sign-In and SHA-1 fingerprints in Firebase Console."
    }
  }

  companion object {
    private const val TAG = "GoogleAuthManager"
    // Conservative in-memory TTL so tokens are refreshed proactively before expiry
    private const val DRIVE_TOKEN_TTL_MS = 45L * 60L * 1000L
  }
}
