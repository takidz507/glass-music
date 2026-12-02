package com.taki.glassmusic

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.Virtualizer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import java.io.File
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode as AnimationRepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.VolumeDown
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.PrismalGlassSurface
import com.styropyr0.prismal.components.PrismalGlassButton
import com.styropyr0.prismal.shapes.PrismalCapsule
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle
import com.styropyr0.prismal.sources.prismalGlassLayer
import com.styropyr0.prismal.sources.rememberPrismalGlassLayer
import ir.mahozad.multiplatform.wavyslider.WaveDirection
import ir.mahozad.multiplatform.wavyslider.material3.WavySlider as WavySlider3
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// Inter — free OFL lookalike for Apple's San Francisco (which is proprietary
// and cannot be bundled). Variable font from the official Google Fonts repo
// (github.com/google/fonts, ofl/inter/Inter[opsz,wght].ttf), weights picked
// via FontVariation.
// ---------------------------------------------------------------------------

@OptIn(ExperimentalTextApi::class)
val InterFamily = FontFamily(
    Font(R.font.inter_variable, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.inter_variable, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.inter_variable, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.inter_variable, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

// ---------------------------------------------------------------------------
// Data — one unified track model: built-in demo tracks + the user's own
// audio files from MediaStore, mixed in a single list sorted by title.
// ---------------------------------------------------------------------------

data class PlayableTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Int,
    val colors: List<Color>,
    val isDemo: Boolean,
    val resId: Int = 0,
    val uri: Uri? = null,
    // v1.2 — device-file metadata (empty for demo tracks).
    val folder: String = "",
    val fileSize: Long = 0L,
    val displayName: String = "",
    val dateAdded: Long = 0L,
    // v1.3 — MediaStore album id (for the system album-art URI).
    val albumId: Long = 0L,
    // v1.3 — online tracks: remote artwork URL + stream URL (30s preview
    // or a full track from Audius/Jamendo). Empty for local tracks.
    val artworkUrl: String = "",
    val streamUrl: String = "",
    // v1.3.23 — the User-Agent googlevideo expects for this stream URL
    // (VISIONOS UA for VISIONOS-resolved YouTube URLs). Empty = APP_UA.
    val streamUserAgent: String = "",
)

val DEMO_TRACKS = listOf(
    PlayableTrack("demo:0", "Midnight Glass", "Luna Waves", "Refraction", 24_000,
        listOf(Color(0xFF4F46E5), Color(0xFF9333EA), Color(0xFF2563EB)), isDemo = true, resId = R.raw.track1),
    PlayableTrack("demo:1", "Aurora Drive", "Solar Fields", "Northern Lights", 20_000,
        listOf(Color(0xFF0D9488), Color(0xFF06B6D4), Color(0xFF2563EB)), isDemo = true, resId = R.raw.track2),
    PlayableTrack("demo:2", "Golden Hour", "Coastline", "Sunset Tapes", 22_000,
        listOf(Color(0xFFEA580C), Color(0xFFDB2777), Color(0xFF9333EA)), isDemo = true, resId = R.raw.track3),
    PlayableTrack("demo:3", "Deep Current", "Marina Blue", "Undertow", 26_000,
        listOf(Color(0xFF2563EB), Color(0xFF4F46E5), Color(0xFF000000)), isDemo = true, resId = R.raw.track4),
)

private val DEVICE_PALETTES = listOf(
    listOf(Color(0xFF0EA5E9), Color(0xFF6366F1), Color(0xFF1E1B4B)),
    listOf(Color(0xFFEC4899), Color(0xFF8B5CF6), Color(0xFF312E81)),
    listOf(Color(0xFF10B981), Color(0xFF0EA5E9), Color(0xFF0C4A6E)),
    listOf(Color(0xFFF59E0B), Color(0xFFEF4444), Color(0xFF7F1D1D)),
    listOf(Color(0xFF14B8A6), Color(0xFF84CC16), Color(0xFF1A2E05)),
    listOf(Color(0xFFA855F7), Color(0xFFEC4899), Color(0xFF500724)),
)

fun gradientFor(key: String): List<Color> =
    DEVICE_PALETTES[(key.hashCode() and Int.MAX_VALUE) % DEVICE_PALETTES.size]

enum class RepeatMode { OFF, ALL, ONE }

/** Scan the device for the user's own audio files (mp3, m4a, wav, flac, ogg). */
fun scanDeviceTracks(context: Context): List<PlayableTrack> {
    val result = mutableListOf<PlayableTrack>()
    val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    val projection = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.TITLE,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.ALBUM,
        MediaStore.Audio.Media.DURATION,
        MediaStore.Audio.Media.MIME_TYPE,
        MediaStore.Audio.Media.DISPLAY_NAME,
        MediaStore.Audio.Media.SIZE,
        MediaStore.Audio.Media.DATE_ADDED,
        MediaStore.Audio.Media.RELATIVE_PATH,
        MediaStore.Audio.Media.ALBUM_ID,
    )
    // v1.3.7 — audio/webm + audio/opus added: best-quality YouTube
    // downloads are Opus-in-WebM; without these they never show up.
    val selection = "${MediaStore.Audio.Media.MIME_TYPE} IN (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"
    val args = arrayOf(
        "audio/mpeg", "audio/mp4", "audio/x-m4a", "audio/wav",
        "audio/x-wav", "audio/flac", "audio/ogg", "audio/aac",
        "audio/webm", "audio/opus",
    )
    val sort = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
    try {
        context.contentResolver.query(collection, projection, selection, args, sort)?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val nameCol = c.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
            val sizeCol = c.getColumnIndex(MediaStore.Audio.Media.SIZE)
            val addedCol = c.getColumnIndex(MediaStore.Audio.Media.DATE_ADDED)
            val pathCol = c.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
            val albumIdCol = c.getColumnIndex(MediaStore.Audio.Media.ALBUM_ID)
            while (c.moveToNext()) {
                val dur = c.getInt(durCol)
                if (dur <= 0) continue
                val id = c.getLong(idCol)
                val title = c.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Unknown title"
                val artist = c.getString(artistCol)?.takeIf { it.isNotBlank() } ?: "Unknown artist"
                val album = c.getString(albumCol) ?: ""
                val uri = ContentUris.withAppendedId(collection, id)
                val relPath = if (pathCol >= 0) c.getString(pathCol) ?: "" else ""
                val folder = relPath.trim('/').substringAfterLast('/', "").ifBlank {
                    relPath.trim('/').substringBefore('/', "").ifBlank { "Device" }
                }
                result.add(
                    PlayableTrack(
                        id = "device:$id",
                        title = title,
                        artist = artist,
                        album = album,
                        durationMs = dur,
                        colors = gradientFor(title),
                        isDemo = false,
                        uri = uri,
                        folder = folder,
                        fileSize = if (sizeCol >= 0) c.getLong(sizeCol) else 0L,
                        displayName = if (nameCol >= 0) c.getString(nameCol) ?: "" else "",
                        dateAdded = if (addedCol >= 0) c.getLong(addedCol) else 0L,
                        albumId = if (albumIdCol >= 0) c.getLong(albumIdCol) else 0L,
                    ),
                )
            }
        }
    } catch (_: Exception) {
        // MediaStore unavailable / denied — caller keeps demo tracks only.
    }
    return result
}

// ---------------------------------------------------------------------------
// Player — real MediaPlayer playback, no ExoPlayer, no network.
// ---------------------------------------------------------------------------

class PlayerController(private val app: Application) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var player: MediaPlayer? = null
    // v1.3.17 — true only after onPrepared. togglePlayPause used to call
    // start() on a still-preparing player, which MediaPlayer answers
    // with error (-38, 0) INVALID_OPERATION and then never plays.
    private var playerPrepared = false
    // v1.3.18 — ExoPlayer for ONLINE playback (see playOnlineTrack).
    private var exoPlayer: ExoPlayer? = null
    private var exoCache: SimpleCache? = null
    private val _isBuffering = MutableStateFlow(false)
    val isBuffering: StateFlow<Boolean> = _isBuffering.asStateFlow()

    // v1.2 — small persisted prefs (likes, recents, rename overrides, EQ,
    // speed, capsule toggle). SharedPreferences, not DataStore: simple,
    // synchronous, no extra dependency.
    private val prefs: SharedPreferences =
        app.getSharedPreferences("glass_music_prefs", Context.MODE_PRIVATE)

    private val _tracks = MutableStateFlow(DEMO_TRACKS)
    val tracks: StateFlow<List<PlayableTrack>> = _tracks.asStateFlow()
    private val _currentIndex = MutableStateFlow(0)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()
    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()
    private val _progressMs = MutableStateFlow(0)
    val progressMs: StateFlow<Int> = _progressMs.asStateFlow()
    private val _durationMs = MutableStateFlow(DEMO_TRACKS[0].durationMs)
    val durationMs: StateFlow<Int> = _durationMs.asStateFlow()
    private val _volume = MutableStateFlow(0.7f)
    val volume: StateFlow<Float> = _volume.asStateFlow()
    private val _shuffle = MutableStateFlow(false)
    val shuffle: StateFlow<Boolean> = _shuffle.asStateFlow()
    private val _repeat = MutableStateFlow(RepeatMode.OFF)
    val repeat: StateFlow<RepeatMode> = _repeat.asStateFlow()
    private val _liked = MutableStateFlow(prefs.getStringSet("liked", emptySet()) ?: emptySet())
    val liked: StateFlow<Set<String>> = _liked.asStateFlow()

    // v1.2 — play queue (Up Next): ordered track ids + position in it.
    private val _queue = MutableStateFlow(DEMO_TRACKS.map { it.id })
    val queue: StateFlow<List<String>> = _queue.asStateFlow()
    private val _queuePos = MutableStateFlow(0)
    val queuePos: StateFlow<Int> = _queuePos.asStateFlow()

    // v1.2 — recently played track ids, most recent first (max 20).
    private val _recent = MutableStateFlow(
        prefs.getString("recent", "")?.split('\n')?.filter { it.isNotBlank() } ?: emptyList(),
    )
    val recent: StateFlow<List<String>> = _recent.asStateFlow()

    // v1.2 — rename overrides: track id -> display title (persisted).
    private val _renames = MutableStateFlow(
        (prefs.getStringSet("renames", emptySet()) ?: emptySet())
            .mapNotNull { it.split('\u0001', limit = 2).takeIf { p -> p.size == 2 }?.let { p -> p[0] to p[1] } }
            .toMap(),
    )
    val renames: StateFlow<Map<String, String>> = _renames.asStateFlow()

    // v1.3 — online preview / full-track playback (Deezer / iTunes
    // previews, Audius / Jamendo full tracks). A preview replaces the
    // library track in the UI while it plays, but never enters the queue
    // or the library list.
    private val _previewTrack = MutableStateFlow<PlayableTrack?>(null)
    val previewTrack: StateFlow<PlayableTrack?> = _previewTrack.asStateFlow()

    /** Whatever is actually playing: the preview, or the library track. */
    val displayTrack: StateFlow<PlayableTrack?> = combine(
        _previewTrack, _tracks, _currentIndex,
    ) { preview, tracks, idx -> preview ?: tracks.getOrNull(idx) }
        .stateIn(scope, SharingStarted.Eagerly, null)

    // v1.3 — search history (persisted, max 10, most recent first).
    private val _searchHistory = MutableStateFlow(
        prefs.getString("search_history", "")?.split('\n')?.filter { it.isNotBlank() }
            ?: emptyList(),
    )
    val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()

    // v1.3.6 — Jamendo client_id: the developer's own free key, baked in
    // as the default so users type NOTHING (his order). A saved pref
    // overrides it; the Settings field is gone. Spotify keys and the
    // YouTube API key were REMOVED in v1.3.2 — no API-key fields
    // anywhere in the app anymore.
    // The client_id is a public app identifier by design (Jamendo: "send
    // with each API request") — it is NOT the Client Secret, which must
    // never be embedded or shared.
    private val DEFAULT_JAMENDO_CLIENT_ID = "d8cdfe80"
    private val _jamendoClientId = MutableStateFlow(
        prefs.getString("jamendo_client_id", DEFAULT_JAMENDO_CLIENT_ID) ?: DEFAULT_JAMENDO_CLIENT_ID
    )
    val jamendoClientId: StateFlow<String> = _jamendoClientId.asStateFlow()

    // v1.3 — bumped whenever YouTube-imported entries change, so the
    // Library recomposes its playlist counts and drill-in lists.
    private val _onlineVersion = MutableStateFlow(0)
    val onlineVersion: StateFlow<Int> = _onlineVersion.asStateFlow()

    // v1.2 — demo tracks the user deleted (session only: the WAVs are
    // baked into the APK, so "delete" just hides them from the list).
    private val hiddenDemoIds = mutableSetOf<String>()

    // v1.2 — sleep timer: remaining ms (null = off) + end-of-track flag.
    private val _sleepRemainingMs = MutableStateFlow<Long?>(null)
    val sleepRemainingMs: StateFlow<Long?> = _sleepRemainingMs.asStateFlow()
    private val _sleepEndOfTrack = MutableStateFlow(false)
    val sleepEndOfTrack: StateFlow<Boolean> = _sleepEndOfTrack.asStateFlow()
    private var sleepJob: Job? = null

    // v1.2 — playback speed (persisted, applied via PlaybackParams).
    private val _speed = MutableStateFlow(prefs.getFloat("speed", 1f).coerceIn(0.5f, 2f))
    val speed: StateFlow<Float> = _speed.asStateFlow()

    // v1.2 — equalizer (on the MediaPlayer audio session) + bass boost.
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private val _eqSupported = MutableStateFlow(true)
    val eqSupported: StateFlow<Boolean> = _eqSupported.asStateFlow()
    private val _eqPresets = MutableStateFlow<List<String>>(emptyList())
    val eqPresets: StateFlow<List<String>> = _eqPresets.asStateFlow()
    private val _eqPreset = MutableStateFlow(prefs.getString("eq_preset", "Normal") ?: "Normal")
    val eqPreset: StateFlow<String> = _eqPreset.asStateFlow()
    private val _eqBandLevels = MutableStateFlow<List<Short>>(emptyList())
    val eqBandLevels: StateFlow<List<Short>> = _eqBandLevels.asStateFlow()
    private val _eqBandRange = MutableStateFlow(-1500..1500)
    val eqBandRange: StateFlow<IntRange> = _eqBandRange.asStateFlow()
    // v1.2.2 — centre frequency of each band (Hz), for the EQ labels.
    private val _eqCenterFreqs = MutableStateFlow<List<Int>>(emptyList())
    val eqCenterFreqs: StateFlow<List<Int>> = _eqCenterFreqs.asStateFlow()
    private val _bassBoostOn = MutableStateFlow(prefs.getBoolean("bass_boost", false))
    val bassBoostOn: StateFlow<Boolean> = _bassBoostOn.asStateFlow()

    // v1.2.2 — Virtualizer + LoudnessEnhancer (same audio session as the EQ).
    private var virtualizer: Virtualizer? = null
    private var loudness: LoudnessEnhancer? = null
    private val _virtualizerOn = MutableStateFlow(prefs.getBoolean("virtualizer", false))
    val virtualizerOn: StateFlow<Boolean> = _virtualizerOn.asStateFlow()
    private val _virtualizerSupported = MutableStateFlow(true)
    val virtualizerSupported: StateFlow<Boolean> = _virtualizerSupported.asStateFlow()
    private val _loudnessOn = MutableStateFlow(prefs.getBoolean("loudness", false))
    val loudnessOn: StateFlow<Boolean> = _loudnessOn.asStateFlow()
    private val _loudnessSupported = MutableStateFlow(true)
    val loudnessSupported: StateFlow<Boolean> = _loudnessSupported.asStateFlow()

    // v1.2.2 — play counts for Most played / Top artists (persisted).
    private val _playCounts = MutableStateFlow(
        (prefs.getStringSet("play_counts", emptySet()) ?: emptySet())
            .mapNotNull { it.split('\u0001', limit = 2).takeIf { p -> p.size == 2 }?.let { p -> p[0] to (p[1].toIntOrNull() ?: 0) } }
            .toMap(),
    )
    val playCounts: StateFlow<Map<String, Int>> = _playCounts.asStateFlow()

    // v1.2.2 — notification-permission prompt flag lives on the controller
    // (not the Activity) so a rotation does not re-ask while music plays.
    var notificationPermissionAsked = false

    // v1.2 — in-app top glass capsule toggle (persisted, default ON).
    private val _capsuleEnabled = MutableStateFlow(prefs.getBoolean("capsule_enabled", true))
    val capsuleEnabled: StateFlow<Boolean> = _capsuleEnabled.asStateFlow()
    fun setCapsuleEnabled(on: Boolean) {
        _capsuleEnabled.value = on
        prefs.edit().putBoolean("capsule_enabled", on).apply()
    }

    // v1.2 — dark mode toggle (persisted, default ON = the v1.0–v1.1 look).
    private val _darkMode = MutableStateFlow(prefs.getBoolean("dark_mode", true))
    val darkMode: StateFlow<Boolean> = _darkMode.asStateFlow()
    fun setDarkMode(on: Boolean) {
        _darkMode.value = on
        prefs.edit().putBoolean("dark_mode", on).apply()
    }

    // v1.2 — custom playlists. Persisted in SharedPreferences as one entry
    // per playlist: "id\u0001name\u0001trackId,trackId,…". A playlist only
    // REFERENCES tracks — adding never moves or deletes a song.
    data class Playlist(val id: String, val name: String, val trackIds: List<String>)

    private fun loadPlaylists(): List<Playlist> =
        (prefs.getStringSet("playlists", emptySet()) ?: emptySet()).mapNotNull { entry ->
            val parts = entry.split('\u0001', limit = 3)
            if (parts.size < 2) null
            else Playlist(
                id = parts[0],
                name = parts[1],
                trackIds = if (parts.size > 2 && parts[2].isNotBlank()) parts[2].split(',') else emptyList(),
            )
        }.sortedBy { it.name.lowercase() }

    private fun savePlaylists(list: List<Playlist>) {
        prefs.edit().putStringSet(
            "playlists",
            list.map { "${it.id}\u0001${it.name}\u0001${it.trackIds.joinToString(",")}" }.toSet(),
        ).apply()
    }

    private val _playlists = MutableStateFlow(loadPlaylists())
    val playlists: StateFlow<List<Playlist>> = _playlists.asStateFlow()

    /** Create a playlist, returns its id. */
    fun createPlaylist(name: String): String {
        val id = "pl:${System.currentTimeMillis()}"
        val updated = _playlists.value + Playlist(id, name.trim().ifBlank { "Playlist" }, emptyList())
        _playlists.value = updated.sortedBy { it.name.lowercase() }
        savePlaylists(_playlists.value)
        return id
    }

    fun renamePlaylist(id: String, name: String) {
        _playlists.value = _playlists.value.map {
            if (it.id == id) it.copy(name = name.trim().ifBlank { it.name }) else it
        }.sortedBy { it.name.lowercase() }
        savePlaylists(_playlists.value)
    }

    fun deletePlaylist(id: String) {
        _playlists.value = _playlists.value.filter { it.id != id }
        savePlaylists(_playlists.value)
    }

    /** Add tracks to a playlist (no duplicates, order kept). */
    fun addToPlaylist(playlistId: String, trackIds: List<String>) {
        _playlists.value = _playlists.value.map {
            if (it.id == playlistId) {
                it.copy(trackIds = (it.trackIds + trackIds.filter { id -> id !in it.trackIds }))
            } else it
        }
        savePlaylists(_playlists.value)
    }

    /** Remove ONE track from a playlist — the song stays in the Library. */
    fun removeFromPlaylist(playlistId: String, trackId: String) {
        _playlists.value = _playlists.value.map {
            if (it.id == playlistId) it.copy(trackIds = it.trackIds - trackId) else it
        }
        savePlaylists(_playlists.value)
    }

    /** Play a whole playlist from its first song. */
    fun playPlaylist(playlistId: String) {
        val pl = _playlists.value.firstOrNull { it.id == playlistId } ?: return
        val ids = pl.trackIds.filter { id -> _tracks.value.any { it.id == id } }
        if (ids.isEmpty()) return
        _queue.value = ids
        _queuePos.value = 0
        val track = _tracks.value.first { it.id == ids[0] }
        loadTrack(track, autoplay = true)
    }

    /** Play a playlist starting at one of its songs. */
    fun playPlaylistAt(playlistId: String, trackId: String) {
        val pl = _playlists.value.firstOrNull { it.id == playlistId } ?: return
        val ids = pl.trackIds.filter { id -> _tracks.value.any { it.id == id } }
        val pos = ids.indexOf(trackId)
        if (pos < 0) return
        _queue.value = ids
        _queuePos.value = pos
        val track = _tracks.value.first { it.id == trackId }
        loadTrack(track, autoplay = true)
    }

    /** v1.2.2 — build an M3U playlist file (EXTINF + content URIs).
     * Demo tracks have no file to export and are skipped. Null when
     * nothing is exportable. */
    fun buildM3u(playlistId: String): String? {
        val pl = _playlists.value.firstOrNull { it.id == playlistId } ?: return null
        val byId = _tracks.value.associateBy { it.id }
        val out = StringBuilder("#EXTM3U\n")
        var count = 0
        for (id in pl.trackIds) {
            val t = byId[id] ?: continue
            val uri = t.uri ?: continue
            out.append("#EXTINF:${t.durationMs / 1000},${displayTitle(t)} - ${t.artist}\n")
            out.append(uri.toString()).append('\n')
            count++
        }
        return if (count == 0) null else out.toString()
    }

    // v1.2.2 — nullable: the list CAN be empty (user deleted all demos and
    // has no device tracks). The old non-null getter crashed the app then.
    val currentTrack: PlayableTrack? get() = _tracks.value.getOrNull(_currentIndex.value)

    /** Display title: user rename wins, otherwise the MediaStore title. */
    fun displayTitle(track: PlayableTrack): String = _renames.value[track.id] ?: track.title

    /** Queue as tracks, in play order (ids that no longer exist are dropped). */
    fun queueTracks(): List<PlayableTrack> {
        val byId = _tracks.value.associateBy { it.id }
        return _queue.value.mapNotNull { byId[it] }
    }

    init {
        scope.launch {
            while (true) {
                delay(250)
                player?.let {
                    try {
                        if (it.isPlaying) _progressMs.value = it.currentPosition
                    } catch (_: Exception) {
                    }
                }
                exoPlayer?.let {
                    try {
                        if (it.isPlaying) _progressMs.value = it.currentPosition.toInt()
                    } catch (_: Exception) {
                    }
                }
            }
        }
    }

    /** Merge scanned device tracks into the unified list, keeping the selection. */
    fun setDeviceTracks(device: List<PlayableTrack>) {
        val currentId = _tracks.value.getOrNull(_currentIndex.value)?.id
        val merged = (DEMO_TRACKS.filter { it.id !in hiddenDemoIds } + device)
            .sortedBy { displayTitle(it).lowercase() }
        _tracks.value = merged
        _currentIndex.value = merged.indexOfFirst { it.id == currentId }.takeIf { it >= 0 } ?: 0
        _queue.value = _queue.value.filter { qid -> merged.any { it.id == qid } }
            .ifEmpty { merged.map { it.id } }
        _queuePos.value = _queue.value.indexOf(currentId).takeIf { it >= 0 } ?: 0
        _recent.value = _recent.value.filter { rid -> merged.any { it.id == rid } }
    }

    /** Core loader: play this exact track, keeping queue + index in sync. */
    private fun loadTrack(track: PlayableTrack, autoplay: Boolean) {
        releaseAudioEffects()
        player?.release()
        player = null
        // v1.3.18 — a library track replaces any online preview: stop
        // the ExoPlayer too, or the YouTube audio keeps playing over it.
        releaseExo()
        // v1.3 — a library track replaces any online preview.
        _previewTrack.value = null
        _currentIndex.value = _tracks.value.indexOfFirst { it.id == track.id }
            .takeIf { it >= 0 } ?: _currentIndex.value
        _queuePos.value = _queue.value.indexOf(track.id).takeIf { it >= 0 } ?: _queuePos.value
        _durationMs.value = track.durationMs
        _progressMs.value = 0
        pushRecent(track.id)
        incrementPlayCount(track.id)
        if (track.isDemo) {
            val mp = MediaPlayer.create(app.applicationContext, track.resId)
            if (mp == null) {
                _isPlaying.value = false
                return
            }
            player = mp
            playerPrepared = true // MediaPlayer.create returns prepared
            mp.setVolume(_volume.value, _volume.value)
            _durationMs.value = if (mp.duration > 0) mp.duration else track.durationMs
            mp.setOnCompletionListener { onTrackFinished() }
            attachAudioEffects(mp.audioSessionId)
            applySpeed()
            if (autoplay) {
                mp.start()
                _isPlaying.value = true
            }
        } else {
            val mp = MediaPlayer()
            playerPrepared = false
            try {
                mp.setDataSource(app.applicationContext, track.uri!!)
            } catch (_: Exception) {
                // v1.2.2 — the old code returned here WITHOUT releasing the
                // just-created player: a MediaPlayer leak on every bad file.
                try { mp.release() } catch (_: Exception) { }
                _isPlaying.value = false
                return
            }
            mp.setVolume(_volume.value, _volume.value)
            mp.setOnCompletionListener { onTrackFinished() }
            mp.setOnErrorListener { _, _, _ ->
                _isPlaying.value = false
                playerPrepared = false
                true
            }
            mp.setOnPreparedListener {
                playerPrepared = true
                _durationMs.value = if (mp.duration > 0) mp.duration else track.durationMs
                attachAudioEffects(mp.audioSessionId)
                applySpeed()
                if (autoplay) {
                    try {
                        mp.start()
                        _isPlaying.value = true
                    } catch (_: Exception) {
                        _isPlaying.value = false
                    }
                }
            }
            player = mp
            try {
                mp.prepareAsync()
            } catch (_: Exception) {
                // v1.2.2 — prepare failed: release instead of keeping a
                // half-built player that the next load would have to clean up.
                try { mp.release() } catch (_: Exception) { }
                player = null
                _isPlaying.value = false
            }
        }
    }

    private fun load(index: Int, autoplay: Boolean) {
        _tracks.value.getOrNull(index)?.let { loadTrack(it, autoplay) }
    }

    private fun onTrackFinished() {
        if (_sleepEndOfTrack.value) {
            // Sleep timer: stop at the end of this track.
            _sleepEndOfTrack.value = false
            _sleepRemainingMs.value = null
            _isPlaying.value = false
            _progressMs.value = _durationMs.value
            return
        }
        when (_repeat.value) {
            RepeatMode.ONE -> {
                // v1.2.2 — the old code set isPlaying=true even when there
                // was no player at all (e.g. load failed): the UI claimed
                // to play while silent.
                if (player == null) {
                    _isPlaying.value = false
                } else {
                    try {
                        player?.seekTo(0)
                        player?.start()
                        _progressMs.value = 0
                        _isPlaying.value = true
                    } catch (_: Exception) {
                        _isPlaying.value = false
                    }
                }
            }
            else -> {
                val size = _queue.value.size
                val last = _queuePos.value >= size - 1
                if (last && _repeat.value == RepeatMode.OFF && !_shuffle.value) {
                    _isPlaying.value = false
                    _progressMs.value = _durationMs.value
                } else {
                    next(autoplay = true)
                }
            }
        }
    }

    fun togglePlayPause() {
        // v1.3.18 — an online preview plays through ExoPlayer: tapping
        // ▶ while it buffers is harmless (ExoPlayer just sets
        // playWhenReady) — no -38 death the way MediaPlayer had it.
        if (_previewTrack.value != null) {
            exoPlayer?.let { exo ->
                if (exo.isPlaying) exo.pause() else exo.play()
            }
            return
        }
        val mp = player
        // v1.3.17 — a tap on ▶ while prepareAsync is still running used
        // to call start() in the Preparing state: error (-38, 0) and the
        // player never recovers. The track auto-starts in onPrepared,
        // so an early tap is simply ignored.
        if (mp != null && !playerPrepared) return
        if (mp == null) {
            // v1.3 — reload the paused online preview, if one is showing.
            _previewTrack.value?.let { playOnlineTrack(it); return }
            load(_currentIndex.value, autoplay = true)
            return
        }
        try {
            if (mp.isPlaying) {
                mp.pause()
                _progressMs.value = mp.currentPosition
                _isPlaying.value = false
            } else {
                applySpeed()
                mp.start()
                _isPlaying.value = true
            }
        } catch (_: Exception) {
            _isPlaying.value = false
        }
    }

    fun next(autoplay: Boolean = true) {
        // v1.3 — an online preview is standalone: Next does nothing for it.
        if (_previewTrack.value != null) return
        val size = _queue.value.size
        if (size == 0) return
        val nextPos = if (_shuffle.value) {
            var r: Int
            do { r = (0 until size).random() } while (size > 1 && r == _queuePos.value)
            r
        } else {
            val p = _queuePos.value + 1
            if (p >= size) {
                if (_repeat.value == RepeatMode.ALL) 0 else return
            } else p
        }
        val wasPlaying = _isPlaying.value || autoplay
        playQueuePos(nextPos, autoplay = wasPlaying)
    }

    fun previous() {
        val mp = player
        val pos = try { mp?.currentPosition ?: 0 } catch (_: Exception) { 0 }
        if (mp != null && pos > 3000) {
            try { mp.seekTo(0) } catch (_: Exception) { }
            _progressMs.value = 0
            return
        }
        // v1.3 — an online preview is standalone: Previous does nothing.
        if (_previewTrack.value != null) return
        val size = _queue.value.size
        if (size == 0) return
        val prevPos = if (_queuePos.value - 1 < 0) size - 1 else _queuePos.value - 1
        playQueuePos(prevPos, autoplay = _isPlaying.value)
    }

    /** Play the track at this queue position. */
    fun playQueuePos(pos: Int, autoplay: Boolean = true) {
        val id = _queue.value.getOrNull(pos) ?: return
        val track = _tracks.value.firstOrNull { it.id == id } ?: return
        _queuePos.value = pos
        loadTrack(track, autoplay)
    }

    fun select(index: Int) {
        // Playing from the Library (re)builds the queue from the full list.
        _queue.value = _tracks.value.map { it.id }
        _queuePos.value = index
        load(index, autoplay = true)
    }

    // -- Queue (Up Next) management -----------------------------------------

    fun reorderQueue(fromPos: Int, toPos: Int) {
        val q = _queue.value.toMutableList()
        if (fromPos !in q.indices || toPos !in q.indices || fromPos == toPos) return
        val currentId = q.getOrNull(_queuePos.value)
        val item = q.removeAt(fromPos)
        q.add(toPos, item)
        _queue.value = q
        _queuePos.value = q.indexOf(currentId).takeIf { it >= 0 } ?: 0
    }

    fun removeFromQueue(pos: Int) {
        val q = _queue.value.toMutableList()
        if (pos !in q.indices) return
        val removedCurrent = pos == _queuePos.value
        q.removeAt(pos)
        if (q.isEmpty()) {
            _queue.value = emptyList()
            _queuePos.value = 0
            try { player?.pause() } catch (_: Exception) { }
            _isPlaying.value = false
            return
        }
        _queue.value = q
        if (removedCurrent) {
            val nextPos = pos.coerceAtMost(q.size - 1)
            playQueuePos(nextPos, autoplay = true)
        } else if (pos < _queuePos.value) {
            _queuePos.value -= 1
        }
    }

    fun clearQueue() {
        val currentId = _queue.value.getOrNull(_queuePos.value) ?: return
        _queue.value = listOf(currentId)
        _queuePos.value = 0
    }

    /** v1.2.2 — insert a track to play right after the current one. */
    fun playNext(trackId: String) {
        val q = _queue.value.toMutableList()
        q.remove(trackId)
        val insertAt = (_queuePos.value + 1).coerceAtMost(q.size)
        q.add(insertAt, trackId)
        _queue.value = q
    }

    /** v1.2.2 — append a track to the end of the queue (no duplicates). */
    fun addToQueue(trackId: String) {
        if (trackId !in _queue.value) _queue.value = _queue.value + trackId
    }

    // -- Play counts / Most played / Top artists (v1.2.2) --------------------

    private fun incrementPlayCount(id: String) {
        val map = _playCounts.value.toMutableMap()
        map[id] = (map[id] ?: 0) + 1
        _playCounts.value = map
        prefs.edit().putStringSet(
            "play_counts",
            map.entries.map { "${it.key}\u0001${it.value}" }.toSet(),
        ).apply()
    }

    /** Most-played tracks (played at least once), most plays first. */
    fun topTracks(limit: Int = 20): List<PlayableTrack> {
        val counts = _playCounts.value
        return _tracks.value.filter { (counts[it.id] ?: 0) > 0 }
            .sortedByDescending { counts[it.id] ?: 0 }.take(limit)
    }

    /** Top artists: (name, total plays, song count), most plays first. */
    fun topArtists(limit: Int = 10): List<Triple<String, Int, Int>> {
        val counts = _playCounts.value
        return _tracks.value.filter { !it.isDemo }
            .groupBy { it.artist }
            .map { (artist, songs) ->
                Triple(artist, songs.sumOf { counts[it.id] ?: 0 }, songs.size)
            }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .take(limit)
    }

    // -- Recently played ------------------------------------------------------

    private fun pushRecent(id: String) {
        val updated = (_recent.value - id).take(19)
        _recent.value = listOf(id) + updated
        prefs.edit().putString("recent", _recent.value.joinToString("\n")).apply()
    }

    fun clearRecent() {
        _recent.value = emptyList()
        prefs.edit().putString("recent", "").apply()
    }

    // -- Sleep timer ----------------------------------------------------------

    /** minutes = null cancels; endOfTrack stops after the current track. */
    fun setSleepTimer(minutes: Int?, endOfTrack: Boolean = false) {
        sleepJob?.cancel()
        sleepJob = null
        _sleepEndOfTrack.value = false
        if (endOfTrack) {
            _sleepEndOfTrack.value = true
            _sleepRemainingMs.value = null
            return
        }
        if (minutes == null) {
            _sleepRemainingMs.value = null
            return
        }
        val total = minutes * 60_000L
        _sleepRemainingMs.value = total
        sleepJob = scope.launch {
            var left = total
            while (left > 0) {
                delay(1_000)
                left -= 1_000
                _sleepRemainingMs.value = left
            }
            _sleepRemainingMs.value = null
            try { player?.pause() } catch (_: Exception) { }
            _isPlaying.value = false
        }
    }

    fun cancelSleepTimer() = setSleepTimer(null)

    // -- Playback speed -------------------------------------------------------

    fun setSpeed(speed: Float) {
        _speed.value = speed.coerceIn(0.5f, 2f)
        prefs.edit().putFloat("speed", _speed.value).apply()
        applySpeed()
    }

    private fun applySpeed() {
        // v1.3.18 — speed applies to the ExoPlayer path too.
        exoPlayer?.setPlaybackSpeed(_speed.value)
        val mp = player ?: return
        try {
            val params = mp.playbackParams ?: PlaybackParams()
            mp.playbackParams = params.setSpeed(_speed.value)
        } catch (_: Exception) {
        }
    }

    // -- Equalizer + BassBoost (on the MediaPlayer audio session) ------------

    private fun attachAudioEffects(sessionId: Int) {
        if (sessionId == 0) return
        try {
            val eq = Equalizer(0, sessionId)
            eq.enabled = true
            equalizer = eq
            _eqSupported.value = true
            val count = eq.numberOfPresets.toInt()
            val names = (0 until count).map { eq.getPresetName(it.toShort()) }
            _eqPresets.value = names
            _eqBandRange.value = eq.bandLevelRange[0].toInt()..eq.bandLevelRange[1].toInt()
            // v1.2.2 — centre frequencies, so the EQ shows "60 Hz / 230 Hz…"
            // instead of bare band numbers (and so ALL device bands show).
            _eqCenterFreqs.value = (0 until eq.numberOfBands).map { eq.getCenterFreq(it.toShort()) / 1000 }
            applyEqPreset(_eqPreset.value)
            if (_eqPreset.value == "Custom") applySavedBandLevels()
            if (_bassBoostOn.value) {
                try {
                    val bb = BassBoost(0, sessionId)
                    bb.enabled = true
                    bb.setStrength(1000)
                    bassBoost = bb
                } catch (_: Exception) {
                }
            }
            // v1.2.2 — Virtualizer + LoudnessEnhancer on the same session.
            // Each is tried separately: a device may support one and not
            // the other, and neither may break the EQ.
            if (_virtualizerOn.value) {
                try {
                    val v = Virtualizer(0, sessionId)
                    v.enabled = true
                    v.setStrength(1000)
                    virtualizer = v
                    _virtualizerSupported.value = true
                } catch (_: Exception) {
                    _virtualizerSupported.value = false
                }
            }
            if (_loudnessOn.value) {
                try {
                    val l = LoudnessEnhancer(sessionId)
                    l.enabled = true
                    l.setTargetGain(800)
                    loudness = l
                    _loudnessSupported.value = true
                } catch (_: Exception) {
                    _loudnessSupported.value = false
                }
            }
        } catch (_: Exception) {
            // This device has no audio-effects support for this session.
            _eqSupported.value = false
            equalizer = null
        }
    }

    // v1.2.2 — custom band levels, persisted. The old code set preset
    // "Custom" in setBandLevel but never saved the levels — and
    // attachAudioEffects re-applied the preset on every track change, so a
    // custom EQ was flattened to 0 on the next song. Now the levels survive
    // track changes AND app restarts.
    private fun savedBandLevels(): List<Short> =
        prefs.getString("eq_bands", "")?.split(',')?.mapNotNull { it.toShortOrNull() } ?: emptyList()

    private fun saveBandLevels(levels: List<Short>) {
        prefs.edit().putString("eq_bands", levels.joinToString(",")).apply()
    }

    private fun applyEqPreset(name: String) {
        val eq = equalizer ?: return
        try {
            val idx = _eqPresets.value.indexOf(name)
            if (idx >= 0) {
                eq.usePreset(idx.toShort())
                _eqBandLevels.value = (0 until eq.numberOfBands).map { eq.getBandLevel(it.toShort()) }
                saveBandLevels(_eqBandLevels.value)
            } else if (name != "Custom") {
                for (b in 0 until eq.numberOfBands) eq.setBandLevel(b.toShort(), 0)
                _eqBandLevels.value = (0 until eq.numberOfBands).map { eq.getBandLevel(it.toShort()) }
                saveBandLevels(_eqBandLevels.value)
            }
            // "Custom": levels are re-applied by the caller
            // (attachAudioEffects) from the saved band levels — never
            // flattened here.
        } catch (_: Exception) {
        }
    }

    /** Re-apply saved custom band levels to a freshly attached equalizer. */
    private fun applySavedBandLevels() {
        val eq = equalizer ?: return
        val saved = savedBandLevels()
        if (saved.isEmpty()) return
        try {
            saved.forEachIndexed { b, level ->
                if (b < eq.numberOfBands) eq.setBandLevel(b.toShort(), level)
            }
            _eqBandLevels.value = (0 until eq.numberOfBands).map { eq.getBandLevel(it.toShort()) }
        } catch (_: Exception) {
        }
    }

    fun setEqPreset(name: String) {
        _eqPreset.value = name
        prefs.edit().putString("eq_preset", name).apply()
        applyEqPreset(name)
    }

    fun setBandLevel(band: Int, level: Short) {
        val eq = equalizer ?: return
        try {
            eq.setBandLevel(band.toShort(), level)
            _eqBandLevels.value = (0 until eq.numberOfBands).map { eq.getBandLevel(it.toShort()) }
            _eqPreset.value = "Custom"
            prefs.edit().putString("eq_preset", "Custom").apply()
            saveBandLevels(_eqBandLevels.value)
        } catch (_: Exception) {
        }
    }

    fun setBassBoost(on: Boolean) {
        _bassBoostOn.value = on
        prefs.edit().putBoolean("bass_boost", on).apply()
        val sessionId = try { player?.audioSessionId ?: 0 } catch (_: Exception) { 0 }
        try {
            if (on && sessionId != 0) {
                val bb = BassBoost(0, sessionId)
                bb.enabled = true
                bb.setStrength(1000)
                bassBoost = bb
            } else {
                bassBoost?.enabled = false
                bassBoost?.release()
                bassBoost = null
            }
        } catch (_: Exception) {
        }
    }

    /** v1.2.2 — Virtualizer toggle (3D surround, same session as the EQ). */
    fun setVirtualizer(on: Boolean) {
        _virtualizerOn.value = on
        prefs.edit().putBoolean("virtualizer", on).apply()
        val sessionId = try { player?.audioSessionId ?: 0 } catch (_: Exception) { 0 }
        try {
            if (on && sessionId != 0) {
                val v = Virtualizer(0, sessionId)
                v.enabled = true
                v.setStrength(1000)
                virtualizer = v
                _virtualizerSupported.value = true
            } else {
                virtualizer?.enabled = false
                virtualizer?.release()
                virtualizer = null
            }
        } catch (_: Exception) {
            _virtualizerSupported.value = false
        }
    }

    /** v1.2.2 — Loudness enhancer toggle (+8 dB target gain). */
    fun setLoudness(on: Boolean) {
        _loudnessOn.value = on
        prefs.edit().putBoolean("loudness", on).apply()
        val sessionId = try { player?.audioSessionId ?: 0 } catch (_: Exception) { 0 }
        try {
            if (on && sessionId != 0) {
                val l = LoudnessEnhancer(sessionId)
                l.enabled = true
                l.setTargetGain(800)
                loudness = l
                _loudnessSupported.value = true
            } else {
                loudness?.enabled = false
                loudness?.release()
                loudness = null
            }
        } catch (_: Exception) {
            _loudnessSupported.value = false
        }
    }

    private fun releaseAudioEffects() {
        try { equalizer?.release() } catch (_: Exception) { }
        try { bassBoost?.release() } catch (_: Exception) { }
        try { virtualizer?.release() } catch (_: Exception) { }
        try { loudness?.release() } catch (_: Exception) { }
        equalizer = null
        bassBoost = null
        virtualizer = null
        loudness = null
        _eqBandLevels.value = emptyList()
        _eqCenterFreqs.value = emptyList()
    }

    // -- Delete / rename (Library multi-select) ------------------------------

    /** Remove tracks from the library list + queue + likes + recents.
     * v1.2.2 — the old version never updated _currentIndex after the
     * removal (it kept pointing at the old position, so the UI showed the
     * WRONG track), never released the player when the current track was
     * deleted with nothing left to play (toggle would have resumed a
     * deleted file), and the UI crashed when the list became empty. */
    fun removeTracksFromLibrary(ids: List<String>) {
        if (ids.isEmpty()) return
        val currentIdBefore = _tracks.value.getOrNull(_currentIndex.value)?.id
        val wasCurrent = currentIdBefore in ids
        val posBefore = _queuePos.value
        val remaining = _tracks.value.filter { it.id !in ids }
        hiddenDemoIds += ids.filter { it.startsWith("demo:") }
        _tracks.value = remaining
        _queue.value = (_queue.value - ids.toSet()).let { q ->
            if (q.isEmpty()) remaining.map { it.id } else q
        }
        _liked.value = _liked.value - ids.toSet()
        prefs.edit().putStringSet("liked", _liked.value).apply()
        _recent.value = _recent.value - ids.toSet()
        if (remaining.isEmpty()) {
            // Nothing left to play: stop everything, release the player.
            releaseAudioEffects()
            try { player?.release() } catch (_: Exception) { }
            player = null
            _currentIndex.value = 0
            _queuePos.value = 0
            _isPlaying.value = false
            _progressMs.value = 0
            _durationMs.value = 0
            return
        }
        if (wasCurrent) {
            // Play the track that slid into the deleted one's queue slot.
            val nextPos = posBefore.coerceAtMost(_queue.value.size - 1)
            val nextId = _queue.value.getOrNull(nextPos)
            val nextTrack = remaining.firstOrNull { it.id == nextId }
            if (nextTrack != null) {
                _queuePos.value = nextPos
                _currentIndex.value = remaining.indexOfFirst { it.id == nextId }
                loadTrack(nextTrack, autoplay = _isPlaying.value)
            } else {
                releaseAudioEffects()
                try { player?.release() } catch (_: Exception) { }
                player = null
                _currentIndex.value = 0
                _queuePos.value = 0
                _isPlaying.value = false
            }
        } else {
            // The current track survived: point the index/position at it.
            _currentIndex.value = remaining.indexOfFirst { it.id == currentIdBefore }
                .takeIf { it >= 0 } ?: 0
            _queuePos.value = _queue.value.indexOf(currentIdBefore)
                .takeIf { it >= 0 } ?: 0
        }
    }

    /** Demo-track rename: display name only, persisted. */
    fun renameTrack(id: String, newTitle: String) {
        val map = _renames.value.toMutableMap()
        map[id] = newTitle
        _renames.value = map
        saveRenames(map)
    }

    private fun saveRenames(map: Map<String, String>) {
        prefs.edit().putStringSet(
            "renames",
            map.entries.map { "${it.key}\u0001${it.value}" }.toSet(),
        ).apply()
    }

    /** Device file rename via MediaStore DISPLAY_NAME.
     * Returns null on success, or an IntentSender the user must confirm
     * (RecoverableSecurityException) — call [confirmRename] afterwards. */
    fun tryRenameDeviceTrack(track: PlayableTrack, newFileName: String): IntentSender? {
        val uri = track.uri ?: return null
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, newFileName)
            }
            app.contentResolver.update(uri, values, null, null)
            // Show the new name in the list too.
            renameTrack(track.id, newFileName.substringBeforeLast('.'))
            null
        } catch (e: android.app.RecoverableSecurityException) {
            e.userAction.actionIntent.intentSender
        } catch (_: Exception) {
            null
        }
    }

    /** Retry a device rename after the user confirmed the system dialog. */
    fun confirmRename(track: PlayableTrack, newFileName: String) {
        try {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, newFileName)
            }
            app.contentResolver.update(track.uri!!, values, null, null)
            renameTrack(track.id, newFileName.substringBeforeLast('.'))
        } catch (_: Exception) {
        }
    }

    // -- Tag editor (v1.2.2): edit a device track's title / artist / album
    // in MediaStore. Same confirm flow as rename (RecoverableSecurity-
    // Exception) — the app never touches files it doesn't own silently.

    /** Returns null on success, or an IntentSender the user must confirm. */
    fun tryUpdateTrackTags(track: PlayableTrack, title: String, artist: String, album: String): IntentSender? {
        val uri = track.uri ?: return null
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.TITLE, title)
                put(MediaStore.Audio.Media.ARTIST, artist)
                put(MediaStore.Audio.Media.ALBUM, album)
            }
            app.contentResolver.update(uri, values, null, null)
            applyTagUpdate(track, title, artist, album)
            null
        } catch (e: android.app.RecoverableSecurityException) {
            e.userAction.actionIntent.intentSender
        } catch (_: Exception) {
            null
        }
    }

    /** Retry a tag edit after the user confirmed the system dialog. */
    fun confirmUpdateTags(track: PlayableTrack, title: String, artist: String, album: String) {
        try {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.TITLE, title)
                put(MediaStore.Audio.Media.ARTIST, artist)
                put(MediaStore.Audio.Media.ALBUM, album)
            }
            app.contentResolver.update(track.uri!!, values, null, null)
            applyTagUpdate(track, title, artist, album)
        } catch (_: Exception) {
        }
    }

    private fun applyTagUpdate(track: PlayableTrack, title: String, artist: String, album: String) {
        // The new tag title wins: drop any rename override for this track.
        val map = _renames.value.toMutableMap()
        map.remove(track.id)
        _renames.value = map
        saveRenames(map)
        _tracks.value = _tracks.value.map {
            if (it.id == track.id) it.copy(title = title, artist = artist, album = album) else it
        }
    }

    // -- Open an audio file sent to the app (ACTION_VIEW / ACTION_SEND) ------

    fun playExternalUri(uri: Uri) {
        var name = uri.lastPathSegment?.substringAfterLast('/') ?: "Audio file"
        try {
            app.contentResolver.query(uri, arrayOf(MediaStore.MediaColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val col = c.getColumnIndex(MediaStore.MediaColumns.DISPLAY_NAME)
                    if (col >= 0) c.getString(col)?.takeIf { it.isNotBlank() }?.let { name = it }
                }
            }
        } catch (_: Exception) {
        }
        val track = PlayableTrack(
            id = "external:${uri}",
            title = name.substringBeforeLast('.'),
            artist = "Unknown artist",
            album = "",
            durationMs = 0,
            colors = gradientFor(name),
            isDemo = false,
            uri = uri,
        )
        val existing = _tracks.value.indexOfFirst { it.id == track.id }
        if (existing < 0) {
            _tracks.value = _tracks.value + track
            _queue.value = _queue.value + track.id
        }
        val idx = _tracks.value.indexOfFirst { it.id == track.id }
        _queuePos.value = _queue.value.indexOf(track.id)
        load(idx, autoplay = true)
    }

    fun seekTo(ms: Int) {
        try { player?.seekTo(ms) } catch (_: Exception) { }
        _progressMs.value = ms
    }

    fun setVolume(v: Float) {
        _volume.value = v
        try { player?.setVolume(v, v) } catch (_: Exception) { }
    }

    fun toggleShuffle() { _shuffle.value = !_shuffle.value }

    fun cycleRepeat() {
        _repeat.value = when (_repeat.value) {
            RepeatMode.OFF -> RepeatMode.ALL
            RepeatMode.ALL -> RepeatMode.ONE
            RepeatMode.ONE -> RepeatMode.OFF
        }
    }

    fun toggleLike(id: String) {
        _liked.value = if (id in _liked.value) _liked.value - id else _liked.value + id
        prefs.edit().putStringSet("liked", _liked.value).apply()
    }

    // -- v1.3: online playback (previews + full tracks) -----------------------

    /**
     * Plays an online track (30s preview from Deezer / iTunes, or a
     * full track from Audius/Jamendo) by streaming its URL. Standalone: it
     * does not enter the queue or the library list, and Next/Previous
     * ignore it. Pausing keeps the player so resume works; playing a
     * library track (loadTrack) clears it.
     */
    // v1.3.18 — ONLINE playback now runs on ExoPlayer (Media3), NOT
    // MediaPlayer. MediaPlayer has no buffering control, no retry on
    // stalls, and dies on state errors (-38); ExoPlayer + a disk cache
    // is what every serious YouTube app uses, and what makes a flaky
    // 2-11 KB/s connection usable: a stall pauses and resumes instead
    // of killing playback, and already-fetched audio replays from
    // cache instantly. Local library files stay on MediaPlayer.
    // The buffer is deliberately deep for his connection: playback
    // starts after 5s of audio is buffered, and waits for 10s after a
    // rebuffer. One silent retry on error, then an honest toast with
    // ExoPlayer's real error code.
    private fun exoCache(): SimpleCache {
        exoCache?.let { return it }
        val dir = File(app.cacheDir, "exo-audio-cache")
        val evictor = LeastRecentlyUsedCacheEvictor(200L * 1024 * 1024)
        return SimpleCache(dir, evictor, StandaloneDatabaseProvider(app.applicationContext))
            .also { exoCache = it }
    }

    private fun releaseExo() {
        exoPlayer?.let { try { it.release() } catch (_: Exception) { } }
        exoPlayer = null
        _isBuffering.value = false
    }

    fun playOnlineTrack(track: PlayableTrack, allowRetry: Boolean = true, fallback: Int = 0) {
        releaseAudioEffects()
        player?.release()
        player = null
        playerPrepared = false
        releaseExo()
        _previewTrack.value = track
        _durationMs.value = track.durationMs
        _progressMs.value = 0
        _isBuffering.value = true
        val dataSourceFactory = CacheDataSource.Factory()
            .setCache(exoCache())
            .setUpstreamDataSourceFactory(
                // v1.3.23 — the stream's own UA: a VISIONOS-resolved URL
                // MUST be fetched with the VISIONOS UA (googlevideo
                // checks it); everything else uses the app UA.
                DefaultHttpDataSource.Factory().setUserAgent(track.streamUserAgent.ifBlank { APP_UA }),
            )
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        val exo = ExoPlayer.Builder(app.applicationContext)
            .setLoadControl(
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(15_000, 60_000, 5_000, 10_000)
                    .build(),
            )
            .build()
        exoPlayer = exo
        exo.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                when (state) {
                    Player.STATE_BUFFERING -> _isBuffering.value = true
                    Player.STATE_READY -> {
                        _isBuffering.value = false
                        val d = exo.duration
                        if (d > 0 && d != C.TIME_UNSET) _durationMs.value = d.toInt()
                        applySpeed()
                    }
                    Player.STATE_ENDED -> {
                        _isPlaying.value = false
                        _progressMs.value = _durationMs.value
                    }
                    Player.STATE_IDLE -> _isBuffering.value = false
                }
            }
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isPlaying.value = isPlaying
            }
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                // Same equalizer as the MediaPlayer path, on ExoPlayer's
                // session (it exposes audioSessionId too).
                attachAudioEffects(audioSessionId)
            }
            override fun onPlayerError(error: PlaybackException) {
                _isPlaying.value = false
                _isBuffering.value = false
                // v1.3.19 — the error NAME alone doesn't say what
                // googlevideo answered (403? 404? 400?). Walk the cause
                // chain for the real HTTP status: it decides the fix
                // (IP problem vs bad URL vs redirect).
                val httpStatus = generateSequence(error.cause) { it.cause }
                    .filterIsInstance<HttpDataSource.InvalidResponseCodeException>()
                    .firstOrNull()?.responseCode
                val detail = if (httpStatus != null) {
                    "HTTP $httpStatus (${error.errorCodeName} ${error.errorCode})"
                } else {
                    "${error.errorCodeName} ${error.errorCode}"
                }
                fun failToast() {
                    Toast.makeText(
                        app.applicationContext,
                        "Couldn't play this stream ($detail) — try again.",
                        Toast.LENGTH_LONG,
                    ).show()
                }
                // v1.3.21/1.3.22 — fallback chain for YouTube
                // playback failures (his 403): each step tries a
                // different source, because a stale, IP-bound or
                // client-enforced URL can't be fixed by replaying
                // it. 0 = ANDROID low-bitrate (fresh URL, current
                // IP), 1 = IOS low-bitrate (different client,
                // different signature), 2 = Invidious proxy itag
                // 139, 3 = Invidious proxy itag 251 (best quality).
                // The proxy (step 2/3) is the only step that does
                // NOT fetch from googlevideo with his IP: the
                // instance fetches the audio with ITS IP and
                // re-serves it (verified live 2026-12-02 on 3
                // videos, 206 + real audio, with the app's UA).
                // Only one public instance verified working:
                // yt.chocolatemoo53.com (Piped is dead: 0/8
                // instances, same bot wall). Toast only when all
                // four fail. Privacy note: the instance sees his
                // IP + the video IDs he plays (no account).
                // v1.3.23 — BUG FIX: the chain NEVER ran in 1.3.20–1.3.22.
                // PlayableTrack ids are "online:innertube:<id>" (the
                // "online:" prefix is added by toPlayableTrack), so
                // startsWith("innertube:") was always false and every
                // 403 was a first-attempt failure — the IOS step and the
                // proxy steps never executed. contains + substringAfter
                // fix it. (The two Loading/403 cycles in his 07:49 video
                // were two separate taps, not the chain.)
                if (allowRetry && track.id.contains("innertube:") && fallback < 4) {
                    val videoId = track.id.substringAfter("innertube:")
                    val step = fallback
                    scope.launch {
                        val fresh = withContext(Dispatchers.IO) {
                            when (step) {
                                // v1.3.23 — step 0 is now VISIONOS-first
                                // (resolveInnerTubeStream tries VISIONOS,
                                // then ANDROID, then IOS) with the right
                                // UA carried through.
                                0 -> resolveInnerTubeStream(videoId, lowBitrate = true)
                                1 -> resolveInnerTubeStreamIOS(videoId, lowBitrate = true)
                                2 -> ResolvedStream("https://yt.chocolatemoo53.com/latest_version?id=$videoId&itag=139&local=true", APP_UA)
                                else -> ResolvedStream("https://yt.chocolatemoo53.com/latest_version?id=$videoId&itag=251&local=true", APP_UA)
                            }
                        }
                        if (fresh != null) {
                            playOnlineTrack(track.copy(streamUrl = fresh.url, streamUserAgent = fresh.userAgent), allowRetry = true, fallback = fallback + 1)
                        } else {
                            failToast()
                        }
                    }
                } else {
                    failToast()
                }
            }
        })
        exo.setMediaSource(
            ProgressiveMediaSource.Factory(dataSourceFactory)
                .createMediaSource(MediaItem.fromUri(track.streamUrl)),
        )
        exo.playWhenReady = true
        exo.prepare()
    }

    // -- v1.3: search history ---------------------------------------------------

    fun searchHistory(): List<String> = _searchHistory.value

    fun addSearchHistory(query: String) {
        val q = query.trim()
        if (q.isEmpty()) return
        val updated = (listOf(q) + _searchHistory.value.filter { it != q }).take(10)
        _searchHistory.value = updated
        prefs.edit().putString("search_history", updated.joinToString("\n")).apply()
    }

    fun clearSearchHistory() {
        _searchHistory.value = emptyList()
        prefs.edit().putString("search_history", "").apply()
    }

    // -- v1.3.2: per-item delete for search history ---------------------------
    // Removes exactly one saved entry (exact match); persisted the same way
    // as add/clear, so a deleted suggestion never comes back after restart.
    fun removeSearchHistory(entry: String) {
        val updated = _searchHistory.value.filter { it != entry }
        _searchHistory.value = updated
        prefs.edit().putString("search_history", updated.joinToString("\n")).apply()
    }

    // Removes every saved entry containing this keyword word (a keyword chip
    // is a word taken from one or more entries, not an entry itself).
    fun removeSearchHistoryContaining(word: String) {
        val w = word.lowercase()
        val updated = _searchHistory.value.filter { h ->
            w !in h.lowercase().split(Regex("\\s+"))
        }
        _searchHistory.value = updated
        prefs.edit().putString("search_history", updated.joinToString("\n")).apply()
    }

    // -- v1.3: Jamendo client_id (developer key baked in since v1.3.6) ------------

    fun setJamendoClientId(id: String) {
        _jamendoClientId.value = id
        prefs.edit().putString("jamendo_client_id", id).apply()
    }

    // -- v1.3.9: in-app updates (GetGo-style) --------------------------------
    // Checks GitHub Releases (takidz507/glass-music) at most once a day,
    // notifies when a new version lands, downloads the APK and opens the
    // system installer. Until the releases repo exists, the check honestly
    // reports NotSetUp — nothing is faked.
    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val updateState: StateFlow<UpdateState> = _updateState.asStateFlow()
    private val _updateDownloadProgress = MutableStateFlow<Float?>(null)
    val updateDownloadProgress: StateFlow<Float?> = _updateDownloadProgress.asStateFlow()

    fun currentVersion(): String = try {
        app.packageManager.getPackageInfo(app.packageName, 0).versionName ?: "0.0.0"
    } catch (_: Exception) {
        "0.0.0"
    }

    fun autoCheckForUpdates() {
        val last = prefs.getLong("update_last_check_ms", 0L)
        if (System.currentTimeMillis() - last < 24L * 60L * 60L * 1000L) return
        checkForUpdates(manual = false)
    }

    fun checkForUpdates(manual: Boolean) {
        if (_updateState.value == UpdateState.Checking) return
        _updateState.value = UpdateState.Checking
        scope.launch {
            prefs.edit().putLong("update_last_check_ms", System.currentTimeMillis()).apply()
            val result = fetchLatestRelease(currentVersion())
            _updateState.value = result
            if (result is UpdateState.Available && !manual) {
                val notified = prefs.getString("update_notified_version", "")
                if (notified != result.version) {
                    prefs.edit().putString("update_notified_version", result.version).apply()
                    postUpdateNotification(app, result.version)
                }
            }
        }
    }

    fun downloadUpdate() {
        val state = _updateState.value as? UpdateState.Available ?: return
        if (_updateDownloadProgress.value != null) return
        _updateDownloadProgress.value = 0f
        scope.launch {
            val file = downloadUpdateApk(app, state.downloadUrl) { done, total ->
                if (total > 0) _updateDownloadProgress.value = done.toFloat() / total.toFloat()
            }
            _updateDownloadProgress.value = null
            if (file != null) {
                installUpdateApk(app, file)
            } else {
                _updateState.value = UpdateState.Error
            }
        }
    }

    // -- v1.3.3: Spotify sign-in (OAuth PKCE, user's own account) --------------
    // The user types NOTHING — one tap, then Spotify's own login page.
    // Tokens live in a separate prefs file. TODO: move to
    // EncryptedSharedPreferences once androidx.security:security-crypto is
    // available in the Gradle cache; tokens are never logged.
    private val spotifyPrefs: SharedPreferences =
        app.getSharedPreferences("spotify_auth", Context.MODE_PRIVATE)

    private val _spotifySignedIn = MutableStateFlow(
        !spotifyPrefs.getString("refresh_token", "").isNullOrBlank(),
    )
    val spotifySignedIn: StateFlow<Boolean> = _spotifySignedIn.asStateFlow()

    private val _spotifyDisplayName = MutableStateFlow(
        spotifyPrefs.getString("display_name", "") ?: "",
    )
    val spotifyDisplayName: StateFlow<String> = _spotifyDisplayName.asStateFlow()

    private val _spotifyAuthBusy = MutableStateFlow(false)
    val spotifyAuthBusy: StateFlow<Boolean> = _spotifyAuthBusy.asStateFlow()

    private fun saveSpotifyTokens(tokens: SpotifyTokens) {
        spotifyPrefs.edit()
            .putString("access_token", tokens.accessToken)
            .putString("refresh_token", tokens.refreshToken)
            .putLong("expires_at_ms", tokens.expiresAtMs)
            .apply()
    }

    fun signOutSpotify() {
        spotifyPrefs.edit().clear().apply()
        _spotifySignedIn.value = false
        _spotifyDisplayName.value = ""
    }

    /** Opens Spotify's login page in a Custom Tab (browser fallback). The
     * user logs in there; Spotify redirects back to glassmusic://callback.
     * When the build-time SPOTIFY_CLIENT_ID is still empty, this shows
     * only "Spotify sign-in isn't set up yet." — it never asks the user
     * for an ID. */
    fun startSpotifySignIn(context: Context) {
        if (SPOTIFY_CLIENT_ID.isBlank()) {
            Toast.makeText(context, "Spotify sign-in isn't set up yet.", Toast.LENGTH_SHORT).show()
            return
        }
        val verifier = generateCodeVerifier()
        val state = generateOAuthState()
        spotifyPrefs.edit()
            .putString("code_verifier", verifier)
            .putString("oauth_state", state)
            .apply()
        val url = buildSpotifyAuthUrl(state, codeChallenge(verifier))
        try {
            CustomTabsIntent.Builder().build()
                .launchUrl(context, Uri.parse(url))
        } catch (_: Exception) {
            try {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
            } catch (_: Exception) {
                Toast.makeText(context, "Couldn't open the browser.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** Handles the glassmusic://callback redirect. Returns true when the
     * intent was a Spotify callback (handled or failed). The code exchange
     * runs in the background; the UI updates via the StateFlows. */
    fun handleSpotifyCallback(uri: Uri): Boolean {
        if (uri.scheme != "glassmusic" || uri.host != "callback") return false
        if (uri.getQueryParameter("error") != null) {
            Toast.makeText(app, "Spotify sign-in cancelled.", Toast.LENGTH_SHORT).show()
            return true
        }
        val code = uri.getQueryParameter("code")
        val state = uri.getQueryParameter("state")
        val savedState = spotifyPrefs.getString("oauth_state", null)
        val verifier = spotifyPrefs.getString("code_verifier", null)
        if (code.isNullOrBlank() || state.isNullOrBlank() || savedState == null ||
            state != savedState || verifier.isNullOrBlank()
        ) {
            Toast.makeText(app, "Spotify sign-in failed — please try again.", Toast.LENGTH_SHORT).show()
            return true
        }
        spotifyPrefs.edit().remove("oauth_state").remove("code_verifier").apply()
        _spotifyAuthBusy.value = true
        scope.launch {
            try {
                val tokens = exchangeCodeForTokens(code, verifier)
                if (tokens == null) {
                    Toast.makeText(
                        app,
                        "Couldn't finish Spotify sign-in — check your connection.",
                        Toast.LENGTH_LONG,
                    ).show()
                } else {
                    saveSpotifyTokens(tokens)
                    val name = fetchSpotifyDisplayName(tokens.accessToken) ?: ""
                    _spotifyDisplayName.value = name
                    spotifyPrefs.edit().putString("display_name", name).apply()
                    _spotifySignedIn.value = true
                    Toast.makeText(
                        app,
                        if (name.isNotBlank()) "Signed in to Spotify as $name."
                        else "Signed in to Spotify.",
                        Toast.LENGTH_SHORT,
                    ).show()
                }
            } finally {
                _spotifyAuthBusy.value = false
            }
        }
        return true
    }

    /** A valid user access token, refreshing it first when expired. Null
     * when signed out (or when the refresh fails — then the user is signed
     * out so search falls back to Deezer + iTunes). */
    suspend fun spotifyAccessToken(): String? {
        if (!_spotifySignedIn.value) return null
        val access = spotifyPrefs.getString("access_token", "") ?: ""
        val expiresAt = spotifyPrefs.getLong("expires_at_ms", 0)
        if (access.isNotBlank() && System.currentTimeMillis() < expiresAt - 60_000) return access
        val refresh = spotifyPrefs.getString("refresh_token", "") ?: ""
        if (refresh.isBlank()) {
            signOutSpotify()
            return null
        }
        val fresh = refreshSpotifyTokens(refresh) ?: run {
            signOutSpotify()
            return null
        }
        saveSpotifyTokens(fresh)
        return fresh.accessToken
    }

    // -- v1.3: YouTube-imported online entries -----------------------------------

    fun getOnlineEntries(playlistId: String): List<YtEntry> {
        val raw = prefs.getString("playlist_online_$playlistId", "") ?: ""
        if (raw.isBlank()) return emptyList()
        return raw.split('\u0002').mapNotNull { e ->
            val p = e.split('\u0001')
            if (p.size == 3) YtEntry(p[0], p[1], p[2]) else null
        }
    }

    fun addOnlineEntries(playlistId: String, entries: List<YtEntry>) {
        val merged = (getOnlineEntries(playlistId) + entries).distinctBy { it.videoId }
        prefs.edit().putString(
            "playlist_online_$playlistId",
            merged.joinToString("\u0002") { "${it.videoId}\u0001${it.title}\u0001${it.artist}" },
        ).apply()
        _onlineVersion.value += 1
    }

    fun removeOnlineEntry(playlistId: String, videoId: String) {
        val kept = getOnlineEntries(playlistId).filter { it.videoId != videoId }
        prefs.edit().putString(
            "playlist_online_$playlistId",
            kept.joinToString("\u0002") { "${it.videoId}\u0001${it.title}\u0001${it.artist}" },
        ).apply()
        _onlineVersion.value += 1
    }

    /**
     * Best-effort local match for an imported YouTube title: normalises
     * away punctuation/case, then checks title containment + artist
     * containment. Returns null when nothing matches.
     */
    fun matchLocalTrack(title: String, artist: String): PlayableTrack? {
        fun norm(s: String): String = s.lowercase()
            .replace(Regex("\\(.*?\\)|\\[.*?\\]"), " ")
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        val nt = norm(title)
        if (nt.isBlank()) return null
        val na = norm(artist)
        return _tracks.value.filter { !it.isDemo }.firstOrNull { t ->
            val lt = norm(displayTitle(t))
            val titleHit = lt == nt || lt.contains(nt) || nt.contains(lt)
            if (!titleHit) return@firstOrNull false
            if (na.isBlank()) return@firstOrNull true
            val la = norm(t.artist)
            la.contains(na) || na.contains(la) || la == "Unknown artist"
        }
    }

    /** v1.3 — re-scan the device (after a download lands in Music/). */
    fun refreshDeviceTracks(context: Context) {
        scope.launch {
            val device = withContext(Dispatchers.IO) { scanDeviceTracks(context) }
            setDeviceTracks(device)
        }
    }

    /**
     * Plays an imported YouTube entry: its 30s preview on Deezer when
     * found (v1.3.2 — Deezer needs no keys; Spotify keys were removed).
     * When nothing matches, the caller gets an honest message.
     */
    fun playOnlineEntry(entry: YtEntry, onNoPreview: (String) -> Unit) {
        scope.launch {
            val first = searchDeezer(
                "${cleanYouTubeTitle(entry.title)} ${entry.artist}",
                5,
            )?.firstOrNull()
            if (first == null) {
                onNoPreview("No 30s preview found for this song")
                return@launch
            }
            playOnlineTrack(first.toPlayableTrack())
        }
    }

    fun release() {
        sleepJob?.cancel()
        releaseAudioEffects()
        player?.release()
        player = null
        releaseExo()
        scope.cancel()
    }
}

// ---------------------------------------------------------------------------
// Activity
// ---------------------------------------------------------------------------

// v1.3 — what the home-screen widget shows (incl. the track id, so the
// widget knows which artwork to display).
private data class WidgetState(
    val title: String,
    val artist: String,
    val playing: Boolean,
    val trackId: String,
)

class MainActivity : ComponentActivity() {
    private lateinit var controller: PlayerController
    private var mediaSession: MediaSessionManager? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // v1.2.2 — keep the SAME controller across rotation: playback used
        // to stop dead when the phone rotated (new controller + release in
        // onDispose). Released only when the Activity is really finishing.
        controller = lastCustomNonConfigurationInstance as? PlayerController
            ?: PlayerController(application)
        enableEdgeToEdge()
        handleIncomingIntent(intent)
        setContent {
            DisposableEffect(controller) {
                onDispose { if (isFinishing) controller.release() }
            }
            GlassMusicApp(controller)
        }
        // v1.2 — MediaSession + media notification (the fallback player:
        // works on every phone, minSdk 26, no capsule needed) + the Android
        // 16 Live Updates capsule notification (system decides the render).
        mediaSession = MediaSessionManager(this, controller)
        // v1.3.9 — in-app updates (GetGo-style): one automatic check a
        // day; a notification when a new version is on GitHub Releases.
        controller.autoCheckForUpdates()
        // v1.2 — light theme: dark status-bar icons on the light background.
        lifecycleScope.launch {
            controller.darkMode.collect { dark ->
                WindowCompat.getInsetsController(window, window.decorView)
                    .isAppearanceLightStatusBars = !dark
            }
        }
        // v1.2.2 — keep the home-screen widget in sync (last track + state).
        // v1.3 — follows the online preview too, and sends the real album
        // art (embedded art for device tracks, artwork URL for online ones).
        lifecycleScope.launch {
            combine(controller.displayTrack, controller.isPlaying) { t, playing ->
                WidgetState(
                    t?.let { controller.displayTitle(it) } ?: "Glass Music",
                    t?.artist ?: "Tap to open",
                    playing,
                    t?.id ?: "",
                )
            }.collect { state ->
                getSharedPreferences("glass_music_prefs", MODE_PRIVATE).edit()
                    .putString("widget_title", state.title)
                    .putString("widget_artist", state.artist)
                    .putBoolean("widget_playing", state.playing)
                    .putString("widget_track_id", state.trackId)
                    .apply()
                val track = controller.displayTrack.value
                val art = if (track != null) {
                    withContext(Dispatchers.IO) {
                        if (track.artworkUrl.isNotBlank()) {
                            loadRemoteArtwork(applicationContext, track)
                        } else if (!track.isDemo) {
                            loadLocalArtwork(applicationContext, track)
                        } else {
                            null
                        }
                    }
                } else {
                    null
                }
                GlassMusicWidgetProvider.setArt(state.trackId, art)
                GlassMusicWidgetProvider.updateAll(applicationContext)
            }
        }
        // Ask for the notification permission the first time music plays.
        lifecycleScope.launch {
            controller.isPlaying.collect { playing ->
                if (playing && !controller.notificationPermissionAsked) {
                    controller.notificationPermissionAsked = true
                    if (Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(
                            this@MainActivity, Manifest.permission.POST_NOTIFICATIONS,
                        ) != PackageManager.PERMISSION_GRANTED
                    ) {
                        ActivityCompat.requestPermissions(
                            this@MainActivity,
                            arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1001,
                        )
                    }
                }
            }
        }
    }

    // v1.2.2 — retain the player controller across rotation (see onCreate).
    override fun onRetainCustomNonConfigurationInstance(): Any = controller

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    /** Notification action intents + opening / sharing an audio file +
     * the Spotify OAuth redirect (glassmusic://callback). */
    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null || !::controller.isInitialized) return
        val data = intent.data
        if (data != null && controller.handleSpotifyCallback(data)) return
        when (intent.action) {
            ACTION_TOGGLE_PLAY -> controller.togglePlayPause()
            ACTION_NEXT -> controller.next()
            ACTION_PREV -> controller.previous()
            Intent.ACTION_VIEW, Intent.ACTION_SEND -> {
                val uri = intent.data
                    ?: intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                if (uri != null) controller.playExternalUri(uri)
            }
        }
    }

    override fun onDestroy() {
        mediaSession?.release()
        super.onDestroy()
    }

    companion object {
        const val ACTION_TOGGLE_PLAY = "com.taki.glassmusic.TOGGLE_PLAY"
        const val ACTION_NEXT = "com.taki.glassmusic.NEXT"
        const val ACTION_PREV = "com.taki.glassmusic.PREV"
    }
}

// ---------------------------------------------------------------------------
// UI helpers
// ---------------------------------------------------------------------------

fun formatTime(ms: Int): String {
    val s = ms / 1000
    return "%d:%02d".format(s / 60, s % 60)
}

fun Modifier.blurIfSupported(radius: Dp): Modifier =
    if (Build.VERSION.SDK_INT >= 31) blur(radius) else this

// ---------------------------------------------------------------------------
// Prismal liquid glass wrappers (v1.1).
// Performance (OnePlus Ace 3, API 36 = full Liquid tier): ONE shared backdrop
// layer for the whole screen, moderate blurRadius 10.dp, default refraction
// recipe — no per-surface capture, no maxed-out blur.
// ---------------------------------------------------------------------------

@Composable
fun GlassBox(
    backdrop: PrismalBackdrop,
    modifier: Modifier = Modifier,
    corner: Dp = 28.dp,
    tint: Color = Color.Transparent,
    tintAlpha: Float = 0f,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    PrismalGlassSurface(
        backdrop = backdrop,
        shape = { PrismalRoundedRectangle(corner) },
        blurRadius = 10.dp,
        tint = tint,
        tintAlpha = tintAlpha,
        onClick = onClick ?: {},
        modifier = modifier,
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
fun GlassRoundButton(
    backdrop: PrismalBackdrop,
    size: Dp,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    PrismalGlassButton(
        onClick = onClick,
        backdrop = backdrop,
        modifier = Modifier.size(size),
    ) {
        Box(contentAlignment = Alignment.Center) { content() }
    }
}

@Composable
fun ArtworkThumb(track: PlayableTrack, size: Dp, iconSize: Dp, corner: Dp, modifier: Modifier = Modifier) {
    val palette = LocalGlassPalette.current
    Box(
        modifier = modifier
            .size(size)
            .background(
                Brush.linearGradient(track.colors),
                RoundedCornerShape(corner),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.MusicNote,
            contentDescription = null,
            tint = palette.text,
            modifier = Modifier.size(iconSize),
        )
    }
}

// ---------------------------------------------------------------------------
// App root — shared-element morph between Library mini bar and Now Playing.
// ---------------------------------------------------------------------------

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun GlassMusicApp(controller: PlayerController) {
    val tracks by controller.tracks.collectAsState()
    val currentIndex by controller.currentIndex.collectAsState()
    val isPlaying by controller.isPlaying.collectAsState()
    val isBuffering by controller.isBuffering.collectAsState()
    val progressMs by controller.progressMs.collectAsState()
    val durationMs by controller.durationMs.collectAsState()
    val volume by controller.volume.collectAsState()
    val shuffle by controller.shuffle.collectAsState()
    val repeat by controller.repeat.collectAsState()
    val liked by controller.liked.collectAsState()

    val libraryTrack = tracks.getOrNull(currentIndex) ?: tracks.firstOrNull()
    // v1.3 — an online preview (or full track) replaces the library track
    // in the UI while it plays.
    val previewTrack by controller.previewTrack.collectAsState()
    val track = previewTrack ?: libraryTrack
    // v1.2.2 — open on the LIBRARY tab (the user asked for it), and keep
    // the tab + overlay across rotation (rememberSaveable, not remember).
    var tab by rememberSaveable { mutableStateOf(1) } // 0 = Now Playing, 1 = Library
    var overlay by rememberSaveable { mutableStateOf(0) } // 0 = none, 1 = Queue, 2 = Settings
    // v1.3.10 — Library navigation state (tab + album/folder drill-in)
    // lives here so the Library returns to the exact page you left
    // (his video: Albums → GlassMusic → Now Playing → Library landed
    // on the Songs root instead of the GlassMusic album).
    var libraryTab by remember { mutableStateOf(LibTab.SONGS) }
    var libraryGroup by remember { mutableStateOf<Pair<LibTab, String>?>(null) }
    // v1.3.10 — mini-player close: hidden until playback starts again.
    var miniBarHidden by remember { mutableStateOf(false) }
    LaunchedEffect(isPlaying) { if (isPlaying) miniBarHidden = false }
    // v1.3.10 — system back from Now Playing goes to the Library
    // (the page you were on), instead of leaving the app.
    BackHandler(enabled = tab == 0 && overlay == 0) { tab = 1 }
    val queue by controller.queue.collectAsState()
    val queuePos by controller.queuePos.collectAsState()
    val upNextCount = (queue.size - queuePos - 1).coerceAtLeast(0)
    val darkMode by controller.darkMode.collectAsState()
    val palette = if (darkMode) DarkPalette else LightPalette
    val capsuleEnabled by controller.capsuleEnabled.collectAsState()

    // Prismal backdrop: every glass surface samples this one layer.
    val backdrop = rememberPrismalGlassLayer()

    // Animated background: the album colours bleed behind the glass
    // (lightened in the light theme so the text stays readable).
    // v1.2.2 — track can be null (empty library): fall back to a demo
    // track's colours so the background still has something to show.
    val bgTarget = themeBackgroundColors(track ?: DEMO_TRACKS[0], darkMode)
    val c1 by animateColorAsState(bgTarget[0], label = "c1")
    val c2 by animateColorAsState(bgTarget[1], label = "c2")
    val c3 by animateColorAsState(bgTarget[2], label = "c3")
    val c4 by animateColorAsState(bgTarget[3], label = "c4")

    // v1.3 — dark-mode auras: a faint glow only (track colour darkened
    // 75% + low alpha). The old full-colour 0.55/0.45 alphas are a big
    // part of why dark mode read as violet. Light theme keeps the full
    // auras. On pure black the glow is barely a hint, never a wash.
    val trackColors = (track ?: DEMO_TRACKS[0]).colors
    val aura1 = if (darkMode) darken(trackColors[1], 0.75f).copy(alpha = 0.18f)
    else c2.copy(alpha = 0.55f)
    val aura2 = if (darkMode) darken(trackColors[0], 0.75f).copy(alpha = 0.15f)
    else c1.copy(alpha = 0.45f)

    // Drifting "auras" — slow colour blobs moving behind the glass so the
    // app never feels static. Cheap layer transforms (offset), not re-blurs.
    val drift = rememberInfiniteTransition(label = "drift")
    val ax1 by drift.animateFloat(0f, 70f, infiniteRepeatable(tween(11000, easing = LinearEasing), AnimationRepeatMode.Reverse), label = "ax1")
    val ay1 by drift.animateFloat(0f, -50f, infiniteRepeatable(tween(14000, easing = LinearEasing), AnimationRepeatMode.Reverse), label = "ay1")
    val ax2 by drift.animateFloat(0f, -60f, infiniteRepeatable(tween(16000, easing = LinearEasing), AnimationRepeatMode.Reverse), label = "ax2")
    val ay2 by drift.animateFloat(0f, 40f, infiniteRepeatable(tween(12000, easing = LinearEasing), AnimationRepeatMode.Reverse), label = "ay2")

    CompositionLocalProvider(LocalGlassPalette provides palette) {
    SharedTransitionLayout {
        val artState = rememberSharedContentState(key = "artwork")
        val titleState = rememberSharedContentState(key = "title")

        Box(modifier = Modifier.fillMaxSize()) {
            // Backdrop content sampled by all Prismal glass.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .prismalGlassLayer(backdrop),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.linearGradient(listOf(c1, c2, c3, c4))),
                )
                Box(
                    modifier = Modifier
                        .size(280.dp)
                        .align(Alignment.TopEnd)
                        .offset { IntOffset(ax1.roundToInt(), ay1.roundToInt()) }
                        .blurIfSupported(90.dp)
                        .background(aura1, CircleShape),
                )
                Box(
                    modifier = Modifier
                        .size(240.dp)
                        .align(Alignment.BottomStart)
                        .offset { IntOffset(ax2.roundToInt(), ay2.roundToInt()) }
                        .blurIfSupported(90.dp)
                        .background(aura2, CircleShape),
                )
            }
            backdrop.readSamplingState()

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp),
            ) {
                // v1.2.2 — ONE header, same height in every state (no jump):
                // main tabs show the title + a full-size 48.dp glass gear;
                // Queue / Settings show a back arrow + the title instead.
                // v1.3.10 — Now Playing also gets a back arrow (his video):
                // it returns to the Library page you were on.
                // The gear NEVER appears on the Settings screen itself
                // (user's screenshot: it was there AND the title was
                // duplicated by the screen's own "← Settings" row — both
                // rows are now gone from the overlay screens).
                AnimatedContent(
                    targetState = overlay,
                    transitionSpec = {
                        fadeIn(animationSpec = tween(200)) togetherWith
                            fadeOut(animationSpec = tween(200))
                    },
                    label = "header",
                ) { ov ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp, bottom = 16.dp),
                    ) {
                        if (ov == 0) {
                            if (tab == 0) {
                                IconButton(
                                    onClick = { tab = 1 },
                                    modifier = Modifier.size(48.dp),
                                ) {
                                    Icon(
                                        Icons.Filled.ArrowBack, "Back",
                                        tint = palette.text, modifier = Modifier.size(24.dp),
                                    )
                                }
                            }
                            Text(
                                text = if (tab == 0) "Now Playing" else if (tab == 1) "Library" else "Search",
                                color = palette.text,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = InterFamily,
                                modifier = Modifier.weight(1f),
                            )
                            GlassRoundButton(backdrop, size = 48.dp, onClick = { overlay = 2 }) {
                                Icon(
                                    Icons.Filled.Settings, "Settings",
                                    tint = palette.text, modifier = Modifier.size(24.dp),
                                )
                            }
                        } else {
                            IconButton(
                                onClick = { overlay = 0 },
                                modifier = Modifier.size(48.dp),
                            ) {
                                Icon(
                                    Icons.Filled.ArrowBack, "Back",
                                    tint = palette.text, modifier = Modifier.size(24.dp),
                                )
                            }
                            Text(
                                text = if (ov == 1) "Up Next" else "Settings",
                                color = palette.text,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = InterFamily,
                                modifier = Modifier.weight(1f),
                            )
                            if (ov == 1 && upNextCount > 0) {
                                GlassChip("Clear") { controller.clearQueue() }
                            }
                        }
                    }
                }

                // v1.2 — in-app top glass capsule while a song plays.
                // Dismissible FROM THE TOP: X button, or swipe up on it.
                // The Settings toggle turns it back on.
                // v1.2.2 — track can be null (empty library): no capsule then.
                if (capsuleEnabled && isPlaying && overlay == 0 && track != null) {
                    GlassBox(
                        backdrop = backdrop,
                        corner = 22.dp,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(Unit) {
                                    detectVerticalDragGestures { _, dragAmount ->
                                        if (dragAmount < -60f) controller.setCapsuleEnabled(false)
                                    }
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .background(Brush.linearGradient(track.colors), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    Icons.Filled.MusicNote, null,
                                    tint = palette.text, modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f).padding(start = 10.dp)) {
                                Text(
                                    controller.displayTitle(track),
                                    color = palette.text,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    fontFamily = InterFamily,
                                    maxLines = 1,
                                )
                                Text(
                                    track.artist,
                                    color = palette.textSecondary,
                                    fontSize = 12.sp,
                                    fontFamily = InterFamily,
                                    maxLines = 1,
                                )
                            }
                            IconButton(onClick = { controller.togglePlayPause() }, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    if (isPlaying) "Pause" else "Play",
                                    tint = palette.text,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            IconButton(onClick = { controller.setCapsuleEnabled(false) }, modifier = Modifier.size(36.dp)) {
                                Icon(
                                    Icons.Filled.Close, "Dismiss capsule",
                                    tint = palette.textSecondary, modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                // v1.2.2 — overlays slide in/out instead of swapping
                // instantly (the instant swap read as a jump). One
                // AnimatedContent for all three states; the tab content
                // keeps its own fade inside. When the library is empty
                // there is no track to show: a calm empty state instead
                // of the old IndexOutOfBounds crash.
                AnimatedContent(
                    targetState = overlay,
                    transitionSpec = {
                        (fadeIn(animationSpec = tween(250)) +
                            slideInHorizontally(animationSpec = tween(250)) { it / 4 }) togetherWith
                            (fadeOut(animationSpec = tween(250)) +
                                slideOutHorizontally(animationSpec = tween(250)) { -it / 4 })
                    },
                    label = "overlay",
                    modifier = Modifier.weight(1f),
                ) { ov ->
                    when (ov) {
                        1 -> QueueScreen(
                            controller = controller,
                            backdrop = backdrop,
                            onBack = { overlay = 0 },
                            modifier = Modifier.fillMaxSize(),
                        )
                        2 -> SettingsScreen(
                            controller = controller,
                            backdrop = backdrop,
                            onBack = { overlay = 0 },
                            modifier = Modifier.fillMaxSize(),
                        )
                        else -> if (track == null) {
                            EmptyLibraryView(
                                onOpenSettings = { overlay = 2 },
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            AnimatedContent(
                                targetState = tab,
                                transitionSpec = {
                                    fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(300))
                                },
                                label = "tab",
                                modifier = Modifier.fillMaxSize(),
                            ) { targetTab ->
                                if (targetTab == 0) {
                                    NowPlayingScreen(
                                        controller = controller,
                                        track = track,
                                        isPlaying = isPlaying,
                                        isBuffering = isBuffering,
                                        progressMs = progressMs,
                                        durationMs = durationMs,
                                        volume = volume,
                                        shuffle = shuffle,
                                        repeat = repeat,
                                        liked = liked,
                                        // v1.3 — a preview is standalone: 1 of 1.
                                        currentIndex = if (previewTrack != null) 0 else currentIndex,
                                        totalCount = if (previewTrack != null) 1 else tracks.size,
                                        sharedTransitionScope = this@SharedTransitionLayout,
                                        animatedVisibilityScope = this,
                                        artState = artState,
                                        titleState = titleState,
                                        backdrop = backdrop,
                                        onOpenQueue = { overlay = 1 },
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else if (targetTab == 1) {
                                    LibraryScreen(
                                        controller = controller,
                                        tracks = tracks,
                                        currentIndex = currentIndex,
                                        isPlaying = isPlaying,
                                        libraryTab = libraryTab,
                                        onLibraryTabChange = { libraryTab = it },
                                        libraryGroup = libraryGroup,
                                        onLibraryGroupChange = { libraryGroup = it },
                                        miniBarHidden = miniBarHidden,
                                        onMiniBarDismiss = { miniBarHidden = true },
                                        onOpenPlayer = { tab = 0 },
                                        sharedTransitionScope = this@SharedTransitionLayout,
                                        animatedVisibilityScope = this,
                                        artState = artState,
                                        titleState = titleState,
                                        backdrop = backdrop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                } else {
                                    // v1.3.2 — Search: Deezer + iTunes +
                                    // free full tracks (Audius / Jamendo).
                                    SearchScreen(
                                        controller = controller,
                                        backdrop = backdrop,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                }
                            }
                        }
                    }
                }

                // Glass tab bar (hidden while Queue / Settings is open).
                if (overlay == 0) {
                GlassBox(
                    backdrop = backdrop,
                    corner = 28.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(6.dp),
                    ) {
                        TabButton(
                            selected = tab == 0,
                            icon = { Icon(Icons.Filled.PlayCircle, null, tint = palette.text) },
                            label = "Now Playing",
                            onClick = { tab = 0 },
                            modifier = Modifier.weight(1f),
                        )
                        TabButton(
                            selected = tab == 1,
                            icon = { Icon(Icons.Filled.LibraryMusic, null, tint = palette.text) },
                            label = "Library",
                            onClick = { tab = 1 },
                            modifier = Modifier.weight(1f),
                        )
                        TabButton(
                            selected = tab == 2,
                            icon = { Icon(Icons.Filled.Search, null, tint = palette.text) },
                            label = "Search",
                            onClick = { tab = 2 },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                }
            }
        }
    }
    }
}

@Composable
fun TabButton(
    selected: Boolean,
    icon: @Composable () -> Unit,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    // v1.2.2 — real tab semantics for screen readers (was a plain clickable).
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(
                if (selected) palette.chipBg else Color.Transparent,
                RoundedCornerShape(22.dp),
            )
            .selectable(selected = selected, role = Role.Tab, onClick = onClick)
            .padding(vertical = 10.dp),
    ) {
        icon()
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            label,
            color = palette.text,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            fontFamily = InterFamily,
        )
    }
}

/** v1.2.2 — empty library: the user deleted every track (or has no audio
 * files). The old code crashed here (tracks[currentIndex] on an empty
 * list); now a calm empty state with a way back into Settings. */
@Composable
fun EmptyLibraryView(onOpenSettings: () -> Unit, modifier: Modifier = Modifier) {
    val palette = LocalGlassPalette.current
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Filled.MusicNote, null, tint = palette.textSecondary, modifier = Modifier.size(64.dp))
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            "No music yet",
            color = palette.text,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = InterFamily,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            "Your library is empty.\nAdd audio files on your phone, or check the demo tracks in Settings.",
            color = palette.textSecondary,
            fontSize = 14.sp,
            fontFamily = InterFamily,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp),
        )
        Spacer(modifier = Modifier.height(20.dp))
        GlassChip("Open settings", onClick = onOpenSettings)
    }
}

// ---------------------------------------------------------------------------
// Now Playing — rotating vinyl art, drag-to-flip info card, wavy seek bar.
// ---------------------------------------------------------------------------

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun NowPlayingScreen(
    controller: PlayerController,
    track: PlayableTrack,
    isPlaying: Boolean,
    isBuffering: Boolean,
    progressMs: Int,
    durationMs: Int,
    volume: Float,
    shuffle: Boolean,
    repeat: RepeatMode,
    liked: Set<String>,
    currentIndex: Int,
    totalCount: Int,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    artState: SharedTransitionScope.SharedContentState,
    titleState: SharedTransitionScope.SharedContentState,
    backdrop: PrismalBackdrop,
    onOpenQueue: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var showSleepDialog by remember { mutableStateOf(false) }
    var showEqDialog by remember { mutableStateOf(false) }
    var showSpeedDialog by remember { mutableStateOf(false) }
    var showLyricsDialog by remember { mutableStateOf(false) }
    val sleepRemaining by controller.sleepRemainingMs.collectAsState()
    val sleepEndOfTrack by controller.sleepEndOfTrack.collectAsState()
    val speed by controller.speed.collectAsState()
    val palette = LocalGlassPalette.current
    var sliderPos by remember { mutableStateOf<Float?>(null) }
    val fraction = if (durationMs > 0) progressMs.toFloat() / durationMs else 0f

    // Vinyl rotation: infinite slow spin while playing; glides to a stop.
    val rotation = remember { Animatable(0f) }
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            while (true) {
                rotation.animateTo(rotation.value + 360f, animationSpec = tween(14000, easing = LinearEasing))
                rotation.snapTo(rotation.value % 360f)
            }
        } else if (rotation.value != 0f) {
            rotation.animateTo(rotation.value + 45f, animationSpec = tween(700, easing = FastOutSlowInEasing))
        }
    }
    val pulse by animateFloatAsState(
        targetValue = if (isPlaying) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 140f),
        label = "pulse",
    )

    // Drag-to-flip card (NOT tap): rotationY follows the finger 0° -> 180°,
    // release springs to the nearest side. Small drag springs back.
    val flipScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val flip = remember { Animatable(0f) }
    var flipWidthPx by remember { mutableFloatStateOf(1f) }
    LaunchedEffect(track.id) { flip.snapTo(0f) }
    val flipRotation = flip.value * 180f

    // Wavy seek bar: wave dances while playing, flattens when paused.
    val waveHeight by animateDpAsState(
        targetValue = if (isPlaying) 10.dp else 0.dp,
        animationSpec = tween(400),
        label = "waveH",
    )

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Artwork — shared-element morph + Prismal glass frame, content flips.
        with(sharedTransitionScope) {
            Box(
                // v1.3.10 — art 280 -> 200.dp: on his phone the transport
                // bar sat below the fold and needed a scroll to reach.
                // Smaller art puts play / queue / volume on screen.
                modifier = Modifier
                    .size(200.dp)
                    .sharedElement(artState, animatedVisibilityScope),
            ) {
                GlassBox(backdrop = backdrop, corner = 28.dp, modifier = Modifier.fillMaxSize()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .onSizeChanged { flipWidthPx = it.width.toFloat() }
                            .draggable(
                                state = rememberDraggableState { delta ->
                                    flipScope.launch {
                                        flip.snapTo((flip.value - delta / flipWidthPx).coerceIn(0f, 1f))
                                    }
                                },
                                orientation = Orientation.Horizontal,
                                onDragStopped = { velocity ->
                                    flipScope.launch {
                                        val target = when {
                                            velocity < -400f -> 1f
                                            velocity > 400f -> 0f
                                            flip.value > 0.5f -> 1f
                                            else -> 0f
                                        }
                                        flip.animateTo(
                                            target,
                                            animationSpec = spring(dampingRatio = 0.75f, stiffness = 350f),
                                        )
                                    }
                                },
                            )
                            .graphicsLayer {
                                rotationY = flipRotation
                                cameraDistance = 12f * density.density
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (flipRotation <= 90f) {
                            // Front — rotating vinyl disc.
                            // v1.3 — real album art on the disc when the
                            // track has any (embedded / online); gradient +
                            // note when it doesn't.
                            val discArt = rememberArtworkBitmap(track)
                            Box(
                                modifier = Modifier
                                    .size(168.dp)
                                    .graphicsLayer {
                                        rotationZ = rotation.value
                                        scaleX = pulse
                                        scaleY = pulse
                                    }
                                    .background(Brush.linearGradient(track.colors), CircleShape)
                                    .border(1.dp, palette.border, CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (track.artworkUrl.isNotBlank()) {
                                    coil.compose.AsyncImage(
                                        model = track.artworkUrl,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                                    )
                                } else if (discArt != null) {
                                    Image(
                                        bitmap = discArt.asImageBitmap(),
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(CircleShape),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.MusicNote,
                                        contentDescription = null,
                                        tint = palette.text,
                                        modifier = Modifier.size(96.dp),
                                    )
                                }
                                // Spindle hole.
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .background(Color.Black.copy(0.4f), CircleShape),
                                )
                            }
                        } else {
                            // Back — glass info card (pre-rotated so it reads correctly).
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { rotationY = 180f }
                                    .background(palette.chipBg, RoundedCornerShape(28.dp))
                                    .border(1.dp, palette.borderSoft, RoundedCornerShape(28.dp))
                                    .padding(22.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        "GLASS MUSIC",
                                        color = palette.textMuted,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = InterFamily,
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    Text(
                                        // v1.2.2 — show the renamed title,
                                        // like the Library does (was raw).
                                        controller.displayTitle(track),
                                        color = palette.text,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = InterFamily,
                                    )
                                    Text(
                                        track.artist,
                                        color = palette.textSecondary,
                                        fontSize = 15.sp,
                                        fontFamily = InterFamily,
                                    )
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Text(
                                        "Album: ${track.album}",
                                        color = palette.textSecondary,
                                        fontSize = 13.sp,
                                        fontFamily = InterFamily,
                                    )
                                    Text(
                                        "Length: ${formatTime(track.durationMs)}",
                                        color = palette.textSecondary,
                                        fontSize = 13.sp,
                                        fontFamily = InterFamily,
                                    )
                                    Text(
                                        "Track ${currentIndex + 1} / $totalCount",
                                        color = palette.textSecondary,
                                        fontSize = 13.sp,
                                        fontFamily = InterFamily,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Title + artist in a glass pill (title morphs with the mini bar).
        with(sharedTransitionScope) {
            GlassBox(backdrop = backdrop, corner = 28.dp) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                ) {
                    Text(
                        // v1.2.2 — renamed title, like the Library (was raw).
                        controller.displayTitle(track),
                        color = palette.text,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = InterFamily,
                        modifier = Modifier.sharedElement(titleState, animatedVisibilityScope),
                    )
                    Text(
                        "${track.artist} — ${track.album}",
                        color = palette.textSecondary,
                        fontSize = 14.sp,
                        fontFamily = InterFamily,
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Seek — animated wavy line (Android 13 media style).
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
            WavySlider3(
                value = sliderPos ?: fraction,
                onValueChange = { sliderPos = it },
                onValueChangeFinished = {
                    sliderPos?.let { controller.seekTo((it * durationMs).toInt()) }
                    sliderPos = null
                },
                waveLength = 18.dp,
                waveHeight = waveHeight,
                waveVelocity = (if (isPlaying) 18.dp else 0.dp) to WaveDirection.HEAD,
                waveThickness = 4.dp,
                colors = SliderDefaults.colors(
                    thumbColor = palette.text,
                    activeTrackColor = palette.text,
                    inactiveTrackColor = palette.trackInactive,
                ),
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                Text(
                    formatTime(((sliderPos ?: fraction) * durationMs).toInt()),
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    fontFamily = InterFamily,
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    formatTime(durationMs),
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    fontFamily = InterFamily,
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Shuffle / repeat / like row.
        Row(
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassRoundButton(backdrop, size = 44.dp, onClick = { controller.toggleShuffle() }) {
                Icon(
                    Icons.Filled.Shuffle, null,
                    tint = if (shuffle) palette.accent else palette.text,
                    modifier = Modifier.size(22.dp),
                )
            }
            GlassRoundButton(backdrop, size = 44.dp, onClick = { controller.cycleRepeat() }) {
                Icon(
                    when (repeat) {
                        RepeatMode.ONE -> Icons.Filled.RepeatOne
                        else -> Icons.Filled.Repeat
                    },
                    null,
                    tint = if (repeat != RepeatMode.OFF) palette.accent else palette.text,
                    modifier = Modifier.size(22.dp),
                )
            }
            GlassRoundButton(backdrop, size = 44.dp, onClick = { controller.toggleLike(track.id) }) {
                Icon(
                    if (track.id in liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                    null,
                    tint = if (track.id in liked) palette.heart else palette.text,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Controls — one liquid-glass bar: previous / big play-pause / next.
        // v1.2 FIX (user's screenshot): the play button hung below the bar
        // and its triangle sat right of centre. The bar is now a FIXED
        // height (96.dp) with a centred inner Box; every button has a fixed
        // equal size and nothing uses asymmetric padding or offsets. The play
        // button is a plain white circle (deterministic geometry — the glass
        // surface's own sizing could shift it) with its icon centred in a
        // Box; the Play triangle gets a -2.dp optical correction because the
        // Material PlayArrow glyph's bounding box is shifted right
        // (path spans x=8..19 of a 24 viewport). Pause is symmetric: no offset.
        GlassBox(
            backdrop = backdrop,
            corner = 40.dp,
            modifier = Modifier.fillMaxWidth().height(96.dp),
        ) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(28.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassRoundButton(backdrop, size = 56.dp, onClick = { controller.previous() }) {
                        Icon(Icons.Filled.SkipPrevious, "Previous", tint = palette.text, modifier = Modifier.size(30.dp))
                    }
                    // Big prominent play button — white circle, exactly centred.
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .background(Color.White, CircleShape)
                            .border(1.dp, palette.border, CircleShape)
                            .clip(CircleShape)
                            .clickable { controller.togglePlayPause() },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isBuffering) {
                            // v1.3.18 — visible buffering state, so the
                            // wait never looks frozen and nobody taps ▶
                            // twice (the old -38 was partly a UX problem).
                            CircularProgressIndicator(
                                color = Color.Black,
                                strokeWidth = 4.dp,
                                modifier = Modifier.size(34.dp),
                            )
                        } else {
                            Icon(
                                if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                if (isPlaying) "Pause" else "Play",
                                tint = Color.Black,
                                modifier = Modifier
                                    .size(38.dp)
                                    .then(if (!isPlaying) Modifier.offset(x = (-2).dp) else Modifier),
                            )
                        }
                    }
                    GlassRoundButton(backdrop, size = 56.dp, onClick = { controller.next() }) {
                        Icon(Icons.Filled.SkipNext, "Next", tint = palette.text, modifier = Modifier.size(30.dp))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // v1.2 — quick actions: queue, sleep timer, equalizer, speed, lyrics.
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            GlassRoundButton(backdrop, size = 44.dp, onClick = onOpenQueue) {
                Icon(Icons.Filled.QueueMusic, "Queue", tint = palette.text, modifier = Modifier.size(22.dp))
            }
            GlassRoundButton(backdrop, size = 44.dp, onClick = { showSleepDialog = true }) {
                Icon(
                    Icons.Filled.Timer, "Sleep timer",
                    tint = if (sleepRemaining != null || sleepEndOfTrack) palette.accent else palette.text,
                    modifier = Modifier.size(22.dp),
                )
            }
            GlassRoundButton(backdrop, size = 44.dp, onClick = { showEqDialog = true }) {
                Icon(Icons.Filled.Tune, "Equalizer", tint = palette.text, modifier = Modifier.size(22.dp))
            }
            GlassRoundButton(backdrop, size = 44.dp, onClick = { showSpeedDialog = true }) {
                Text(
                    if (speed == 1f) "1x" else "${speed}x",
                    color = palette.text,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = InterFamily,
                )
            }
            GlassRoundButton(backdrop, size = 44.dp, onClick = { showLyricsDialog = true }) {
                Icon(Icons.Filled.Lyrics, "Lyrics", tint = palette.text, modifier = Modifier.size(22.dp))
            }
        }
        if (showSleepDialog) SleepTimerDialog(controller, backdrop) { showSleepDialog = false }
        if (showEqDialog) EqualizerDialog(controller, backdrop) { showEqDialog = false }
        if (showSpeedDialog) SpeedDialog(controller, backdrop) { showSpeedDialog = false }
        if (showLyricsDialog) LyricsDialog(track, backdrop, onDismiss = { showLyricsDialog = false }, progressMs = progressMs)

        Spacer(modifier = Modifier.height(20.dp))

        // Volume in a glass capsule.
        GlassBox(backdrop = backdrop, corner = 28.dp) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 6.dp),
            ) {
                Icon(Icons.Filled.VolumeDown, null, tint = palette.text, modifier = Modifier.size(20.dp))
                Slider(
                    value = volume,
                    onValueChange = { controller.setVolume(it) },
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                    colors = SliderDefaults.colors(
                        thumbColor = palette.text,
                        activeTrackColor = palette.text,
                        inactiveTrackColor = palette.trackInactive,
                    ),
                )
                Icon(Icons.Filled.VolumeUp, null, tint = palette.text, modifier = Modifier.size(20.dp))
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

