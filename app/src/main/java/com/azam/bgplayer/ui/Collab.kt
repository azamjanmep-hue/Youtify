package com.azam.bgplayer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.azam.bgplayer.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

const val BUILD_YEAR = "2026"
private val MepsGreen = Color(0xFF8CC63F)

/** Version name from the installed package, so it always matches build.gradle. */
@Composable
fun appVersion(): String {
    val ctx = LocalContext.current
    return remember {
        runCatching { ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName }
            .getOrNull() ?: "-"
    }
}

/** The two logos with an × between them. */
@Composable
private fun CollabLogos(xAlpha: Float = 1f, xRotation: Float = 0f, leftAlpha: Float = 1f, rightAlpha: Float = 1f) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center) {
        Image(
            painterResource(R.drawable.logo_full), "Youtify",
            Modifier.size(92.dp).alpha(leftAlpha)
        )
        Text(
            "×", color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Light,
            modifier = Modifier.padding(horizontal = 14.dp).alpha(xAlpha).rotate(xRotation)
        )
        Box(
            Modifier
                .alpha(rightAlpha)
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .padding(horizontal = 12.dp, vertical = 14.dp)
        ) {
            Image(
                painterResource(R.drawable.meps_logo), "MEP Solutions",
                Modifier.width(140.dp), contentScale = ContentScale.FillWidth
            )
        }
    }
}

// ───────────────────────────── Launch splash ─────────────────────────────

/** Youtify × MEP Solutions intro. Plays once per launch, then fades away and calls [onDone]. */
@Composable
fun CollabSplash(onDone: () -> Unit) {
    val left = remember { Animatable(0f) }
    val right = remember { Animatable(0f) }
    val x = remember { Animatable(0f) }
    val text = remember { Animatable(0f) }
    val whole = remember { Animatable(1f) }

    LaunchedEffect(Unit) {
        launch { left.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }
        launch { delay(250); right.animateTo(1f, tween(600, easing = FastOutSlowInEasing)) }
        launch { delay(600); x.animateTo(1f, tween(500, easing = FastOutSlowInEasing)) }
        delay(1000)
        text.animateTo(1f, tween(500, easing = LinearEasing))
        delay(1300)
        whole.animateTo(0f, tween(450))
        onDone()
    }

    Box(
        Modifier
            .fillMaxSize()
            .alpha(whole.value)
            .background(Brush.verticalGradient(listOf(Color(0xFF1A0B1E), Bg, Color(0xFF07140A))))
            // Swallow taps so nothing underneath reacts while the intro plays.
            .clickable(remember { MutableInteractionSource() }, indication = null) {},
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.scale(0.92f + 0.08f * whole.value)
        ) {
            Box(Modifier.scale(0.85f + 0.15f * left.value)) {
                CollabLogos(
                    xAlpha = x.value,
                    xRotation = (1f - x.value) * -180f,
                    leftAlpha = left.value,
                    rightAlpha = right.value
                )
            }
            Spacer(Modifier.height(28.dp))
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.alpha(text.value)
            ) {
                Text(
                    "IN COLLABORATION WITH", color = Dim, fontSize = 12.sp,
                    letterSpacing = 3.sp, fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.height(6.dp))
                Text("MEP Solutions", color = MepsGreen, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Beyond Engineering...", color = Dim, fontSize = 13.sp, fontStyle = FontStyle.Italic)
            }
        }
        Text(
            "v${appVersion()}  •  $BUILD_YEAR", color = Dim.copy(alpha = 0.6f), fontSize = 11.sp,
            modifier = Modifier.align(Alignment.BottomCenter).systemBarsPadding().padding(bottom = 24.dp).alpha(text.value)
        )
    }
}

// ───────────────────────────── About the creator ─────────────────────────────

@Composable
fun CreatorScreen(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val version = appVersion()

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF2A0A1A), Bg, Bg)))
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, "Back") }
                Text("About the Creator", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }

            // Photo in a gradient ring frame
            Spacer(Modifier.height(12.dp))
            Box(
                Modifier
                    .size(188.dp)
                    .clip(CircleShape)
                    .background(Brush.sweepGradient(listOf(Accent, Accent2, MepsGreen, Accent))),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painterResource(R.drawable.creator_photo), "Azam Jan",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(176.dp)
                        .clip(CircleShape)
                        .border(4.dp, Bg, CircleShape)
                )
            }
            Spacer(Modifier.height(16.dp))
            Text("Azam Jan", fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            Text("Pir Azam Jan Sarhandi", color = Dim, fontSize = 13.sp)
            Spacer(Modifier.height(6.dp))
            Text(
                "Senior Planning Engineer  •  MEP Solutions", color = MepsGreen,
                fontSize = 14.sp, fontWeight = FontWeight.SemiBold
            )
            Text("Creator & Developer of Youtify", color = Accent, fontSize = 13.sp, fontWeight = FontWeight.Medium)

            Spacer(Modifier.height(20.dp))
            InfoCard("A note from me ✍️") {
                Body(
                    "Hi, I'm Azam. 👋\n\n" +
                        "By profession I'm a planner, but honestly I've never been able to sit still. " +
                        "I love to travel. I've been to all four provinces of Pakistan (Punjab, Sindh, " +
                        "Khyber Pakhtunkhwa and Balochistan) and to Kashmir too. Every road taught me something new.\n\n" +
                        "I like making things with my own hands. I built an incubator, raised birds and chickens, " +
                        "grew plants, installed CCTV cameras and solar systems, worked on road construction, and made 3D drawings " +
                        "and 2D plans. And a lot more stuff along the way.\n\n" +
                        "Youtify is one more of those things. I made it because I love music and wanted it to keep " +
                        "playing with the screen off. If it makes your day a little better, then it was worth every " +
                        "late night. 🎧\n\n" +
                        "Thank you for listening.",
                    italic = false
                )
                Spacer(Modifier.height(12.dp))
                Text("— Azam", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
                    fontStyle = FontStyle.Italic)
            }

            Spacer(Modifier.height(24.dp))
            Box(Modifier.scale(0.8f)) { CollabLogos() }
            Spacer(Modifier.height(12.dp))
            Text("Youtify × MEP Solutions", fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Text("Version $version  •  Built in $BUILD_YEAR", color = Dim, fontSize = 13.sp)
            Text("Made with ♥ in Lahore, Pakistan", color = Dim, fontSize = 12.sp, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun InfoCard(title: String, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Card)
            .padding(16.dp)
    ) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White)
        Spacer(Modifier.height(8.dp))
        content()
    }
}

@Composable
private fun Body(text: String, italic: Boolean = false) {
    Text(
        text, color = Color(0xFFD6D6D6), fontSize = 14.sp, lineHeight = 21.sp,
        fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal
    )
}
