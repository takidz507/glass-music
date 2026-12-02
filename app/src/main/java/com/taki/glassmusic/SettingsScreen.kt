package com.taki.glassmusic

import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.styropyr0.prismal.PrismalBackdrop

// ---------------------------------------------------------------------------
// v1.2 — Settings, one home for: equalizer + bass boost, playback speed,
// sleep timer, live capsule (in-app pill on/off + system Live Updates page),
// "Set as default music app" (opens the system Default Apps page — Android
// has no official default-music role, so the app cannot set itself
// directly), and version info. Same glass language as the rest of the app.
// ---------------------------------------------------------------------------

@Composable
fun SettingsSectionTitle(text: String) {
    val palette = LocalGlassPalette.current
    Text(
        text,
        color = palette.text,
        fontSize = 16.sp,
        fontWeight = FontWeight.Bold,
        fontFamily = InterFamily,
    )
}

@Composable
fun SettingsNote(text: String) {
    val palette = LocalGlassPalette.current
    Text(
        text,
        color = palette.textMuted,
        fontSize = 12.sp,
        fontFamily = InterFamily,
    )
}

@Composable
fun SettingsScreen(
    controller: PlayerController,
    backdrop: PrismalBackdrop,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val capsuleEnabled by controller.capsuleEnabled.collectAsState()
    val darkMode by controller.darkMode.collectAsState()
    BackHandler(onBack = onBack)

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
    ) {
        // v1.2.2 — NO header row here: the app header (back arrow + "Settings")
        // already lives in GlassMusicApp. The old second "← Settings" row
        // duplicated it (user's screenshot).
        // Appearance — dark mode (label in English, as the user asked).
        GlassBox(backdrop = backdrop, corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "dark mode",
                            color = palette.text,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = InterFamily,
                        )
                        SettingsNote("ON = dark theme. OFF = light theme.")
                    }
                    IosSwitch(
                        checked = darkMode,
                        onCheckedChange = { controller.setDarkMode(it) },
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))

        // Equalizer.
        GlassBox(backdrop = backdrop, corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                SettingsSectionTitle("Equalizer")
                Spacer(modifier = Modifier.height(10.dp))
                EqualizerControls(controller)
            }
        }
        Spacer(modifier = Modifier.height(14.dp))

        // Playback speed.
        GlassBox(backdrop = backdrop, corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                SettingsSectionTitle("Playback speed")
                Spacer(modifier = Modifier.height(10.dp))
                SpeedControls(controller)
            }
        }
        Spacer(modifier = Modifier.height(14.dp))

        // Sleep timer.
        GlassBox(backdrop = backdrop, corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                SettingsSectionTitle("Sleep timer")
                Spacer(modifier = Modifier.height(10.dp))
                SleepTimerControls(controller)
            }
        }
        Spacer(modifier = Modifier.height(14.dp))

        // Live capsule.
        GlassBox(backdrop = backdrop, corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                SettingsSectionTitle("Live capsule")
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "In-app capsule",
                            color = palette.text,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = InterFamily,
                        )
                        SettingsNote("Floating glass pill at the top while a song plays.")
                    }
                    IosSwitch(
                        checked = capsuleEnabled,
                        onCheckedChange = { controller.setCapsuleEnabled(it) },
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    "System capsule (Live Updates)",
                    color = palette.text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = InterFamily,
                )
                Spacer(modifier = Modifier.height(4.dp))
                SettingsNote(
                    if (Build.VERSION.SDK_INT >= 36) {
                        "Android 16 shows the playing song as a Live Updates capsule " +
                            "(Fluid Cloud / Live Alerts on ColorOS 16) while music plays."
                    } else {
                        "Live Updates capsules need Android 16. On this phone the " +
                            "media notification below is the player instead."
                    },
                )
                Spacer(modifier = Modifier.height(10.dp))
                GlassChip("Open notification settings") {
                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    }
                    context.startActivity(intent)
                }
                Spacer(modifier = Modifier.height(6.dp))
                SettingsNote(
                    "The Live Alerts switch itself is a system setting — " +
                        "the app can only open this page for you.",
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))

        // Default music app.
        GlassBox(backdrop = backdrop, corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                SettingsSectionTitle("Default music app")
                Spacer(modifier = Modifier.height(6.dp))
                SettingsNote(
                    "Android has no official “default music player” role. " +
                        "Glass Music registers for audio files, so the system offers it " +
                        "when you open one — pick your defaults on the system page.",
                )
                Spacer(modifier = Modifier.height(10.dp))
                GlassChip("Set as default music app") {
                    context.startActivity(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))

        // v1.3.6 — Online: Jamendo client_id is now baked in (the
        // developer's own free key) — no key field anywhere in the app.
        GlassBox(backdrop = backdrop, corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                SettingsSectionTitle("Online")
                Spacer(modifier = Modifier.height(6.dp))
                SettingsNote(
                    "Search uses Deezer, iTunes and YouTube — no keys, no login. " +
                        "YouTube tracks are full-length. Audius full tracks are " +
                        "indie/discovery. Previews are 30 seconds. Jamendo full " +
                        "tracks are CC-licensed.",
                )
            }
        }
        Spacer(modifier = Modifier.height(14.dp))

        // Version.
        GlassBox(backdrop = backdrop, corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                Text(
                    "Glass Music 1.3.22",
                    color = palette.text,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = InterFamily,
                )
                SettingsNote("Version code 28 • Prismal liquid glass • Inter")
            }
        }
        Spacer(modifier = Modifier.height(14.dp))

        // v1.3.9 — Updates (GetGo-style), at the very bottom: check GitHub
        // Releases, get notified when a new version lands, download +
        // install it from here. No Play Store, no account.
        val updateState by controller.updateState.collectAsState()
        val updateProgress by controller.updateDownloadProgress.collectAsState()
        GlassBox(backdrop = backdrop, corner = 24.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(18.dp)) {
                SettingsSectionTitle("Updates")
                Spacer(modifier = Modifier.height(6.dp))
                SettingsNote(
                    "You'll get a notification when a new version is " +
                        "available — download and install it from here.",
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    when (val s = updateState) {
                        UpdateState.Idle -> "Not checked yet."
                        UpdateState.Checking -> "Checking for updates…"
                        UpdateState.UpToDate -> "You're on the latest version."
                        is UpdateState.Available -> "Version ${s.version} is available."
                        UpdateState.NotSetUp -> "Update check isn't set up yet — the releases page is coming."
                        UpdateState.Error -> "Couldn't check right now — try again."
                    },
                    color = palette.text,
                    fontSize = 14.sp,
                    fontFamily = InterFamily,
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassChip("Check for updates") {
                        controller.checkForUpdates(manual = true)
                    }
                    if (updateState is UpdateState.Available) {
                        GlassChip("Download update") {
                            controller.downloadUpdate()
                        }
                    }
                }
                if (updateProgress != null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { updateProgress ?: 0f },
                        modifier = Modifier.fillMaxWidth(),
                        color = palette.text,
                        trackColor = palette.chipBg,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    SettingsNote("Downloading… ${((updateProgress ?: 0f) * 100).toInt()}%")
                }
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}
