package com.airmouse.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.airmouse.app.data.CalibrationState
import com.airmouse.app.data.HoldingOrientation
import com.airmouse.app.ui.AirMouseUiState
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    uiState: AirMouseUiState,
    onHorizontalSensitivity: (Float) -> Unit,
    onVerticalSensitivity: (Float) -> Unit,
    onAcceleration: (Float) -> Unit,
    onDeadZone: (Float) -> Unit,
    onSmoothing: (Float) -> Unit,
    onScrollSensitivity: (Float) -> Unit,
    onInvertHorizontalScroll: (Boolean) -> Unit,
    onHorizontalScrollViaShiftWheel: (Boolean) -> Unit,
    onWristTiltScroll: (Boolean) -> Unit,
    onHoldingOrientation: (HoldingOrientation) -> Unit,
    onHapticFeedback: (Boolean) -> Unit,
    onDarkTheme: (Boolean) -> Unit,
    onAutoReconnect: (Boolean) -> Unit,
    onStartCalibration: () -> Unit,
    onResetDefaults: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val s = uiState.settings
    val ptr = uiState.pointer

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "AirMouse Settings",
                style = MaterialTheme.typography.titleLarge,
                color = colors.onBackground
            )
        }

        item {
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, colors.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Gyroscope Calibration",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface
                    )
                    Text(
                        text = "Place the phone flat and still on a table for 1.5 seconds to measure zero-rate drift bias.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )

                    if (ptr.calibrationState == CalibrationState.CALIBRATING) {
                        LinearProgressIndicator(
                            progress = { ptr.calibrationProgress },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Sampling gyroscope bias... ${(ptr.calibrationProgress * 100).roundToInt()}%",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.primary
                        )
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (s.isCalibrated) {
                                    "Calibrated (Bias: %.4f, %.4f, %.4f)".format(
                                        s.gyroBiasX,
                                        s.gyroBiasY,
                                        s.gyroBiasZ
                                    )
                                } else {
                                    "Using factory default zero-rate bias"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (s.isCalibrated) colors.secondary else colors.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = onStartCalibration,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Calibrate")
                            }
                        }
                    }
                }
            }
        }

        item {
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, colors.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Cursor & Sensor Tuning",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface
                    )

                    SliderSetting(
                        label = "Horizontal Sensitivity",
                        valueText = "${(s.horizontalSensitivity * 100).roundToInt()}%",
                        value = s.horizontalSensitivity,
                        range = 0.25f..3.5f,
                        onValueChange = onHorizontalSensitivity
                    )

                    SliderSetting(
                        label = "Vertical Sensitivity",
                        valueText = "${(s.verticalSensitivity * 100).roundToInt()}%",
                        value = s.verticalSensitivity,
                        range = 0.25f..3.5f,
                        onValueChange = onVerticalSensitivity
                    )

                    SliderSetting(
                        label = "Cursor Acceleration",
                        valueText = "${(s.cursorAcceleration * 100).roundToInt()}%",
                        value = s.cursorAcceleration,
                        range = 0f..1.5f,
                        onValueChange = onAcceleration
                    )

                    SliderSetting(
                        label = "Dead-Zone Filter",
                        valueText = "%.3f rad/s".format(s.deadZoneRadPerSec),
                        value = s.deadZoneRadPerSec,
                        range = 0f..0.15f,
                        onValueChange = onDeadZone
                    )

                    SliderSetting(
                        label = "Motion Smoothing",
                        valueText = "${(s.motionSmoothing * 100).roundToInt()}%",
                        value = s.motionSmoothing,
                        range = 0f..0.85f,
                        onValueChange = onSmoothing
                    )

                    SliderSetting(
                        label = "Scroll Sensitivity",
                        valueText = "${(s.scrollSensitivity * 100).roundToInt()}%",
                        value = s.scrollSensitivity,
                        range = 0.25f..3.0f,
                        onValueChange = onScrollSensitivity
                    )
                }
            }
        }

        item {
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, colors.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Holding Orientation",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.onSurface
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        HoldingOrientation.entries.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { orientation ->
                                    FilterChip(
                                        selected = s.holdingOrientation == orientation,
                                        onClick = { onHoldingOrientation(orientation) },
                                        label = { Text(orientation.label, maxLines = 1) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Surface(
                color = colors.surface,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, colors.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ToggleSetting(
                        title = "Invert Horizontal Scroll",
                        subtitle = "Flip left/right swipe scroll direction (natural pan)",
                        checked = s.invertHorizontalScroll,
                        onCheckedChange = onInvertHorizontalScroll
                    )
                    HorizontalDivider(color = colors.outline.copy(alpha = 0.5f))

                    ToggleSetting(
                        title = "Horizontal Scroll via Shift + Wheel",
                        subtitle = "Use Left Shift + vertical wheel for Windows apps that ignore AC Pan",
                        checked = s.horizontalScrollViaShiftWheel,
                        onCheckedChange = onHorizontalScrollViaShiftWheel
                    )
                    HorizontalDivider(color = colors.outline.copy(alpha = 0.5f))

                    ToggleSetting(
                        title = "Wrist Tilt Scrolling",
                        subtitle = "Roll wrist sideways past 17° to scroll",
                        checked = s.wristTiltScrollEnabled,
                        onCheckedChange = onWristTiltScroll
                    )
                    HorizontalDivider(color = colors.outline.copy(alpha = 0.5f))

                    ToggleSetting(
                        title = "Haptic Feedback",
                        subtitle = "Tactile vibration on clicks & recenter",
                        checked = s.hapticFeedbackEnabled,
                        onCheckedChange = onHapticFeedback
                    )
                    HorizontalDivider(color = colors.outline.copy(alpha = 0.5f))

                    ToggleSetting(
                        title = "Dark Theme",
                        subtitle = "OLED-friendly dark interface by default",
                        checked = s.darkThemeEnabled,
                        onCheckedChange = onDarkTheme
                    )
                    HorizontalDivider(color = colors.outline.copy(alpha = 0.5f))

                    ToggleSetting(
                        title = "Automatic Reconnection",
                        subtitle = "Reconnect to last paired laptop on drop",
                        checked = s.autoReconnectEnabled,
                        onCheckedChange = onAutoReconnect
                    )
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onResetDefaults,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Reset Sensitivity & Filter Defaults")
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SliderSetting(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium, color = colors.onSurface)
            Text(
                text = valueText,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.primary
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range
        )
    }
}

@Composable
private fun ToggleSetting(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
