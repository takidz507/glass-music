package com.taki.glassmusic

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------
// v1.2 — MediaSession + media notification (the FALLBACK player).
// Works on every phone from minSdk 26, no capsule needed: lock screen +
// notification shade controls. On top of that, Android 16 (API 36) gets a
// Live Updates capsule notification (ProgressStyle + short critical text),
// which ColorOS 16 renders as a Fluid Cloud / Live Alerts capsule at the
// top of the screen. Rendering as a capsule is the SYSTEM's decision — the
// app only posts a standards-compliant Live Update; the Live Alerts system
// toggle itself is user-only (Settings has a button that opens it).
// ---------------------------------------------------------------------------

private const val CHANNEL_ID = "glass_music_playback"
private const val NOTIF_ID_MEDIA = 1
private const val NOTIF_ID_LIVE = 2

class MediaSessionManager(
    private val activity: Activity,
    private val controller: PlayerController,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val notificationManager =
        activity.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private val session: MediaSession = MediaSession(activity, "GlassMusic")

    private var lastLiveUpdateMs = 0L
    private var lastMediaKey: String? = null

    init {
        session.setCallback(object : MediaSession.Callback() {
            override fun onPlay() {
                if (!controller.isPlaying.value) controller.togglePlayPause()
            }

            override fun onPause() {
                if (controller.isPlaying.value) controller.togglePlayPause()
            }

            override fun onSkipToNext() = controller.next()
            override fun onSkipToPrevious() = controller.previous()
            override fun onStop() {
                if (controller.isPlaying.value) controller.togglePlayPause()
            }
        })
        session.isActive = true
        createChannel()
        scope.launch {
            // v1.3 — displayTrack follows the online preview too.
            combine(
                controller.displayTrack,
                controller.isPlaying,
                controller.progressMs,
                controller.durationMs,
            ) { track, playing, progress, duration ->
                track?.let { Quad(it, playing, progress, duration) }
            }.collect { quad ->
                quad ?: return@collect
                updateSession(quad)
                // The media notification has no position in it: re-post it
                // only when the track or the play state changes (the flow
                // ticks every 250 ms for progress — re-posting that often
                // would flicker the shade).
                val key = "${quad.track.id}|${quad.playing}"
                if (key != lastMediaKey) {
                    lastMediaKey = key
                    updateMediaNotification(quad)
                }
                updateLiveNotification(quad)
            }
        }
    }

    private data class Quad(
        val track: PlayableTrack,
        val playing: Boolean,
        val progress: Int,
        val duration: Int,
    )

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Now Playing",
                NotificationManager.IMPORTANCE_LOW,
            ).apply { description = "Playback controls and Live Updates capsule" }
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun actionIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(activity, MainActivity::class.java).apply {
            this.action = action
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        return PendingIntent.getActivity(
            activity, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(activity, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        return PendingIntent.getActivity(
            activity, 10, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    /** v1.3 — real album art when cached, gradient when there is none. */
    private fun trackBitmap(track: PlayableTrack): Bitmap =
        ArtworkCache.get(track.id) ?: gradientBitmap(track)

    private fun updateSession(q: Quad) {
        val title = controller.displayTitle(q.track)
        session.setMetadata(
            MediaMetadata.Builder()
                .putString(MediaMetadata.METADATA_KEY_TITLE, title)
                .putString(MediaMetadata.METADATA_KEY_ARTIST, q.track.artist)
                .putString(MediaMetadata.METADATA_KEY_ALBUM, q.track.album)
                .putLong(MediaMetadata.METADATA_KEY_DURATION, q.duration.toLong())
                .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, trackBitmap(q.track))
                .build(),
        )
        val state = if (q.playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
        session.setPlaybackState(
            PlaybackState.Builder()
                .setActions(
                    PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or
                        PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                        PlaybackState.ACTION_PLAY_PAUSE or PlaybackState.ACTION_STOP,
                )
                .setState(state, q.progress.toLong(), 1f)
                .build(),
        )
    }

    private fun gradientBitmap(track: PlayableTrack): Bitmap {
        val size = 512
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val c0 = track.colors.getOrNull(0) ?: androidx.compose.ui.graphics.Color.Black
        val c1 = track.colors.getOrNull(1) ?: c0
        val paint = Paint().apply {
            shader = LinearGradient(
                0f, 0f, size.toFloat(), size.toFloat(),
                android.graphics.Color.argb(255, (c0.red * 255).toInt(), (c0.green * 255).toInt(), (c0.blue * 255).toInt()),
                android.graphics.Color.argb(255, (c1.red * 255).toInt(), (c1.green * 255).toInt(), (c1.blue * 255).toInt()),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, size.toFloat(), size.toFloat(), paint)
        return bmp
    }

    private fun updateMediaNotification(q: Quad) {
        val title = controller.displayTitle(q.track)
        val playPauseAction = Notification.Action.Builder(
            null,
            if (q.playing) "Pause" else "Play",
            actionIntent(MainActivity.ACTION_TOGGLE_PLAY, 1),
        ).build()
        val notif = Notification.Builder(activity, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText("${q.track.artist} — ${q.track.album}")
            .setLargeIcon(trackBitmap(q.track))
            .setContentIntent(openAppIntent())
            .setOngoing(q.playing)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(
                Notification.Action.Builder(
                    null, "Previous", actionIntent(MainActivity.ACTION_PREV, 2),
                ).build(),
            )
            .addAction(playPauseAction)
            .addAction(
                Notification.Action.Builder(
                    null, "Next", actionIntent(MainActivity.ACTION_NEXT, 3),
                ).build(),
            )
            .setStyle(
                Notification.MediaStyle()
                    .setMediaSession(session.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2),
            )
            .build()
        try {
            notificationManager.notify(NOTIF_ID_MEDIA, notif)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS not granted (API 33+) — nothing to do here.
        }
    }

    /** Android 16 Live Updates capsule. Throttled to ~1 update/second. */
    private fun updateLiveNotification(q: Quad) {
        if (Build.VERSION.SDK_INT < 36) return
        val now = System.currentTimeMillis()
        if (now - lastLiveUpdateMs < 1_000 && q.playing) return
        lastLiveUpdateMs = now
        val title = controller.displayTitle(q.track)
        val percent = if (q.duration > 0) (q.progress * 100 / q.duration).coerceIn(0, 100) else 0
        val style = Notification.ProgressStyle()
            .setProgress(percent)
            .setProgressTrackerIcon(
                android.graphics.drawable.Icon.createWithResource(
                    activity, R.drawable.ic_launcher_foreground,
                ),
            )
        val notif = Notification.Builder(activity, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText("${q.track.artist} — ${formatTime(q.progress)} / ${formatTime(q.duration)}")
            .setContentIntent(openAppIntent())
            .setOngoing(true)
            // v1.2.1 — PROMOTION REQUEST. This is the mechanism on Android
            // 16.0: without the "android.requestPromotedOngoing" extra,
            // ColorOS treats the Live Update as an ordinary ongoing
            // notification and never renders a Fluid Cloud / Live Alerts
            // capsule. (The typed Builder.setRequestPromotedOngoing only
            // exists in SDK 36.1; compileSdk here is 36, so the extras key
            // is used instead.) Posted unconditionally while playing — do
            // NOT gate on canPostPromotedNotifications(): on ColorOS it
            // returns false even when the chip renders (tigerduck PR #126).
            .addExtras(Bundle().apply { putBoolean("android.requestPromotedOngoing", true) })
            .setShortCriticalText("♪ $title")
            .setStyle(style)
            .addAction(
                Notification.Action.Builder(
                    null,
                    if (q.playing) "Pause" else "Play",
                    actionIntent(MainActivity.ACTION_TOGGLE_PLAY, 4),
                ).build(),
            )
            .addAction(
                Notification.Action.Builder(
                    null, "Next", actionIntent(MainActivity.ACTION_NEXT, 5),
                ).build(),
            )
            .build()
        try {
            notificationManager.notify(NOTIF_ID_LIVE, notif)
        } catch (_: SecurityException) {
        }
    }

    fun release() {
        try { notificationManager.cancel(NOTIF_ID_MEDIA) } catch (_: Exception) { }
        try { notificationManager.cancel(NOTIF_ID_LIVE) } catch (_: Exception) { }
        try { session.isActive = false } catch (_: Exception) { }
        try { session.release() } catch (_: Exception) { }
        scope.cancel()
    }
}
