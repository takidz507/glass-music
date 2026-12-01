package com.taki.glassmusic

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.styropyr0.prismal.PrismalBackdrop
import com.styropyr0.prismal.drawPrismalGlass
import com.styropyr0.prismal.prismalGlassEffects
import com.styropyr0.prismal.shapes.PrismalRoundedRectangle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

// ---------------------------------------------------------------------------
// v1.2 — Library: ONE unified list (device mp3s + 4 demo tracks) with
// tabs Songs / Artists / Albums / Folders / Liked / Recent, sort options,
// long-press multi-select (select all, delete with confirm, rename),
// song details + share. Demo tracks live under a "Demo" group in the
// Artists / Albums / Folders tabs.
// ---------------------------------------------------------------------------

enum class LibTab { SONGS, ARTISTS, ALBUMS, FOLDERS, LIKED, RECENT, PLAYLISTS, TOP }
enum class SortMode { TITLE, ARTIST, DATE_ADDED }

/** v1.2.2 — pending tag edit (track + the three edited fields). */
data class TagEdit(val track: PlayableTrack, val title: String, val artist: String, val album: String)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun LibraryScreen(
    controller: PlayerController,
    tracks: List<PlayableTrack>,
    currentIndex: Int,
    isPlaying: Boolean,
    onOpenPlayer: () -> Unit,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: androidx.compose.animation.AnimatedVisibilityScope,
    artState: SharedTransitionScope.SharedContentState,
    titleState: SharedTransitionScope.SharedContentState,
    backdrop: PrismalBackdrop,
    modifier: Modifier = Modifier,
    // v1.3.10 — Library navigation state, hoisted to MainActivity:
    // AnimatedContent disposes the Library when the tab changes, so the
    // page you were on (e.g. Albums → GlassMusic) was lost on every visit
    // to Now Playing. Hoisted, the Library comes back to the exact page.
    libraryTab: LibTab = LibTab.SONGS,
    onLibraryTabChange: (LibTab) -> Unit = {},
    libraryGroup: Pair<LibTab, String>? = null,
    onLibraryGroupChange: (Pair<LibTab, String>?) -> Unit = {},
    // v1.3.10 — mini-player close (his screenshot: the X goes on the
    // mini bar, NOT on song rows — the row X was my misreading).
    miniBarHidden: Boolean = false,
    onMiniBarDismiss: () -> Unit = {},
) {
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val audioPermission = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionAsked by remember { mutableStateOf(false) }
    var scanned by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted -> hasPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasPermission && !permissionAsked) {
            permissionAsked = true
            permissionLauncher.launch(audioPermission)
        }
    }
    LaunchedEffect(hasPermission) {
        if (hasPermission && !scanned) {
            scanned = true
            val device = withContext(Dispatchers.IO) { scanDeviceTracks(context) }
            controller.setDeviceTracks(device)
        }
    }

    val liked by controller.liked.collectAsState()
    val recentIds by controller.recent.collectAsState()
    // v1.2.2 — play counts drive the Top tab; collect so it recomputes.
    val playCounts by controller.playCounts.collectAsState()
    var query by remember { mutableStateOf("") }
    val tab = libraryTab
    var sort by remember { mutableStateOf(SortMode.TITLE) }
    val group = libraryGroup
    var selection by remember { mutableStateOf<Set<String>>(emptySet()) }
    var renameTarget by remember { mutableStateOf<PlayableTrack?>(null) }
    var detailsTarget by remember { mutableStateOf<PlayableTrack?>(null) }
    var pendingDeleteIds by remember { mutableStateOf<List<String>>(emptyList()) }
    var pendingRename by remember { mutableStateOf<Pair<PlayableTrack, String>?>(null) }
    // v1.2 — playlists.
    val playlists by controller.playlists.collectAsState()
    var openPlaylist by remember { mutableStateOf<PlayerController.Playlist?>(null) }
    var addToPlaylistTargets by remember { mutableStateOf<List<PlayableTrack>?>(null) }
    var showNewPlaylist by remember { mutableStateOf(false) }
    var newPlaylistPendingTargets by remember { mutableStateOf<List<PlayableTrack>?>(null) }
    var deletePlaylistTarget by remember { mutableStateOf<PlayerController.Playlist?>(null) }
    var renamePlaylistTarget by remember { mutableStateOf<PlayerController.Playlist?>(null) }
    // v1.2.2 — tag editor state.
    var editTagsTarget by remember { mutableStateOf<PlayableTrack?>(null) }
    var pendingTags by remember { mutableStateOf<TagEdit?>(null) }
    // v1.3 — online entries version (already-imported YouTube playlists
    // still render; no new imports can be created since v1.3.2).
    val onlineVersion by controller.onlineVersion.collectAsState()
    val previewTrack by controller.previewTrack.collectAsState()

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && pendingDeleteIds.isNotEmpty()) {
            controller.removeTracksFromLibrary(pendingDeleteIds)
        }
        pendingDeleteIds = emptyList()
        selection = emptySet()
    }
    val renameLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            pendingRename?.let { (track, name) -> controller.confirmRename(track, name) }
        }
        pendingRename = null
    }
    // v1.2.2 — tag-edit confirm flow (same pattern as rename).
    val tagsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            pendingTags?.let { controller.confirmUpdateTags(it.track, it.title, it.artist, it.album) }
        }
        pendingTags = null
    }

    fun requestDelete(selected: List<PlayableTrack>) {
        if (selected.isEmpty()) return
        val device = selected.filter { !it.isDemo }
        val ids = selected.map { it.id }
        if (device.isEmpty()) {
            controller.removeTracksFromLibrary(ids)
            selection = emptySet()
            return
        }
        if (Build.VERSION.SDK_INT >= 30) {
            val uris = device.mapNotNull { it.uri }
            try {
                val pi = MediaStore.createDeleteRequest(context.contentResolver, uris)
                pendingDeleteIds = ids
                deleteLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
            } catch (_: Exception) {
                // Fall back to direct deletes.
                device.forEach { runCatching { context.contentResolver.delete(it.uri!!, null, null) } }
                controller.removeTracksFromLibrary(ids)
                selection = emptySet()
            }
        } else {
            device.forEach { runCatching { context.contentResolver.delete(it.uri!!, null, null) } }
            controller.removeTracksFromLibrary(ids)
            selection = emptySet()
        }
    }

    fun requestRename(track: PlayableTrack, newTitle: String) {
        if (newTitle.isBlank() || newTitle == controller.displayTitle(track)) return
        if (track.isDemo) {
            controller.renameTrack(track.id, newTitle)
            return
        }
        val ext = track.displayName.substringAfterLast('.', "").takeIf { it.isNotBlank() } ?: "mp3"
        val newFileName = "$newTitle.$ext"
        val sender = controller.tryRenameDeviceTrack(track, newFileName)
        if (sender != null) {
            pendingRename = track to newFileName
            renameLauncher.launch(IntentSenderRequest.Builder(sender).build())
        }
    }

    fun shareTrack(track: PlayableTrack) {
        val uri = track.uri ?: return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "audio/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share ${controller.displayTitle(track)}"))
    }

    /** v1.2.2 — apply a tag edit (MediaStore); ask the system for
     * confirmation first when Android requires it (Android 10+). */
    fun requestTags(track: PlayableTrack, title: String, artist: String, album: String) {
        if (track.isDemo) return
        val sender = controller.tryUpdateTrackTags(track, title, artist, album)
        if (sender != null) {
            pendingTags = TagEdit(track, title, artist, album)
            tagsLauncher.launch(IntentSenderRequest.Builder(sender).build())
        }
    }

    /** v1.2.2 — export a playlist as an .m3u file via the share sheet. */
    fun exportPlaylistM3u(playlist: PlayerController.Playlist) {
        val m3u = controller.buildM3u(playlist.id) ?: return
        try {
            val file = File(context.cacheDir, "${playlist.name}.m3u")
            file.writeText(m3u)
            val uri = FileProvider.getUriForFile(
                context, "${context.packageName}.fileprovider", file,
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "audio/x-mpegurl"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(
                Intent.createChooser(intent, "Export ${playlist.name}"),
            )
        } catch (_: Exception) {
        }
    }

    BackHandler(enabled = selection.isNotEmpty()) { selection = emptySet() }
    BackHandler(enabled = selection.isEmpty() && group != null) { onLibraryGroupChange(null) }
    BackHandler(enabled = selection.isEmpty() && group == null && openPlaylist != null) { openPlaylist = null }

    val byId = tracks.associateBy { it.id }
    val sortedSongs = remember(tracks, sort, controller) {
        val base = tracks
        when (sort) {
            SortMode.TITLE -> base.sortedBy { controller.displayTitle(it).lowercase() }
            SortMode.ARTIST -> base.sortedWith(compareBy({ it.artist.lowercase() }, { controller.displayTitle(it).lowercase() }))
            SortMode.DATE_ADDED -> base.sortedByDescending { it.dateAdded }
        }
    }
    // v1.3.1 — local search with transliteration + partial matching: typing
    // Arabic ("ديدين كلاش") finds Latin-titled files (Didine Canon 16),
    // and typing part of a title ("canon", "did") still matches. Best
    // matches first; ties keep the chosen sort order (stable sort).
    val queryFiltered = { list: List<PlayableTrack> ->
        if (query.isBlank()) list else list
            .filter { localMatches(controller.displayTitle(it), it.artist, it.album, query) }
            .sortedByDescending { localMatchScore(controller.displayTitle(it), it.artist, it.album, query) }
    }
    val likedTracks = tracks.filter { it.id in liked }
    val recentTracks = recentIds.mapNotNull { byId[it] }

    fun groupMap(key: (PlayableTrack) -> String): List<Pair<String, List<PlayableTrack>>> {
        val device = tracks.filter { !it.isDemo }
        val demo = tracks.filter { it.isDemo }
        val groups = device.groupBy(key).toList().sortedBy { it.first.lowercase() }
        return if (demo.isEmpty()) groups else groups + ("Demo" to demo)
    }

    val currentTrack = previewTrack ?: tracks.getOrNull(currentIndex) ?: tracks.firstOrNull()

    Column(modifier = modifier) {
        TextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search tracks… Arabic or Latin", color = palette.textMuted, fontFamily = InterFamily) },
            leadingIcon = { Icon(Icons.Filled.Search, null, tint = palette.textSecondary) },
            singleLine = true,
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

        Spacer(modifier = Modifier.height(12.dp))

        if (!hasPermission && permissionAsked) {
            GlassBox(backdrop = backdrop, corner = 18.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        "Your music lives on this device",
                        color = palette.text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        fontFamily = InterFamily,
                    )
                    Text(
                        "Allow access to audio files to see all your mp3s here, mixed with the demo tracks.",
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        fontFamily = InterFamily,
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(palette.chipBg, RoundedCornerShape(20.dp))
                            .border(1.dp, palette.border, RoundedCornerShape(20.dp))
                            .clickable {
                                val activity = context as? Activity
                                val showRationale = activity?.let {
                                    ActivityCompat.shouldShowRequestPermissionRationale(it, audioPermission)
                                } ?: false
                                if (showRationale) {
                                    permissionLauncher.launch(audioPermission)
                                } else {
                                    val intent = Intent(
                                        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts("package", context.packageName, null),
                                    )
                                    context.startActivity(intent)
                                }
                            }
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "Allow access to audio",
                            color = palette.text,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = InterFamily,
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Selection bar (replaces the tabs while selecting).
        if (selection.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.rowSelectedBg, RoundedCornerShape(16.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    "${selection.size} selected",
                    color = palette.text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    fontFamily = InterFamily,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "All",
                    color = palette.text,
                    fontSize = 13.sp,
                    fontFamily = InterFamily,
                    modifier = Modifier
                        .clickable {
                            selection = if (selection.size == tracks.size) emptySet()
                            else tracks.map { it.id }.toSet()
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
                IconButton(
                    onClick = { addToPlaylistTargets = selection.mapNotNull { byId[it] } },
                    modifier = Modifier.size(36.dp),
                ) { Icon(Icons.Filled.PlaylistAdd, "Add to playlist", tint = palette.text) }
                if (selection.size == 1) {
                    IconButton(
                        onClick = { detailsTarget = byId[selection.first()] },
                        modifier = Modifier.size(36.dp),
                    ) { Icon(Icons.Filled.Info, "Details", tint = palette.text) }
                }
                IconButton(
                    onClick = {
                        requestDelete(selection.mapNotNull { byId[it] })
                    },
                    modifier = Modifier.size(36.dp),
                ) { Icon(Icons.Filled.Delete, "Delete", tint = palette.heart) }
                Text(
                    "✕",
                    color = palette.text,
                    fontSize = 16.sp,
                    fontFamily = InterFamily,
                    modifier = Modifier
                        .clickable { selection = emptySet() }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
        } else {
            // Tabs.
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                items(LibTab.values().toList()) { t ->
                    val label = when (t) {
                        LibTab.SONGS -> "Songs"
                        LibTab.ARTISTS -> "Artists"
                        LibTab.ALBUMS -> "Albums"
                        LibTab.FOLDERS -> "Folders"
                        LibTab.LIKED -> "Liked"
                        LibTab.RECENT -> "Recent"
                        LibTab.PLAYLISTS -> "Playlists"
                        LibTab.TOP -> "Top"
                    }
                    GlassChip(label, tab == t && group == null) {
                        onLibraryTabChange(t)
                        onLibraryGroupChange(null)
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            if (tab == LibTab.SONGS && group == null) {
                // v1.3 — Library cards (like the reference app): Recently
                // played, Liked songs, Local / Offline — glass cards on
                // the same pure-black background, tappable to each list.
                // v1.3.10 — Downloads card: every downloaded track lives
                // in the GlassMusic folder (old downloads too — the
                // "Downloads" album tag only exists from v1.3.8 on).
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    LibraryCard(
                        icon = Icons.Filled.History,
                        iconBg = listOf(Color(0xFF8B5CF6), Color(0xFF6366F1)),
                        label = "Recently played",
                        count = "${recentTracks.size} song${if (recentTracks.size == 1) "" else "s"}",
                        onClick = { onLibraryTabChange(LibTab.RECENT) },
                        modifier = Modifier.weight(1f),
                    )
                    LibraryCard(
                        icon = Icons.Filled.Favorite,
                        iconBg = listOf(Color(0xFFEF4444), Color(0xFFDC2626)),
                        label = "Liked songs",
                        count = "${likedTracks.size} song${if (likedTracks.size == 1) "" else "s"}",
                        onClick = { onLibraryTabChange(LibTab.LIKED) },
                        modifier = Modifier.weight(1f),
                    )
                    LibraryCard(
                        icon = Icons.Filled.Download,
                        iconBg = listOf(Color(0xFFF59E0B), Color(0xFFEA580C)),
                        label = "Local / Offline",
                        count = "${tracks.count { !it.isDemo }} songs",
                        onClick = { /* already on Songs */ },
                        modifier = Modifier.weight(1f),
                    )
                    LibraryCard(
                        icon = Icons.Filled.DownloadDone,
                        iconBg = listOf(Color(0xFF10B981), Color(0xFF059669)),
                        label = "Downloads",
                        count = "${tracks.count { it.folder == "GlassMusic" }} songs",
                        onClick = {
                            onLibraryTabChange(LibTab.FOLDERS)
                            onLibraryGroupChange(LibTab.FOLDERS to "GlassMusic")
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GlassChip("Title A–Z", sort == SortMode.TITLE) { sort = SortMode.TITLE }
                    GlassChip("Artist", sort == SortMode.ARTIST) { sort = SortMode.ARTIST }
                    GlassChip("Date added", sort == SortMode.DATE_ADDED) { sort = SortMode.DATE_ADDED }
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }

        // Group drill-in header.
        if (group != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onLibraryGroupChange(null) }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Filled.ArrowBack, "Back", tint = palette.text)
                }
                Text(
                    group!!.second,
                    color = palette.text,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    fontFamily = InterFamily,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
        }

        val listModifier = Modifier.weight(1f)
        when {
            group != null -> {
                val (gTab, gName) = group!!
                val key: (PlayableTrack) -> String = when (gTab) {
                    LibTab.ARTISTS -> { t -> if (t.isDemo) "Demo" else t.artist }
                    LibTab.ALBUMS -> { t -> if (t.isDemo) "Demo" else t.album.ifBlank { "Unknown album" } }
                    else -> { t -> if (t.isDemo) "Demo" else t.folder.ifBlank { "Device" } }
                }
                val groupTracks = queryFiltered(tracks.filter { key(it) == gName })
                TrackList(
                    tracks = groupTracks,
                    allTracks = tracks,
                    currentIndex = currentIndex,
                    isPlaying = isPlaying,
                    selection = selection,
                    onSelectionChange = { selection = it },
                    onPlay = { t ->
                        val idx = tracks.indexOfFirst { it.id == t.id }
                        if (idx >= 0) {
                            controller.select(idx)
                            onOpenPlayer()
                        }
                    },
                    controller = controller,
                    backdrop = backdrop,
                    modifier = listModifier,
                )
            }
            tab == LibTab.SONGS -> {
                TrackList(
                    tracks = queryFiltered(sortedSongs),
                    allTracks = tracks,
                    currentIndex = currentIndex,
                    isPlaying = isPlaying,
                    selection = selection,
                    onSelectionChange = { selection = it },
                    onPlay = { t ->
                        val idx = tracks.indexOfFirst { it.id == t.id }
                        if (idx >= 0) {
                            controller.select(idx)
                            onOpenPlayer()
                        }
                    },
                    controller = controller,
                    backdrop = backdrop,
                    modifier = listModifier,
                )
            }
            tab == LibTab.LIKED -> {
                TrackList(
                    tracks = queryFiltered(likedTracks),
                    allTracks = tracks,
                    currentIndex = currentIndex,
                    isPlaying = isPlaying,
                    selection = selection,
                    onSelectionChange = { selection = it },
                    onPlay = { t ->
                        val idx = tracks.indexOfFirst { it.id == t.id }
                        if (idx >= 0) {
                            controller.select(idx)
                            onOpenPlayer()
                        }
                    },
                    controller = controller,
                    backdrop = backdrop,
                    modifier = listModifier,
                    emptyText = "No liked songs yet — tap ♥ on a song.",
                )
            }
            tab == LibTab.RECENT -> {
                TrackList(
                    tracks = queryFiltered(recentTracks),
                    allTracks = tracks,
                    currentIndex = currentIndex,
                    isPlaying = isPlaying,
                    selection = selection,
                    onSelectionChange = { selection = it },
                    onPlay = { t ->
                        val idx = tracks.indexOfFirst { it.id == t.id }
                        if (idx >= 0) {
                            controller.select(idx)
                            onOpenPlayer()
                        }
                    },
                    controller = controller,
                    backdrop = backdrop,
                    modifier = listModifier,
                    emptyText = "Nothing played yet.",
                )
            }
            tab == LibTab.PLAYLISTS -> {
                val open = openPlaylist
                if (open != null) {
                    // Playlist drill-in: its songs, play-all, rename, delete.
                    val plTracks = open.trackIds.mapNotNull { byId[it] }
                    // v1.3 — YouTube-imported online entries (not local files).
                    val onlineEntries = remember(open, onlineVersion) {
                        controller.getOnlineEntries(open.id)
                    }
                    val totalCount = plTracks.size + onlineEntries.size
                    Column(modifier = listModifier) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { openPlaylist = null }, modifier = Modifier.size(36.dp)) {
                                Icon(Icons.Filled.ArrowBack, "Back", tint = palette.text)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    open.name,
                                    color = palette.text,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 17.sp,
                                    fontFamily = InterFamily,
                                )
                                Text(
                                    "$totalCount song${if (totalCount == 1) "" else "s"}",
                                    color = palette.textSecondary,
                                    fontSize = 12.sp,
                                    fontFamily = InterFamily,
                                )
                            }
                            GlassChip("Play all") { controller.playPlaylist(open.id) }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            GlassChip("Rename") { renamePlaylistTarget = open }
                            GlassChip("Delete") { deletePlaylistTarget = open }
                            // v1.2.2 — share the playlist as an .m3u file.
                            GlassChip("Export M3U") { exportPlaylistM3u(open) }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        TrackList(
                            tracks = queryFiltered(plTracks),
                            allTracks = tracks,
                            currentIndex = currentIndex,
                            isPlaying = isPlaying,
                            selection = selection,
                            onSelectionChange = { selection = it },
                            onPlay = { t -> controller.playPlaylistAt(open.id, t.id) },
                            controller = controller,
                            backdrop = backdrop,
                            modifier = Modifier.weight(1f),
                            emptyText = "This playlist is empty — add songs from the Library.",
                            onRemoveFromPlaylist = { t ->
                                controller.removeFromPlaylist(open.id, t.id)
                                openPlaylist = controller.playlists.value.firstOrNull { it.id == open.id }
                            },
                        )
                        // v1.3 — online entries: tap to play the 30s preview
                        // when a match is found online; ✕ removes the entry.
                        if (onlineEntries.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                "From YouTube",
                                color = palette.text,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                fontFamily = InterFamily,
                            )
                            Text(
                                "Tap to play a 30s preview when found online.",
                                color = palette.textMuted,
                                fontSize = 12.sp,
                                fontFamily = InterFamily,
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.heightIn(max = 240.dp),
                            ) {
                                items(onlineEntries, key = { it.videoId }) { e ->
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(palette.rowBg, RoundedCornerShape(16.dp))
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                controller.playOnlineEntry(e) { msg ->
                                                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                            .padding(12.dp),
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                e.title,
                                                color = palette.text,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 15.sp,
                                                fontFamily = InterFamily,
                                                maxLines = 1,
                                            )
                                            Text(
                                                e.artist,
                                                color = palette.textSecondary,
                                                fontSize = 12.sp,
                                                fontFamily = InterFamily,
                                                maxLines = 1,
                                            )
                                        }
                                        IconButton(
                                            onClick = { controller.removeOnlineEntry(open.id, e.videoId) },
                                            modifier = Modifier.size(36.dp),
                                        ) {
                                            Icon(Icons.Filled.Close, "Remove", tint = palette.textSecondary)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Column(modifier = listModifier) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.chipBg, RoundedCornerShape(16.dp))
                                .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { showNewPlaylist = true }
                                .padding(14.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                "+  New playlist",
                                color = palette.text,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                fontFamily = InterFamily,
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                            items(playlists, key = { it.id }) { pl ->
                                val members = pl.trackIds.mapNotNull { byId[it] }
                                // v1.3 — count the YouTube-imported entries too.
                                val onlineCount = remember(pl, onlineVersion) {
                                    controller.getOnlineEntries(pl.id).size
                                }
                                val totalSongs = members.size + onlineCount
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(palette.rowBg, RoundedCornerShape(16.dp))
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { openPlaylist = pl }
                                        .padding(12.dp),
                                ) {
                                    // v1.3 — real art of the first member.
                                    val coverTrack = members.firstOrNull()
                                    if (coverTrack != null) {
                                        ArtworkImage(coverTrack, 52.dp, 26.dp, 10.dp)
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(52.dp)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(Color.Gray, Color.DarkGray),
                                                    ),
                                                    RoundedCornerShape(10.dp),
                                                ),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Filled.MusicNote, null, tint = palette.text, modifier = Modifier.size(26.dp))
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
                                        Text(pl.name, color = palette.text, fontWeight = FontWeight.Bold, fontSize = 16.sp, fontFamily = InterFamily)
                                        Text(
                                            "$totalSongs song${if (totalSongs == 1) "" else "s"}",
                                            color = palette.textSecondary,
                                            fontSize = 13.sp,
                                            fontFamily = InterFamily,
                                        )
                                    }
                                    Text("›", color = palette.textMuted, fontSize = 22.sp, fontFamily = InterFamily)
                                }
                            }
                        }
                    }
                }
            }
            tab == LibTab.TOP -> {
                // v1.2.2 — Most played + Top artists, from play counts
                // (recomputed when playCounts changes).
                val top = remember(playCounts) { controller.topTracks() }
                val artists = remember(playCounts) { controller.topArtists() }
                Column(modifier = listModifier) {
                    if (artists.isNotEmpty()) {
                        Text(
                            "Top artists",
                            color = palette.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            fontFamily = InterFamily,
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            items(artists, key = { it.first }) { (name, plays, count) ->
                                Column(
                                    modifier = Modifier
                                        .background(palette.rowBg, RoundedCornerShape(16.dp))
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onLibraryGroupChange(LibTab.ARTISTS to name) }
                                        .padding(12.dp)
                                        .width(140.dp),
                                ) {
                                    Text(
                                        name,
                                        color = palette.text,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        fontFamily = InterFamily,
                                        maxLines = 1,
                                    )
                                    Text(
                                        "$plays plays · $count song${if (count == 1) "" else "s"}",
                                        color = palette.textSecondary,
                                        fontSize = 12.sp,
                                        fontFamily = InterFamily,
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }
                    Text(
                        "Most played",
                        color = palette.text,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        fontFamily = InterFamily,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    TrackList(
                        tracks = queryFiltered(top),
                        allTracks = tracks,
                        currentIndex = currentIndex,
                        isPlaying = isPlaying,
                        selection = selection,
                        onSelectionChange = { selection = it },
                        onPlay = { t ->
                            val idx = tracks.indexOfFirst { it.id == t.id }
                            if (idx >= 0) {
                                controller.select(idx)
                                onOpenPlayer()
                            }
                        },
                        controller = controller,
                        backdrop = backdrop,
                        modifier = Modifier.weight(1f),
                        emptyText = "Play some songs first — your most-played tracks will show up here.",
                    )
                }
            }
            else -> {
                val key: (PlayableTrack) -> String = when (tab) {
                    LibTab.ARTISTS -> { t -> if (t.isDemo) "Demo" else t.artist }
                    LibTab.ALBUMS -> { t -> if (t.isDemo) "Demo" else t.album.ifBlank { "Unknown album" } }
                    else -> { t -> if (t.isDemo) "Demo" else t.folder.ifBlank { "Device" } }
                }
                val groups = groupMap(key).filter { (name, members) ->
                    query.isBlank() || localMatches(name, "", "", query) ||
                        members.any { localMatches(controller.displayTitle(it), it.artist, it.album, query) }
                }
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = listModifier,
                ) {
                    items(groups, key = { it.first }) { (name, members) ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.rowBg, RoundedCornerShape(16.dp))
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onLibraryGroupChange(tab to name) }
                                .padding(12.dp),
                        ) {
                            // v1.3 — real art of the first member.
                            val coverTrack = members.firstOrNull()
                            if (coverTrack != null) {
                                ArtworkImage(coverTrack, 52.dp, 26.dp, 10.dp)
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .background(
                                            Brush.linearGradient(listOf(Color.Gray, Color.DarkGray)),
                                            RoundedCornerShape(10.dp),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Filled.MusicNote, null, tint = palette.text, modifier = Modifier.size(26.dp))
                                }
                            }
                            Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
                                Text(name, color = palette.text, fontWeight = FontWeight.Bold, fontSize = 16.sp, fontFamily = InterFamily)
                                Text(
                                    "${members.size} song${if (members.size == 1) "" else "s"}",
                                    color = palette.textSecondary,
                                    fontSize = 13.sp,
                                    fontFamily = InterFamily,
                                )
                            }
                            Text("›", color = palette.textMuted, fontSize = 22.sp, fontFamily = InterFamily)
                        }
                    }
                }
            }
        }

        // Mini now-playing bar — artwork + title morph into Now Playing.
        if (currentTrack != null && !miniBarHidden) {
            Spacer(modifier = Modifier.height(12.dp))
            with(sharedTransitionScope) {
                GlassBox(
                    backdrop = backdrop,
                    corner = 18.dp,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onOpenPlayer,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                    ) {
                        // v1.3 — real album art in the mini bar (shared
                        // element morph into Now Playing keeps working).
                        ArtworkImage(
                            currentTrack,
                            46.dp,
                            26.dp,
                            23.dp,
                            modifier = Modifier.sharedElement(artState, animatedVisibilityScope),
                        )
                        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(
                                controller.displayTitle(currentTrack),
                                color = palette.text,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                fontFamily = InterFamily,
                                modifier = Modifier.sharedElement(titleState, animatedVisibilityScope),
                            )
                            Text(
                                "${currentTrack.artist} — ${currentTrack.album}",
                                color = palette.textSecondary,
                                fontSize = 12.sp,
                                fontFamily = InterFamily,
                            )
                        }
                        IconButton(onClick = { controller.togglePlayPause() }) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = palette.text,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        // v1.3.10 — close the mini bar: stops playback and
                        // hides the bar until the next play starts.
                        IconButton(onClick = {
                            if (isPlaying) controller.togglePlayPause()
                            onMiniBarDismiss()
                        }) {
                            Icon(
                                Icons.Filled.Close, "Close player",
                                tint = palette.textSecondary, modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    // Rename dialog.
    renameTarget?.let { target ->
        var newName by remember(target.id) { mutableStateOf(controller.displayTitle(target)) }
        androidx.compose.ui.window.Dialog(onDismissRequest = { renameTarget = null }) {
            GlassBox(backdrop = backdrop, corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    DialogTitle("Rename song")
                    Spacer(modifier = Modifier.height(12.dp))
                    TextField(
                        value = newName,
                        onValueChange = { newName = it },
                        singleLine = true,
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
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassChip("Cancel") { renameTarget = null }
                        GlassChip("Save", true) {
                            requestRename(target, newName.trim())
                            renameTarget = null
                        }
                    }
                }
            }
        }
    }

    // Details dialog (rename + share live here too).
    detailsTarget?.let { target ->
        SongDetailsDialog(
            controller = controller,
            track = target,
            backdrop = backdrop,
            onDismiss = { detailsTarget = null },
            onRename = { renameTarget = it },
            onShare = { shareTrack(it) },
            onAddToPlaylist = { addToPlaylistTargets = listOf(it) },
            // v1.2.2 — queue + tag-edit actions.
            onPlayNext = { controller.playNext(it.id); detailsTarget = null },
            onAddToQueue = { controller.addToQueue(it.id); detailsTarget = null },
            onEditTags = { editTagsTarget = it; detailsTarget = null },
        )
    }

    // v1.2.2 — tag editor: title / artist / album for a device track
    // (MediaStore; demo tracks have no file to edit).
    editTagsTarget?.let { target ->
        var newTitle by remember(target.id) { mutableStateOf(controller.displayTitle(target)) }
        var newArtist by remember(target.id) { mutableStateOf(target.artist) }
        var newAlbum by remember(target.id) { mutableStateOf(target.album) }
        androidx.compose.ui.window.Dialog(onDismissRequest = { editTagsTarget = null }) {
            GlassBox(backdrop = backdrop, corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    DialogTitle("Edit tags")
                    Spacer(modifier = Modifier.height(12.dp))
                    TextField(
                        value = newTitle,
                        onValueChange = { newTitle = it },
                        singleLine = true,
                        placeholder = { Text("Title", color = palette.textMuted, fontFamily = InterFamily) },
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
                    Spacer(modifier = Modifier.height(8.dp))
                    TextField(
                        value = newArtist,
                        onValueChange = { newArtist = it },
                        singleLine = true,
                        placeholder = { Text("Artist", color = palette.textMuted, fontFamily = InterFamily) },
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
                    Spacer(modifier = Modifier.height(8.dp))
                    TextField(
                        value = newAlbum,
                        onValueChange = { newAlbum = it },
                        singleLine = true,
                        placeholder = { Text("Album", color = palette.textMuted, fontFamily = InterFamily) },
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
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassChip("Cancel") { editTagsTarget = null }
                        GlassChip("Save", true) {
                            requestTags(target, newTitle.trim(), newArtist.trim(), newAlbum.trim())
                            editTagsTarget = null
                        }
                    }
                }
            }
        }
    }

    // Add-to-playlist dialog: pick a playlist, or create one on the spot.
    addToPlaylistTargets?.let { targets ->
        androidx.compose.ui.window.Dialog(onDismissRequest = { addToPlaylistTargets = null }) {
            GlassBox(backdrop = backdrop, corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    DialogTitle("Add to playlist")
                    Text(
                        "${targets.size} song${if (targets.size == 1) "" else "s"}",
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        fontFamily = InterFamily,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    if (playlists.isEmpty()) {
                        Text(
                            "No playlists yet — create one below.",
                            color = palette.textMuted,
                            fontSize = 14.sp,
                            fontFamily = InterFamily,
                        )
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(playlists, key = { it.id }) { pl ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(palette.chipBg, RoundedCornerShape(14.dp))
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable {
                                            controller.addToPlaylist(pl.id, targets.map { it.id })
                                            addToPlaylistTargets = null
                                            selection = emptySet()
                                        }
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                ) {
                                    Text(pl.name, color = palette.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, fontFamily = InterFamily, modifier = Modifier.weight(1f))
                                    Text("${pl.trackIds.size}", color = palette.textMuted, fontSize = 12.sp, fontFamily = InterFamily)
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    GlassChip("+  New playlist") {
                        newPlaylistPendingTargets = targets
                        addToPlaylistTargets = null
                        showNewPlaylist = true
                    }
                }
            }
        }
    }

    // New-playlist dialog.
    if (showNewPlaylist) {
        var newName by remember { mutableStateOf("") }
        androidx.compose.ui.window.Dialog(onDismissRequest = {
            showNewPlaylist = false
            newPlaylistPendingTargets = null
        }) {
            GlassBox(backdrop = backdrop, corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    DialogTitle("New playlist")
                    Spacer(modifier = Modifier.height(12.dp))
                    TextField(
                        value = newName,
                        onValueChange = { newName = it },
                        placeholder = { Text("Playlist name", color = palette.textMuted, fontFamily = InterFamily) },
                        singleLine = true,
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
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassChip("Cancel") {
                            showNewPlaylist = false
                            newPlaylistPendingTargets = null
                        }
                        GlassChip("Create", true) {
                            val id = controller.createPlaylist(newName)
                            newPlaylistPendingTargets?.let { tg ->
                                controller.addToPlaylist(id, tg.map { it.id })
                                selection = emptySet()
                            }
                            newPlaylistPendingTargets = null
                            showNewPlaylist = false
                        }
                    }
                }
            }
        }
    }

    // Delete-playlist confirm (songs are untouched).
    deletePlaylistTarget?.let { pl ->
        androidx.compose.ui.window.Dialog(onDismissRequest = { deletePlaylistTarget = null }) {
            GlassBox(backdrop = backdrop, corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    DialogTitle("Delete playlist?")
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "\"${pl.name}\" will be deleted. Its songs stay in your Library.",
                        color = palette.textSecondary,
                        fontSize = 14.sp,
                        fontFamily = InterFamily,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassChip("Cancel") { deletePlaylistTarget = null }
                        GlassChip("Delete", true) {
                            controller.deletePlaylist(pl.id)
                            if (openPlaylist?.id == pl.id) openPlaylist = null
                            deletePlaylistTarget = null
                        }
                    }
                }
            }
        }
    }

    // Rename-playlist dialog.
    renamePlaylistTarget?.let { pl ->
        var newName by remember(pl.id) { mutableStateOf(pl.name) }
        androidx.compose.ui.window.Dialog(onDismissRequest = { renamePlaylistTarget = null }) {
            GlassBox(backdrop = backdrop, corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(20.dp)) {
                    DialogTitle("Rename playlist")
                    Spacer(modifier = Modifier.height(12.dp))
                    TextField(
                        value = newName,
                        onValueChange = { newName = it },
                        singleLine = true,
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
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        GlassChip("Cancel") { renamePlaylistTarget = null }
                        GlassChip("Save", true) {
                            controller.renamePlaylist(pl.id, newName.trim())
                            openPlaylist = controller.playlists.value.firstOrNull { it.id == pl.id }
                            renamePlaylistTarget = null
                        }
                    }
                }
            }
        }
    }

}

/** v1.3 — Library card (Recently played / Liked / Local): glass card on
 * the same pure-black dark background, icon in a coloured disc, tappable. */
@Composable
private fun LibraryCard(
    icon: ImageVector,
    iconBg: List<Color>,
    label: String,
    count: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .background(palette.rowBg, RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(Brush.linearGradient(iconBg), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = Color.White, modifier = Modifier.size(24.dp))
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            label,
            color = palette.text,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            fontFamily = InterFamily,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
        Text(
            count,
            color = palette.textSecondary,
            fontSize = 11.sp,
            fontFamily = InterFamily,
            maxLines = 1,
        )
    }
}

@Composable
private fun TrackList(
    tracks: List<PlayableTrack>,
    allTracks: List<PlayableTrack>,
    currentIndex: Int,
    isPlaying: Boolean,
    selection: Set<String>,
    onSelectionChange: (Set<String>) -> Unit,
    onPlay: (PlayableTrack) -> Unit,
    controller: PlayerController,
    backdrop: PrismalBackdrop,
    modifier: Modifier = Modifier,
    emptyText: String? = null,
    onRemoveFromPlaylist: ((PlayableTrack) -> Unit)? = null,
) {
    val density = LocalDensity.current
    val palette = LocalGlassPalette.current
    if (tracks.isEmpty()) {
        Box(modifier = modifier.fillMaxWidth().padding(top = 32.dp), contentAlignment = Alignment.Center) {
            Text(
                emptyText ?: "No songs here yet.",
                color = palette.textMuted,
                fontSize = 14.sp,
                fontFamily = InterFamily,
            )
        }
        return
    }
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = modifier,
    ) {
        items(tracks, key = { it.id }) { track ->
            val selected = track.id in selection
            val isCurrent = allTracks.getOrNull(currentIndex)?.id == track.id
            val inSelectionMode = selection.isNotEmpty()
            // v1.2 press feedback: the tap still darkens the row (kept), and
            // adds a real Prismal glass highlight + a small spring press-scale.
            // The playing row keeps its darker selected state + the glass.
            val interactionSource = remember(track.id) { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()
            val pressScale by animateFloatAsState(
                targetValue = if (pressed) 0.97f else 1f,
                animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f),
                label = "rowPress",
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
                    .then(
                        if (isCurrent || pressed) {
                            Modifier
                                .background(palette.rowSelectedBg, RoundedCornerShape(16.dp))
                                .border(1.dp, palette.border, RoundedCornerShape(16.dp))
                        } else {
                            Modifier.background(palette.rowBg, RoundedCornerShape(16.dp))
                        },
                    )
                    .then(
                        if (pressed || isCurrent) {
                            Modifier.drawPrismalGlass(
                                backdrop = backdrop,
                                shape = { PrismalRoundedRectangle(16.dp) },
                                effects = prismalGlassEffects(
                                    density = density,
                                    adaptiveLuminance = true,
                                    luminance = 1f,
                                ),
                            )
                        } else Modifier,
                    )
                    .clip(RoundedCornerShape(16.dp))
                    .combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        onClick = {
                            if (inSelectionMode) {
                                onSelectionChange(
                                    if (selected) selection - track.id else selection + track.id,
                                )
                            } else {
                                onPlay(track)
                            }
                        },
                        onLongClick = {
                            onSelectionChange(
                                if (selected) selection - track.id else selection + track.id,
                            )
                        },
                    )
                    .padding(10.dp),
            ) {
                if (inSelectionMode) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .background(
                                if (selected) Color.White else Color.Transparent,
                                CircleShape,
                            )
                            .border(1.5.dp, palette.textSecondary, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (selected) {
                            Icon(Icons.Filled.Check, null, tint = Color.Black, modifier = Modifier.size(15.dp))
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                }
                // v1.3 — real album art in every row.
                ArtworkImage(track, 52.dp, 28.dp, 10.dp)
                Column(modifier = Modifier.weight(1f).padding(start = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            controller.displayTitle(track),
                            color = palette.text,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            fontFamily = InterFamily,
                            modifier = Modifier.weight(1f, fill = false),
                            maxLines = 1,
                        )
                        if (track.isDemo) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .background(palette.chipBg, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            ) {
                                Text(
                                    "Demo",
                                    color = palette.text,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = InterFamily,
                                )
                            }
                        }
                    }
                    Text(
                        track.artist,
                        color = palette.textSecondary,
                        fontSize = 13.sp,
                        fontFamily = InterFamily,
                        maxLines = 1,
                    )
                }
                Text(
                    formatTime(track.durationMs),
                    color = palette.textMuted,
                    fontSize = 12.sp,
                    fontFamily = InterFamily,
                )
                Spacer(modifier = Modifier.width(10.dp))
                if (isCurrent) {
                    Icon(
                        if (isPlaying) Icons.Filled.MusicNote else Icons.Filled.PlayArrow,
                        null,
                        tint = palette.text,
                        modifier = Modifier.size(22.dp),
                    )
                }
                if (onRemoveFromPlaylist != null) {
                    IconButton(
                        onClick = { onRemoveFromPlaylist(track) },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(Icons.Filled.Close, "Remove from playlist", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}
