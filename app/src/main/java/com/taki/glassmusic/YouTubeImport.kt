package com.taki.glassmusic

// ---------------------------------------------------------------------------
// v1.3.2 — the "Import YouTube playlist" feature was REMOVED (the user:
// "delete those API ones because users don't know them"). No YouTube API
// key field exists anywhere in the app anymore, and the import dialog +
// API fetch code are gone. What remains in this file are only the two
// helpers that already-imported playlists still need to keep playing:
// YtEntry (the stored entry type) and cleanYouTubeTitle (title matching
// for the 30s-preview lookup). No new imports can be created.
// ---------------------------------------------------------------------------

data class YtEntry(val videoId: String, val title: String, val artist: String)

/** Strips "(Official Video)", "[Official Audio]", "Lyrics", etc. for matching. */
fun cleanYouTubeTitle(title: String): String {
    var t = title
        .replace(Regex("\\(.*?\\)|\\[.*?\\]"), " ")
        .replace(
            Regex("(?i)\\b(official video|official audio|official music video|official lyric video|lyrics|lyric video|clip officiel|audio officiel|official)\\b"),
            " ",
        )
        .replace(Regex("\\s+"), " ")
        .trim()
    // "Artist - Title" -> keep the title part for matching.
    if (" - " in t) t = t.substringAfterLast(" - ").trim()
    return t
}
