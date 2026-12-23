package com.example.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.model.GameLanguage
import com.example.game.model.Localization
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.PaperOffWhite
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.VoidBlack
import kotlinx.coroutines.delay
import kotlin.math.sin

/**
 * Animated cinematic intro sequence styled as a gritty CRT film reel opening
 * before stepping into the basement radio booth.
 */
@Composable
fun IntroScreen(
    language: GameLanguage,
    onFinish: () -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        delay(3400)
        step = 1
        delay(3600)
        step = 2
        delay(3600)
        onFinish()
    }

    val inf = rememberInfiniteTransition(label = "intro_anim")
    val zoom by inf.animateFloat(
        initialValue = 1.04f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(tween(11000, easing = LinearEasing), RepeatMode.Reverse),
        label = "zoom"
    )
    val panX by inf.animateFloat(
        initialValue = -28f,
        targetValue = 28f,
        animationSpec = infiniteRepeatable(tween(11000, easing = LinearEasing), RepeatMode.Reverse),
        label = "pan"
    )
    val wavePhase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "wave"
    )
    val recBlink by inf.animateFloat(
        initialValue = 0.25f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
        label = "blink"
    )

    val lineKey = when (step) {
        0 -> "intro_line_1"
        1 -> "intro_line_2"
        else -> "intro_line_3"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack)
    ) {
        // Ken Burns animated booth film still
        Image(
            painter = painterResource(id = R.drawable.img_intro_booth),
            contentDescription = "Basement radio booth intro",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoom
                    scaleY = zoom
                    translationX = panX
                    alpha = 0.72f
                }
        )

        // Cold vignette + CRT scanlines
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, VoidBlack.copy(alpha = 0.88f)),
                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                    radius = size.maxDimension * 0.62f
                )
            )
            var y = 0f
            while (y < size.height) {
                drawLine(
                    color = Color.Black.copy(alpha = 0.22f),
                    start = Offset(0f, y),
                    end = Offset(size.width, y),
                    strokeWidth = 1.5f
                )
                y += 6f
            }
        }

        // Top REC bar + Skip button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Canvas(modifier = Modifier.height(12.dp).width(12.dp)) {
                    drawCircle(color = AlertCrimson.copy(alpha = recBlink))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "REC · 99.0 MHz · 14 OCT 2026",
                    style = MaterialTheme.typography.labelLarge,
                    color = PhosphorCyan.copy(alpha = 0.88f)
                )
            }

            OutlinedButton(
                onClick = onFinish,
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = PaperOffWhite),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("skip_intro_button")
            ) {
                Text(
                    text = Localization.t(language, "skip_intro"),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        // Bottom cinema subtitles & oscilloscope waveform
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 42.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Live waveform
            Canvas(
                modifier = Modifier
                    .fillMaxWidth(0.56f)
                    .height(34.dp)
                    .border(1.dp, PhosphorCyan.copy(alpha = 0.28f), RoundedCornerShape(2.dp))
                    .background(VoidBlack.copy(alpha = 0.55f))
            ) {
                val path = Path()
                val midY = size.height * 0.5f
                val samples = 64
                for (i in 0..samples) {
                    val t = i.toFloat() / samples
                    val env = sin(t * Math.PI).toFloat()
                    val amp = (sin(t * 22f + wavePhase) * 0.6f + sin(t * 47f - wavePhase * 1.6f) * 0.4f) *
                        midY * 0.78f * env * (if (step == 2) 1.15f else 0.75f)
                    val x = t * size.width
                    val y = midY + amp
                    if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                }
                drawPath(
                    path = path,
                    color = if (step == 2) AlertCrimson else PhosphorCyan,
                    style = Stroke(width = 2.5f, cap = StrokeCap.Round)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            AnimatedContent(
                targetState = lineKey,
                transitionSpec = { fadeIn(tween(500)) togetherWith fadeOut(tween(400)) },
                label = "intro_line"
            ) { key ->
                Text(
                    text = Localization.t(language, key),
                    style = MaterialTheme.typography.titleLarge,
                    color = PaperOffWhite,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(0.84f)
                )
            }

            if (step == 2) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = Localization.t(language, "app_title"),
                    style = MaterialTheme.typography.displayMedium,
                    color = AlertCrimson
                )
            }
        }
    }
}
