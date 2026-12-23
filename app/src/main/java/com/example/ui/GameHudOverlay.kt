package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsRun
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.game.model.GamePhase
import com.example.game.model.GameUiState
import com.example.game.model.InteractableType
import com.example.game.model.Localization
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.AlertCrimsonDark
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.ColdMoonBlue
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.PanelSurface
import com.example.ui.theme.PaperOffWhite
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.VoidBlack
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun GameHudOverlay(
    uiState: GameUiState,
    onMoveInput: (Float, Float) -> Unit,
    onLookDelta: (Float, Float) -> Unit,
    onSprintChanged: (Boolean) -> Unit,
    onToggleCrouchOrHide: () -> Unit,
    onInteract: () -> Unit,
    onToggleFlashlight: () -> Unit,
    onToggleTablet: () -> Unit,
    onToggleMute: () -> Unit,
    onTogglePause: () -> Unit,
    onHoldBreathChanged: (Boolean) -> Unit
) {
    val lang = uiState.settings.language
    val blockingOverlay = uiState.showRadioConsole || uiState.showTablet ||
        uiState.showPhotoInspect || uiState.showMapInspect || uiState.isPaused

    Box(modifier = Modifier.fillMaxSize()) {
        // Right-half smooth camera look drag layer (active behind interactive controls)
        if (!blockingOverlay) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(0.62f)
                    .align(Alignment.CenterEnd)
                    .pointerInput(Unit) {
                        detectDragGestures { change, dragAmount ->
                            change.consume()
                            onLookDelta(dragAmount.x, dragAmount.y)
                        }
                    }
            )
        }

        // Tension / Under-desk vignette effect
        if (uiState.isHiding || uiState.dangerMeter > 0.05f || uiState.awakeEnergy < 25f) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val edgeAlpha = when {
                    uiState.dangerMeter > 0.1f -> (0.35f + uiState.dangerMeter * 0.55f).coerceAtMost(0.92f)
                    uiState.isHiding -> 0.58f
                    else -> 0.50f
                }
                val edgeColor = if (uiState.dangerMeter > 0.25f) AlertCrimsonDark else VoidBlack
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.Transparent, edgeColor.copy(alpha = edgeAlpha)),
                        center = Offset(size.width * 0.5f, size.height * 0.5f),
                        radius = size.maxDimension * 0.54f
                    )
                )
            }
        }

        // Center reticle dot
        if (!blockingOverlay && !uiState.isHiding) {
            val hit = uiState.activePrompt != null
            Canvas(
                modifier = Modifier
                    .size(16.dp)
                    .align(Alignment.Center)
            ) {
                drawCircle(
                    color = if (hit) PhosphorCyan else PaperOffWhite.copy(alpha = 0.65f),
                    radius = if (hit) 5.5f else 3.2f
                )
            }
        }

        // ===== TOP BAR: Date/Time, Zone, Objective & Quick Icons =====
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 18.dp, vertical = 10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Date/Time + Zone + Objective
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(4.dp),
                            color = VoidBlack.copy(alpha = 0.72f),
                            border = BorderStroke(1.dp, BorderSteel)
                        ) {
                            Text(
                                text = uiState.formattedDateTime,
                                style = MaterialTheme.typography.labelLarge,
                                color = PhosphorCyan,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        Text(
                            text = Localization.t(lang, uiState.currentZoneKey),
                            style = MaterialTheme.typography.labelMedium,
                            color = MutedSlateText
                        )

                        if (uiState.saveFlash) {
                            Text(
                                text = "● ${Localization.t(lang, "saved_badge")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SafeEmerald
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    val objectiveText = currentObjectiveText(uiState)
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = if (uiState.phase == GamePhase.HIDE_UNDER_DESK || uiState.phase == GamePhase.INTRUDERS_INCOMING) {
                            AlertCrimsonDark.copy(alpha = 0.85f)
                        } else {
                            VoidBlack.copy(alpha = 0.62f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (uiState.phase == GamePhase.HIDE_UNDER_DESK || uiState.phase == GamePhase.INTRUDERS_INCOMING) {
                                AlertCrimson
                            } else {
                                BorderSteel.copy(alpha = 0.6f)
                            }
                        )
                    ) {
                        Text(
                            text = objectiveText,
                            style = MaterialTheme.typography.labelMedium,
                            color = PaperOffWhite,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                // Quick Top-Right Buttons (Flashlight, Tablet, Mute, Pause)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (uiState.hasFlashlight) {
                        IconButton(
                            onClick = onToggleFlashlight,
                            modifier = Modifier
                                .background(
                                    if (uiState.flashlightOn) SignalAmber.copy(alpha = 0.25f) else VoidBlack.copy(alpha = 0.68f),
                                    RoundedCornerShape(4.dp)
                                )
                                .border(1.dp, if (uiState.flashlightOn) SignalAmber else BorderSteel, RoundedCornerShape(4.dp))
                                .testTag("hud_flashlight_button")
                        ) {
                            Icon(
                                imageVector = if (uiState.flashlightOn) Icons.Filled.FlashlightOn else Icons.Filled.FlashlightOff,
                                contentDescription = "Toggle flashlight",
                                tint = if (uiState.flashlightOn) SignalAmber else MutedSlateText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onToggleTablet,
                        modifier = Modifier
                            .background(
                                if (uiState.intruderAlertActive) AlertCrimsonDark else VoidBlack.copy(alpha = 0.68f),
                                RoundedCornerShape(4.dp)
                            )
                            .border(1.dp, if (uiState.intruderAlertActive) AlertCrimson else BorderSteel, RoundedCornerShape(4.dp))
                            .testTag("hud_tablet_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Videocam,
                            contentDescription = "Open security camera tablet",
                            tint = if (uiState.intruderAlertActive) AlertCrimson else PhosphorCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = onToggleMute,
                        modifier = Modifier
                            .background(VoidBlack.copy(alpha = 0.68f), RoundedCornerShape(4.dp))
                            .border(1.dp, BorderSteel, RoundedCornerShape(4.dp))
                            .testTag("hud_mute_button")
                    ) {
                        Icon(
                            imageVector = if (uiState.settings.musicMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Mute audio",
                            tint = if (uiState.settings.musicMuted) AlertCrimson else PaperOffWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    IconButton(
                        onClick = onTogglePause,
                        modifier = Modifier
                            .background(VoidBlack.copy(alpha = 0.68f), RoundedCornerShape(4.dp))
                            .border(1.dp, BorderSteel, RoundedCornerShape(4.dp))
                            .testTag("hud_pause_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Pause,
                            contentDescription = "Pause game",
                            tint = PaperOffWhite,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Compact Survival Bars (Stamina, Food, Water, Awake, Planks)
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatBar(Localization.t(lang, "hud_stamina"), uiState.stamina / 100f, if (uiState.isExhausted) AlertCrimson else PhosphorCyan)
                StatBar(Localization.t(lang, "hud_hunger"), uiState.hunger / 100f, SignalAmber)
                StatBar(Localization.t(lang, "hud_thirst"), uiState.thirst / 100f, ColdMoonBlue)
                StatBar(Localization.t(lang, "hud_awake"), uiState.awakeEnergy / 100f, if (uiState.awakeEnergy < 25f) AlertCrimson else SafeEmerald)

                if (uiState.phase == GamePhase.REPAIR_WINDOWS || uiState.plankCount > 0 || uiState.hasHammer) {
                    Surface(
                        shape = RoundedCornerShape(3.dp),
                        color = VoidBlack.copy(alpha = 0.68f),
                        border = BorderStroke(1.dp, BorderSteel)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Build, contentDescription = null, tint = SignalAmber, modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "${Localization.t(lang, "hud_planks")}: ${uiState.plankCount}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PaperOffWhite
                            )
                        }
                    }
                }
            }
        }

        // ===== HIDING UNDER DESK: REAL MICROPHONE STEALTH METER =====
        if (uiState.phase == GamePhase.HIDE_UNDER_DESK || uiState.isHiding) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 48.dp)
                    .width(290.dp)
                    .background(VoidBlack.copy(alpha = 0.80f), RoundedCornerShape(6.dp))
                    .border(1.dp, if (uiState.dangerMeter > 0.3f) AlertCrimson else BorderSteel, RoundedCornerShape(6.dp))
                    .padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (uiState.phase == GamePhase.HIDE_UNDER_DESK) {
                    Text(
                        text = Localization.format(lang, "msg_siege_round", uiState.siegeRound.coerceAtLeast(1), uiState.siegeTotalRounds),
                        style = MaterialTheme.typography.labelLarge,
                        color = AlertCrimson
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { uiState.siegeRoundProgress.coerceIn(0f, 1f) },
                        color = AlertCrimson,
                        trackColor = PanelSurface,
                        modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                val usingMic = uiState.settings.micStealthEnabled && uiState.micPermissionGranted
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (usingMic) Icons.Filled.Mic else Icons.Filled.VisibilityOff,
                        contentDescription = null,
                        tint = if (uiState.micLevel > 0.36f) AlertCrimson else PhosphorCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = Localization.t(lang, if (usingMic) "msg_mic_live" else "msg_mic_fallback"),
                        style = MaterialTheme.typography.labelSmall,
                        color = PaperOffWhite,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (usingMic) {
                    // Live microphone dB bar
                    LinearProgressIndicator(
                        progress = { uiState.micLevel.coerceIn(0f, 1f) },
                        color = when {
                            uiState.micLevel > 0.45f -> AlertCrimson
                            uiState.micLevel > 0.25f -> SignalAmber
                            else -> SafeEmerald
                        },
                        trackColor = PanelSurface,
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp))
                    )
                } else {
                    // Tactile hold-breath fallback button when mic permission isn't active
                    val holdSrc = remember { MutableInteractionSource() }
                    val pressed by holdSrc.collectIsPressedAsState()
                    LaunchedEffect(pressed) { onHoldBreathChanged(pressed) }
                    Button(
                        onClick = {},
                        interactionSource = holdSrc,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (pressed) SafeEmerald else AlertCrimson,
                            contentColor = VoidBlack
                        ),
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("hold_breath_button")
                    ) {
                        Text(Localization.t(lang, "msg_hold_breath"), style = MaterialTheme.typography.labelLarge)
                    }
                }

                if (uiState.dangerMeter > 0.02f) {
                    Spacer(modifier = Modifier.height(6.dp))
                    LinearProgressIndicator(
                        progress = { uiState.dangerMeter.coerceIn(0f, 1f) },
                        color = AlertCrimson,
                        trackColor = AlertCrimsonDark,
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp))
                    )
                }
            }
        }

        // ===== SUBTITLES =====
        if (uiState.subtitle != null && !blockingOverlay) {
            val sub = uiState.subtitle
            Surface(
                shape = RoundedCornerShape(4.dp),
                color = VoidBlack.copy(alpha = 0.80f),
                border = BorderStroke(
                    1.dp,
                    when {
                        sub.isAlert -> AlertCrimson
                        sub.isCaller -> SignalAmber.copy(alpha = 0.7f)
                        else -> BorderSteel.copy(alpha = 0.7f)
                    }
                ),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(bottom = 18.dp, start = 140.dp, end = 140.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = sub.speaker,
                        style = MaterialTheme.typography.labelSmall,
                        color = when {
                            sub.isAlert -> AlertCrimson
                            sub.isCaller -> SignalAmber
                            else -> PhosphorCyan
                        }
                    )
                    Text(
                        text = sub.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = PaperOffWhite,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // ===== INTERACT PROMPT CHIP =====
        if (!blockingOverlay && uiState.activePrompt != null) {
            val promptText = promptLabel(uiState, uiState.activePrompt)
            Surface(
                onClick = onInteract,
                shape = RoundedCornerShape(4.dp),
                color = PhosphorCyan.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, PhosphorCyan),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 74.dp)
                    .height(48.dp)
                    .testTag("interact_prompt_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.TouchApp, contentDescription = null, tint = PhosphorCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(promptText, style = MaterialTheme.typography.labelLarge, color = PaperOffWhite)
                }
            }
        }

        // ===== TOUCH CONTROLS (Left Joystick + Right Action Cluster) =====
        if (!blockingOverlay && uiState.settings.showTouchControls) {
            VirtualJoystick(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(start = 22.dp, bottom = 18.dp),
                onMove = onMoveInput
            )

            // Right-side tactile buttons (Interact, Sprint hold, Crouch/Hide)
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(end = 22.dp, bottom = 18.dp),
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    // Hold-to-sprint button
                    val sprintSrc = remember { MutableInteractionSource() }
                    val sprintPressed by sprintSrc.collectIsPressedAsState()
                    LaunchedEffect(sprintPressed) { onSprintChanged(sprintPressed) }
                    Button(
                        onClick = {},
                        interactionSource = sprintSrc,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (uiState.isSprinting) PhosphorCyan else VoidBlack.copy(alpha = 0.72f),
                            contentColor = if (uiState.isSprinting) VoidBlack else PaperOffWhite
                        ),
                        border = BorderStroke(1.dp, if (uiState.isSprinting) PhosphorCyan else BorderSteel),
                        modifier = Modifier.size(58.dp).testTag("touch_sprint_button"),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.AutoMirrored.Filled.DirectionsRun, contentDescription = "Sprint", modifier = Modifier.size(20.dp))
                            Text(Localization.t(lang, "btn_run"), style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    // Crouch / Hide toggle
                    Button(
                        onClick = onToggleCrouchOrHide,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (uiState.isCrouching || uiState.isHiding) SignalAmber else VoidBlack.copy(alpha = 0.72f),
                            contentColor = if (uiState.isCrouching || uiState.isHiding) VoidBlack else PaperOffWhite
                        ),
                        border = BorderStroke(1.dp, if (uiState.isCrouching || uiState.isHiding) SignalAmber else BorderSteel),
                        modifier = Modifier.size(58.dp).testTag("touch_crouch_button"),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.VisibilityOff, contentDescription = "Crouch or hide", modifier = Modifier.size(19.dp))
                            Text(Localization.t(lang, "btn_crouch"), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                // Primary Interact button
                Button(
                    onClick = onInteract,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (uiState.activePrompt != null) PhosphorCyan else VoidBlack.copy(alpha = 0.76f),
                        contentColor = if (uiState.activePrompt != null) VoidBlack else PaperOffWhite
                    ),
                    border = BorderStroke(1.5.dp, if (uiState.activePrompt != null) PhosphorCyan else BorderSteel),
                    modifier = Modifier.size(68.dp).testTag("touch_interact_button"),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(Icons.Filled.TouchApp, contentDescription = "Interact", modifier = Modifier.size(24.dp))
                        Text(Localization.t(lang, "btn_use"), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBar(label: String, progress: Float, color: Color) {
    Column(modifier = Modifier.width(66.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MutedSlateText)
        Spacer(modifier = Modifier.height(2.dp))
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            color = color,
            trackColor = VoidBlack.copy(alpha = 0.65f),
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
        )
    }
}

@Composable
private fun VirtualJoystick(
    modifier: Modifier = Modifier,
    onMove: (Float, Float) -> Unit
) {
    val maxRadiusPx = 110f
    var knob by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(116.dp)
            .clip(CircleShape)
            .background(VoidBlack.copy(alpha = 0.45f))
            .border(1.5.dp, BorderSteel.copy(alpha = 0.75f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = {
                        knob = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knob = Offset.Zero
                        onMove(0f, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val next = knob + dragAmount
                        val dist = hypot(next.x, next.y)
                        knob = if (dist > maxRadiusPx) {
                            Offset(next.x / dist * maxRadiusPx, next.y / dist * maxRadiusPx)
                        } else {
                            next
                        }
                        onMove(knob.x / maxRadiusPx, knob.y / maxRadiusPx)
                    }
                )
            }
            .testTag("virtual_joystick"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knob.x.roundToInt(), knob.y.roundToInt()) }
                .size(48.dp)
                .clip(CircleShape)
                .background(PhosphorCyan.copy(alpha = 0.28f))
                .border(1.5.dp, PhosphorCyan.copy(alpha = 0.75f), CircleShape)
        )
    }
}

private fun currentObjectiveText(state: GameUiState): String {
    val lang = state.settings.language
    return when (state.phase) {
        GamePhase.BOOTH_IDLE, GamePhase.RADIO_TUNING -> Localization.t(lang, "obj_tune_radio")
        GamePhase.CALLER_STAGE_1, GamePhase.CALLER_STAGE_2, GamePhase.CALLER_STAGE_3, GamePhase.CALLER_STAGE_4 ->
            Localization.t(lang, "obj_guide_caller")
        GamePhase.INTRUDERS_INCOMING, GamePhase.HIDE_UNDER_DESK ->
            Localization.t(lang, "obj_hide_desk")
        GamePhase.REPAIR_WINDOWS -> {
            val fixed = state.windowsBoarded.count { it }
            Localization.format(lang, "obj_repair_windows", fixed)
        }
        GamePhase.SURVIVAL_WATCH -> Localization.t(lang, "obj_survive_night")
        else -> ""
    }
}

private fun promptLabel(state: GameUiState, type: InteractableType): String {
    val lang = state.settings.language
    return when (type) {
        InteractableType.RADIO -> Localization.t(lang, "prompt_radio")
        InteractableType.TABLET -> Localization.t(lang, "prompt_tablet")
        InteractableType.HIDE_SPOT -> Localization.t(lang, if (state.isHiding) "prompt_exit_hide" else "prompt_hide")
        InteractableType.WALL_MAP -> Localization.t(lang, "prompt_wall_map")
        InteractableType.FAMILY_PHOTO -> Localization.t(lang, "prompt_family_photo")
        InteractableType.OLD_PHONE -> Localization.t(lang, "prompt_old_phone")
        InteractableType.OLD_PC -> Localization.t(lang, "prompt_old_pc")
        InteractableType.FRONT_DOOR -> Localization.t(lang, "prompt_front_door")
        InteractableType.FLASHLIGHT -> Localization.t(lang, "prompt_flashlight")
        InteractableType.FOOD -> Localization.t(lang, "prompt_food")
        InteractableType.WATER -> Localization.t(lang, "prompt_water")
        InteractableType.HAMMER -> Localization.t(lang, "prompt_hammer")
        InteractableType.PLANKS -> Localization.t(lang, "prompt_planks")
        InteractableType.WINDOW_1 -> windowLabel(state, 0)
        InteractableType.WINDOW_2 -> windowLabel(state, 1)
        InteractableType.WINDOW_3 -> windowLabel(state, 2)
    }
}

private fun windowLabel(state: GameUiState, index: Int): String {
    val lang = state.settings.language
    return when {
        state.windowsBoarded.getOrElse(index) { false } -> Localization.t(lang, "prompt_window_boarded")
        state.windowsBroken.getOrElse(index) { false } -> Localization.t(lang, "prompt_window_broken")
        else -> Localization.t(lang, "prompt_window_intact")
    }
}
