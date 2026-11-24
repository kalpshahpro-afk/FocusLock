package com.example.ui.focus

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.TabularStatTextStyle
import com.example.ui.theme.TagColorOptions
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AmbientSoundsBottomSheet(
    state: AmbientSoundUiState,
    onToggleRain: () -> Unit,
    onToggleBrown: () -> Unit,
    onToggleWhite: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onMuteAll: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var localVolume by remember(state.volume) { mutableFloatStateOf(state.volume) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        contentColor = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.testTag("ambient_sounds_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 24.dp)
                .navigationBarsPadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.ambient_sheet_title),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.ambient_sheet_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (state.isAnyActive) {
                    TextButton(
                        onClick = onMuteAll,
                        modifier = Modifier.testTag("mute_all_sounds_button")
                    ) {
                        Text(
                            text = stringResource(R.string.sound_stop_all),
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            SoundToggleRow(
                title = stringResource(R.string.sound_rain),
                description = stringResource(R.string.sound_rain_desc),
                icon = Icons.Rounded.WaterDrop,
                accentColor = MaterialTheme.colorScheme.secondary,
                checked = state.rainEnabled,
                onCheckedChange = { onToggleRain() },
                testTag = "toggle_sound_rain"
            )

            Spacer(modifier = Modifier.height(12.dp))

            SoundToggleRow(
                title = stringResource(R.string.sound_brown),
                description = stringResource(R.string.sound_brown_desc),
                icon = Icons.Rounded.GraphicEq,
                accentColor = MaterialTheme.colorScheme.primary,
                checked = state.brownEnabled,
                onCheckedChange = { onToggleBrown() },
                testTag = "toggle_sound_brown"
            )

            Spacer(modifier = Modifier.height(12.dp))

            SoundToggleRow(
                title = stringResource(R.string.sound_white),
                description = stringResource(R.string.sound_white_desc),
                icon = Icons.Rounded.Air,
                accentColor = MaterialTheme.colorScheme.tertiary,
                checked = state.whiteEnabled,
                onCheckedChange = { onToggleWhite() },
                testTag = "toggle_sound_white"
            )

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.sound_volume_label),
                        style = MaterialTheme.typography.titleSmall
                    )
                }
                Text(
                    text = "${(localVolume * 100).roundToInt()}%",
                    style = TabularStatTextStyle.copy(fontSize = MaterialTheme.typography.titleSmall.fontSize),
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Slider(
                value = localVolume,
                onValueChange = {
                    localVolume = it
                    onVolumeChange(it)
                },
                valueRange = 0f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = MaterialTheme.colorScheme.secondary,
                    activeTrackColor = MaterialTheme.colorScheme.secondary,
                    inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ambient_volume_slider")
            )
        }
    }
}

@Composable
private fun SoundToggleRow(
    title: String,
    description: String,
    icon: ImageVector,
    accentColor: Color,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (checked) {
            accentColor.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = if (checked) accentColor.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable { onCheckedChange(!checked) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = if (checked) 0.24f else 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = accentColor
                ),
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}

@Composable
fun AddTagDialog(
    onConfirm: (String, Long) -> Unit,
    onDismiss: () -> Unit
) {
    var tagName by remember { mutableStateOf("") }
    var selectedColor by remember { mutableLongStateOf(TagColorOptions.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Text(
                text = stringResource(R.string.dialog_add_tag_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = tagName,
                    onValueChange = { if (it.length <= 24) tagName = it },
                    placeholder = { Text(stringResource(R.string.dialog_add_tag_placeholder)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("add_tag_input")
                )

                Spacer(modifier = Modifier.height(16.dp))

                Text(
                    text = stringResource(R.string.dialog_add_tag_color),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TagColorOptions.forEach { hex ->
                        val isSelected = selectedColor == hex
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(hex))
                                .border(
                                    width = if (isSelected) 2.5.dp else 0.dp,
                                    color = if (isSelected) Color.White else Color.Transparent,
                                    shape = CircleShape
                                )
                                .clickable { selectedColor = hex },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(tagName, selectedColor) },
                enabled = tagName.trim().isNotEmpty(),
                modifier = Modifier.testTag("confirm_add_tag_button")
            ) {
                Text(stringResource(R.string.action_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun EditDailyGoalDialog(
    currentGoalMinutes: Int,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedMinutes by remember { mutableIntStateOf(currentGoalMinutes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Text(
                text = stringResource(R.string.dialog_daily_goal_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.dialog_daily_goal_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(20.dp))
                Text(
                    text = stringResource(R.string.duration_minutes_format, selectedMinutes),
                    style = TabularStatTextStyle.copy(fontSize = MaterialTheme.typography.headlineMedium.fontSize),
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Slider(
                    value = selectedMinutes.toFloat(),
                    onValueChange = { selectedMinutes = ((it / 15f).roundToInt() * 15).coerceIn(15, 480) },
                    valueRange = 15f..480f,
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.secondary,
                        activeTrackColor = MaterialTheme.colorScheme.secondary
                    ),
                    modifier = Modifier.testTag("daily_goal_slider")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedMinutes) },
                modifier = Modifier.testTag("save_daily_goal_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
fun PomodoroSettingsDialog(
    focusMinutes: Int,
    shortBreakMinutes: Int,
    longBreakMinutes: Int,
    onConfirm: (Int, Int, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var focus by remember { mutableIntStateOf(focusMinutes) }
    var shortBreak by remember { mutableIntStateOf(shortBreakMinutes) }
    var longBreak by remember { mutableIntStateOf(longBreakMinutes) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Text(
                text = stringResource(R.string.dialog_pomodoro_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                IntervalSliderItem(
                    label = stringResource(R.string.label_focus_minutes),
                    value = focus,
                    range = 5f..90f,
                    step = 5,
                    accentColor = MaterialTheme.colorScheme.primary,
                    onValueChange = { focus = it }
                )
                IntervalSliderItem(
                    label = stringResource(R.string.label_short_break_minutes),
                    value = shortBreak,
                    range = 1f..20f,
                    step = 1,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    onValueChange = { shortBreak = it }
                )
                IntervalSliderItem(
                    label = stringResource(R.string.label_long_break_minutes),
                    value = longBreak,
                    range = 5f..45f,
                    step = 5,
                    accentColor = MaterialTheme.colorScheme.secondary,
                    onValueChange = { longBreak = it }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(focus, shortBreak, longBreak) },
                modifier = Modifier.testTag("save_pomodoro_settings_button")
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

@Composable
private fun IntervalSliderItem(
    label: String,
    value: Int,
    range: ClosedFloatingPointRange<Float>,
    step: Int,
    accentColor: Color,
    onValueChange: (Int) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.titleSmall)
            Text(
                text = stringResource(R.string.duration_minutes_format, value),
                style = TabularStatTextStyle.copy(fontSize = MaterialTheme.typography.titleSmall.fontSize),
                color = accentColor
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = {
                val snapped = (it / step).roundToInt() * step
                onValueChange(snapped.coerceIn(range.start.toInt(), range.endInclusive.toInt()))
            },
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor
            )
        )
    }
}

@Composable
fun GiveUpConfirmationDialog(
    elapsedSeconds: Int,
    tagName: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val elapsedMin = elapsedSeconds / 60
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        title = {
            Text(
                text = stringResource(R.string.dialog_give_up_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Text(
                text = if (elapsedMin >= 1) {
                    stringResource(R.string.dialog_give_up_body_save, elapsedMin, tagName)
                } else {
                    stringResource(R.string.dialog_give_up_body_short)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                ),
                modifier = Modifier.testTag("confirm_give_up_button")
            ) {
                Text(stringResource(R.string.action_give_up))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
