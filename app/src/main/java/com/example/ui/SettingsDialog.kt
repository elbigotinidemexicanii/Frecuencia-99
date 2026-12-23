package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.model.GameLanguage
import com.example.game.model.GameSettings
import com.example.game.model.GraphicsQuality
import com.example.game.model.Localization
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.ConcreteDark
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.PanelSurface
import com.example.ui.theme.PaperOffWhite
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.VoidBlack

@Composable
fun SettingsDialog(
    settings: GameSettings,
    onUpdate: ((GameSettings) -> GameSettings) -> Unit,
    onClose: () -> Unit
) {
    val lang = settings.language
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.80f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = ConcreteDark,
            border = BorderStroke(1.5.dp, BorderSteel),
            modifier = Modifier
                .fillMaxWidth(0.72f)
                .padding(16.dp)
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = Localization.t(lang, "settings_title"),
                        style = MaterialTheme.typography.titleLarge,
                        color = PhosphorCyan
                    )
                    IconButton(onClick = onClose, modifier = Modifier.testTag("close_settings_button")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close settings", tint = MutedSlateText)
                    }
                }

                // Language picker
                Text(Localization.t(lang, "setting_language"), style = MaterialTheme.typography.labelLarge, color = PaperOffWhite)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    GameLanguage.entries.forEach { option ->
                        val selected = option == settings.language
                        OutlinedButton(
                            onClick = { onUpdate { it.copy(language = option) } },
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, if (selected) PhosphorCyan else BorderSteel),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) PhosphorCyan.copy(alpha = 0.2f) else VoidBlack,
                                contentColor = if (selected) PhosphorCyan else PaperOffWhite
                            ),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text(option.displayName, style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                // Graphics Quality picker (Low / Medium / High)
                Text(Localization.t(lang, "setting_quality"), style = MaterialTheme.typography.labelLarge, color = PaperOffWhite)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    GraphicsQuality.entries.forEach { q ->
                        val selected = q == settings.quality
                        OutlinedButton(
                            onClick = { onUpdate { it.copy(quality = q) } },
                            shape = RoundedCornerShape(4.dp),
                            border = BorderStroke(1.dp, if (selected) PhosphorCyan else BorderSteel),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) PhosphorCyan.copy(alpha = 0.2f) else VoidBlack,
                                contentColor = if (selected) PhosphorCyan else PaperOffWhite
                            ),
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text(Localization.t(lang, q.labelKey), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }

                HorizontalDivider(color = BorderSteel.copy(alpha = 0.5f))

                SettingSwitchRow(
                    label = Localization.t(lang, "setting_music_mute"),
                    checked = settings.musicMuted,
                    onCheckedChange = { v -> onUpdate { it.copy(musicMuted = v) } }
                )
                SettingSwitchRow(
                    label = Localization.t(lang, "setting_inverse_audio"),
                    checked = settings.inverseHeadphoneAudio,
                    onCheckedChange = { v -> onUpdate { it.copy(inverseHeadphoneAudio = v) } }
                )
                SettingSwitchRow(
                    label = Localization.t(lang, "setting_mic_stealth"),
                    checked = settings.micStealthEnabled,
                    onCheckedChange = { v -> onUpdate { it.copy(micStealthEnabled = v) } }
                )
                SettingSwitchRow(
                    label = Localization.t(lang, "setting_touch_controls"),
                    checked = settings.showTouchControls,
                    onCheckedChange = { v -> onUpdate { it.copy(showTouchControls = v) } }
                )

                // Sensitivity slider
                Column {
                    Text(
                        text = "${Localization.t(lang, "setting_sensitivity")}: %.1fx".format(settings.lookSensitivity),
                        style = MaterialTheme.typography.labelMedium,
                        color = PaperOffWhite
                    )
                    Slider(
                        value = settings.lookSensitivity,
                        onValueChange = { v -> onUpdate { it.copy(lookSensitivity = v) } },
                        valueRange = 0.4f..2.2f,
                        colors = SliderDefaults.colors(
                            thumbColor = PhosphorCyan,
                            activeTrackColor = PhosphorCyan,
                            inactiveTrackColor = PanelSurface
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = PaperOffWhite, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = VoidBlack,
                checkedTrackColor = PhosphorCyan,
                uncheckedThumbColor = MutedSlateText,
                uncheckedTrackColor = VoidBlack
            )
        )
    }
}

@Composable
fun ControlsInfoDialog(
    language: GameLanguage,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.80f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = ConcreteDark,
            border = BorderStroke(1.5.dp, BorderSteel),
            modifier = Modifier.fillMaxWidth(0.66f).padding(16.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = Localization.t(language, "controls_title"),
                    style = MaterialTheme.typography.titleLarge,
                    color = PhosphorCyan
                )
                Text(Localization.t(language, "controls_touch"), style = MaterialTheme.typography.bodyMedium, color = PaperOffWhite)
                Text(Localization.t(language, "controls_gamepad"), style = MaterialTheme.typography.bodyMedium, color = PaperOffWhite)
                Text(Localization.t(language, "controls_keyboard"), style = MaterialTheme.typography.bodyMedium, color = PaperOffWhite)
                Spacer(modifier = Modifier.height(6.dp))
                Button(
                    onClick = onClose,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PhosphorCyan, contentColor = VoidBlack),
                    modifier = Modifier.align(Alignment.End).height(48.dp)
                ) {
                    Text(Localization.t(language, "btn_close"), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun PauseOverlay(
    language: GameLanguage,
    onResume: () -> Unit,
    onSave: () -> Unit,
    onSettings: () -> Unit,
    onControls: () -> Unit,
    onMainMenu: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = ConcreteDark,
            border = BorderStroke(1.5.dp, BorderSteel),
            modifier = Modifier.width(340.dp)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = Localization.t(language, "app_title"),
                    style = MaterialTheme.typography.headlineMedium,
                    color = PaperOffWhite
                )
                Button(
                    onClick = onResume,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PhosphorCyan, contentColor = VoidBlack),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("resume_button")
                ) {
                    Text(Localization.t(language, "btn_resume"), style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onSave,
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_now_button")
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(Localization.t(language, "btn_save_now"), style = MaterialTheme.typography.labelLarge)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onSettings, shape = RoundedCornerShape(4.dp), modifier = Modifier.weight(1f).height(48.dp)) {
                        Text(Localization.t(language, "btn_settings"), style = MaterialTheme.typography.labelSmall)
                    }
                    OutlinedButton(onClick = onControls, shape = RoundedCornerShape(4.dp), modifier = Modifier.weight(1f).height(48.dp)) {
                        Text(Localization.t(language, "btn_controls"), style = MaterialTheme.typography.labelSmall)
                    }
                }
                OutlinedButton(
                    onClick = onMainMenu,
                    shape = RoundedCornerShape(4.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Text(Localization.t(language, "btn_main_menu"), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun InspectImageOverlay(
    language: GameLanguage,
    isMap: Boolean,
    onClose: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.86f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = ConcreteDark,
            border = BorderStroke(1.5.dp, BorderSteel),
            modifier = Modifier.fillMaxWidth(if (isMap) 0.68f else 0.42f).padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Image(
                    painter = painterResource(id = if (isMap) R.drawable.img_wall_map else R.drawable.img_family_photo),
                    contentDescription = if (isMap) "Regional topographic map" else "Framed family portrait",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(230.dp)
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = Localization.t(language, if (isMap) "msg_map_inspect" else "msg_photo_inspect"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = PaperOffWhite,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onClose,
                    shape = RoundedCornerShape(4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PhosphorCyan, contentColor = VoidBlack),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(Localization.t(language, "btn_close"), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}
