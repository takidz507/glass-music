package com.taki.glassmusic

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// ---------------------------------------------------------------------------
// v1.3.3 — SPOTIFY search with the SIGNED-IN USER's access token (OAuth
// PKCE, see SpotifyAuth.kt). The old Client Credentials flow (client ID +
// secret typed by the user) was REMOVED in v1.3.2 and is NOT coming back:
// the user types nothing — sign-in is one tap, then Spotify's own login
// page. When signed out, search stays Deezer + iTunes exactly as v1.3.2.
// ---------------------------------------------------------------------------

data class SpotifyResult(
    val tracks: List<OnlineTrack>,
    /** Readable error when the search could not run (revoked token, no net…). */
    val error: String? = null,
)

private suspend fun httpGetBearer(url: String, bearer: String): String? =
    withContext(Dispatchers.IO) {
        try {
            val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Authorization", "Bearer $bearer")
                setRequestProperty("User-Agent", "GlassMusic/1.3.16 (Android)")
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
            conn.inputStream.bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            null
        }
    }

/**
 * Searches Spotify tracks with the signed-in user's token (max 10 — the
 * Development Mode cap). Only tracks with a playable 30s preview are
 * returned; Spotify leaves preview_url empty for many tracks, and those
 * are skipped honestly instead of being shown as unplayable rows.
 */
suspend fun searchSpotifyUser(token: String, query: String): SpotifyResult {
    if (token.isBlank()) return SpotifyResult(emptyList())
    val url = "https://api.spotify.com/v1/search?q=${URLEncoder.encode(query, "UTF-8")}" +
        "&type=track&limit=10"
    val json = httpGetBearer(url, token)
        ?: return SpotifyResult(
            emptyList(),
            error = "Couldn't reach Spotify — check your connection and try again.",
        )
    return try {
        val items = JSONObject(json)
            .optJSONObject("tracks")?.optJSONArray("items")
            ?: return SpotifyResult(emptyList())
        val out = mutableListOf<OnlineTrack>()
        for (i in 0 until items.length()) {
            val o = items.optJSONObject(i) ?: continue
            val preview = o.optString("preview_url").takeIf { it.isNotBlank() } ?: continue
            val artists = o.optJSONArray("artists")
            val artistNames = (0 until (artists?.length() ?: 0))
                .mapNotNull { artists?.optJSONObject(it)?.optString("name") }
                .filter { it.isNotBlank() }
                .joinToString(", ")
            val images = o.optJSONObject("album")?.optJSONArray("images")
            // Prefer a mid-size image (~300px) over the 640px one.
            var art = ""
            var bestWidth = Int.MAX_VALUE
            for (j in 0 until (images?.length() ?: 0)) {
                val img = images?.optJSONObject(j) ?: continue
                val w = img.optInt("width", 0)
                val u = img.optString("url")
                if (u.isBlank()) continue
                if (w in 200..400 && w < bestWidth) {
                    art = u
                    bestWidth = w
                } else if (art.isBlank() && w > 0) {
                    art = u
                }
            }
            out.add(
                OnlineTrack(
                    id = "spotify:${o.optString("id")}",
                    title = o.optString("name").ifBlank { "Unknown title" },
                    artist = artistNames.ifBlank { "Unknown artist" },
                    album = o.optJSONObject("album")?.optString("name").orEmpty(),
                    artworkUrl = art,
                    streamUrl = preview,
                    durationMs = 30_000,
                    isFullTrack = false,
                    source = "Spotify",
                    webUrl = o.optJSONObject("external_urls")?.optString("url").orEmpty(),
                ),
            )
        }
        SpotifyResult(out)
    } catch (_: Exception) {
        SpotifyResult(emptyList(), error = "Spotify answered in an unexpected format.")
    }
}

/** "Open in Spotify" for an exact track id (app when installed, else web). */
fun openInSpotifyTrack(context: android.content.Context, spotifyTrackId: String) {
    val app = android.content.Intent(
        android.content.Intent.ACTION_VIEW,
        android.net.Uri.parse("spotify:track:$spotifyTrackId"),
    )
    if (app.resolveActivity(context.packageManager) != null) {
        context.startActivity(app)
    } else {
        context.startActivity(
            android.content.Intent(
                android.content.Intent.ACTION_VIEW,
                android.net.Uri.parse("https://open.spotify.com/track/$spotifyTrackId"),
            ),
        )
    }
}
