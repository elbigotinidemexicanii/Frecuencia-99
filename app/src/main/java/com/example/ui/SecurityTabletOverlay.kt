package com.example.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.model.CameraFeedId
import com.example.game.model.GamePhase
import com.example.game.model.GameUiState
import com.example.game.model.Localization
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.ConcreteDark
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.PanelSurface
import com.example.ui.theme.PaperOffWhite
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.VoidBlack
import kotlin.math.sin

@Composable
fun SecurityTabletOverlay(
    uiState: GameUiState,
    onSelectCamera: (CameraFeedId) -> Unit,
    onClose: () -> Unit
) {
    val lang = uiState.settings.language
    val active = uiState.activeCamera
    val inf = rememberInfiniteTransition(label = "cctv_anim")
    val blink by inf.animateFloat(
        initialValue = 0.2f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
        label = "blink"
    )
    val drift by inf.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(tween(4200), RepeatMode.Restart),
        label = "drift"
    )

    val intruderHere = uiState.intruderAlertActive && (
        (active == CameraFeedId.CAM_01_EXTERIOR && uiState.phase == GamePhase.INTRUDERS_INCOMING) ||
            (active == CameraFeedId.CAM_04_STAIRS && uiState.phase == GamePhase.HIDE_UNDER_DESK)
        )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.84f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = ConcreteDark,
            border = BorderStroke(2.dp, if (uiState.intruderAlertActive) AlertCrimson else BorderSteel),
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .fillMaxHeight(0.84f)
                .padding(8.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Videocam, contentDescription = null, tint = PhosphorCyan, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = Localization.t(lang, "tablet_title"),
                            style = MaterialTheme.typography.titleLarge,
                            color = PaperOffWhite
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = uiState.formattedDateTime,
                            style = MaterialTheme.typography.labelMedium,
                            color = PhosphorCyan
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        IconButton(onClick = onClose, modifier = Modifier.testTag("close_tablet_button")) {
                            Icon(Icons.Filled.Close, contentDescription = "Close tablet", tint = MutedSlateText)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Main CCTV viewport + right camera selector
                Row(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Viewport
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(VoidBlack, RoundedCornerShape(4.dp))
                            .border(1.5.dp, if (intruderHere) AlertCrimson else BorderSteel, RoundedCornerShape(4.dp))
                    ) {
                        when (active) {
                            CameraFeedId.CAM_01_EXTERIOR -> {
                                Image(
                                    painter = painterResource(id = R.drawable.img_cctv_exterior),
                                    contentDescription = "Exterior porch security camera feed",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                // Silhouette figure if intruder approaches
                                if (intruderHere) {
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val px = size.width * (0.48f + sin(drift) * 0.05f)
                                        val py = size.height * 0.56f
                                        drawOval(
                                            color = Color.Black.copy(alpha = 0.85f),
                                            topLeft = Offset(px - 22f, py - 95f),
                                            size = Size(44f, 52f)
                                        )
                                        drawRect(
                                            color = Color.Black.copy(alpha = 0.88f),
                                            topLeft = Offset(px - 36f, py - 45f),
                                            size = Size(72f, 155f)
                                        )
                                    }
                                }
                            }
                            CameraFeedId.CAM_02_LIVING -> {
                                InteriorSchematicFeed(
                                    uiState = uiState,
                                    isLiving = true,
                                    isStairs = false,
                                    intruderHere = false,
                                    drift = drift
                                )
                            }
                            CameraFeedId.CAM_03_KITCHEN -> {
                                InteriorSchematicFeed(
                                    uiState = uiState,
                                    isLiving = false,
                                    isStairs = false,
                                    intruderHere = false,
                                    drift = drift
                                )
                            }
                            CameraFeedId.CAM_04_STAIRS -> {
                                InteriorSchematicFeed(
                                    uiState = uiState,
                                    isLiving = false,
                                    isStairs = true,
                                    intruderHere = intruderHere,
                                    drift = drift
                                )
                            }
                        }

                        // Scanline overlay + corner HUD
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            var y = 0f
                            while (y < size.height) {
                                drawLine(
                                    color = Color.Black.copy(alpha = 0.24f),
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1.5f
                                )
                                y += 5f
                            }
                            // Night-vision reticle brackets
                            val c = if (intruderHere) AlertCrimson else PhosphorCyan.copy(alpha = 0.7f)
                            val pad = 18f
                            val arm = 26f
                            drawLine(c, Offset(pad, pad), Offset(pad + arm, pad), 2f)
                            drawLine(c, Offset(pad, pad), Offset(pad, pad + arm), 2f)
                            drawLine(c, Offset(size.width - pad, pad), Offset(size.width - pad - arm, pad), 2f)
                            drawLine(c, Offset(size.width - pad, pad), Offset(size.width - pad, pad + arm), 2f)
                        }

                        // Live feed label & alert badge
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .background(AlertCrimson.copy(alpha = blink), CircleShape)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${active.code} · ${camName(lang, active)}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = PaperOffWhite
                                )
                            }

                            Surface(
                                shape = RoundedCornerShape(3.dp),
                                color = if (intruderHere) AlertCrimson else VoidBlack.copy(alpha = 0.72f)
                            ) {
                                Text(
                                    text = Localization.t(lang, if (intruderHere) "cam_motion" else "cam_clear"),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (intruderHere) VoidBlack else SafeEmerald,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    // Camera selector buttons
                    Column(
                        modifier = Modifier.width(196.dp).fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CameraFeedId.entries.forEach { cam ->
                            val selected = cam == active
                            val alertCam = uiState.intruderAlertActive && (
                                (cam == CameraFeedId.CAM_01_EXTERIOR && uiState.phase == GamePhase.INTRUDERS_INCOMING) ||
                                    (cam == CameraFeedId.CAM_04_STAIRS && uiState.phase == GamePhase.HIDE_UNDER_DESK)
                                )
                            Surface(
                                onClick = { onSelectCamera(cam) },
                                shape = RoundedCornerShape(4.dp),
                                color = when {
                                    selected -> PhosphorCyan.copy(alpha = 0.22f)
                                    else -> PanelSurface
                                },
                                border = BorderStroke(
                                    1.dp,
                                    when {
                                        alertCam -> AlertCrimson
                                        selected -> PhosphorCyan
                                        else -> BorderSteel
                                    }
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                                    .testTag("camera_button_${cam.name.lowercase()}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = cam.code,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (alertCam) AlertCrimson else PhosphorCyan
                                    )
                                    Text(
                                        text = camName(lang, cam),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PaperOffWhite
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InteriorSchematicFeed(
    uiState: GameUiState,
    isLiving: Boolean,
    isStairs: Boolean,
    intruderHere: Boolean,
    drift: Float
) {
    val lang = uiState.settings.language
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF061116))
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Cold IR perspective grid
            val lineCol = PhosphorCyan.copy(alpha = 0.16f)
            drawRect(color = lineCol, topLeft = Offset(size.width * 0.14f, size.height * 0.16f), size = Size(size.width * 0.72f, size.height * 0.68f), style = Stroke(2f))
            drawLine(lineCol, Offset(0f, 0f), Offset(size.width * 0.14f, size.height * 0.16f), 2f)
            drawLine(lineCol, Offset(size.width, 0f), Offset(size.width * 0.86f, size.height * 0.16f), 2f)
            drawLine(lineCol, Offset(0f, size.height), Offset(size.width * 0.14f, size.height * 0.84f), 2f)
            drawLine(lineCol, Offset(size.width, size.height), Offset(size.width * 0.86f, size.height * 0.84f), 2f)

            when {
                isLiving -> {
                    // Draw 3 living room windows reflecting real broken/boarded state!
                    for (i in 0 until 3) {
                        val wx = size.width * (0.20f + i * 0.23f)
                        val wy = size.height * 0.28f
                        val isBroken = uiState.windowsBroken.getOrElse(i) { false }
                        val isBoarded = uiState.windowsBoarded.getOrElse(i) { false }
                        val col = when {
                            isBoarded -> SafeEmerald.copy(alpha = 0.55f)
                            isBroken -> AlertCrimson.copy(alpha = 0.75f)
                            else -> PhosphorCyan.copy(alpha = 0.35f)
                        }
                        drawRect(col, Offset(wx, wy), Size(size.width * 0.15f, size.height * 0.30f), style = Stroke(3f))
                        if (isBoarded) {
                            drawLine(SignalAmber, Offset(wx, wy + 24f), Offset(wx + size.width * 0.15f, wy + 24f), 8f)
                            drawLine(SignalAmber, Offset(wx, wy + 54f), Offset(wx + size.width * 0.15f, wy + 54f), 8f)
                        } else if (isBroken) {
                            drawLine(AlertCrimson, Offset(wx, wy), Offset(wx + size.width * 0.15f, wy + size.height * 0.30f), 2f)
                            drawLine(AlertCrimson, Offset(wx + size.width * 0.15f, wy), Offset(wx, wy + size.height * 0.30f), 2f)
                        }
                    }
                }
                isStairs -> {
                    // Draw stairwell treads
                    for (i in 0 until 8) {
                        val sy = size.height * (0.30f + i * 0.065f)
                        drawLine(PhosphorCyan.copy(alpha = 0.28f), Offset(size.width * 0.28f, sy), Offset(size.width * 0.72f, sy), 3f)
                    }
                    if (intruderHere) {
                        val sx = size.width * (0.50f + sin(drift) * 0.08f)
                        drawOval(Color.Black, Offset(sx - 24f, size.height * 0.30f), Size(48f, 54f))
                        drawRect(Color.Black, Offset(sx - 40f, size.height * 0.37f), Size(80f, 160f))
                        drawCircle(AlertCrimson.copy(alpha = 0.7f), radius = 3.5f, center = Offset(sx - 8f, size.height * 0.34f))
                        drawCircle(AlertCrimson.copy(alpha = 0.7f), radius = 3.5f, center = Offset(sx + 8f, size.height * 0.34f))
                    }
                }
                else -> {
                    // Kitchen counters & supply markers
                    drawRect(PhosphorCyan.copy(alpha = 0.25f), Offset(size.width * 0.18f, size.height * 0.56f), Size(size.width * 0.64f, size.height * 0.22f), style = Stroke(3f))
                    if (!uiState.hasFlashlight) {
                        drawCircle(SignalAmber, radius = 10f, center = Offset(size.width * 0.35f, size.height * 0.52f))
                    }
                }
            }
        }

        if (isLiving) {
            val statusKey = when {
                uiState.windowsBoarded.all { it } -> "cam_boarded"
                uiState.windowsBroken.any { it } -> "cam_broken"
                else -> "cam_clear"
            }
            Text(
                text = Localization.t(lang, statusKey),
                style = MaterialTheme.typography.labelLarge,
                color = if (statusKey == "cam_broken") AlertCrimson else SafeEmerald,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp)
            )
        }
    }
}

private fun camName(lang: com.example.game.model.GameLanguage, cam: CameraFeedId): String = when (cam) {
    CameraFeedId.CAM_01_EXTERIOR -> Localization.t(lang, "cam_01")
    CameraFeedId.CAM_02_LIVING -> Localization.t(lang, "cam_02")
    CameraFeedId.CAM_03_KITCHEN -> Localization.t(lang, "cam_03")
    CameraFeedId.CAM_04_STAIRS -> Localization.t(lang, "cam_04")
}
