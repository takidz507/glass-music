package com.taki.glassmusic

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.styropyr0.prismal.PrismalBackdrop

// ---------------------------------------------------------------------------
// v1.3.3 — SPOTIFY SIGN-IN SCREEN, from the approved mockup (2026-12-01):
// glass card, vinyl disc, "Glass Music" / "Sign in with Spotify", white
// "Continue with Google" pill (G logo) + dark glass "Continue with
// Spotify" pill (Spotify mark), "By continuing you agree to our Terms &
// Privacy Policy" footer. Same glass language, pure-black dark mode,
// palette colours only (the white Google pill is the mockup's own white
// button, black text on it, in both themes).
//
// The user types NOTHING: both buttons open Spotify's own login page
// (Spotify offers the Google / Spotify choice there — its authorize
// endpoint has no "log in with Google" param). No Client ID field
// anywhere; when the build-time SPOTIFY_CLIENT_ID is empty the buttons
// show only "Spotify sign-in isn't set up yet."
// ---------------------------------------------------------------------------

/** Vinyl record: black disc, thin grooves, pale label, red centre dot. */
@Composable
fun VinylDisc(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = size.minDimension
        val c = Offset(s / 2f, s / 2f)
        drawCircle(Color.Black, radius = s / 2f, center = c)
        val ring = Color.White.copy(alpha = 0.22f)
        val thin = s * 0.012f
        drawCircle(ring, radius = s * 0.42f, center = c, style = Stroke(thin))
        drawCircle(ring, radius = s * 0.33f, center = c, style = Stroke(thin))
        drawCircle(ring, radius = s * 0.24f, center = c, style = Stroke(thin))
        drawCircle(Color(0xFFE8E8E8), radius = s * 0.09f, center = c)
        drawCircle(Color(0xFFD43D2A), radius = s * 0.035f, center = c)
    }
}

/** Simplified Google "G": four coloured arcs + the blue bar. */
@Composable
fun GoogleGLogo(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = size.minDimension
        val stroke = s * 0.16f
        val c = Offset(s / 2f, s / 2f)
        val r = s / 2f - stroke / 2f
        val style = Stroke(stroke, cap = StrokeCap.Butt)
        val arcTopLeft = Offset(c.x - r, c.y - r)
        val arcSize = Size(2 * r, 2 * r)
        drawArc(Color(0xFFEA4335), 115f, 115f, false, topLeft = arcTopLeft, size = arcSize, style = style)
        drawArc(Color(0xFFFBBC05), 230f, 80f, false, topLeft = arcTopLeft, size = arcSize, style = style)
        drawArc(Color(0xFF34A853), 310f, 80f, false, topLeft = arcTopLeft, size = arcSize, style = style)
        drawArc(Color(0xFF4285F4), 30f, 85f, false, topLeft = arcTopLeft, size = arcSize, style = style)
        drawLine(
            Color(0xFF4285F4),
            Offset(c.x, c.y),
            Offset(s - stroke / 2f, c.y),
            stroke,
            StrokeCap.Butt,
        )
    }
}

/** Spotify mark: green disc + three black curved lines. */
@Composable
fun SpotifyLogoMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val s = size.minDimension
        val c = Offset(s / 2f, s / 2f)
        drawCircle(Color(0xFF1DB954), radius = s / 2f, center = c)
        val stroke = s * 0.11f
        val style = Stroke(stroke, cap = StrokeCap.Round)
        for (i in 0..2) {
            val cy = s * 0.30f + i * s * 0.20f
            drawArc(Color.Black, -40f, 80f, false, topLeft = Offset(s * 0.02f, cy - s * 0.225f), size = Size(s * 0.96f, s * 0.45f), style = style)
        }
    }
}

@Composable
fun SpotifySignInScreen(
    controller: PlayerController,
    backdrop: PrismalBackdrop,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val context = LocalContext.current
    val signedIn by controller.spotifySignedIn.collectAsState()
    val displayName by controller.spotifyDisplayName.collectAsState()
    val busy by controller.spotifyAuthBusy.collectAsState()
    BackHandler(onBack = onBack)

    Column(
        modifier = modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
    ) {
        GlassBox(backdrop = backdrop, corner = 32.dp, modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                VinylDisc(modifier = Modifier.size(84.dp))
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    "Glass Music",
                    color = palette.text,
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = InterFamily,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Sign in with Spotify",
                    color = palette.textSecondary,
                    fontSize = 16.sp,
                    fontFamily = InterFamily,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(28.dp))
                if (signedIn) {
                    Text(
                        if (displayName.isNotBlank()) "Signed in as $displayName"
                        else "Signed in to Spotify",
                        color = palette.text,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        fontFamily = InterFamily,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    GlassChip("Sign out") {
                        controller.signOutSpotify()
                        Toast.makeText(context, "Signed out of Spotify.", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    // White pill — "Continue with Google" (mockup's white
                    // button; the G logo is drawn, not an asset).
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(Color.White)
                            .border(1.dp, palette.borderSoft, RoundedCornerShape(28.dp))
                            .clickable { controller.startSpotifySignIn(context) },
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            GoogleGLogo(modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                "Continue with Google",
                                color = Color.Black,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = InterFamily,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    // Dark glass pill — "Continue with Spotify".
                    GlassBox(
                        backdrop = backdrop,
                        corner = 28.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp),
                        onClick = { controller.startSpotifySignIn(context) },
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            SpotifyLogoMark(modifier = Modifier.size(26.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                "Continue with Spotify",
                                color = palette.text,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = InterFamily,
                            )
                        }
                    }
                    if (busy) {
                        Spacer(modifier = Modifier.height(16.dp))
                        CircularProgressIndicator(color = palette.text)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            "By continuing you agree to our Terms & Privacy Policy",
            color = palette.textMuted,
            fontSize = 11.sp,
            fontFamily = InterFamily,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
    }
}
