package com.example.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.game.model.GameUiState
import com.example.game.model.Localization
import com.example.game.model.RadioChoice
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.ConcreteDark
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.PanelSurface
import com.example.ui.theme.PaperOffWhite
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.VoidBlack
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun RadioConsoleOverlay(
    uiState: GameUiState,
    onFrequencyChange: (Float) -> Unit,
    onSelectChoice: (RadioChoice) -> Unit,
    onClose: () -> Unit
) {
    val lang = uiState.settings.language
    val dist = abs(uiState.tunedFrequency - 99.0f)
    val locked = uiState.signalLocked
    val inf = rememberInfiniteTransition(label = "radio_wave")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2.0).toFloat(),
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "phase"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.78f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = ConcreteDark,
            border = BorderStroke(1.5.dp, if (locked) AlertCrimson else BorderSteel),
            modifier = Modifier
                .fillMaxWidth(0.76f)
                .padding(16.dp)
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Filled.Radio,
                            contentDescription = null,
                            tint = if (locked) AlertCrimson else SignalAmber,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = Localization.t(lang, "radio_title"),
                            style = MaterialTheme.typography.titleLarge,
                            color = PaperOffWhite
                        )
                    }

                    IconButton(onClick = onClose, modifier = Modifier.testTag("close_radio_button")) {
                        Icon(Icons.Filled.Close, contentDescription = "Close radio", tint = MutedSlateText)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Frequency readout & live signal waveform
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VoidBlack, RoundedCornerShape(4.dp))
                        .border(1.dp, if (locked) AlertCrimson.copy(alpha = 0.7f) else BorderSteel, RoundedCornerShape(4.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "%.1f".format(uiState.tunedFrequency),
                            style = MaterialTheme.typography.displayMedium,
                            color = if (locked) AlertCrimson else SignalAmber
                        )
                        Text(
                            text = Localization.t(lang, if (locked) "radio_locked" else "radio_static"),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (locked) AlertCrimson else MutedSlateText
                        )
                    }

                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        val path = Path()
                        val mid = size.height * 0.5f
                        val noise = if (locked) 0.15f else (dist / 8f).coerceIn(0.25f, 1f)
                        for (i in 0..64) {
                            val t = i / 64f
                            val y = mid + (
                                sin(t * 18f + phase) * 0.55f +
                                    sin(t * 49f - phase * 2.1f) * noise
                                ) * mid * 0.7f
                            val x = t * size.width
                            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                        }
                        drawPath(
                            path = path,
                            color = if (locked) PhosphorCyan else SignalAmber.copy(alpha = 0.75f),
                            style = Stroke(width = 2.6f, cap = StrokeCap.Round)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                if (!locked) {
                    Text(
                        text = Localization.t(lang, "radio_tune_hint"),
                        style = MaterialTheme.typography.labelMedium,
                        color = PhosphorCyan
                    )
                    Slider(
                        value = uiState.tunedFrequency,
                        onValueChange = onFrequencyChange,
                        valueRange = 88.0f..108.0f,
                        colors = SliderDefaults.colors(
                            thumbColor = SignalAmber,
                            activeTrackColor = PhosphorCyan,
                            inactiveTrackColor = PanelSurface
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("radio_frequency_slider")
                    )
                } else {
                    // Caller dialogue box
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = PanelSurface,
                        border = BorderStroke(1.dp, BorderSteel),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = Localization.t(lang, "speaker_caller"),
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalAmber
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = uiState.callerLine,
                                style = MaterialTheme.typography.bodyLarge,
                                color = PaperOffWhite
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = Localization.t(lang, "radio_respond_prompt"),
                        style = MaterialTheme.typography.labelSmall,
                        color = PhosphorCyan
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        uiState.radioChoices.forEachIndexed { idx, choice ->
                            Button(
                                onClick = { onSelectChoice(choice) },
                                shape = RoundedCornerShape(4.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidBlack,
                                    contentColor = PaperOffWhite
                                ),
                                border = BorderStroke(1.dp, PhosphorCyan.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("radio_choice_$idx")
                            ) {
                                Icon(Icons.Filled.Mic, contentDescription = null, tint = PhosphorCyan, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = choice.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
