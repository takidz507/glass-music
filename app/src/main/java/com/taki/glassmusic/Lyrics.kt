package com.taki.glassmusic

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------------------
// v1.2 — lyrics, nice-to-have. MediaMetadataRetriever exposes NO lyrics key
// on Android, so embedded lyrics are read straight from the file: ID3v2
// USLT (unsynchronised lyrics) frames in mp3 files. Anything else (flac /
// m4a / files without USLT) reports "no lyrics for this track".
// ---------------------------------------------------------------------------

/** Returns the embedded lyrics text, or null when the file has none. */
suspend fun readEmbeddedLyrics(context: Context, track: PlayableTrack): String? {
    val uri = track.uri ?: return null
    return withContext(Dispatchers.IO) {
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                val head = ByteArray(10)
                if (input.read(head) != 10) return@withContext null
                if (head[0] != 'I'.code.toByte() || head[1] != 'D'.code.toByte() || head[2] != '3'.code.toByte()) {
                    return@withContext null
                }
                val version = head[3].toInt()
                val tagSize = synchsafeInt(head, 6)
                if (tagSize <= 0 || tagSize > 16 * 1024 * 1024) return@withContext null
                val tag = ByteArray(tagSize)
                var read = 0
                while (read < tagSize) {
                    val n = input.read(tag, read, tagSize - read)
                    if (n < 0) break
                    read += n
                }
                parseUslt(tag, version)
            }
        } catch (_: Exception) {
            null
        }
    }
}

private fun synchsafeInt(b: ByteArray, off: Int): Int =
    ((b[off].toInt() and 0x7F) shl 21) or
        ((b[off + 1].toInt() and 0x7F) shl 14) or
        ((b[off + 2].toInt() and 0x7F) shl 7) or
        (b[off + 3].toInt() and 0x7F)

private fun frameSize(b: ByteArray, off: Int, v4: Boolean): Int =
    if (v4) synchsafeInt(b, off) else
        ((b[off].toInt() and 0xFF) shl 24) or ((b[off + 1].toInt() and 0xFF) shl 16) or
            ((b[off + 2].toInt() and 0xFF) shl 8) or (b[off + 3].toInt() and 0xFF)

private fun parseUslt(tag: ByteArray, version: Int): String? {
    val v4 = version >= 4
    var i = 0
    while (i + 10 <= tag.size) {
        val id = String(tag, i, 4, Charsets.ISO_8859_1)
        if (id[0] == '\u0000') break
        val size = frameSize(tag, i + 4, v4)
        if (size <= 0 || i + 10 + size > tag.size) break
        if (id == "USLT") {
            val body = tag.copyOfRange(i + 10, i + 10 + size)
            return decodeUsltBody(body)
        }
        i += 10 + size
    }
    return null
}

private fun decodeUsltBody(body: ByteArray): String? {
    if (body.isEmpty()) return null
    return when (body[0].toInt()) {
        0 -> { // ISO-8859-1: encoding(1) + language(3) + descriptor (0-term) + text
            val start = 4 + indexOfZero(body, 4)
            if (start < 0 || start >= body.size) null
            else String(body, start, body.size - start, Charsets.ISO_8859_1).trim().ifBlank { null }
        }
        1 -> { // UTF-16 with BOM: encoding(1) + language(3) + descriptor (00-term) + text
            var start = indexOfDoubleZero(body, 4)
            if (start < 0) return null
            start += 2
            if (start >= body.size) return null
            val textBytes = body.copyOfRange(start, body.size)
            val charset = if (textBytes.size >= 2 && textBytes[0] == 0xFF.toByte() && textBytes[1] == 0xFE.toByte()) {
                Charsets.UTF_16LE
            } else if (textBytes.size >= 2 && textBytes[0] == 0xFE.toByte() && textBytes[1] == 0xFF.toByte()) {
                Charsets.UTF_16BE
            } else {
                Charsets.UTF_16LE
            }
            String(textBytes, charset).trim().trim('\u0000').ifBlank { null }
        }
        3 -> { // UTF-8
            val start = 4 + indexOfZero(body, 4)
            if (start < 0 || start >= body.size) null
            else String(body, start, body.size - start, Charsets.UTF_8).trim().ifBlank { null }
        }
        else -> null
    }
}

private fun indexOfZero(b: ByteArray, from: Int): Int {
    for (i in from until b.size) if (b[i] == 0.toByte()) return i - from + 1
    return -1
}

private fun indexOfDoubleZero(b: ByteArray, from: Int): Int {
    var i = from
    while (i + 1 < b.size) {
        if (b[i] == 0.toByte() && b[i + 1] == 0.toByte()) return i
        i += 2
    }
    return -1
}
