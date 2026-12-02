package com.taki.glassmusic

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.util.zip.GZIPInputStream
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

// ---------------------------------------------------------------------------
// v1.3.5 — INNERTUBE (YouTube Music's internal API) — FULL-LENGTH tracks.
//
// Unofficial, no official API exists: this emulates the YouTube Music web
// client, exactly as the public ytmusicapi library does
// (ytmusicapi.readthedocs.io — "emulates web requests that would occur
// if you performed the same actions in your web browser").
//
// Request shape VERIFIED 2026-12-01 from public sources:
//  - Base URL: https://music.youtube.com/youtubei/v1/ (ytmusicapi
//    YTM_BASE_API; also the clibeats ADR-005 doc, which states
//    "No API key or quota limits for unauthenticated song searches").
//  - Client: WEB_REMIX, clientVersion "1.<yyyyMMdd>.01.00" (today's UTC
//    date) — ytmusicapi's initializeContext() builds exactly this; live
//    responses show e.g. cver 1.20251121.01.00, c WEB_REMIX.
//  - NO api-key query param: unauthenticated search/player calls work
//    without one. The well-known WEB_REMIX public key was deliberately
//    NOT embedded — its exact value could not be verified from a public
//    source in-session, and it is not required for these calls.
//  - Endpoints: POST search {context, query}, POST player
//    {context, videoId}.
//  - No login, no user setup, no key of ours: the app stays zero-setup.
//
// GRACEFUL DEGRADATION (the user's own words: "it's fine if it breaks,
// other sources still support it"): every function here returns null on
// ANY failure (network, HTTP error, unexpected JSON, ciphered-only
// streams). Callers MUST treat null as "YouTube is down right now" and
// keep showing Deezer + iTunes — never crash, never a blocking error.
// Stream URLs expire in ~6h, so they are resolved FRESH on every play
// and every download, never cached or stored.
// ---------------------------------------------------------------------------

private const val INNERTUBE_BASE = "https://music.youtube.com/youtubei/v1/"
private const val YTM_ORIGIN = "https://music.youtube.com"
private const val YTM_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
        "(KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

/** v1.3.23 — the app's own User-Agent for stream fetches (ANDROID/IOS
 * URLs, downloads, ExoPlayer). Single source of truth; the version
 * bump sed keeps this in step. */
internal const val APP_UA = "GlassMusic/1.3.23 (Android)"

/**
 * v1.3.23 — VISIONOS (Apple Vision Pro client), from the Reddit/GitHub
 * research 2026-12-02: the strongest zero-setup path left. yt-dlp's
 * signed-out default since 18 Aug 2026, NewPipeExtractor 0.27.0,
 * InterTune (measured: VISIONOS returned a full 6.13 MB track where
 * IOS stopped at 1.05 MB). YouTube does not demand a PO token from
 * this client, so its URLs are exempt from the ~1 MB googlevideo wall
 * that 403s ANDROID/IOS URLs. My own 2026-12-02 VISIONOS test was
 * WRONG (v1.02 on music.youtube.com) — the working recipe is 1.04 on
 * youtubei.googleapis.com with the device strings below. Treat it as
 * a window that can close, not a permanent exemption.
 * googlevideo checks the issuing client's UA on the stream fetch, so
 * a VISIONOS URL MUST be fetched with VISIONOS_UA (see ResolvedStream).
 */
private const val VISIONOS_BASE = "https://youtubei.googleapis.com/youtubei/v1/"
private const val VISIONOS_UA =
    "com.google.visionos.youtube/1.04(RealityDevice17,1; U; CPU visionOS 26_6_0 like Mac OS X; en_US)"

/** ytmusicapi's WEB_REMIX client version: "1.<today UTC yyyyMMdd>.01.00". */
private fun innerTubeClientVersion(): String {
    val today = LocalDate.now(ZoneOffset.UTC).format(DateTimeFormatter.ofPattern("yyyyMMdd"))
    return "1.$today.01.00"
}

private fun innerTubeContext(
    clientName: String = "WEB_REMIX",
    clientVersion: String = innerTubeClientVersion(),
): JSONObject = JSONObject().apply {
    put(
        "context",
        JSONObject().apply {
            put(
                "client",
                JSONObject().apply {
                    put("clientName", clientName)
                    put("clientVersion", clientVersion)
                },
            )
            put("user", JSONObject())
        },
    )
}

/** v1.3.15 — last InnerTube failure, in plain words, so the failure
 * toast can say WHY YouTube didn't answer (timeout / HTTP code /
 * UNPLAYABLE / no direct audio) instead of guessing from the phone.
 * Written by innerTubePost / resolveWithClient on every failure. */
internal var lastResolveFailure: String? = null

/** POSTs a JSON body, returns the response body on HTTP 200, null on any
 * failure (network, non-200, timeout, malformed). Never throws. */
private suspend fun innerTubePost(endpoint: String, body: JSONObject): String? =
    withContext(Dispatchers.IO) {
        try {
            val conn = (URL(INNERTUBE_BASE + endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                // v1.3.10 — his connection is very slow (his screenshots
                // show 0.08–14 KB/s): the old 8s/10s timeouts failed
                // outright on big player responses. Longer waits.
                connectTimeout = 15_000
                // v1.3.13 — 30s was not enough for big player responses
                // (a 22h Quran video) on his ~5 KB/s connection.
                readTimeout = 60_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Origin", YTM_ORIGIN)
                setRequestProperty("Referer", "$YTM_ORIGIN/")
                setRequestProperty("User-Agent", YTM_UA)
                // v1.3.18 — gzip: the player JSON is 86 KB uncompressed,
                // 16 KB gzipped (curl-verified on the Quran video). At
                // 2 KB/s that's 43s -> 8s just to get the link.
                // HttpURLConnection does NOT decompress for us.
                setRequestProperty("Accept-Encoding", "gzip")
            }
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) {
                lastResolveFailure = "HTTP ${conn.responseCode}"
                return@withContext null
            }
            val raw = conn.inputStream
            val stream = if (conn.getHeaderField("Content-Encoding") == "gzip") {
                GZIPInputStream(raw)
            } else {
                raw
            }
            stream.bufferedReader().use { it.readText() }
        } catch (_: SocketTimeoutException) {
            lastResolveFailure = "timeout"
            null
        } catch (_: Exception) {
            lastResolveFailure = "network error"
            null
        }
    }

// --- JSON helpers -------------------------------------------------------------

/** Runs of a text object ({runs:[{text}]}) joined; plain strings kept. */
private fun runsText(o: JSONObject?): String {
    if (o == null) return ""
    val runs = o.optJSONArray("runs") ?: return o.optString("text").orEmpty()
    val sb = StringBuilder()
    for (i in 0 until runs.length()) {
        sb.append(runs.optJSONObject(i)?.optString("text").orEmpty())
    }
    return sb.toString()
}

private fun flexColumnText(item: JSONObject, index: Int): String {
    val cols = item.optJSONArray("flexColumns") ?: return ""
    val col = cols.optJSONObject(index)?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
        ?: return ""
    return runsText(col.optJSONObject("text"))
}

/** "3:45" → 225000 ms; "1:02:03" → 3723000 ms; anything else → 0. */
private fun parseDurationMs(s: String): Int {
    val parts = s.trim().split(":")
    return try {
        when (parts.size) {
            2 -> (parts[0].toInt() * 60 + parts[1].toInt()) * 1000
            3 -> (parts[0].toInt() * 3600 + parts[1].toInt() * 60 + parts[2].toInt()) * 1000
            else -> 0
        }
    } catch (_: Exception) {
        0
    }
}

private val DURATION_RE = Regex("^\\d{1,2}:\\d{2}(:\\d{2})?$")

/** Recursively collects every musicResponsiveListItemRenderer in the
 * response tree (all shelves: Songs, Videos, Top result…). Artist rows
 * have no videoId and are dropped by the caller. */
private fun collectSongItems(node: Any?, out: MutableList<JSONObject>) {
    when (node) {
        is JSONObject -> {
            if (node.has("musicResponsiveListItemRenderer")) {
                out.add(node.getJSONObject("musicResponsiveListItemRenderer"))
            }
            val keys = node.keys()
            while (keys.hasNext()) {
                collectSongItems(node.opt(keys.next()), out)
            }
        }
        is JSONArray -> {
            for (i in 0 until node.length()) collectSongItems(node.opt(i), out)
        }
    }
}

private fun itemVideoId(item: JSONObject): String {
    // Direct watch endpoint on the row itself.
    item.optJSONObject("navigationEndpoint")
        ?.optJSONObject("watchEndpoint")?.optString("videoId")
        ?.takeIf { it.isNotBlank() }?.let { return it }
    // Watch endpoint on the title run.
    val cols = item.optJSONArray("flexColumns")
    val titleCol = cols?.optJSONObject(0)
        ?.optJSONObject("musicResponsiveListItemFlexColumnRenderer")
    val runs = titleCol?.optJSONObject("text")?.optJSONArray("runs")
    for (i in 0 until (runs?.length() ?: 0)) {
        runs?.optJSONObject(i)?.optJSONObject("navigationEndpoint")
            ?.optJSONObject("watchEndpoint")?.optString("videoId")
            ?.takeIf { it.isNotBlank() }?.let { return it }
    }
    // Playlist-item payload.
    item.optJSONObject("playlistItemData")?.optString("videoId")
        ?.takeIf { it.isNotBlank() }?.let { return it }
    return ""
}

private fun itemArtwork(item: JSONObject): String {
    val thumbs = item.optJSONObject("thumbnail")
        ?.optJSONObject("musicThumbnailRenderer")
        ?.optJSONObject("thumbnail")
        ?.optJSONArray("thumbnails") ?: return ""
    var best = ""
    var bestWidth = 0
    for (i in 0 until thumbs.length()) {
        val t = thumbs.optJSONObject(i) ?: continue
        val w = t.optInt("width", 0)
        val u = t.optString("url").orEmpty()
        if (u.isNotBlank() && w > bestWidth) {
            best = u
            bestWidth = w
        }
    }
    // Upsize the small web thumbs (…=w60-h60-l90-rj → w540-h540).
    return best.replace(Regex("=w\\d+-h\\d+"), "=w540-h540")
}

// --- Search -------------------------------------------------------------------

/**
 * Searches YouTube Music (unauthenticated). Null = InnerTube could not
 * be reached or answered in an unexpected format; empty = no matches.
 * Stream URLs are NOT resolved here (they expire in ~6h) — they are
 * resolved fresh on play/download via resolveInnerTubeStream().
 */
suspend fun searchInnerTube(query: String, limit: Int = 25): List<OnlineTrack>? {
    // v1.3.11 — his Quran search showed Deezer + iTunes only, no YouTube
    // rows at all: WEB_REMIX search had answered nothing (slow connection),
    // so no full downloadable version appeared. Same fallback as the
    // player: retry with the ANDROID client before giving up.
    val first = searchWithClient(query, limit, "WEB_REMIX", innerTubeClientVersion())
    if (!first.isNullOrEmpty()) return first
    // v1.3.12 — 19.09.37 gets HTTP 400 now; 20.10.37 verified working.
    return searchWithClient(query, limit, "ANDROID", "20.10.37")
}

private suspend fun searchWithClient(
    query: String,
    limit: Int,
    clientName: String,
    clientVersion: String,
): List<OnlineTrack>? {
    val body = innerTubeContext(clientName, clientVersion).apply { put("query", query) }
    val json = innerTubePost("search", body) ?: return null
    return try {
        val root = JSONObject(json)
        val items = mutableListOf<JSONObject>()
        collectSongItems(root, items)
        val seen = mutableSetOf<String>()
        val out = mutableListOf<OnlineTrack>()
        for (item in items) {
            if (out.size >= limit) break
            val videoId = itemVideoId(item)
            if (videoId.isBlank() || !seen.add(videoId)) continue
            val title = flexColumnText(item, 0).ifBlank { continue }
            // Column 1 is "Artist • Album • Duration" (runs joined, the
            // duration is the last segment when present).
            val col1 = flexColumnText(item, 1)
            val segments = col1.split("•").map { it.trim() }.filter { it.isNotEmpty() }
            var durationMs = 0
            var artist = ""
            if (segments.isNotEmpty()) {
                val last = segments.last()
                if (DURATION_RE.matches(last)) {
                    durationMs = parseDurationMs(last)
                    artist = segments.dropLast(1).firstOrNull().orEmpty()
                } else {
                    artist = segments.firstOrNull().orEmpty()
                }
            }
            out.add(
                OnlineTrack(
                    id = "innertube:$videoId",
                    title = title,
                    artist = artist.ifBlank { "Unknown artist" },
                    album = "",
                    artworkUrl = itemArtwork(item),
                    // Resolved fresh at play/download time (see above).
                    streamUrl = "",
                    durationMs = durationMs,
                    isFullTrack = true,
                    source = "YouTube",
                    webUrl = "https://music.youtube.com/watch?v=$videoId",
                    // v1.3.5 — the user's order: download for ALL tracks,
                    // YouTube included (resolved URL, same in-app flow as
                    // Audius/Jamendo). Previews (Deezer/iTunes 30s) stay
                    // stream-only.
                    isDownloadable = true,
                ),
            )
        }
        out
    } catch (_: Exception) {
        null
    }
}

// --- Stream resolution ----------------------------------------------------------

/**
 * Resolves a fresh, playable audio-only stream URL for a YouTube Music
 * videoId. Prefers itag 140 (m4a 128k), then any audio/mp4, then any
 * audio formats with a direct URL. Returns null when the track is
 * unplayable, the response has no direct audio URL (ciphered-only
 * formats are skipped — deciphering needs base.js and is out of scope),
 * or InnerTube fails. Never throws. URLs expire in ~6h: resolve fresh
 * on every play/download, never cache.
 */
// v1.3.18 — lowBitrate: playback on his 2-11 KB/s connection wants the
// LOWEST bitrate (139 AAC 48k first), while downloads keep the BEST
// quality (the file is kept). Same resolver serves both; only the pick
// differs.
/**
 * v1.3.23 — a resolved stream URL plus the User-Agent googlevideo
 * expects for it. ANDROID/IOS URLs use APP_UA; VISIONOS URLs MUST
 * use VISIONOS_UA (the URL carries c= for the issuing client and
 * googlevideo checks the UA). Callers must carry both through to the
 * player and the downloader — a URL fetched with the wrong UA 403s.
 */
data class ResolvedStream(val url: String, val userAgent: String)

/** v1.3.23 — visitorData, fetched once per app run from /visitor_id
 * (same VISIONOS client) and reused; best-effort, never fatal. */
private var cachedVisitorData: String? = null

suspend fun resolveInnerTubeStream(videoId: String, lowBitrate: Boolean = false): ResolvedStream? {
    if (videoId.isBlank()) return null
    // v1.3.23 — VISIONOS FIRST (Reddit/GitHub research 2026-12-02):
    // the only client exempt from the PO-token wall. Then ANDROID,
    // then IOS (their URLs still 403 on his network, but they cost
    // little and work on networks that are not flagged).
    // v1.3.12 — WEB_REMIX is dead (UNPLAYABLE always) and ANDROID
    // 19.09.37 gets HTTP 400; ANDROID 20.10.37 returns OK. v1.3.18 —
    // sequential, never the 1.3.13 parallel race (3 x ~80 KB fighting
    // over one 2 KB/s pipe). NOTE: YouTube raises its minimum client
    // version over time — if playback breaks again, bump these first.
    resolveWithVisionOS(videoId, lowBitrate)?.let { return it }
    resolveWithClient(videoId, "ANDROID", "20.10.37", lowBitrate)?.let {
        return ResolvedStream(it, APP_UA)
    }
    resolveWithClient(videoId, "IOS", "20.10.37", lowBitrate)?.let {
        return ResolvedStream(it, APP_UA)
    }
    return null
}

// --- VISIONOS (v1.3.23) ---------------------------------------------------

/** Random alphanumeric string, for the VISIONOS cpn / t params. */
private fun randomToken(length: Int): String {
    val alphabet = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    return (1..length).map { alphabet.random() }.joinToString("")
}

/** The VISIONOS client context (shared by /visitor_id and /player). */
private fun visionosClientContext(visitor: String?): JSONObject = JSONObject().apply {
    put("context", JSONObject().apply {
        put("client", JSONObject().apply {
            put("clientName", "VISIONOS")
            put("clientVersion", "1.04")
            put("deviceMake", "Apple")
            put("deviceModel", "RealityDevice17,1")
            put("osName", "visionOS")
            put("osVersion", "26.6.0.23O770")
            put("platform", "MOBILE")
            put("clientScreen", "WATCH")
            put("hl", "en")
            put("gl", "US")
            if (visitor != null) put("visitorData", visitor)
        })
    })
}

/**
 * v1.3.23 — best-effort visitorData for the VISIONOS client. POSTs to
 * /visitor_id with the same client context; the reply's
 * responseContext.visitorData is sent back as X-Goog-Visitor-Id and
 * context.client.visitorData. Cached for the app run; a failure is
 * NOT fatal (the player call still goes out without it).
 */
private suspend fun fetchVisitorData(): String? = withContext(Dispatchers.IO) {
    cachedVisitorData?.let { return@withContext it }
    try {
        val conn = (URL(VISIONOS_BASE + "visitor_id").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 30_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", VISIONOS_UA)
            setRequestProperty("X-Goog-Api-Format-Version", "2")
            setRequestProperty("Accept-Encoding", "gzip")
        }
        conn.outputStream.use { it.write(visionosClientContext(null).toString().toByteArray(Charsets.UTF_8)) }
        if (conn.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
        val raw = conn.inputStream
        val stream = if (conn.getHeaderField("Content-Encoding") == "gzip") GZIPInputStream(raw) else raw
        val json = stream.bufferedReader().use { it.readText() }
        val vd = JSONObject(json).optJSONObject("responseContext")?.optString("visitorData")
            ?.takeIf { it.isNotBlank() }
        cachedVisitorData = vd
        vd
    } catch (_: Exception) {
        null
    }
}

/**
 * v1.3.23 — VISIONOS player request (the recipe from the research:
 * youtubei.googleapis.com, client 1.04, RealityDevice17,1, visionOS
 * 26.6.0.23O770, X-Goog-Api-Format-Version: 2, cpn + contentCheckOk +
 * racyCheckOk, NO playbackContext/sts/PO token). Returns the raw
 * player JSON, or null (lastResolveFailure set).
 */
private suspend fun visionosPlayerJson(videoId: String): String? = withContext(Dispatchers.IO) {
    try {
        val visitor = fetchVisitorData()
        val body = visionosClientContext(visitor).apply {
            put("videoId", videoId)
            put("cpn", randomToken(16))
            put("contentCheckOk", true)
            put("racyCheckOk", true)
        }
        val url = VISIONOS_BASE + "player?prettyPrint=false&t=" + randomToken(12) + "&id=" + videoId
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15_000
            readTimeout = 60_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", VISIONOS_UA)
            setRequestProperty("X-Goog-Api-Format-Version", "2")
            if (visitor != null) setRequestProperty("X-Goog-Visitor-Id", visitor)
            setRequestProperty("Accept-Encoding", "gzip")
        }
        conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
        if (conn.responseCode != HttpURLConnection.HTTP_OK) {
            lastResolveFailure = "HTTP ${conn.responseCode}"
            return@withContext null
        }
        val raw = conn.inputStream
        val stream = if (conn.getHeaderField("Content-Encoding") == "gzip") GZIPInputStream(raw) else raw
        stream.bufferedReader().use { it.readText() }
    } catch (_: SocketTimeoutException) {
        lastResolveFailure = "timeout"
        null
    } catch (_: Exception) {
        lastResolveFailure = "network error"
        null
    }
}

/** v1.3.23 — VISIONOS resolve: player JSON -> audio URL + VISIONOS UA. */
suspend fun resolveWithVisionOS(videoId: String, lowBitrate: Boolean = false): ResolvedStream? {
    if (videoId.isBlank()) return null
    val json = visionosPlayerJson(videoId) ?: return null
    return pickAudioUrl(json, lowBitrate)?.let { ResolvedStream(it, VISIONOS_UA) }
}

// v1.3.21 — IOS-only resolve for the playback fallback chain. IOS URLs
// are a genuinely different URL (different sig, no shared enforcement
// with ANDROID), so when googlevideo 403s the ANDROID URL the IOS one
// may still play. Verified live: IOS 20.10.37 returns OK + direct
// audio (itags 139, 140) for the Quran video.
suspend fun resolveInnerTubeStreamIOS(videoId: String, lowBitrate: Boolean = false): ResolvedStream? {
    if (videoId.isBlank()) return null
    return resolveWithClient(videoId, "IOS", "20.10.37", lowBitrate)?.let {
        ResolvedStream(it, APP_UA)
    }
}

private suspend fun resolveWithClient(
    videoId: String,
    clientName: String,
    clientVersion: String,
    lowBitrate: Boolean = false,
): String? {
    val body = innerTubeContext(clientName, clientVersion).apply { put("videoId", videoId) }
    val json = innerTubePost("player", body) ?: return null
    return pickAudioUrl(json, lowBitrate)
}

/**
 * v1.3.23 — shared player-JSON -> audio-URL picker (used by the
 * ANDROID/IOS path and by VISIONOS). Extracted from
 * resolveWithClient; the pick logic is unchanged.
 */
private fun pickAudioUrl(json: String, lowBitrate: Boolean): String? {
    return try {
        val root = JSONObject(json)
        val status = root.optJSONObject("playabilityStatus")?.optString("status")
        if (status != "OK") {
            lastResolveFailure = "playability: $status"
            return null
        }
        val streaming = root.optJSONObject("streamingData") ?: run {
            lastResolveFailure = "no stream data"
            return null
        }
        val adaptive = streaming.optJSONArray("adaptiveFormats")
        val progressive = streaming.optJSONArray("formats")
        val candidates = mutableListOf<JSONObject>()
        for (i in 0 until (adaptive?.length() ?: 0)) {
            adaptive?.optJSONObject(i)?.let { candidates.add(it) }
        }
        for (i in 0 until (progressive?.length() ?: 0)) {
            progressive?.optJSONObject(i)?.let { candidates.add(it) }
        }
        fun directUrl(o: JSONObject): String? =
            o.optString("url").takeIf { it.isNotBlank() }
        // v1.3.7 — BEST audio quality: the highest-bitrate audio format
        // with a direct URL. YouTube's ceiling is itag 141 (AAC 256k,
        // rare), then Opus 251 (160k); 140 (AAC 128k) is the common
        // fallback. The JSON "bitrate" field (bps) wins when present,
        // else the itag map. Audio-only (no video formats), and ciphered
        // formats (no direct URL) are still skipped.
        fun audioBitrate(o: JSONObject): Int {
            val b = o.optInt("bitrate", 0)
            if (b > 0) return b
            return when (o.optInt("itag", 0)) {
                141 -> 256_000
                256 -> 192_000
                251 -> 160_000
                140, 258, 171 -> 128_000
                250 -> 70_000
                249 -> 50_000
                139 -> 48_000
                else -> 0
            }
        }
        val audio = candidates.filter { it.optString("mimeType").startsWith("audio/") }
            .mapNotNull { o -> directUrl(o)?.let { o to it } }
        if (audio.isEmpty()) {
            lastResolveFailure = "no direct audio URL"
            return null
        }
        if (lowBitrate) {
            // v1.3.18 — playback pick: the JSON bitrate for itag 251 on
            // the Quran video is 244k (~30 KB/s needed); the old
            // max-bitrate pick could never sustain on his 2-11 KB/s.
            // 139 (AAC 48k, MP4 — also the most compatible container)
            // first, then Opus 249/250, then 140, then the rest.
            val order = listOf(139, 249, 250, 140, 251, 256, 141)
            audio.minByOrNull { (o, _) ->
                order.indexOf(o.optInt("itag", 0)).takeIf { it >= 0 } ?: 99
            }?.second?.let { return it }
        } else {
            // Download pick: best quality, the file is kept.
            audio.maxByOrNull { (o, _) -> audioBitrate(o) }
                ?.second?.let { return it }
        }
        lastResolveFailure = "no direct audio URL"
        null
    } catch (_: Exception) {
        null
    }
}
