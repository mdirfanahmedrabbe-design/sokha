package com.irfan.sokha.account

import android.content.Context

/**
 * Minimal account layer. Today there is only a local account ("local").
 * A real Google sign-in will drop a client ID in later; the rest of the app
 * already records [accountId] in backup files, so switching to a Google account
 * later only needs a real [GoogleAuthManager] implementation.
 */
class AccountStore(context: Context? = null) {
    private val prefs = context?.applicationContext?.getSharedPreferences("sokha_account", Context.MODE_PRIVATE)

    var accountId: String = (prefs?.getString(KEY_ACCOUNT, "local") ?: "local")
        private set

    fun setAccountId(id: String) {
        accountId = id.ifBlank { "local" }
        prefs?.edit()?.putString(KEY_ACCOUNT, accountId)?.apply()
    }

    companion object {
        private const val KEY_ACCOUNT = "account_id"
    }
}

interface GoogleAuthManager {
    /** True only when a real Google client id has been configured. */
    fun isConfigured(): Boolean

    /** Sign in with a Google ID token. Returns the resulting accountId. */
    fun signInWithIdToken(idToken: String): Result<String>

    fun signOut()
}

/** Honest stub: Google sign-in is not configured yet. */
class GoogleAuthManagerStub : GoogleAuthManager {
    override fun isConfigured(): Boolean = false
    override fun signInWithIdToken(idToken: String): Result<String> =
        Result.failure(IllegalStateException("Google sign-in is not configured yet."))
    override fun signOut() { }
}
