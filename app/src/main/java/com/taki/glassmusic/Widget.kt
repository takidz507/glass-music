package com.taki.glassmusic

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews

// ---------------------------------------------------------------------------
// v1.2.2 — home-screen widget (glass style): track title + artist, prev /
// play-pause / next. RemoteViews only — no Glance, no foreground service
// refactor (too risky for this build).
//
// Honest limit: the widget buttons launch the app (MainActivity handles
// the action intents); there is no background playback service yet, so
// playback itself still lives in the app process.
// ---------------------------------------------------------------------------

class GlassMusicWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        for (id in appWidgetIds) updateWidget(context, appWidgetManager, id)
    }

    companion object {
        // v1.3 — last artwork, held in memory (never persisted): the widget
        // sync in MainActivity loads it (embedded art / artwork URL) and
        // hands it here before updateAll().
        private var lastArt: android.graphics.Bitmap? = null
        private var lastArtId: String? = null

        fun setArt(trackId: String, bmp: android.graphics.Bitmap?) {
            lastArtId = trackId
            lastArt = bmp
        }

        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(
                ComponentName(context, GlassMusicWidgetProvider::class.java),
            )
            for (id in ids) updateWidget(context, manager, id)
        }

        private fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            widgetId: Int,
        ) {
            val prefs = context.getSharedPreferences("glass_music_prefs", Context.MODE_PRIVATE)
            val title = prefs.getString("widget_title", "Glass Music") ?: "Glass Music"
            val artist = prefs.getString("widget_artist", "Tap to open") ?: "Tap to open"
            val playing = prefs.getBoolean("widget_playing", false)
            val trackId = prefs.getString("widget_track_id", "") ?: ""

            val views = RemoteViews(context.packageName, R.layout.widget_glass_music)
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_artist, artist)
            // v1.3 — real album art when it matches the current track.
            if (lastArt != null && lastArtId == trackId) {
                views.setImageViewBitmap(R.id.widget_art, lastArt)
                views.setViewVisibility(R.id.widget_art, android.view.View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_art, android.view.View.GONE)
            }
            views.setImageViewResource(
                R.id.widget_play,
                if (playing) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play,
            )
            views.setOnClickPendingIntent(R.id.widget_prev, actionIntent(context, MainActivity.ACTION_PREV))
            views.setOnClickPendingIntent(R.id.widget_play, actionIntent(context, MainActivity.ACTION_TOGGLE_PLAY))
            views.setOnClickPendingIntent(R.id.widget_next, actionIntent(context, MainActivity.ACTION_NEXT))
            views.setOnClickPendingIntent(R.id.widget_root, openAppIntent(context))
            manager.updateAppWidget(widgetId, views)
        }

        private fun actionIntent(context: Context, action: String): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                this.action = action
            }
            return PendingIntent.getActivity(
                context,
                action.hashCode(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        private fun openAppIntent(context: Context): PendingIntent {
            val intent = Intent(context, MainActivity::class.java).apply {
                action = Intent.ACTION_MAIN
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            return PendingIntent.getActivity(
                context,
                0,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
