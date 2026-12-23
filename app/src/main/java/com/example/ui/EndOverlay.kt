package com.example.ui

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.game.model.GamePhase
import com.example.game.model.GameUiState
import com.example.game.model.Localization
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.BorderSteel
import com.example.ui.theme.ConcreteDark
import com.example.ui.theme.MutedSlateText
import com.example.ui.theme.PaperOffWhite
import com.example.ui.theme.PhosphorCyan
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.VoidBlack

@Composable
fun EndOverlay(
    uiState: GameUiState,
    onRetry: () -> Unit,
    onMainMenu: () -> Unit
) {
    val lang = uiState.settings.language
    val isSafe = uiState.phase == GamePhase.ENDING_SAFE
    val titleKey = when (uiState.phase) {
        GamePhase.ENDING_SAFE -> "end_safe_title"
        GamePhase.ENDING_SLEEP -> "end_sleep_title"
        else -> "end_caught_title"
    }
    val descKey = when (uiState.phase) {
        GamePhase.ENDING_SAFE -> "end_safe_desc"
        GamePhase.ENDING_SLEEP -> "end_sleep_desc"
        else -> "end_caught_desc"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack.copy(alpha = 0.88f)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = ConcreteDark,
            border = BorderStroke(1.5.dp, if (isSafe) SafeEmerald else AlertCrimson),
            modifier = Modifier.width(440.dp).padding(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = Localization.t(lang, titleKey),
                    style = MaterialTheme.typography.displayMedium,
                    color = if (isSafe) SafeEmerald else AlertCrimson,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = Localization.t(lang, descKey),
                    style = MaterialTheme.typography.bodyLarge,
                    color = PaperOffWhite,
                    textAlign = TextAlign.Center
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(Localization.t(lang, "stat_windows"), style = MaterialTheme.typography.labelSmall, color = MutedSlateText)
                        Text("${uiState.windowsBoarded.count { it }}/3", style = MaterialTheme.typography.titleLarge, color = PhosphorCyan)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(Localization.t(lang, "stat_caller"), style = MaterialTheme.typography.labelSmall, color = MutedSlateText)
                        Text(
                            Localization.t(lang, if (uiState.callerSaved) "stat_yes" else "stat_no"),
                            style = MaterialTheme.typography.titleLarge,
                            color = if (uiState.callerSaved) SafeEmerald else AlertCrimson
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onRetry,
                        shape = RoundedCornerShape(4.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSafe) SafeEmerald else PhosphorCyan,
                            contentColor = VoidBlack
                        ),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("retry_button")
                    ) {
                        Text(Localization.t(lang, "btn_retry"), style = MaterialTheme.typography.labelLarge)
                    }
                    OutlinedButton(
                        onClick = onMainMenu,
                        shape = RoundedCornerShape(4.dp),
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(Localization.t(lang, "btn_main_menu"), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }
    }
}
