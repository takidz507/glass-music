package com.taki.glassmusic

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.styropyr0.prismal.PrismalBackdrop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// ---------------------------------------------------------------------------
// v1.3 — ONLINE, no accounts, no keys baked in anywhere.
//
// SEARCH (v1.3.5 — GLOBAL): Spotify (only when signed in, user token)
// + YouTube (InnerTube, full-length — see InnerTube.kt) + Deezer +
// iTunes, run in parallel and merged into ONE list, deduped by
// normalized (title + artist), ranked by word-level partial matching.
// Deezer, iTunes and YouTube need no key at all. Spotify sign-in is
// OAuth PKCE: the user types nothing — one tap, then Spotify's own login
// page. See GlobalSearch.kt, SpotifyAuth.kt, SpotifySignInScreen.kt.
//
// Free full tracks (real full songs, fully legal): Audius (no key, only an
// app_name param; indie / electronic / hip-hop — ZERO Rai, labelled
// honestly as discovery, not a Spotify replacement) + Jamendo (needs the
// developer's own free client_id, baked in since v1.3.6
// Settings; CC-licensed, attribution shown). Both are downloadable
// (Audius only when the artist allows it) — see downloadOnlineTrack.
//
// Synced lyrics: LRCLIB (free, no key) — plain + time-synced LRC.
// ---------------------------------------------------------------------------

data class OnlineTrack(
    val id: String, // "deezer:123" / "itunes:456" / "audius:xxx" / "jamendo:789"
    val title: String,
    val artist: String,
    val album: String,
    val artworkUrl: String,
    /** Stream URL: a 30s preview (Deezer / iTunes) or a full track (Audius/Jamendo). */
    val streamUrl: String,
    /** v1.3.23 — the User-Agent googlevideo expects for this stream URL
     * (VISIONOS UA for VISIONOS-resolved YouTube URLs, APP_UA
     * otherwise). Empty = APP_UA. Carried through to the player and
     * the downloader; a URL fetched with the wrong UA 403s. */
    val streamUserAgent: String = "",
    val durationMs: Int,
    val isFullTrack: Boolean,
    val source: String, // "Deezer" / "iTunes" / "Audius" / "Jamendo"
    val webUrl: String = "",
    val licenseUrl: String = "",
    /** Legal to download: Audius only when the artist allows it, Jamendo
     * (CC) always. Previews (Deezer / iTunes) are stream-only — never downloadable. */
    val isDownloadable: Boolean = false,
) {
    fun toPlayableTrack(): PlayableTrack = PlayableTrack(
        id = "online:$id",
        title = title,
        artist = artist,
        album = album,
        durationMs = durationMs,
        colors = gradientFor(title),
        isDemo = false,
        artworkUrl = artworkUrl,
        streamUrl = streamUrl,
        streamUserAgent = streamUserAgent,
    )
}

internal suspend fun httpGet(url: String): String? = withContext(Dispatchers.IO) {
    try {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            // v1.3.14 — 15s read was tight on his ~2 KB/s connection
            // (a 25-track Jamendo reply is ~20 KB).
            connectTimeout = 15_000
            readTimeout = 60_000
            setRequestProperty("User-Agent", APP_UA)
            setRequestProperty("Accept", "application/json")
            // v1.3.18 — gzip (same win as InnerTube: JSON shrinks ~5x).
            setRequestProperty("Accept-Encoding", "gzip")
        }
        if (conn.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
        val raw = conn.inputStream
        val stream = if (conn.getHeaderField("Content-Encoding") == "gzip") {
            java.util.zip.GZIPInputStream(raw)
        } else {
            raw
        }
        stream.bufferedReader().use { it.readText() }
    } catch (_: Exception) {
        null
    }
}

private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

// --- Audius (free FULL tracks, indie / discovery) ----------------------------

suspend fun fetchAudiusTrending(limit: Int = 25, offset: Int = 0): List<OnlineTrack> {
    val json = httpGet(
        "https://discoveryprovider.audius.co/v1/tracks/trending?app_name=GlassMusic&limit=$limit&offset=$offset",
    ) ?: return emptyList()
    val out = mutableListOf<OnlineTrack>()
    return try {
        val data = JSONObject(json).optJSONArray("data") ?: return out
        for (i in 0 until data.length()) {
            val o = data.optJSONObject(i) ?: continue
            val id = o.optString("id").takeIf { it.isNotBlank() } ?: continue
            val art = o.optJSONObject("artwork")?.optString("480x480").orEmpty()
            val durationSec = o.optInt("duration", 0)
            if (durationSec <= 0) continue
            out.add(
                OnlineTrack(
                    id = "audius:$id",
                    title = o.optString("title").ifBlank { "Unknown title" },
                    artist = o.optJSONObject("user")?.optString("name")
                        ?.ifBlank { "Unknown artist" } ?: "Unknown artist",
                    album = "",
                    artworkUrl = art,
                    // The stream endpoint 302-redirects to the mp3; the
                    // signed URL expires, so it is used immediately only.
                    streamUrl = "https://discoveryprovider.audius.co/v1/tracks/$id/stream?app_name=GlassMusic",
                    durationMs = durationSec * 1000,
                    isFullTrack = true,
                    source = "Audius",
                    // v1.3.7 — download for ALL full tracks (his order):
                    // the stream URL already serves the full file, so the
                    // Download button saves that same stream.
                    isDownloadable = true,
                ),
            )
        }
        out
    } catch (_: Exception) {
        emptyList()
    }
}

// --- Jamendo (free FULL tracks, CC-licensed — user's own client_id) ----------

suspend fun fetchJamendoTrending(clientId: String, limit: Int = 25, offset: Int = 0): List<OnlineTrack> {
    if (clientId.isBlank()) return emptyList()
    // v1.3.14 — ROOT CAUSE, verified live 2026-12-02: ANY order=
    // value (popularity_total, downloads_total, listened_total,
    // releasedate_desc, buzzrate, popularity) makes Jamendo return
    // results_count 0 — the tab NEVER worked since v1.3.6. Without
    // order= it returns 25 tracks. include=musicinfo is also dropped:
    // the parser uses none of its fields and it only inflates the
    // reply (~23 KB vs ~20 KB for 25 tracks).
    val json = httpGet(
        "https://api.jamendo.com/v3.0/tracks/?client_id=${enc(clientId)}" +
            "&format=json&limit=$limit&offset=$offset",
    ) ?: return emptyList()
    val out = mutableListOf<OnlineTrack>()
    return try {
        val root = JSONObject(json)
        if (root.optJSONObject("headers")?.optString("status") != "success") return out
        val results = root.optJSONArray("results") ?: return out
        for (i in 0 until results.length()) {
            val o = results.optJSONObject(i) ?: continue
            val audio = o.optString("audio").takeIf { it.isNotBlank() } ?: continue
            val durationSec = o.optInt("duration", 0)
            if (durationSec <= 0) continue
            out.add(
                OnlineTrack(
                    id = "jamendo:${o.optString("id")}",
                    title = o.optString("name").ifBlank { "Unknown title" },
                    artist = o.optString("artist_name").ifBlank { "Unknown artist" },
                    album = o.optString("album_name").orEmpty(),
                    artworkUrl = o.optString("image").orEmpty(),
                    streamUrl = audio,
                    durationMs = durationSec * 1000,
                    isFullTrack = true,
                    source = "Jamendo",
                    webUrl = o.optString("shareurl"),
                    licenseUrl = o.optString("license_ccurl"),
                    // CC-licensed: downloadable by design.
                    isDownloadable = true,
                ),
            )
        }
        out
    } catch (_: Exception) {
        emptyList()
    }
}

// --- LRCLIB synced lyrics -----------------------------------------------------

data class LyricsResult(
    val plain: String?,
    /** (timestampMs, line), sorted. */
    val synced: List<Pair<Int, String>>?,
)

suspend fun fetchLyrics(artist: String, title: String): LyricsResult? {
    val json = httpGet(
        "https://lrclib.net/api/get?artist_name=${enc(artist)}&track_name=${enc(title)}",
    ) ?: return null
    return try {
        val o = JSONObject(json)
        val syncedRaw = o.optString("syncedLyrics").takeIf { it.isNotBlank() }
        val plain = o.optString("plainLyrics").takeIf { it.isNotBlank() }
        val synced = syncedRaw?.let { parseLrc(it) }?.takeIf { it.isNotEmpty() }
        if (synced == null && plain == null) null else LyricsResult(plain, synced)
    } catch (_: Exception) {
        null
    }
}

private fun parseLrc(lrc: String): List<Pair<Int, String>> {
    val out = mutableListOf<Pair<Int, String>>()
    val re = Regex("""\[(\d+):(\d+)\.(\d+)\](.*)""")
    for (raw in lrc.lines()) {
        val m = re.matchEntire(raw.trim()) ?: continue
        val (min, sec, cs, text) = m.destructured
        if (text.isBlank()) continue
        out.add(
            (min.toInt() * 60_000 + sec.toInt() * 1000 + cs.toInt() * 10) to text.trim(),
        )
    }
    return out.sortedBy { it.first }
}

// --- Downloads (full tracks only) -----------------------------------------
// Audius when the artist allows it, Jamendo (CC) always, and YouTube
// (InnerTube, v1.3.5 — the user's order: download for ALL tracks). A
// YouTube track's stream URL is resolved fresh at download time (it
// expires in ~6h) and then flows through the SAME in-app download as
// Audius/Jamendo (cache → MediaStore Music/GlassMusic → Library rescan).
// Deezer / iTunes previews are NEVER downloadable here — their terms
// allow streaming only (30s previews). The Download button is not even
// shown on preview rows (v1.3.2); only downloadable full tracks get it.

/**
 * Downloads a full track into the public Music folder
 * (Music/GlassMusic/<artist> - <title>.<ext>) via MediaStore — no
 * WRITE_EXTERNAL_STORAGE needed on API 29+. The file is downloaded to a
 * temp file first so the format can be sniffed (Audius serves the
 * original file: mp3, wav, flac…), then moved into MediaStore with
 * IS_PENDING. Returns true on success.
 */
suspend fun downloadOnlineTrack(
    context: Context,
    track: OnlineTrack,
    onProgress: (downloaded: Long, total: Long) -> Unit,
): Boolean = withContext(Dispatchers.IO) {
    var tmp: java.io.File? = null
    try {
        val conn = (URL(track.streamUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            // v1.3.16 — 30s of no data killed downloads on his stalling
            // connection; 60s matches the resolver.
            readTimeout = 60_000
            setRequestProperty("User-Agent", track.streamUserAgent.ifBlank { APP_UA })
            instanceFollowRedirects = true
        }
        if (conn.responseCode != HttpURLConnection.HTTP_OK) return@withContext false
        val total = conn.contentLengthLong.takeIf { it > 0 } ?: -1L
        tmp = java.io.File(context.cacheDir, "dl_${System.currentTimeMillis()}.tmp")
        var downloaded = 0L
        conn.inputStream.use { input ->
            tmp.outputStream().use { out ->
                val buf = ByteArray(8192)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    downloaded += n
                    onProgress(downloaded, total)
                }
            }
        }
        if (tmp.length() == 0L) {
            tmp.delete()
            return@withContext false
        }
        val (ext, mime) = sniffAudioFormat(tmp)
        val safeName = "${track.artist} - ${track.title}"
            .replace(Regex("[\\\\/:*?\"<>|]"), "-").trim().take(120)
        val resolver = context.contentResolver
        // v1.3.8 — Downloads album: every download is tagged TITLE +
        // ARTIST + ALBUM "Downloads" so the Library's Albums tab shows
        // one dedicated Downloads album (and the Folders tab already
        // separates them under Music/GlassMusic) — never mixed with
        // the phone's own songs. No new tab or section added.
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Audio.Media.DISPLAY_NAME, "$safeName.$ext")
            put(android.provider.MediaStore.Audio.Media.TITLE, track.title)
            put(android.provider.MediaStore.Audio.Media.ARTIST, track.artist)
            put(android.provider.MediaStore.Audio.Media.ALBUM, "Downloads")
            put(android.provider.MediaStore.Audio.Media.MIME_TYPE, mime)
            put(android.provider.MediaStore.Audio.Media.RELATIVE_PATH, "Music/GlassMusic")
            put(android.provider.MediaStore.Audio.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(
            android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values,
        ) ?: run { tmp.delete(); return@withContext false }
        try {
            resolver.openOutputStream(uri)?.use { out ->
                tmp.inputStream().use { it.copyTo(out) }
            } ?: run {
                resolver.delete(uri, null, null)
                tmp.delete()
                return@withContext false
            }
            resolver.update(
                uri,
                android.content.ContentValues().apply {
                    put(android.provider.MediaStore.Audio.Media.IS_PENDING, 0)
                },
                null, null,
            )
        } catch (_: Exception) {
            resolver.delete(uri, null, null)
            tmp.delete()
            return@withContext false
        }
        tmp.delete()
        true
    } catch (e: Exception) {
        // Cancellation (user tapped the X) must propagate so the Job
        // really ends; anything else is a plain failure.
        if (e is CancellationException) throw e
        false
    } finally {
        // Deletes the temp file on failure/cancel; on success it was
        // already deleted above (a second delete is a no-op).
        tmp?.delete()
    }
}

private fun sniffAudioFormat(file: java.io.File): Pair<String, String> {
    return try {
        val head = ByteArray(12)
        file.inputStream().use { it.read(head) }
        when {
            head[0] == 'f'.code.toByte() && head[1] == 'l'.code.toByte() &&
                head[2] == 'a'.code.toByte() && head[3] == 'C'.code.toByte() ->
                "flac" to "audio/flac"
            head[0] == 'R'.code.toByte() && head[1] == 'I'.code.toByte() &&
                head[2] == 'F'.code.toByte() && head[3] == 'F'.code.toByte() ->
                "wav" to "audio/wav"
            head[0] == 'O'.code.toByte() && head[1] == 'g'.code.toByte() &&
                head[2] == 'g'.code.toByte() && head[3] == 'S'.code.toByte() ->
                "ogg" to "audio/ogg"
            // v1.3.7 — MP4/M4A ("....ftyp") and WebM/Opus (EBML magic).
            // Before this, m4a downloads were mislabelled ".mp3".
            head[4] == 'f'.code.toByte() && head[5] == 't'.code.toByte() &&
                head[6] == 'y'.code.toByte() && head[7] == 'p'.code.toByte() ->
                "m4a" to "audio/mp4"
            head[0] == 0x1A.toByte() && head[1] == 0x45.toByte() &&
                head[2] == 0xDF.toByte() && head[3] == 0xA3.toByte() ->
                "webm" to "audio/webm"
            else -> "mp3" to "audio/mpeg"
        }
    } catch (_: Exception) {
        "mp3" to "audio/mpeg"
    }
}

// --- Deep links (app when installed, else web — no login, no SDK) -------------

fun openInSpotify(context: Context, query: String) {
    val encoded = Uri.encode(query)
    val app = Intent(Intent.ACTION_VIEW, Uri.parse("spotify:search:$encoded"))
    if (app.resolveActivity(context.packageManager) != null) {
        context.startActivity(app)
    } else {
        context.startActivity(
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://open.spotify.com/search/$encoded"),
            ),
        )
    }
}

fun openInYouTube(context: Context, query: String) {
    context.startActivity(
        Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(query)}"),
        ),
    )
}

fun openInDeezer(context: Context, query: String, trackId: Long? = null) {
    if (trackId != null) {
        val app = Intent(Intent.ACTION_VIEW, Uri.parse("deezer://track/$trackId"))
        if (app.resolveActivity(context.packageManager) != null) {
            context.startActivity(app)
            return
        }
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.deezer.com/track/$trackId")),
        )
        return
    }
    val encoded = Uri.encode(query)
    val app = Intent(Intent.ACTION_VIEW, Uri.parse("deezer://search/$encoded"))
    if (app.resolveActivity(context.packageManager) != null) {
        context.startActivity(app)
    } else {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.deezer.com/search/$encoded")),
        )
    }
}

// ---------------------------------------------------------------------------
// v1.3.2 — per-item delete for saved search suggestions: same glass styling
// as GlassChip, but the label taps to search while the small × removes only
// that entry. The × is a separate clickable, so it never triggers a search.
// ---------------------------------------------------------------------------
@Composable
private fun DeletableGlassChip(
    label: String,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    val palette = LocalGlassPalette.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(palette.chipBg, RoundedCornerShape(18.dp))
            .border(1.dp, palette.borderSoft, RoundedCornerShape(18.dp))
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label,
            color = palette.text,
            fontSize = 13.sp,
            fontFamily = InterFamily,
            modifier = Modifier.clickable(onClick = onClick),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            Icons.Filled.Close,
            "Remove suggestion",
            tint = palette.textMuted,
            modifier = Modifier
                .size(14.dp)
                .clickable(onClick = onDelete),
        )
    }
}

// ---------------------------------------------------------------------------
// Search screen (v1.3.3 — GLOBAL): Spotify (when signed in) + Deezer +
// iTunes merged into one deduped list + history chips (like the reference
// app) + the "Free full tracks" section (Audius + Jamendo, downloadable)
// underneath.
// ---------------------------------------------------------------------------

@Composable
fun SearchScreen(
    controller: PlayerController,
    backdrop: PrismalBackdrop,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var results by remember { mutableStateOf<List<OnlineTrack>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var searched by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    // v1.3.1 — global search state: quiet per-source notes, load-more, and
    // search-as-you-type suggestions.
    var loadingMore by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var quietNotes by remember { mutableStateOf<List<String>>(emptyList()) }
    var loadMoreNote by remember { mutableStateOf<String?>(null) }
    var suggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    var history by remember { mutableStateOf(controller.searchHistory()) }
    var actionsTarget by remember { mutableStateOf<OnlineTrack?>(null) }
    val previewTrack by controller.previewTrack.collectAsState()
    val isPlaying by controller.isPlaying.collectAsState()
    // v1.3.3 — Spotify adds its results when signed in (user token).
    val spotifySignedIn by controller.spotifySignedIn.collectAsState()

    // Downloads: track id -> progress 0..1 while downloading.
    var downloadProgress by remember { mutableStateOf<Map<String, Float>>(emptyMap()) }
    // v1.3.9 — stop a download in progress (his order): track id -> job.
    var downloadJobs by remember { mutableStateOf<Map<String, Job>>(emptyMap()) }
    var downloadedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    // Free full tracks.
    var audius by remember { mutableStateOf<List<OnlineTrack>?>(null) }
    var jamendo by remember { mutableStateOf<List<OnlineTrack>?>(null) }
    var freeTab by remember { mutableStateOf(0) } // 0 = Audius, 1 = Jamendo
    val jamendoClientId by controller.jamendoClientId.collectAsState()

    // v1.3.9 — "Show more" pagination for the free lists (his order):
    // scrolling without searching keeps showing more tracks, 25 at a
    // time, from the same source. First page only is re-ranked by
    // TASTE: his most-played artists (+3) and words from his recent
    // searches (+2) float to the top, so the kind of music he actually
    // plays shows first; later pages keep trending order.
    var audiusOffset by remember { mutableStateOf(25) }
    var audiusLoadingMore by remember { mutableStateOf(false) }
    var audiusExhausted by remember { mutableStateOf(false) }
    var jamendoOffset by remember { mutableStateOf(25) }
    var jamendoLoadingMore by remember { mutableStateOf(false) }
    var jamendoExhausted by remember { mutableStateOf(false) }
    val topArtistNames = remember { controller.topArtists(10).map { it.first } }
    val searchHistoryWords by controller.searchHistory.collectAsState()
    val tasteWords = remember(searchHistoryWords) {
        searchHistoryWords.flatMap { it.split(" ", ",", "-") }
            .map { it.trim().lowercase() }.filter { it.length >= 3 }.distinct()
    }
    fun tasteScore(track: OnlineTrack): Int {
        val hay = "${track.artist} ${track.title}".lowercase()
        var s = 0
        if (topArtistNames.any { it.equals(track.artist, ignoreCase = true) }) s += 3
        for (w in tasteWords) if (hay.contains(w)) s += 2
        return s
    }
    fun rankFree(list: List<OnlineTrack>): List<OnlineTrack> =
        list.sortedByDescending { tasteScore(it) }

    LaunchedEffect(Unit) {
        if (audius == null) {
            audius = runCatching { rankFree(fetchAudiusTrending()) }.getOrElse { emptyList() }
        }
    }
    LaunchedEffect(jamendoClientId) {
        jamendo = if (jamendoClientId.isBlank()) {
            null
        } else {
            runCatching { rankFree(fetchJamendoTrending(jamendoClientId)) }.getOrElse { emptyList() }
        }
    }

    // Search-as-you-type suggestions (debounced 300 ms): matching history
    // first, then artist names from a lightweight Deezer search.
    LaunchedEffect(query) {
        val q = query.trim()
        if (q.length < 2) {
            suggestions = emptyList()
            return@LaunchedEffect
        }
        delay(300)
        if (q != query.trim()) return@LaunchedEffect
        val fromHistory = history.filter {
            it.startsWith(q, ignoreCase = true) && !it.equals(q, ignoreCase = true)
        }.take(3)
        val artists = runCatching { suggestDeezerArtists(q) }.getOrElse { emptyList() }
        if (q != query.trim()) return@LaunchedEffect
        suggestions = (fromHistory + artists.filter { it !in fromHistory }).take(6)
    }

    /** Download a full track (Audius / Jamendo / YouTube). Previews just
     * get the honest note — they are stream-only by their terms. A
     * YouTube track's stream URL is resolved fresh here (it expires in
     * ~6h); the download itself is the same flow as Audius/Jamendo
     * (downloadOnlineTrack → MediaStore Music/GlassMusic), and the
     * Library is rescanned after success, so the file shows up in the
     * Library as a local file under "artist - title". */
    fun onDownload(track: OnlineTrack) {
        if (!track.isDownloadable) {
            Toast.makeText(
                context,
                "Previews can't be downloaded — full tracks only from the free sources.",
                Toast.LENGTH_LONG,
            ).show()
            return
        }
        if (track.id in downloadProgress) return
        val job = scope.launch {
            try {
            // v1.3.5 — YouTube rows carry no stream URL at search time;
            // resolve it fresh now. If it can't be resolved, nothing is
            // downloaded and the rest of the app is untouched.
            // v1.3.23 — the resolve returns the URL AND the UA googlevideo
            // expects for it (VISIONOS UA for VISIONOS URLs); both travel
            // with the track to the downloader.
            val effective = if (track.id.startsWith("innertube:")) {
                val s = resolveInnerTubeStream(track.id.removePrefix("innertube:"))
                if (s == null) {
                    Toast.makeText(
                        context,
                        "Couldn't get this YouTube track right now " +
                            "(${lastResolveFailure ?: "unknown reason"}) — try again.",
                        Toast.LENGTH_LONG,
                    ).show()
                    return@launch
                }
                track.copy(streamUrl = s.url, streamUserAgent = s.userAgent)
            } else {
                track
            }
            downloadProgress = downloadProgress + (track.id to 0f)
            val ok = downloadOnlineTrack(context, effective) { done, total ->
                if (total > 0) {
                    downloadProgress = downloadProgress + (track.id to (done.toFloat() / total.toFloat()))
                }
            }
            downloadProgress = downloadProgress - track.id
            if (ok) {
                downloadedIds = downloadedIds + track.id
                Toast.makeText(context, "Downloaded to Music/GlassMusic", Toast.LENGTH_SHORT).show()
                controller.refreshDeviceTracks(context)
            } else {
                Toast.makeText(
                    context,
                    "Download failed — check your connection and try again.",
                    Toast.LENGTH_SHORT,
                ).show()
            }
            } finally {
                downloadJobs = downloadJobs - track.id
            }
        }
        downloadJobs = downloadJobs + (track.id to job)
    }

    /** v1.3.9 — stop a download in progress (his order): cancels the
     * download coroutine (the temp file is deleted by the cleanup in
     * downloadOnlineTrack) and clears the progress ring. */
    fun onCancelDownload(track: OnlineTrack) {
        downloadJobs[track.id]?.cancel()
        downloadJobs = downloadJobs - track.id
        downloadProgress = downloadProgress - track.id
    }

    /**
     * v1.3.5 — plays an online track. YouTube rows have no stream URL at
     * search time (InnerTube URLs expire in ~6h), so the audio URL is
     * resolved fresh on tap. If it can't be resolved, the same song's
     * Deezer/iTunes 30s preview plays when one is in the current
     * results; otherwise an honest toast and nothing breaks.
     */
    fun playOnline(track: OnlineTrack) {
        if (!track.id.startsWith("innertube:")) {
            controller.playOnlineTrack(track.toPlayableTrack())
            return
        }
        scope.launch {
            // v1.3.13 — resolving can take seconds on a slow connection;
            // say so immediately, so the tap never looks frozen.
            Toast.makeText(context, "Loading YouTube track…", Toast.LENGTH_SHORT).show()
            // v1.3.18 — playback resolves LOW bitrate (139/249): the only
            // itags his 2-11 KB/s connection can sustain. Downloads keep
            // the best quality (see onDownload).
            // v1.3.23 — the resolve returns the URL AND the UA googlevideo
            // expects for it (VISIONOS UA for VISIONOS URLs); both travel
            // with the track to the player.
            val s = resolveInnerTubeStream(track.id.removePrefix("innertube:"), lowBitrate = true)
            if (s != null) {
                controller.playOnlineTrack(track.toPlayableTrack().copy(streamUrl = s.url, streamUserAgent = s.userAgent))
                return@launch
            }
            val key = normalizeKey(track.title, track.artist)
            val alt = results.firstOrNull {
                it.id != track.id && it.streamUrl.isNotBlank() &&
                    normalizeKey(it.title, it.artist) == key
            }
            if (alt != null) {
                controller.playOnlineTrack(alt.toPlayableTrack())
                Toast.makeText(
                    context,
                    "YouTube didn't answer — playing the 30s preview instead.",
                    Toast.LENGTH_SHORT,
                ).show()
            } else {
                Toast.makeText(
                    context,
                    "Couldn't play this YouTube track right now " +
                        "(${lastResolveFailure ?: "unknown reason"}) — try another result.",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }
    }

    /**
     * v1.3.3 — GLOBAL search (Spotify when signed in + Deezer + iTunes,
     * merged + deduped). BUG FIX (kept from v1.3.1): this NEVER returns
     * silently. Loading shows the moment a search starts, and it always
     * ends with results or a clear message.
     */
    fun doSearch(q: String, limit: Int = 25, append: Boolean = false) {
        val text = q.trim()
        if (text.isEmpty()) return
        if (!append) {
            controller.addSearchHistory(text)
            history = controller.searchHistory()
            searched = true
            error = null
            quietNotes = emptyList()
            loadMoreNote = null
            results = emptyList()
            expanded = false
        }
        // Feedback starts immediately — never a silent empty screen.
        if (append) loadingMore = true else loading = true
        val existing = results
        scope.launch {
            try {
                // v1.3.3 — a valid user token when signed in (refreshes
                // first when expired); null when signed out, so search
                // stays Deezer + iTunes exactly as v1.3.2.
                val token = controller.spotifyAccessToken()
                val res = searchGlobal(text, limit, spotifyToken = token)
                val merged = if (append) mergeInto(existing, res.tracks) else res.tracks
                val ranked = rankResults(merged, text)
                if (append && ranked.size == existing.size) {
                    loadMoreNote = "No more results found."
                }
                results = ranked
                val notes = mutableListOf<String>()
                if (res.spotifyError) {
                    notes.add("Spotify search failed — showing the rest.")
                }
                if (res.youtubeError) {
                    notes.add("YouTube search didn't answer — showing the rest.")
                }
                if (res.itunesThrottled) {
                    notes.add("iTunes paused (rate limit) — showing the rest.")
                }
                quietNotes = notes
                if (ranked.isEmpty()) {
                    error = when {
                        res.allFailed -> "Couldn't reach the music services. Check your connection and try again."
                        else -> "No results for \"$text\" — try another spelling."
                    }
                } else {
                    error = null
                }
            } catch (_: Exception) {
                if (append) {
                    loadMoreNote = "Couldn't load more — check your connection and try again."
                } else {
                    results = emptyList()
                    error = "Couldn't reach the music services. Check your connection and try again."
                }
            }
            if (append) loadingMore = false else loading = false
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            TextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search songs, artists…", color = palette.textMuted, fontFamily = InterFamily) },
                leadingIcon = { Icon(Icons.Filled.Search, null, tint = palette.textSecondary) },
                trailingIcon = {
                    if (query.isNotBlank()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(Icons.Filled.Close, "Clear", tint = palette.textSecondary)
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { doSearch(query) }),
                shape = RoundedCornerShape(28.dp),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = palette.chipBg,
                    unfocusedContainerColor = palette.chipBg,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent,
                    focusedTextColor = palette.text,
                    unfocusedTextColor = palette.text,
                    cursorColor = palette.text,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // v1.3.1 — VISIBLE Search button: the keyboard search key alone was
        // not enough (v1.3 bug: pressing it did nothing visible).
        // This always calls doSearch.
        item {
            GlassBox(backdrop = backdrop, corner = 28.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { doSearch(query) }
                        .padding(vertical = 12.dp),
                ) {
                    Icon(Icons.Filled.Search, null, tint = palette.text, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "Search",
                        color = palette.text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        fontFamily = InterFamily,
                    )
                }
            }
        }

        // Global search — Spotify (when signed in) + YouTube + Deezer +
        // iTunes, one merged list, no duplicates. The note is always
        // visible under the search box.
        item {
            Text(
                if (spotifySignedIn) "Search uses Spotify · Deezer · iTunes · YouTube — one merged list, no duplicates."
                else "Search uses Deezer · iTunes · YouTube — one merged list, no duplicates.",
                color = palette.textMuted,
                fontSize = 11.sp,
                fontFamily = InterFamily,
            )
        }

        if (query.isNotBlank() && suggestions.isNotEmpty()) {
            item {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    suggestions.forEach { s ->
                        GlassChip(s) {
                            query = s
                            suggestions = emptyList()
                            doSearch(s)
                        }
                    }
                }
            }
        }

        if (query.isBlank()) {
            item {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val starterKeywords = listOf("rai", "pop", "rock", "cheb")
                    val recentKeywords = history.flatMap { it.split(Regex("\\s+")) }
                        .map { it.lowercase() }
                        .filter { it.length > 2 && it !in starterKeywords }
                        .distinct()
                        .take(6)
                    // Starters are fixed keywords — no ×, never deleted.
                    starterKeywords.forEach { kw ->
                        GlassChip(kw) {
                            query = kw
                            doSearch(kw)
                        }
                    }
                    // Recent keywords come from saved history — × removes the
                    // entries that keyword came from, so the chip disappears.
                    recentKeywords.forEach { kw ->
                        DeletableGlassChip(
                            label = kw,
                            onClick = {
                                query = kw
                                doSearch(kw)
                            },
                            onDelete = {
                                controller.removeSearchHistoryContaining(kw)
                                history = controller.searchHistory()
                            },
                        )
                    }
                }
            }
        }

        if (history.isNotEmpty()) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Search history",
                        color = palette.text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        fontFamily = InterFamily,
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            controller.clearSearchHistory()
                            history = emptyList()
                        },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(Icons.Filled.Delete, "Clear history", tint = palette.textSecondary)
                    }
                }
            }
            item {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    history.forEach { h ->
                        DeletableGlassChip(
                            label = h,
                            onClick = {
                                query = h
                                doSearch(h)
                            },
                            onDelete = {
                                controller.removeSearchHistory(h)
                                history = controller.searchHistory()
                            },
                        )
                    }
                }
            }
        }

        if (loading) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator(color = palette.text)
                }
            }
        } else if (error != null) {
            item {
                Text(
                    error!!,
                    color = palette.textSecondary,
                    fontSize = 14.sp,
                    fontFamily = InterFamily,
                    modifier = Modifier.padding(top = 12.dp),
                )
                Spacer(modifier = Modifier.height(8.dp))
                GlassChip("Retry") { doSearch(query) }
            }
        } else if (searched) {
            if (results.isEmpty()) {
                item {
                    Text(
                        "No results for \"$query\" — try another spelling.",
                        color = palette.textMuted,
                        fontSize = 14.sp,
                        fontFamily = InterFamily,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            } else {
                item {
                    // v1.3.11 — the old text always said Deezer + iTunes,
                    // even when YouTube full tracks were in the list (his
                    // screenshot: he could not tell YouTube was searched).
                    val hasYouTube = results.any { it.source == "YouTube" }
                    Text(
                        if (hasYouTube) "Results · Deezer + iTunes + YouTube · full tracks downloadable"
                        else "Results · Deezer + iTunes · 30s previews",
                        color = palette.textMuted,
                        fontSize = 12.sp,
                        fontFamily = InterFamily,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                quietNotes.forEach { note ->
                    item {
                        Text(
                            note,
                            color = palette.textMuted,
                            fontSize = 12.sp,
                            fontFamily = InterFamily,
                        )
                    }
                }
                items(results, key = { it.id }) { track ->
                    OnlineTrackRow(
                        track = track,
                        isCurrentPreview = previewTrack?.id == "online:${track.id}" && isPlaying,
                        isPreviewPaused = previewTrack?.id == "online:${track.id}" && !isPlaying,
                        onPlay = { playOnline(track) },
                        onToggle = { controller.togglePlayPause() },
                        onMore = { actionsTarget = track },
                        backdrop = backdrop,
                        downloadProgress = downloadProgress[track.id],
                        downloaded = track.id in downloadedIds,
                        onDownload = { onDownload(track) },
                        onCancelDownload = { onCancelDownload(track) },
                    )
                }
                if (!expanded) {
                    item {
                        GlassChip(if (loadingMore) "Loading more…" else "Show more results") {
                            if (loadingMore) return@GlassChip
                            expanded = true
                            doSearch(query, limit = 50, append = true)
                        }
                    }
                }
                if (loadMoreNote != null) {
                    item {
                        Text(
                            loadMoreNote!!,
                            color = palette.textMuted,
                            fontSize = 12.sp,
                            fontFamily = InterFamily,
                        )
                    }
                }
            }
        }

        // Free full tracks — full songs, no preview limit.
        item {
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "Free full tracks",
                color = palette.text,
                fontWeight = FontWeight.Bold,
                fontSize = 18.sp,
                fontFamily = InterFamily,
            )
            Text(
                "Full songs from indie artists (Audius / Jamendo) — discovery, " +
                    "not a Spotify replacement: no Rai here. For Rai, search above.",
                color = palette.textMuted,
                fontSize = 12.sp,
                fontFamily = InterFamily,
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GlassChip("Audius", freeTab == 0) { freeTab = 0 }
                GlassChip("Jamendo", freeTab == 1) { freeTab = 1 }
            }
        }

        if (freeTab == 0) {
            when (val list = audius) {
                null -> item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        contentAlignment = Alignment.Center,
                    ) { CircularProgressIndicator(color = palette.text) }
                }
                else -> {
                    if (list.isEmpty()) {
                        item {
                            Text(
                                "Couldn't load Audius right now — check your connection.",
                                color = palette.textMuted,
                                fontSize = 13.sp,
                                fontFamily = InterFamily,
                            )
                        }
                    }
                    items(list, key = { it.id }) { track ->
                        OnlineTrackRow(
                            track = track,
                            isCurrentPreview = previewTrack?.id == "online:${track.id}" && isPlaying,
                            isPreviewPaused = previewTrack?.id == "online:${track.id}" && !isPlaying,
                            onPlay = { playOnline(track) },
                            onToggle = { controller.togglePlayPause() },
                            onMore = { actionsTarget = track },
                            backdrop = backdrop,
                            downloadProgress = downloadProgress[track.id],
                            downloaded = track.id in downloadedIds,
                            onDownload = { onDownload(track) },
                            onCancelDownload = { onCancelDownload(track) },
                        )
                    }
                    if (!audiusExhausted) {
                        item {
                            Box(
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                GlassChip(if (audiusLoadingMore) "Loading…" else "Show more") {
                                    if (audiusLoadingMore) return@GlassChip
                                    audiusLoadingMore = true
                                    scope.launch {
                                        val more = runCatching {
                                            fetchAudiusTrending(limit = 25, offset = audiusOffset)
                                        }.getOrElse { emptyList() }
                                        val seen = audius?.map { it.id }?.toSet() ?: emptySet()
                                        audius = (audius ?: emptyList()) + more.filter { it.id !in seen }
                                        audiusOffset += more.size
                                        if (more.size < 25) audiusExhausted = true
                                        audiusLoadingMore = false
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // v1.3.6 — Jamendo client_id is baked in (developer's own
            // key); the key-entry box is gone, the list always loads.
            run {
                when (val list = jamendo) {
                    null -> item {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                            contentAlignment = Alignment.Center,
                        ) { CircularProgressIndicator(color = palette.text) }
                    }
                    else -> {
                        if (list.isEmpty()) {
                            item {
                                Text(
                                    "Couldn't load Jamendo — check your connection and try again.",
                                    color = palette.textMuted,
                                    fontSize = 13.sp,
                                    fontFamily = InterFamily,
                                )
                            }
                        }
                        item {
                            Text(
                                "Jamendo tracks are CC-licensed — artists are credited. " +
                                    "See the license link on a track's actions.",
                                color = palette.textMuted,
                                fontSize = 12.sp,
                                fontFamily = InterFamily,
                            )
                        }
                        items(list, key = { it.id }) { track ->
                            OnlineTrackRow(
                                track = track,
                                isCurrentPreview = previewTrack?.id == "online:${track.id}" && isPlaying,
                                isPreviewPaused = previewTrack?.id == "online:${track.id}" && !isPlaying,
                                onPlay = { playOnline(track) },
                                onToggle = { controller.togglePlayPause() },
                                onMore = { actionsTarget = track },
                                backdrop = backdrop,
                                downloadProgress = downloadProgress[track.id],
                                downloaded = track.id in downloadedIds,
                                onDownload = { onDownload(track) },
                                onCancelDownload = { onCancelDownload(track) },
                            )
                        }
                        if (!jamendoExhausted) {
                            item {
                                Box(
                                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    GlassChip(if (jamendoLoadingMore) "Loading…" else "Show more") {
                                        if (jamendoLoadingMore) return@GlassChip
                                        jamendoLoadingMore = true
                                        scope.launch {
                                            val more = runCatching {
                                                fetchJamendoTrending(jamendoClientId, limit = 25, offset = jamendoOffset)
                                            }.getOrElse { emptyList() }
                                            val seen = jamendo?.map { it.id }?.toSet() ?: emptySet()
                                            jamendo = (jamendo ?: emptyList()) + more.filter { it.id !in seen }
                                            jamendoOffset += more.size
                                            if (more.size < 25) jamendoExhausted = true
                                            jamendoLoadingMore = false
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }

    // Actions dialog: deep links (+ license for Jamendo).
    actionsTarget?.let { track ->
        val ctx = LocalContext.current
        Dialog(onDismissRequest = { actionsTarget = null }) {
            GlassBox(backdrop = backdrop, corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    DialogTitle(track.title)
                    Text(
                        "${track.artist} — ${track.album.ifBlank { track.source }}",
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        fontFamily = InterFamily,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GlassChip("Open in Spotify") {
                            val spotifyId = track.id.removePrefix("spotify:")
                            if (track.source == "Spotify" && spotifyId.isNotBlank()) {
                                openInSpotifyTrack(ctx, spotifyId)
                            } else {
                                openInSpotify(ctx, "${track.title} ${track.artist}")
                            }
                            actionsTarget = null
                        }
                        GlassChip("Open in YouTube") {
                            openInYouTube(ctx, "${track.title} ${track.artist}")
                            actionsTarget = null
                        }
                        GlassChip("Open in Deezer") {
                            val deezerId = track.id.removePrefix("deezer:").toLongOrNull()
                            openInDeezer(ctx, "${track.title} ${track.artist}", deezerId)
                            actionsTarget = null
                        }
                        if (track.webUrl.isNotBlank()) {
                            GlassChip("Open web page") {
                                ctx.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(track.webUrl)),
                                )
                                actionsTarget = null
                            }
                        }
                        if (track.licenseUrl.isNotBlank()) {
                            GlassChip("License (CC)") {
                                ctx.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(track.licenseUrl)),
                                )
                                actionsTarget = null
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        if (track.isFullTrack) "Full track · ${track.source}" else "30s preview · ${track.source}",
                        color = palette.textMuted,
                        fontSize = 12.sp,
                        fontFamily = InterFamily,
                    )
                }
            }
        }
    }
}

@Composable
private fun OnlineTrackRow(
    track: OnlineTrack,
    isCurrentPreview: Boolean,
    isPreviewPaused: Boolean,
    onPlay: () -> Unit,
    onToggle: () -> Unit,
    onMore: () -> Unit,
    backdrop: PrismalBackdrop,
    downloadProgress: Float? = null,
    downloaded: Boolean = false,
    onDownload: () -> Unit = {},
    onCancelDownload: () -> Unit = {},
) {
    val palette = LocalGlassPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.rowBg, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .padding(10.dp),
    ) {
        // Artwork (Coil) with the gradient as the backdrop while loading.
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    androidx.compose.ui.graphics.Brush.linearGradient(
                        gradientFor(track.title),
                    ),
                    RoundedCornerShape(10.dp),
                ),
        ) {
            if (track.artworkUrl.isNotBlank()) {
                coil.compose.AsyncImage(
                    model = track.artworkUrl,
                    contentDescription = null,
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    modifier = Modifier.matchParentSize(),
                )
            }
        }
        Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
            Text(
                track.title,
                color = palette.text,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                fontFamily = InterFamily,
                maxLines = 1,
            )
            Text(
                track.artist,
                color = palette.textSecondary,
                fontSize = 13.sp,
                fontFamily = InterFamily,
                maxLines = 1,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.chipBg, RoundedCornerShape(8.dp))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                ) {
                    Text(
                        track.source,
                        color = palette.textSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterFamily,
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    if (track.isFullTrack) "Full track · ${formatTime(track.durationMs)}" else "30s preview",
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    fontFamily = InterFamily,
                    maxLines = 1,
                )
            }
        }
        IconButton(
            onClick = { if (isCurrentPreview || isPreviewPaused) onToggle() else onPlay() },
            modifier = Modifier.size(40.dp),
        ) {
            Icon(
                if (isCurrentPreview) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                if (isCurrentPreview) "Pause" else "Play",
                tint = palette.text,
                modifier = Modifier.size(24.dp),
            )
        }
        // v1.3.2 — Download button ONLY on downloadable full tracks
        // (Audius, Jamendo, YouTube — every full track since v1.3.7): the
        // download runs ENTIRELY inside the app (downloadOnlineTrack →
        // MediaStore Music/GlassMusic, no browser, no website). Preview
        // rows (Deezer / iTunes 30s) show play + more only — previews are
        // stream-only by their terms, never downloadable.
        if (track.isDownloadable) {
            when {
                downloaded -> Icon(
                    Icons.Filled.DownloadDone,
                    "Downloaded",
                    tint = palette.textSecondary,
                    modifier = Modifier.size(22.dp),
                )
                downloadProgress != null -> {
                    CircularProgressIndicator(
                        progress = downloadProgress,
                        color = palette.text,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(22.dp),
                    )
                    IconButton(onClick = onCancelDownload, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Filled.Close, "Cancel download", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                    }
                }
                else -> IconButton(onClick = onDownload, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.Download, "Download", tint = palette.textSecondary)
                }
            }
        }
        IconButton(onClick = onMore, modifier = Modifier.size(36.dp)) {
            Icon(Icons.Filled.MoreVert, "More", tint = palette.textSecondary)
        }
        Spacer(modifier = Modifier.width(2.dp))
    }
}
