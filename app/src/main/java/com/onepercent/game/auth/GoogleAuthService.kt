package com.onepercent.game.auth

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.onepercent.game.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

data class GoogleUser(
    val id: String,
    val name: String,
    val email: String,
    val photoUrl: String?
)

data class AuthState(
    val user: GoogleUser? = null,
    val isSigningIn: Boolean = false,
    val errorMessage: String? = null
)

class GoogleAuthService(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _authState = MutableStateFlow(AuthState(user = loadSavedUser()))
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    private var pendingCodeVerifier: String? = null
    private var isExchangingToken: Boolean = false

    fun onActivityResumed() {
        if (_authState.value.isSigningIn && !isExchangingToken) {
            _authState.value = _authState.value.copy(isSigningIn = false)
        }
    }

    fun isConfigured(): Boolean =
        BuildConfig.GOOGLE_CLIENT_ID.isNotBlank() && BuildConfig.GOOGLE_REDIRECT_URI.isNotBlank()

    fun startSignIn(context: Context) {
        if (!isConfigured()) {
            _authState.value = _authState.value.copy(
                errorMessage = "Google OAuth credentials missing in local.properties."
            )
            return
        }

        val verifier = generateCodeVerifier()
        pendingCodeVerifier = verifier
        val challenge = generateCodeChallenge(verifier)

        val authUri = Uri.parse("https://accounts.google.com/o/oauth2/v2/auth")
            .buildUpon()
            .appendQueryParameter("client_id", BuildConfig.GOOGLE_CLIENT_ID)
            .appendQueryParameter("redirect_uri", BuildConfig.GOOGLE_REDIRECT_URI)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("scope", "openid profile email")
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("prompt", "select_account")
            .build()

        _authState.value = _authState.value.copy(isSigningIn = true, errorMessage = null)

        val intent = Intent(Intent.ACTION_VIEW, authUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    suspend fun handleAuthCallback(uri: Uri?): Boolean {
        if (uri == null) return false
        val scheme = uri.scheme ?: return false
        if (scheme != "com.onepercent.game" && scheme != "com.cisko.jacknpoy") return false

        val error = uri.getQueryParameter("error")
        if (!error.isNullOrBlank()) {
            _authState.value = _authState.value.copy(
                isSigningIn = false,
                errorMessage = "Sign-in cancelled ($error)"
            )
            return true
        }

        val code = uri.getQueryParameter("code")
        if (code.isNullOrBlank()) {
            _authState.value = _authState.value.copy(
                isSigningIn = false,
                errorMessage = "No authorization code returned."
            )
            return true
        }

        isExchangingToken = true
        _authState.value = _authState.value.copy(isSigningIn = true, errorMessage = null)

        val result = withContext(Dispatchers.IO) {
            exchangeCodeAndFetchUser(code)
        }
        isExchangingToken = false

        result.onSuccess { user ->
            saveUser(user)
            _authState.value = AuthState(user = user, isSigningIn = false, errorMessage = null)
        }.onFailure { err ->
            _authState.value = _authState.value.copy(
                isSigningIn = false,
                errorMessage = err.message ?: "Google Sign-In failed."
            )
        }

        return true
    }

    fun signOut() {
        prefs.edit().clear().apply()
        pendingCodeVerifier = null
        _authState.value = AuthState(user = null, isSigningIn = false, errorMessage = null)
    }

    fun clearError() {
        _authState.value = _authState.value.copy(errorMessage = null)
    }

    private fun exchangeCodeAndFetchUser(code: String): Result<GoogleUser> = runCatching {
        val params = linkedMapOf(
            "client_id" to BuildConfig.GOOGLE_CLIENT_ID,
            "client_secret" to BuildConfig.GOOGLE_CLIENT_SECRET,
            "code" to code,
            "grant_type" to "authorization_code",
            "redirect_uri" to BuildConfig.GOOGLE_REDIRECT_URI
        )
        pendingCodeVerifier?.let { params["code_verifier"] = it }

        val formBody = params.entries.joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }

        val tokenConn = (URL("https://oauth2.googleapis.com/token").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        }

        OutputStreamWriter(tokenConn.outputStream, Charsets.UTF_8).use { it.write(formBody) }

        val tokenStatus = tokenConn.responseCode
        val tokenStream = if (tokenStatus in 200..299) tokenConn.inputStream else tokenConn.errorStream
        val tokenBody = tokenStream?.bufferedReader()?.use { it.readText() }.orEmpty()
        tokenConn.disconnect()

        if (tokenStatus !in 200..299) {
            val errDesc = runCatching { JSONObject(tokenBody).optString("error_description") }.getOrNull()
            error(if (!errDesc.isNullOrBlank()) errDesc else "Token exchange failed ($tokenStatus)")
        }

        val accessToken = JSONObject(tokenBody).optString("access_token")
        if (accessToken.isBlank()) error("No access token received from Google.")

        val userConn = (URL("https://www.googleapis.com/oauth2/v2/userinfo").openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Authorization", "Bearer $accessToken")
        }

        val userStatus = userConn.responseCode
        val userBody = userConn.inputStream.bufferedReader().use { it.readText() }
        userConn.disconnect()

        if (userStatus !in 200..299) error("Failed to fetch Google profile ($userStatus)")

        val json = JSONObject(userBody)
        val id = json.optString("id").ifBlank { json.optString("sub") }
        val name = json.optString("name").ifBlank { json.optString("given_name", "Player") }
        val email = json.optString("email", "")
        val photo = json.optString("picture").ifBlank { null }

        GoogleUser(id = id, name = name, email = email, photoUrl = photo)
    }

    private fun saveUser(user: GoogleUser) {
        prefs.edit()
            .putString(KEY_ID, user.id)
            .putString(KEY_NAME, user.name)
            .putString(KEY_EMAIL, user.email)
            .putString(KEY_PHOTO, user.photoUrl)
            .apply()
    }

    private fun loadSavedUser(): GoogleUser? {
        val id = prefs.getString(KEY_ID, null) ?: return null
        val name = prefs.getString(KEY_NAME, null) ?: "Player"
        val email = prefs.getString(KEY_EMAIL, "") ?: ""
        val photo = prefs.getString(KEY_PHOTO, null)
        return GoogleUser(id = id, name = name, email = email, photoUrl = photo)
    }

    private fun generateCodeVerifier(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun generateCodeChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    companion object {
        private const val PREFS_NAME = "one_percent_auth"
        private const val KEY_ID = "user_id"
        private const val KEY_NAME = "user_name"
        private const val KEY_EMAIL = "user_email"
        private const val KEY_PHOTO = "user_photo_url"
    }
}
