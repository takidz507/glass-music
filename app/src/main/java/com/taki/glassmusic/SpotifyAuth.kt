package com.taki.glassmusic

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

// ---------------------------------------------------------------------------
// v1.3.3 — SPOTIFY SIGN-IN (OAuth 2.0 Authorization Code Flow with PKCE).
//
// The user types NOTHING. Sign-in is exactly: tap "Continue with Spotify"
// (or "Continue with Google") -> Spotify's own login page opens -> the
// user logs in with their Spotify/Google account -> Spotify redirects
// back to glassmusic://callback -> the app exchanges the code for tokens.
// There is NO input field for a Client ID anywhere — not on the sign-in
// screen, not in Settings, nowhere.
//
// The Client ID lives ONLY here, as a build-time constant, baked in by
// the developer and invisible to users. Until the developer registers the
// app at developer.spotify.com/dashboard and pastes the Client ID here,
// the sign-in button shows only "Spotify sign-in isn't set up yet."
// ---------------------------------------------------------------------------

/** Developer: paste the Client ID from developer.spotify.com here — baked
 * in at build time, never typed by users. Empty = sign-in not set up yet. */
const val SPOTIFY_CLIENT_ID = ""

const val SPOTIFY_REDIRECT_URI = "glassmusic://callback"
const val SPOTIFY_AUTH_SCOPES = "user-read-private user-read-email"

private const val SPOTIFY_AUTH_URL = "https://accounts.spotify.com/authorize"
private const val SPOTIFY_TOKEN_URL = "https://accounts.spotify.com/api/token"

data class SpotifyTokens(
    val accessToken: String,
    val refreshToken: String,
    /** Epoch ms when the access token expires. */
    val expiresAtMs: Long,
)

/** PKCE code_verifier: 64 random bytes, base64url, no padding (86 chars). */
fun generateCodeVerifier(): String {
    val bytes = ByteArray(64)
    SecureRandom().nextBytes(bytes)
    return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
}

/** PKCE code_challenge: BASE64URL(SHA256(verifier)), no padding. */
fun codeChallenge(verifier: String): String {
    val digest = MessageDigest.getInstance("SHA-256")
        .digest(verifier.toByteArray(Charsets.US_ASCII))
    return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
}

/** Random CSRF state, verified on the callback. */
fun generateOAuthState(): String {
    val bytes = ByteArray(16)
    SecureRandom().nextBytes(bytes)
    return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
}

private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

/** The Spotify login page. "Continue with Google" and "Continue with
 * Spotify" open the SAME page — Spotify itself offers the Google / Spotify
 * choice there; its authorize endpoint has no "log in with Google" param. */
fun buildSpotifyAuthUrl(state: String, challenge: String): String =
    "$SPOTIFY_AUTH_URL?client_id=${enc(SPOTIFY_CLIENT_ID)}" +
        "&response_type=code" +
        "&redirect_uri=${enc(SPOTIFY_REDIRECT_URI)}" +
        "&scope=${enc(SPOTIFY_AUTH_SCOPES)}" +
        "&code_challenge_method=S256" +
        "&code_challenge=${enc(challenge)}" +
        "&state=${enc(state)}"

private suspend fun postTokenForm(params: Map<String, String>): JSONObject? =
    withContext(Dispatchers.IO) {
        try {
            val body = params.entries.joinToString("&") { "${enc(it.key)}=${enc(it.value)}" }
            val conn = (URL(SPOTIFY_TOKEN_URL).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                setRequestProperty("User-Agent", "GlassMusic/1.3.10 (Android)")
                setRequestProperty("Accept", "application/json")
            }
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
            JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        } catch (_: Exception) {
            null
        }
    }

private fun tokensFromJson(obj: JSONObject, previousRefresh: String = ""): SpotifyTokens? {
    val access = obj.optString("access_token").takeIf { it.isNotBlank() } ?: return null
    // Spotify only returns a new refresh_token when one is issued; the old
    // one stays valid otherwise.
    val refresh = obj.optString("refresh_token").takeIf { it.isNotBlank() } ?: previousRefresh
    if (refresh.isBlank()) return null
    val expiresIn = obj.optLong("expires_in", 3600)
    return SpotifyTokens(access, refresh, System.currentTimeMillis() + expiresIn * 1000)
}

/** Exchanges the authorization code for tokens (PKCE — no client secret). */
suspend fun exchangeCodeForTokens(code: String, verifier: String): SpotifyTokens? {
    val obj = postTokenForm(
        mapOf(
            "grant_type" to "authorization_code",
            "code" to code,
            "redirect_uri" to SPOTIFY_REDIRECT_URI,
            "client_id" to SPOTIFY_CLIENT_ID,
            "code_verifier" to verifier,
        ),
    ) ?: return null
    return tokensFromJson(obj)
}

/** Refreshes an expired access token (PKCE — no client secret). */
suspend fun refreshSpotifyTokens(refreshToken: String): SpotifyTokens? {
    val obj = postTokenForm(
        mapOf(
            "grant_type" to "refresh_token",
            "refresh_token" to refreshToken,
            "client_id" to SPOTIFY_CLIENT_ID,
        ),
    ) ?: return null
    return tokensFromJson(obj, previousRefresh = refreshToken)
}

/** The signed-in user's display name (scope user-read-private). */
suspend fun fetchSpotifyDisplayName(accessToken: String): String? =
    withContext(Dispatchers.IO) {
        try {
            val conn = (URL("https://api.spotify.com/v1/me").openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("User-Agent", "GlassMusic/1.3.10 (Android)")
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
            JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
                .optString("display_name").takeIf { it.isNotBlank() }
        } catch (_: Exception) {
            null
        }
    }
