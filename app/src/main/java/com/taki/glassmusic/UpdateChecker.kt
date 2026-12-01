package com.taki.glassmusic

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

// v1.3.9 — in-app updates, GetGo-style: the app checks GitHub Releases for
// the public repo takidz507/glass-music, notifies when a new version lands,
// and downloads + installs the APK itself. No Play Store, no account.
// Until the releases repo exists, the check honestly reports NotSetUp —
// nothing is faked.

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val version: String, val downloadUrl: String) : UpdateState
    data object NotSetUp : UpdateState
    data object Error : UpdateState
}

private const val UPDATE_RELEASES_URL =
    "https://api.github.com/repos/takidz507/glass-music/releases/latest"

private fun compareVersions(a: String, b: String): Int {
    val pa = a.trim().split(".").map { it.toIntOrNull() ?: 0 }
    val pb = b.trim().split(".").map { it.toIntOrNull() ?: 0 }
    val n = maxOf(pa.size, pb.size)
    for (i in 0 until n) {
        val d = (pa.getOrElse(i) { 0 }) - (pb.getOrElse(i) { 0 })
        if (d != 0) return d
    }
    return 0
}

suspend fun fetchLatestRelease(currentVersion: String): UpdateState =
    withContext(Dispatchers.IO) {
        try {
            val conn = (URL(UPDATE_RELEASES_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty("User-Agent", "GlassMusic/1.3.10 (Android)")
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            when (conn.responseCode) {
                HttpURLConnection.HTTP_NOT_FOUND -> return@withContext UpdateState.NotSetUp
                HttpURLConnection.HTTP_OK -> Unit
                else -> return@withContext UpdateState.Error
            }
            val json = conn.inputStream.bufferedReader().use { it.readText() }
            val root = JSONObject(json)
            val latest = root.optString("tag_name").removePrefix("v").trim()
            if (latest.isBlank()) return@withContext UpdateState.Error
            if (compareVersions(latest, currentVersion) <= 0) {
                return@withContext UpdateState.UpToDate
            }
            val assets = root.optJSONArray("assets")
            var url: String? = null
            for (i in 0 until (assets?.length() ?: 0)) {
                val asset = assets?.optJSONObject(i) ?: continue
                if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                    url = asset.optString("browser_download_url")
                    break
                }
            }
            if (url.isNullOrBlank()) return@withContext UpdateState.Error
            UpdateState.Available(latest, url)
        } catch (_: Exception) {
            UpdateState.Error
        }
    }

suspend fun downloadUpdateApk(
    context: Context,
    url: String,
    onProgress: (downloaded: Long, total: Long) -> Unit,
): File? = withContext(Dispatchers.IO) {
    try {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            setRequestProperty("User-Agent", "GlassMusic/1.3.10 (Android)")
            instanceFollowRedirects = true
        }
        if (conn.responseCode != HttpURLConnection.HTTP_OK) return@withContext null
        val total = conn.contentLengthLong.takeIf { it > 0 } ?: -1L
        val file = File(context.cacheDir, "glass-music-update.apk")
        if (file.exists()) file.delete()
        var downloaded = 0L
        conn.inputStream.use { input ->
            file.outputStream().use { out ->
                val buf = ByteArray(8192)
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    out.write(buf, 0, n)
                    downloaded += n
                    onProgress(downloaded, total)
                }
            }
        }
        if (file.length() == 0L) {
            file.delete()
            return@withContext null
        }
        file
    } catch (_: Exception) {
        null
    }
}

fun installUpdateApk(context: Context, file: File) {
    val uri: Uri = FileProvider.getUriForFile(
        context, "com.taki.glassmusic.fileprovider", file,
    )
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(intent)
}

fun postUpdateNotification(context: Context, version: String) {
    if (Build.VERSION.SDK_INT >= 33 &&
        ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.POST_NOTIFICATIONS,
        ) != PackageManager.PERMISSION_GRANTED
    ) return
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    manager.createNotificationChannel(
        NotificationChannel(
            "glass_music_updates", "Updates", NotificationManager.IMPORTANCE_DEFAULT,
        ),
    )
    val open = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val pending = PendingIntent.getActivity(
        context, 0, open,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val notification = NotificationCompat.Builder(context, "glass_music_updates")
        .setSmallIcon(R.mipmap.ic_launcher)
        .setContentTitle("Glass Music update available")
        .setContentText("Version $version is ready — tap to open and download it.")
        .setContentIntent(pending)
        .setAutoCancel(true)
        .build()
    manager.notify(9001, notification)
}
