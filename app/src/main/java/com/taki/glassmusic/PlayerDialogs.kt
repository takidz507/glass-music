package com.taki.glassmusic

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.styropyr0.prismal.PrismalBackdrop
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// v1.2 — glass dialogs: sleep timer, equalizer, playback speed, lyrics,
// song details. Same Prismal glass + Inter language as the rest of the app.
// ---------------------------------------------------------------------------

@Composable
fun GlassChip(label: String, selected: Boolean = false, onClick: () -> Unit) {
    val palette = LocalGlassPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (selected) palette.chipSelectedBg else palette.chipBg,
                RoundedCornerShape(18.dp),
            )
            .border(1.dp, if (selected) palette.text.copy(alpha = 0.5f) else palette.borderSoft, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            color = palette.text,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            fontFamily = InterFamily,
        )
    }
}

@Composable
fun DialogTitle(text: String) {
    val palette = LocalGlassPalette.current
    Text(
        text,
        color = palette.text,
        fontSize = 19.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = InterFamily,
    )
}

@Composable
fun DialogShell(backdrop: PrismalBackdrop, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        GlassBox(backdrop = backdrop, corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                content()
            }
        }
    }
}

@Composable
fun SleepTimerControls(controller: PlayerController) {
    val palette = LocalGlassPalette.current
    val remaining by controller.sleepRemainingMs.collectAsState()
    val endOfTrack by controller.sleepEndOfTrack.collectAsState()
    if (remaining != null) {
        val mins = (remaining!! / 60_000).toInt()
        val secs = ((remaining!! % 60_000) / 1_000).toInt()
        Text(
            "Stopping in %d:%02d".format(mins, secs),
            color = palette.accent,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = InterFamily,
        )
        Spacer(modifier = Modifier.height(10.dp))
    }
    if (endOfTrack) {
        Text(
            "Stops at the end of the current track",
            color = palette.accent,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = InterFamily,
        )
        Spacer(modifier = Modifier.height(10.dp))
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        GlassChip("Off", remaining == null && !endOfTrack) { controller.cancelSleepTimer() }
        GlassChip("End of track", endOfTrack) { controller.setSleepTimer(null, endOfTrack = true) }
    }
    Spacer(modifier = Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        listOf(5, 10, 15, 30, 60).forEach { mins ->
            GlassChip(
                "$mins min",
                remaining != null && remaining!! in (mins * 60_000L - 61_000L)..(mins * 60_000L),
            ) { controller.setSleepTimer(mins) }
        }
    }
}

@Composable
fun SleepTimerDialog(controller: PlayerController, backdrop: PrismalBackdrop, onDismiss: () -> Unit) {
    val palette = LocalGlassPalette.current
    DialogShell(backdrop, onDismiss) {
        DialogTitle("Sleep timer")
        Spacer(modifier = Modifier.height(6.dp))
        SleepTimerControls(controller)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            "Playback stops when the timer ends.",
            color = palette.textMuted,
            fontSize = 12.sp,
            fontFamily = InterFamily,
        )
    }
}

/**
 * Equalizer controls, shared by the dialog and the Settings screen.
 * v1.2.2 — full rewrite. The old version used Material3 Sliders inside a
 * glass card: on the user's screenshot the presets sat far above "Bass
 * boost" with a dead empty gap, and the band sliders rendered oddly (a
 * white bar on the left of a divider, a grey track with a dot on the
 * right). The new version uses a deterministic custom slider (track +
 * centre 0 dB tick + fill from the centre to the thumb, exactly at the
 * value), a horizontally scrollable presets row (long device preset lists
 * overflowed and clipped before), and tight, even spacing.
 */
@Composable
fun EqualizerControls(controller: PlayerController) {
    val palette = LocalGlassPalette.current
    val supported by controller.eqSupported.collectAsState()
    val presets by controller.eqPresets.collectAsState()
    val preset by controller.eqPreset.collectAsState()
    val bassOn by controller.bassBoostOn.collectAsState()
    val virtualizerOn by controller.virtualizerOn.collectAsState()
    val virtualizerSupported by controller.virtualizerSupported.collectAsState()
    val loudnessOn by controller.loudnessOn.collectAsState()
    val loudnessSupported by controller.loudnessSupported.collectAsState()
    val bandLevels by controller.eqBandLevels.collectAsState()
    val centerFreqs by controller.eqCenterFreqs.collectAsState()
    val bandRange by controller.eqBandRange.collectAsState()
    if (!supported) {
        Text(
            "Equalizer is not supported on this device.",
            color = palette.textSecondary,
            fontSize = 14.sp,
            fontFamily = InterFamily,
        )
        return
    }
    val shownPresets = if (presets.isEmpty()) listOf("Normal") else presets
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
    ) {
        shownPresets.forEach { name ->
            GlassChip(name, preset == name) { controller.setEqPreset(name) }
        }
        GlassChip("Custom", preset == "Custom") { controller.setEqPreset("Custom") }
    }
    Spacer(modifier = Modifier.height(10.dp))
    EqEffectRow(
        label = "Bass boost",
        description = "Extra low-end punch",
        on = bassOn,
        onToggle = { controller.setBassBoost(it) },
    )
    EqEffectRow(
        label = "Virtualizer",
        description = if (virtualizerSupported) "3D surround sound" else "Not supported on this device",
        on = virtualizerOn,
        enabled = virtualizerSupported,
        onToggle = { controller.setVirtualizer(it) },
    )
    EqEffectRow(
        label = "Loudness enhancer",
        description = if (loudnessSupported) "Boosts quiet parts" else "Not supported on this device",
        on = loudnessOn,
        enabled = loudnessSupported,
        onToggle = { controller.setLoudness(it) },
    )
    if (bandLevels.isNotEmpty()) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            "Bands",
            color = palette.textSecondary,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            fontFamily = InterFamily,
        )
        val lo = bandRange.first.toFloat()
        val hi = bandRange.last.toFloat()
        bandLevels.forEachIndexed { i, level ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    freqLabel(centerFreqs.getOrNull(i) ?: 0),
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                    fontFamily = InterFamily,
                    modifier = Modifier.width(44.dp),
                )
                EqBandSlider(
                    value = level.toFloat(),
                    range = lo..hi,
                    onValueChange = { controller.setBandLevel(i, it.roundToInt().toShort()) },
                    modifier = Modifier.weight(1f),
                )
                Text(
                    "${level / 100} dB",
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    fontFamily = InterFamily,
                    modifier = Modifier.width(44.dp),
                )
            }
        }
    }
}

@Composable
private fun EqEffectRow(
    label: String,
    description: String,
    on: Boolean,
    onToggle: (Boolean) -> Unit,
    enabled: Boolean = true,
) {
    val palette = LocalGlassPalette.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = palette.text, fontSize = 15.sp, fontWeight = FontWeight.Medium, fontFamily = InterFamily)
            Text(description, color = palette.textSecondary, fontSize = 12.sp, fontFamily = InterFamily)
        }
        IosSwitch(
            checked = on,
            onCheckedChange = onToggle,
            enabled = enabled,
            modifier = Modifier.padding(start = 8.dp),
        )
    }
}

/** v1.2.2 — a deterministic horizontal EQ slider. Material3's Slider
 * rendered unpredictably inside the glass card (white bar + dot on the
 * right in the user's screenshot); this one draws its own track, a centre
 * 0 dB tick, a fill from the centre to the thumb, and a white thumb
 * exactly at the value. Tap or drag anywhere on the row. */
@Composable
private fun EqBandSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val density = LocalDensity.current
    val trackH = 4.dp
    val thumbSize = 20.dp
    BoxWithConstraints(
        modifier = modifier
            .height(28.dp)
            .pointerInput(range) {
                val setFrom = { x: Float ->
                    val f = (x / size.width).coerceIn(0f, 1f)
                    onValueChange(range.start + f * (range.endInclusive - range.start))
                }
                coroutineScope {
                    launch {
                        detectTapGestures { offset -> setFrom(offset.x) }
                    }
                    launch {
                        detectHorizontalDragGestures(
                            onDragStart = { offset -> setFrom(offset.x) },
                            onHorizontalDrag = { change, _ -> setFrom(change.position.x) },
                        )
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val widthPx = with(density) { maxWidth.toPx() }
        val thumbPx = with(density) { thumbSize.toPx() }
        val frac = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
        val centreFrac = ((0f - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
        // The thumb centre travels from thumbPx/2 to widthPx - thumbPx/2.
        val travelPx = widthPx - thumbPx
        val thumbCenterPx = thumbPx / 2 + frac * travelPx
        val centrePx = thumbPx / 2 + centreFrac * travelPx
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(trackH)
                .clip(CircleShape)
                .background(palette.trackInactive),
        ) {
            // Fill from the 0 dB centre to the thumb.
            val fillLeftPx = minOf(thumbCenterPx, centrePx)
            val fillWidthPx = abs(thumbCenterPx - centrePx)
            Box(
                modifier = Modifier
                    .offset(x = with(density) { fillLeftPx.toDp() })
                    .width(with(density) { fillWidthPx.toDp() })
                    .height(trackH)
                    .background(palette.text, CircleShape),
            )
            // Centre 0 dB tick (same height as the track: the parent clips).
            Box(
                modifier = Modifier
                    .offset(x = with(density) { (centrePx - 1.dp.toPx()).toDp() })
                    .width(2.dp)
                    .height(trackH)
                    .background(palette.textSecondary, CircleShape),
            )
        }
        // The thumb is centred in the row by BoxWithConstraints, so the
        // offset is measured from the centre, not from the left edge.
        Box(
            modifier = Modifier
                .offset(x = with(density) { ((frac - 0.5f) * travelPx).toDp() })
                .size(thumbSize)
                .background(Color.White, CircleShape)
                .border(1.dp, palette.borderSoft, CircleShape),
        )
    }
}

private fun freqLabel(hz: Int): String =
    if (hz >= 1000) "${hz / 1000}k" else if (hz > 0) "$hz" else ""

@Composable
fun EqualizerDialog(controller: PlayerController, backdrop: PrismalBackdrop, onDismiss: () -> Unit) {
    DialogShell(backdrop, onDismiss) {
        DialogTitle("Equalizer")
        Spacer(modifier = Modifier.height(6.dp))
        EqualizerControls(controller)
    }
}

@Composable
fun SpeedControls(controller: PlayerController) {
    val speed by controller.speed.collectAsState()
    val options = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        options.forEach { s ->
            GlassChip(
                if (s == 1f) "1x" else "${s}x",
                speed == s,
            ) { controller.setSpeed(s) }
        }
    }
}

@Composable
fun SpeedDialog(controller: PlayerController, backdrop: PrismalBackdrop, onDismiss: () -> Unit) {
    val palette = LocalGlassPalette.current
    DialogShell(backdrop, onDismiss) {
        DialogTitle("Playback speed")
        Spacer(modifier = Modifier.height(10.dp))
        SpeedControls(controller)
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            "Applies to the track that is playing now and the next ones.",
            color = palette.textMuted,
            fontSize = 12.sp,
            fontFamily = InterFamily,
        )
    }
}

@Composable
fun LyricsDialog(
    track: PlayableTrack,
    backdrop: PrismalBackdrop,
    onDismiss: () -> Unit,
    progressMs: Int = 0,
) {
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    var plain by remember { mutableStateOf<String?>(null) }
    var synced by remember { mutableStateOf<List<Pair<Int, String>>?>(null) }
    var source by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(track.id) {
        loading = true
        plain = null
        synced = null
        source = ""
        // v1.3 — LRCLIB first (synced lines when available, else plain),
        // embedded ID3 USLT lyrics as the fallback, as before.
        val online = runCatching { fetchLyrics(track.artist, track.title) }.getOrNull()
        if (online != null) {
            synced = online.synced
            plain = online.plain
            source = "LRCLIB"
        }
        if (synced == null && plain == null) {
            plain = readEmbeddedLyrics(context, track)
            source = "Embedded"
        }
        loading = false
    }
    val currentLine = synced?.let { lines ->
        lines.indexOfLast { it.first <= progressMs }.takeIf { it >= 0 }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(currentLine) {
        if (currentLine != null) {
            listState.scrollToItem(currentLine.coerceAtMost((synced?.size ?: 1) - 1))
        }
    }
    DialogShell(backdrop, onDismiss) {
        DialogTitle("Lyrics")
        Text(
            track.title,
            color = palette.textSecondary,
            fontSize = 13.sp,
            fontFamily = InterFamily,
        )
        Spacer(modifier = Modifier.height(12.dp))
        when {
            loading -> Text("Reading lyrics…", color = palette.textMuted, fontSize = 14.sp, fontFamily = InterFamily)
            synced != null -> {
                LazyColumn(
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.heightIn(max = 420.dp).fillMaxWidth(),
                ) {
                    itemsIndexed(synced!!) { idx, (_, line) ->
                        Text(
                            line,
                            color = if (idx == currentLine) palette.text else palette.textMuted,
                            fontSize = if (idx == currentLine) 17.sp else 15.sp,
                            fontWeight = if (idx == currentLine) FontWeight.Bold else FontWeight.Normal,
                            fontFamily = InterFamily,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text("Synced lyrics · LRCLIB", color = palette.textMuted, fontSize = 11.sp, fontFamily = InterFamily)
            }
            plain != null -> {
                Text(plain!!, color = palette.text, fontSize = 15.sp, fontFamily = InterFamily)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    if (source == "LRCLIB") "Lyrics · LRCLIB" else "Embedded lyrics",
                    color = palette.textMuted,
                    fontSize = 11.sp,
                    fontFamily = InterFamily,
                )
            }
            else -> Text(
                "No lyrics for this track.",
                color = palette.textMuted,
                fontSize = 14.sp,
                fontFamily = InterFamily,
            )
        }
    }
}

private fun formatSize(bytes: Long): String = when {
    bytes <= 0 -> "—"
    bytes < 1_024 -> "$bytes B"
    bytes < 1_024 * 1_024 -> "%.1f KB".format(bytes / 1_024.0)
    else -> "%.1f MB".format(bytes / (1_024.0 * 1_024.0))
}

@Composable
fun SongDetailsDialog(
    controller: PlayerController,
    track: PlayableTrack,
    backdrop: PrismalBackdrop,
    onDismiss: () -> Unit,
    onRename: (PlayableTrack) -> Unit,
    onShare: (PlayableTrack) -> Unit,
    onAddToPlaylist: (PlayableTrack) -> Unit = {},
    // v1.2.2 — queue + tag-edit actions (optional, default no-op so
    // existing callers keep compiling).
    onPlayNext: (PlayableTrack) -> Unit = {},
    onAddToQueue: (PlayableTrack) -> Unit = {},
    onEditTags: (PlayableTrack) -> Unit = {},
) {
    val palette = LocalGlassPalette.current
    DialogShell(backdrop, onDismiss) {
        DialogTitle("Song details")
        Spacer(modifier = Modifier.height(10.dp))
        val rows = buildList {
            add("Title" to controller.displayTitle(track))
            add("Artist" to track.artist)
            add("Album" to track.album.ifBlank { "—" })
            add("Duration" to formatTime(track.durationMs))
            if (track.isDemo) {
                add("Source" to "Built-in demo track")
            } else {
                add("File" to track.displayName.ifBlank { "—" })
                add("Folder" to track.folder.ifBlank { "—" })
                add("Size" to formatSize(track.fileSize))
            }
        }
        rows.forEach { (label, value) ->
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                Text(
                    label,
                    color = palette.textMuted,
                    fontSize = 13.sp,
                    fontFamily = InterFamily,
                    modifier = Modifier.width(78.dp),
                )
                Text(
                    value,
                    color = palette.text,
                    fontSize = 14.sp,
                    fontFamily = InterFamily,
                    modifier = Modifier.weight(1f),
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        // v1.2.2 — FlowRow so the chips wrap instead of overflowing the
        // dialog when all actions are present.
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            GlassChip("Rename") { onRename(track) }
            GlassChip("Add to playlist") { onAddToPlaylist(track) }
            GlassChip("Play next") { onPlayNext(track) }
            GlassChip("Add to queue") { onAddToQueue(track) }
            if (!track.isDemo) {
                GlassChip("Share") { onShare(track) }
                GlassChip("Edit tags") { onEditTags(track) }
            }
        }
        // v1.3 — open this song in Spotify / YouTube / Deezer (app when
        // installed, else web). No login, no playback claim — just a link.
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            "Open in",
            color = palette.textMuted,
            fontSize = 12.sp,
            fontFamily = InterFamily,
        )
        Spacer(modifier = Modifier.height(8.dp))
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val ctx = LocalContext.current
            val q = "${controller.displayTitle(track)} ${track.artist}"
            GlassChip("Spotify") { openInSpotify(ctx, q) }
            GlassChip("YouTube") { openInYouTube(ctx, q) }
            GlassChip("Deezer") { openInDeezer(ctx, q) }
        }
    }
}
