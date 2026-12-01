package com.taki.glassmusic

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.styropyr0.prismal.PrismalBackdrop
import kotlin.math.roundToInt

// ---------------------------------------------------------------------------
// v1.2 — Up Next queue. Long-press a row and drag it up/down to reorder
// (rows are a fixed 64.dp so the drag math is exact); X removes an item;
// "Clear" keeps only the track that is playing now.
// ---------------------------------------------------------------------------

private val QueueRowHeight = 64.dp

@Composable
fun QueueScreen(
    controller: PlayerController,
    backdrop: PrismalBackdrop,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val tracks by controller.tracks.collectAsState()
    val queue by controller.queue.collectAsState()
    val queuePos by controller.queuePos.collectAsState()
    val isPlaying by controller.isPlaying.collectAsState()
    val byId = tracks.associateBy { it.id }
    val current = queue.getOrNull(queuePos)?.let { byId[it] }
    val upNext = queue.drop(queuePos + 1).mapNotNull { byId[it] }

    val density = LocalDensity.current
    val rowHeightPx = with(density) { QueueRowHeight.toPx() }
    var draggedPos by remember { mutableStateOf<Int?>(null) }
    var dragOffset by remember { mutableFloatStateOf(0f) }

    // v1.2.2 — NO header row here: the app header (back arrow + "Up Next" +
    // "Clear") already lives in GlassMusicApp. The old second header
    // duplicated it, same as the Settings screen.
    // System back closes the queue (it used to do nothing here).
    androidx.activity.compose.BackHandler(onBack = onBack)

    Column(modifier = modifier.fillMaxSize()) {
        if (current != null) {
            Text("Now playing", color = palette.textMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold, fontFamily = InterFamily)
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.rowSelectedBg, RoundedCornerShape(16.dp))
                    .padding(10.dp),
            ) {
                // v1.3 — real album art for the current track.
                ArtworkImage(current, 48.dp, 26.dp, 10.dp)
                Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                    Text(controller.displayTitle(current), color = palette.text, fontWeight = FontWeight.Bold, fontSize = 15.sp, fontFamily = InterFamily)
                    Text(current.artist, color = palette.textSecondary, fontSize = 12.sp, fontFamily = InterFamily)
                }
                Icon(
                    if (isPlaying) Icons.Filled.MusicNote else Icons.Filled.PlayArrow,
                    null, tint = palette.text, modifier = Modifier.size(22.dp),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }

        Text(
            "Up next (${upNext.size}) — long-press a row to drag it",
            color = palette.textMuted,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            fontFamily = InterFamily,
        )
        Spacer(modifier = Modifier.height(6.dp))

        if (upNext.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(top = 32.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "Nothing queued — play a song and the rest of\nthe list follows it here.",
                    color = palette.textMuted,
                    fontSize = 14.sp,
                    fontFamily = InterFamily,
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                itemsIndexed(upNext, key = { _, t -> t.id }) { pos, track ->
                    val absolutePos = queuePos + 1 + pos
                    val isDragged = draggedPos == pos
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(QueueRowHeight)
                            .zIndex(if (isDragged) 1f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragged) dragOffset else 0f
                                shadowElevation = if (isDragged) 12f else 0f
                            }
                            .background(
                                if (isDragged) palette.chipBg else palette.rowBg,
                                RoundedCornerShape(14.dp),
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .pointerInput(track.id) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = {
                                        draggedPos = pos
                                        dragOffset = 0f
                                    },
                                    onDragEnd = {
                                        draggedPos = null
                                        dragOffset = 0f
                                    },
                                    onDragCancel = {
                                        draggedPos = null
                                        dragOffset = 0f
                                    },
                                    onDrag = { _, dragAmount ->
                                        dragOffset += dragAmount.y
                                        val cur = draggedPos ?: return@detectDragGesturesAfterLongPress
                                        when {
                                            dragOffset > rowHeightPx && cur < upNext.size - 1 -> {
                                                controller.reorderQueue(queuePos + 1 + cur, queuePos + 2 + cur)
                                                draggedPos = cur + 1
                                                dragOffset -= rowHeightPx
                                            }
                                            dragOffset < -rowHeightPx && cur > 0 -> {
                                                controller.reorderQueue(queuePos + 1 + cur, queuePos + cur)
                                                draggedPos = cur - 1
                                                dragOffset += rowHeightPx
                                            }
                                        }
                                    },
                                )
                            }
                            .clickable { controller.playQueuePos(absolutePos) }
                            .padding(horizontal = 10.dp),
                    ) {
                        Icon(
                            Icons.Filled.DragHandle, "Drag to reorder",
                            tint = palette.textMuted, modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        // v1.3 — real album art in queue rows.
                        ArtworkImage(track, 44.dp, 24.dp, 9.dp)
                        Column(modifier = Modifier.weight(1f).padding(start = 12.dp)) {
                            Text(
                                controller.displayTitle(track),
                                color = palette.text,
                                fontWeight = FontWeight.SemiBold,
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
                        Text(
                            formatTime(track.durationMs),
                            color = palette.textMuted,
                            fontSize = 12.sp,
                            fontFamily = InterFamily,
                        )
                        IconButton(
                            onClick = { controller.removeFromQueue(absolutePos) },
                            modifier = Modifier.size(36.dp),
                        ) {
                            Icon(Icons.Filled.Close, "Remove", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}
