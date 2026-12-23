package com.example.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.game.model.GameLanguage
import com.example.game.model.GameUiState
import com.example.game.model.Localization
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.PanelSurface
import com.example.ui.theme.PaperOffWhite
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.VoidBlack

@Composable
fun MainMenuScreen(
    uiState: GameUiState,
    onNewGame: () -> Unit,
    onContinue: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenControls: () -> Unit,
    onToggleMute: () -> Unit,
    onSelectLanguage: (GameLanguage) -> Unit
) {
    val lang = uiState.settings.language
    val inf = rememberInfiniteTransition(label = "menu_pulse")
    val pulse by inf.animateFloat(
        initialValue = 0.65f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(1500), RepeatMode.Reverse),
        label = "pulse"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        VoidBlack.copy(alpha = 0.92f),
                        VoidBlack.copy(alpha = 0.64f),
                        VoidBlack.copy(alpha = 0.28f)
                    )
                )
            )
    ) {
        // Left-aligned brutalist radio-station menu over live 3D basement preview
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .width(420.dp)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 36.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.Radio,
                    contentDescription = "Radio signal",
                    tint = AlertCrimson.copy(alpha = pulse),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "99.0 MHz · ON AIR",
                    style = MaterialTheme.typography.labelLarge,
                    color = PhosphorCyan
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = Localization.t(lang, "app_title"),
                style = MaterialTheme.typography.displayLarge,
                color = PaperOffWhite
            )

            Text(
                text = Localization.t(lang, "app_subtitle"),
                style = MaterialTheme.typography.labelMedium,
                color = MutedSlateText
            )

            Spacer(modifier = Modifier.height(22.dp))

            if (uiState.hasLocalSave) {
                Button(
                    onClick = onContinue,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PhosphorCyan,
                        contentColor = VoidBlack
                    ),
                    modifier = Modifier
                        .fillMaxWidth(0.88f)
                        .height(50.dp)
                        .testTag("continue_button")
                ) {
                    Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = Localization.t(lang, "btn_continue"),
                        style = MaterialTheme.typography.labelLarge
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            Button(
                onClick = onNewGame,
                shape = RoundedCornerShape(4.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (uiState.hasLocalSave) PanelSurface else PhosphorCyan,
                    contentColor = if (uiState.hasLocalSave) PaperOffWhite else VoidBlack
                ),
                border = if (uiState.hasLocalSave) BorderStroke(1.dp, BorderSteel) else null,
                modifier = Modifier
                    .fillMaxWidth(0.88f)
                    .height(50.dp)
                    .testTag("new_game_button")
            ) {
                Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = Localization.t(lang, "btn_new_game"),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(0.88f),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, BorderSteel),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = PaperOffWhite),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("settings_button")
                ) {
                    Icon(Icons.Filled.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(Localization.t(lang, "btn_settings"), style = MaterialTheme.typography.labelMedium)
                }

                OutlinedButton(
                    onClick = onOpenControls,
                    shape = RoundedCornerShape(4.dp),
                    border = BorderStroke(1.dp, BorderSteel),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = PaperOffWhite),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("controls_button")
                ) {
                    Icon(Icons.Filled.Gamepad, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(Localization.t(lang, "btn_controls"), style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Top-right quick language & mute bar
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GameLanguage.entries.forEach { option ->
                val selected = option == lang
                Surface(
                    onClick = { onSelectLanguage(option) },
                    shape = RoundedCornerShape(4.dp),
                    color = if (selected) PhosphorCyan.copy(alpha = 0.22f) else VoidBlack.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, if (selected) PhosphorCyan else BorderSteel),
                    modifier = Modifier.height(48.dp)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = option.code.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (selected) PhosphorCyan else MutedSlateText
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleMute,
                modifier = Modifier
                    .background(VoidBlack.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                    .testTag("menu_mute_button")
            ) {
                Icon(
                    imageVector = if (uiState.settings.musicMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = "Toggle audio mute",
                    tint = if (uiState.settings.musicMuted) AlertCrimson else PhosphorCyan,
                    modifier = Modifier.size(22.dp)
                )
            }
        }

        // Bottom-right subtle headphone recommendation badge
        Text(
            text = "${uiState.formattedDateTime}  ·  ${Localization.t(lang, uiState.settings.quality.labelKey).uppercase()}",
            style = MaterialTheme.typography.labelSmall,
            color = MutedSlateText.copy(alpha = 0.8f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp)
        )
    }
}
