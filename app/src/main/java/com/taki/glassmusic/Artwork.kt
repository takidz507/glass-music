package com.taki.glassmusic

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// ---------------------------------------------------------------------------
// v1.3 — REAL album art. Device tracks show their actual cover:
// embedded art first (MediaMetadataRetriever), then the system album-art
// URI (MediaStore album id). Online tracks use their artwork URL (Coil).
// Everything is cached in memory so rows don't re-decode while scrolling.
// No art -> the gradient thumb, exactly as before.
// ---------------------------------------------------------------------------

object ArtworkCache {
    private val mem = object : LruCache<String, Bitmap>(32) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    fun get(id: String): Bitmap? = synchronized(mem) { mem.get(id) }
    fun put(id: String, bmp: Bitmap) = synchronized(mem) { mem.put(id, bmp) }
}

private fun decodeSampled(bytes: ByteArray, maxDim: Int): Bitmap? {
    return try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxSide / sample > maxDim) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    } catch (_: Exception) {
        null
    }
}

/** Embedded picture (or system album art) for a device track, max 512 px. */
suspend fun loadLocalArtwork(context: Context, track: PlayableTrack): Bitmap? =
    withContext(Dispatchers.IO) {
        if (track.isDemo || track.uri == null) return@withContext null
        ArtworkCache.get(track.id)?.let { return@withContext it }
        var bmp: Bitmap? = null
        try {
            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(context, track.uri)
                mmr.embeddedPicture?.let { bytes -> bmp = decodeSampled(bytes, 512) }
            } finally {
                try { mmr.release() } catch (_: Exception) { }
            }
        } catch (_: Exception) {
        }
        if (bmp == null && track.albumId > 0) {
            try {
                val artUri = ContentUris.withAppendedId(
                    Uri.parse("content://media/external/audio/albumart"),
                    track.albumId,
                )
                context.contentResolver.openInputStream(artUri)?.use { stream ->
                    bmp = decodeSampled(stream.readBytes(), 512)
                }
            } catch (_: Exception) {
            }
        }
        if (bmp != null) ArtworkCache.put(track.id, bmp!!)
        bmp
    }

/** Download a remote artwork image (online tracks) into the same cache. */
suspend fun loadRemoteArtwork(context: Context, track: PlayableTrack): Bitmap? =
    withContext(Dispatchers.IO) {
        if (track.artworkUrl.isBlank()) return@withContext null
        ArtworkCache.get(track.id)?.let { return@withContext it }
        try {
            val url = java.net.URL(track.artworkUrl)
            val conn = url.openConnection() as java.net.HttpURLConnection
            conn.connectTimeout = 8_000
            conn.readTimeout = 10_000
            conn.setRequestProperty("User-Agent", "GlassMusic/1.3.10 (Android)")
            if (conn.responseCode != 200) return@withContext null
            val bytes = conn.inputStream.use { it.readBytes() }
            val bmp = decodeSampled(bytes, 512)
            if (bmp != null) ArtworkCache.put(track.id, bmp)
            bmp
        } catch (_: Exception) {
            null
        }
    }

/** Loads (and caches) the local artwork for this track, or null. */
@Composable
fun rememberArtworkBitmap(track: PlayableTrack): Bitmap? {
    val context = LocalContext.current
    var bmp by remember(track.id) { mutableStateOf(ArtworkCache.get(track.id)) }
    LaunchedEffect(track.id) {
        if (bmp == null && !track.isDemo && track.uri != null) {
            bmp = loadLocalArtwork(context, track)
        }
    }
    return bmp
}

/**
 * Album art for any track: remote URL (Coil) for online tracks, embedded /
 * album art for device tracks, gradient thumb when there is no art at all.
 * Drop-in replacement for ArtworkThumb at every call site.
 */
@Composable
fun ArtworkImage(
    track: PlayableTrack,
    size: Dp,
    iconSize: Dp,
    corner: Dp,
    modifier: Modifier = Modifier,
) {
    val bmp = rememberArtworkBitmap(track)
    if (track.artworkUrl.isNotBlank()) {
        Box(
            modifier = modifier
                .size(size)
                .clip(RoundedCornerShape(corner))
                .background(Brush.linearGradient(track.colors), RoundedCornerShape(corner)),
        ) {
            AsyncImage(
                model = track.artworkUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize(),
            )
        }
    } else if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier.size(size).clip(RoundedCornerShape(corner)),
        )
    } else {
        ArtworkThumb(track, size, iconSize, corner, modifier)
    }
}
