package com.taki.glassmusic

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.json.JSONObject
import java.net.URLEncoder

// ---------------------------------------------------------------------------
// v1.3.5 — GLOBAL search: Deezer + iTunes + YouTube (InnerTube), run in
// parallel and merged into ONE list, deduped by normalized (title +
// artist), ranked by word-level partial matching. Arabic queries are
// transliterated to Latin and fanned out to every source, so typing
// "ديدين كلاش" finds Didine Canon 16. All three sources need no key at
// all. YouTube rows are FULL-LENGTH tracks (InnerTube, see InnerTube.kt)
// and win dedup over 30s previews of the same song; if InnerTube is
// down, search still returns Deezer + iTunes — never a blocking error.
// Spotify joins the merge ONLY when the user is signed in (OAuth PKCE,
// user token — see SpotifyAuth.kt): no API-key fields anywhere in the
// app, the user types nothing.
// ---------------------------------------------------------------------------

// --- Arabic → Latin transliteration (best-effort letter map) -----------------

private val ARABIC_DIACRITICS = Regex("[\\u064B-\\u0652\\u0670\\u0640]")

fun containsArabic(s: String): Boolean = s.any { it.code in 0x0600..0x06FF }

/**
 * Transliterates Arabic to Latin letters. ي is a vowel ("i") between
 * consonants or word-final after a consonant ("didin", "hasni") and a
 * consonant ("y") word-initially or after ا/و ("ray", "youssef") — that
 * is what makes the user's own examples come out right ("ديدين كلاش" →
 * "didin klash", "شاب حسني" → "shab hasni", "راي" → "ray"). All other
 * letters follow the plain map (ث→th, ش→sh, خ→kh, غ→gh, ق→q, ة→a …).
 * Honest limit: this is a letter map, not a dictionary — unusual
 * spellings may still miss; the APIs' fuzzy matching covers the rest.
 */
fun transliterateArabic(input: String): String {
    val stripped = input.replace(ARABIC_DIACRITICS, "")
    val out = StringBuilder()
    val chars = stripped.toCharArray()
    for (i in chars.indices) {
        val ch = chars[i]
        when (ch) {
            'ا', 'أ', 'إ', 'آ', 'ع', 'ء', 'ة', 'ى' -> out.append('a')
            'ب' -> out.append('b')
            'ت' -> out.append('t')
            'ث' -> out.append("th")
            'ج' -> out.append('j')
            'ح' -> out.append('h')
            'خ' -> out.append("kh")
            'د', 'ض' -> out.append('d')
            'ذ' -> out.append("dh")
            'ر' -> out.append('r')
            'ز', 'ظ' -> out.append('z')
            'س', 'ص' -> out.append('s')
            'ش' -> out.append("sh")
            'ط' -> out.append('t')
            'غ' -> out.append("gh")
            'ف' -> out.append('f')
            'ق' -> out.append('q')
            'ك' -> out.append('k')
            'ل' -> out.append('l')
            'م' -> out.append('m')
            'ن' -> out.append('n')
            'ه' -> out.append('h')
            'و', 'ؤ' -> out.append('w')
            'ي', 'ئ' -> {
                val prev = if (i > 0) chars[i - 1] else ' '
                if (i == 0 || prev == ' ' || prev == 'ا' || prev == 'و') out.append('y') else out.append('i')
            }
            else -> out.append(ch)
        }
    }
    return out.toString().replace(Regex("\\s+"), " ").trim()
}

/** Query words: the original words plus the transliterated words (when the
 * query contains Arabic). Both scripts are matched against Latin titles. */
fun searchWords(query: String): List<String> {
    val trimmed = query.trim()
    if (trimmed.isEmpty()) return emptyList()
    val orig = trimmed.lowercase().split(Regex("\\s+"))
        .filter { it.length >= 2 }
    if (!containsArabic(trimmed)) return orig
    val latin = transliterateArabic(trimmed).lowercase()
        .split(Regex("\\s+")).filter { it.length >= 2 }
    return (orig + latin).distinct()
}

/** How many query words appear as substrings in title/artist/album. A
 * single word, or just part of a title ("canon", "did"), still scores. */
fun localMatchScore(title: String, artist: String, album: String, query: String): Int {
    val words = searchWords(query)
    if (words.isEmpty()) return 0
    val hay = (title + " " + artist + " " + album).lowercase()
    return words.count { hay.contains(it) }
}

fun localMatches(title: String, artist: String, album: String, query: String): Boolean =
    localMatchScore(title, artist, album, query) > 0

// --- Dedup + ranking ---------------------------------------------------------

fun normalizeKey(title: String, artist: String): String {
    fun clean(s: String): String = s.lowercase()
        .replace(Regex("\\(.*?\\)|\\[.*?\\]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
    return clean(title) + "|" + clean(artist)
}

/** Merges lists in priority order (first occurrence wins). */
fun mergeTracks(vararg lists: List<OnlineTrack>): List<OnlineTrack> {
    val seen = mutableSetOf<String>()
    val out = mutableListOf<OnlineTrack>()
    for (list in lists) {
        for (t in list) {
            if (seen.add(normalizeKey(t.title, t.artist))) out.add(t)
        }
    }
    return out
}

/** Appends incoming tracks to existing ones, still deduped. */
fun mergeInto(existing: List<OnlineTrack>, incoming: List<OnlineTrack>): List<OnlineTrack> {
    val seen = existing.map { normalizeKey(it.title, it.artist) }.toMutableSet()
    val out = existing.toMutableList()
    for (t in incoming) {
        if (seen.add(normalizeKey(t.title, t.artist))) out.add(t)
    }
    return out
}

private val SOURCE_PRIORITY = mapOf(
    "Spotify" to 0,
    // YouTube first among the keyless sources: its rows are full-length,
    // so they win ties over 30s previews of the same song.
    "YouTube" to 1,
    "Deezer" to 2,
    "iTunes" to 3,
)

/** Ranks by word-level partial matches (more matching words first), then
 * by source priority. Stable: ties keep the merged order. */
fun rankResults(tracks: List<OnlineTrack>, query: String): List<OnlineTrack> {
    return tracks.sortedWith(
        compareByDescending<OnlineTrack> { localMatchScore(it.title, it.artist, it.album, query) }
            .thenBy { SOURCE_PRIORITY[it.source] ?: 3 },
    )
}

// --- Deezer (no key, no login) ------------------------------------------------

private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

/** Null = could not reach Deezer (network/API failure); empty = no matches. */
suspend fun searchDeezer(query: String, limit: Int = 25): List<OnlineTrack>? {
    val json = httpGet("https://api.deezer.com/search?q=${enc(query)}&limit=$limit") ?: return null
    val out = mutableListOf<OnlineTrack>()
    return try {
        val data = JSONObject(json).optJSONArray("data") ?: return null
        for (i in 0 until data.length()) {
            val o = data.optJSONObject(i) ?: continue
            val id = o.optLong("id", 0)
            if (id == 0L) continue
            val preview = o.optString("preview").takeIf { it.isNotBlank() } ?: continue
            val artist = o.optJSONObject("artist")?.optString("name").orEmpty()
            val albumObj = o.optJSONObject("album")
            val art = albumObj?.optString("cover_xl")?.takeIf { it.isNotBlank() }
                ?: albumObj?.optString("cover_medium").orEmpty()
            out.add(
                OnlineTrack(
                    id = "deezer:$id",
                    title = o.optString("title").ifBlank { "Unknown title" },
                    artist = artist.ifBlank { "Unknown artist" },
                    album = albumObj?.optString("title").orEmpty(),
                    artworkUrl = art,
                    streamUrl = preview,
                    durationMs = 30_000,
                    isFullTrack = false,
                    source = "Deezer",
                    webUrl = o.optString("link").orEmpty(),
                ),
            )
        }
        out
    } catch (_: Exception) {
        null
    }
}

/** Null = could not reach iTunes; empty = no matches. Artwork upsized
 * 100x100 → 600x600. */
suspend fun searchITunes(query: String, limit: Int = 25): List<OnlineTrack>? {
    val json = httpGet(
        "https://itunes.apple.com/search?term=${enc(query)}&media=music&entity=song&limit=$limit",
    ) ?: return null
    val out = mutableListOf<OnlineTrack>()
    return try {
        val results = JSONObject(json).optJSONArray("results") ?: return null
        for (i in 0 until results.length()) {
            val o = results.optJSONObject(i) ?: continue
            val id = o.optLong("trackId", 0)
            if (id == 0L) continue
            val preview = o.optString("previewUrl").takeIf { it.isNotBlank() } ?: continue
            val art = o.optString("artworkUrl100").orEmpty().replace("100x100", "600x600")
            out.add(
                OnlineTrack(
                    id = "itunes:$id",
                    title = o.optString("trackName").ifBlank { "Unknown title" },
                    artist = o.optString("artistName").ifBlank { "Unknown artist" },
                    album = o.optString("collectionName").orEmpty(),
                    artworkUrl = art,
                    streamUrl = preview,
                    durationMs = 30_000,
                    isFullTrack = false,
                    source = "iTunes",
                    webUrl = o.optString("trackViewUrl").orEmpty(),
                ),
            )
        }
        out
    } catch (_: Exception) {
        null
    }
}

/** Artist names for search-as-you-type suggestions (lightweight Deezer
 * search, original + transliterated query). */
suspend fun suggestDeezerArtists(query: String): List<String> {
    val q = query.trim()
    val latin = transliterateArabic(q)
    val lists = listOfNotNull(
        searchDeezer(q, 5),
        if (latin != q) searchDeezer(latin, 5) else null,
    )
    return lists.flatten()
        .map { it.artist }
        .filter { it.isNotBlank() }
        .distinct()
        .filter { it.contains(q, ignoreCase = true) || it.contains(latin, ignoreCase = true) }
        .take(4)
}

// --- Global merged search ------------------------------------------------------

data class GlobalSearchResult(
    val tracks: List<OnlineTrack>,
    /** iTunes returned nothing while Deezer returned something — iTunes
     * silently throttles (returns zero results instead of 429), so this
     * is not shown as an error, only as a quiet note. */
    val itunesThrottled: Boolean = false,
    /** True only when every source failed to answer at all (not "no
     * matches" — that is an empty list from a source that did answer). */
    val allFailed: Boolean = false,
    /** A Spotify token was given but the Spotify search errored — shown
     * only as a quiet note, never as a blocking error. */
    val spotifyError: Boolean = false,
    /** InnerTube (YouTube) failed to answer — shown only as a quiet
     * note, never as a blocking error. Deezer + iTunes still show. */
    val youtubeError: Boolean = false,
)

/**
 * Searches Spotify (only when signed in — user token) + YouTube
 * (InnerTube) + Deezer + iTunes in parallel (original query + its Latin
 * transliteration when the query contains Arabic) and merges them into
 * ONE deduped, ranked list. InnerTube is best-effort: when it fails,
 * times out or answers garbage, the Deezer + iTunes results still come
 * back (searchInnerTube returns null and the merge skips it).
 */
suspend fun searchGlobal(
    query: String,
    limit: Int = 25,
    spotifyToken: String? = null,
): GlobalSearchResult = coroutineScope {
    val text = query.trim()
    val latin = transliterateArabic(text)
    val fanOut = latin != text

    val spOrig = async { if (spotifyToken != null) searchSpotifyUser(spotifyToken, text) else null }
    val spLat = async { if (spotifyToken != null && fanOut) searchSpotifyUser(spotifyToken, latin) else null }
    val ytOrig = async { searchInnerTube(text, limit) }
    val ytLat = async { if (fanOut) searchInnerTube(latin, limit) else null }
    val dzOrig = async { searchDeezer(text, limit) }
    val dzLat = async { if (fanOut) searchDeezer(latin, limit) else null }
    val itOrig = async { searchITunes(text, limit) }
    val itLat = async { if (fanOut) searchITunes(latin, limit) else null }

    val sp1 = spOrig.await()
    val sp2 = spLat.await()
    val yt1 = ytOrig.await()
    val yt2 = ytLat.await()
    val dz1 = dzOrig.await()
    val dz2 = dzLat.await()
    val it1 = itOrig.await()
    val it2 = itLat.await()

    // Merge in priority order: Spotify (when signed in), then YouTube
    // (full-length rows win dedup over previews of the same song), then
    // Deezer, then iTunes; original query before its transliteration.
    // First occurrence wins.
    val merged = mergeTracks(
        sp1?.tracks.orEmpty(),
        sp2?.tracks.orEmpty(),
        yt1.orEmpty(),
        yt2.orEmpty(),
        dz1.orEmpty(),
        dz2.orEmpty(),
        it1.orEmpty(),
        it2.orEmpty(),
    )
    val throttled = it1 != null && it1.isEmpty() && dz1 != null && dz1.isNotEmpty()
    // "Failed to answer" for Spotify = an error (a signed-in search always
    // returns a SpotifyResult; only its error field says it failed).
    val spFailed = spotifyToken != null && sp1?.error != null
    val allFailed = dz1 == null && it1 == null && yt1 == null && (spotifyToken == null || spFailed)
    val spError = spotifyToken != null && (sp1?.error != null || sp2?.error != null)
    GlobalSearchResult(
        tracks = rankResults(merged, text),
        itunesThrottled = throttled,
        allFailed = allFailed,
        spotifyError = spError,
        youtubeError = yt1 == null || (fanOut && yt2 == null),
    )
}
