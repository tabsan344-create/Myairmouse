package com.airmouse.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airmouse.app.R
import com.airmouse.app.data.CalibrationState
import com.airmouse.app.hid.HidConnectionState
import com.airmouse.app.hid.HidReportDescriptor
import com.airmouse.app.ui.AirMouseUiState
import kotlin.math.roundToInt

@Composable
fun MainScreen(
    uiState: AirMouseUiState,
    onOpenBluetooth: () -> Unit,
    onReconnect: () -> Unit,
    onDisconnect: () -> Unit,
    onToggleAirPointer: (Boolean) -> Unit,
    onTogglePause: (Boolean) -> Unit,
    onRecenter: () -> Unit,
    onLeftPressChanged: (Boolean) -> Unit,
    onToggleDragLock: () -> Unit,
    onRightPressChanged: (Boolean) -> Unit,
    onMiddlePressChanged: (Boolean) -> Unit,
    onScrollWheel: (Int) -> Unit,
    onHorizontalScrollWheel: (Int) -> Unit,
    onSensitivityChanged: (Float) -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val bt = uiState.bluetooth
    val pointer = uiState.pointer
    val isConnected = uiState.isConnected
    val isLeftActive = (bt.activeButtonsMask and HidReportDescriptor.BUTTON_LEFT) != 0
    val isRightActive = (bt.activeButtonsMask and HidReportDescriptor.BUTTON_RIGHT) != 0
    val isMiddleActive = (bt.activeButtonsMask and HidReportDescriptor.BUTTON_MIDDLE) != 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            color = colors.surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, colors.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            painter = painterResource(id = R.drawable.ic_airmouse_logo),
                            contentDescription = "AirMouse Logo",
                            tint = androidx.compose.ui.graphics.Color.Unspecified,
                            modifier = Modifier.size(34.dp)
                        )
                        Column {
                            Text(
                                text = "AirMouse",
                                style = MaterialTheme.typography.titleLarge,
                                color = colors.onSurface
                            )
                            Text(
                                text = when (bt.connectionState) {
                                    HidConnectionState.CONNECTED ->
                                        bt.connectedDeviceName ?: "Windows Laptop"
                                    HidConnectionState.CONNECTING ->
                                        "Connecting to ${bt.connectedDeviceName ?: "laptop"}..."
                                    HidConnectionState.DISCONNECTING -> "Disconnecting..."
                                    HidConnectionState.DISCONNECTED ->
                                        if (!bt.isBluetoothEnabled) "Bluetooth Off"
                                        else "Not Connected"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isConnected) colors.secondary else colors.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = if (uiState.battery.isCharging) {
                                    Icons.Rounded.BatteryChargingFull
                                } else {
                                    Icons.Rounded.BatteryStd
                                },
                                contentDescription = "Battery level",
                                tint = colors.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${uiState.battery.levelPercent}%",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = if (pointer.calibrationState == CalibrationState.CALIBRATED) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.WarningAmber
                                },
                                contentDescription = "Calibration status",
                                tint = if (pointer.calibrationState == CalibrationState.CALIBRATED) {
                                    colors.secondary
                                } else {
                                    colors.tertiary
                                },
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = when (pointer.calibrationState) {
                                    CalibrationState.CALIBRATED -> "Calibrated"
                                    CalibrationState.CALIBRATING -> "Calibrating"
                                    CalibrationState.UNCALIBRATED -> "Uncalibrated"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.onSurfaceVariant
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = when {
                                !bt.isBluetoothEnabled -> Icons.Rounded.BluetoothDisabled
                                isConnected -> Icons.Rounded.BluetoothConnected
                                else -> Icons.Rounded.Bluetooth
                            },
                            contentDescription = null,
                            tint = when {
                                isConnected -> colors.secondary
                                bt.isBluetoothEnabled -> colors.primary
                                else -> colors.error
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = when {
                                !bt.hasPermissions -> "Bluetooth permission required"
                                !bt.isBluetoothEnabled -> "Enable Bluetooth to pair"
                                isConnected -> "HID Mouse Active"
                                bt.pairedDevices.isNotEmpty() -> "Ready to connect"
                                else -> "Pair with Windows 11"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (isConnected) {
                            OutlinedButton(
                                onClick = onDisconnect,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Disconnect")
                            }
                        } else if (bt.pairedDevices.isNotEmpty() && bt.isBluetoothEnabled) {
                            Button(
                                onClick = onReconnect,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Connect")
                            }
                        } else {
                            Button(
                                onClick = onOpenBluetooth,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Pair PC")
                            }
                        }
                    }
                }
            }
        }

        Surface(
            color = colors.surface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, colors.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Air Pointer",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface
                        )
                        Text(
                            text = when {
                                !pointer.hasGyroscope -> "Gyroscope unavailable"
                                !pointer.isTrackingEnabled -> "Pointer disabled"
                                pointer.isPaused -> "Tracking paused (BT stays connected)"
                                else -> "Wrist gyro tracking active"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { onTogglePause(!pointer.isPaused) },
                            enabled = pointer.isTrackingEnabled,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(
                                imageVector = if (pointer.isPaused) {
                                    Icons.Rounded.PlayArrow
                                } else {
                                    Icons.Rounded.Pause
                                },
                                contentDescription = if (pointer.isPaused) "Resume" else "Pause",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (pointer.isPaused) "Resume" else "Pause")
                        }

                        Switch(
                            checked = pointer.isTrackingEnabled,
                            onCheckedChange = onToggleAirPointer,
                            enabled = pointer.hasGyroscope
                        )
                    }
                }

                val avgSens = (uiState.settings.horizontalSensitivity +
                    uiState.settings.verticalSensitivity) / 2f
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Sensitivity",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurfaceVariant
                    )
                    Slider(
                        value = avgSens,
                        onValueChange = onSensitivityChanged,
                        valueRange = 0.25f..3.0f,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${(avgSens * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onSurface
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1.7f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HoldableMouseButton(
                    label = if (uiState.isDragLocked) "DRAGGING (TAP TO RELEASE)" else "LEFT CLICK",
                    sublabel = "Hold to drag · Tap to click",
                    isActive = isLeftActive,
                    onPressChanged = onLeftPressChanged,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HoldableMouseButton(
                        label = "MIDDLE",
                        sublabel = null,
                        isActive = isMiddleActive,
                        onPressChanged = onMiddlePressChanged,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )

                    FilledTonalButton(
                        onClick = onToggleDragLock,
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (uiState.isDragLocked) {
                                colors.primary
                            } else {
                                colors.surfaceVariant
                            },
                            contentColor = if (uiState.isDragLocked) {
                                colors.onPrimary
                            } else {
                                colors.onSurface
                            }
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DragIndicator,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (uiState.isDragLocked) "Drop" else "Drag Lock",
                            maxLines = 1
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HoldableMouseButton(
                        label = "RIGHT CLICK",
                        sublabel = "Context menu",
                        isActive = isRightActive,
                        onPressChanged = onRightPressChanged,
                        modifier = Modifier
                            .weight(1.15f)
                            .fillMaxHeight()
                    )

                    Button(
                        onClick = onRecenter,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.primaryContainer,
                            contentColor = colors.onPrimaryContainer
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(0.85f)
                            .fillMaxHeight()
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.CenterFocusStrong,
                                contentDescription = "Recenter",
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Recenter",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            ScrollTouchPad(
                scrollSensitivity = uiState.settings.scrollSensitivity,
                onScrollWheel = onScrollWheel,
                modifier = Modifier
                    .weight(0.65f)
                    .fillMaxHeight()
            )
        }

        HorizontalScrollTouchPad(
            scrollSensitivity = uiState.settings.scrollSensitivity,
            onHorizontalScrollWheel = onHorizontalScrollWheel,
            modifier = Modifier
                .fillMaxWidth()
                .height(44.dp)
        )
    }
}

@Composable
private fun HoldableMouseButton(
    label: String,
    sublabel: String?,
    isActive: Boolean,
    onPressChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    var isTouched by remember { mutableStateOf(false) }
    val highlighted = isActive || isTouched

    Surface(
        color = if (highlighted) colors.primary else colors.surface,
        contentColor = if (highlighted) colors.onPrimary else colors.onSurface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (highlighted) 2.dp else 1.dp,
            color = if (highlighted) colors.primary else colors.outline
        ),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    isTouched = true
                    onPressChanged(true)
                    do {
                        val event = awaitPointerEvent()
                        val anyPressed = event.changes.any { it.pressed }
                    } while (anyPressed)
                    isTouched = false
                    onPressChanged(false)
                }
            }
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                if (sublabel != null) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = sublabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (highlighted) {
                            colors.onPrimary.copy(alpha = 0.85f)
                        } else {
                            colors.onSurfaceVariant
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun ScrollTouchPad(
    scrollSensitivity: Float,
    onScrollWheel: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    var scrollAccum by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }

    Surface(
        color = if (isDragging) colors.surfaceVariant else colors.surface,
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(
            width = if (isDragging) 1.5.dp else 1.dp,
            color = if (isDragging) colors.primary else colors.outline
        ),
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .pointerInput(scrollSensitivity) {
                detectVerticalDragGestures(
                    onDragStart = { isDragging = true },
                    onDragEnd = {
                        isDragging = false
                        scrollAccum = 0f
                    },
                    onDragCancel = {
                        isDragging = false
                        scrollAccum = 0f
                    },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        val pxPerNotch = 26f / scrollSensitivity.coerceIn(0.25f, 3.0f)
                        scrollAccum += dragAmount / pxPerNotch
                        val steps = scrollAccum.toInt()
                        if (steps != 0) {
                            scrollAccum -= steps
                            onScrollWheel(steps.coerceIn(-12, 12))
                        }
                    }
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "▲",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Rounded.SwapVert,
                    contentDescription = "Scroll area",
                    tint = if (isDragging) colors.primary else colors.onSurfaceVariant,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "SCROLL",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurfaceVariant
                )
            }

            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(3.dp)
                    .background(colors.outline, RoundedCornerShape(2.dp))
            )

            Text(
                text = "▼",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HorizontalScrollTouchPad(
    scrollSensitivity: Float,
    onHorizontalScrollWheel: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val density = LocalDensity.current
    val pxPerNotch = with(density) { 9.dp.toPx() } / scrollSensitivity.coerceIn(0.25f, 3.0f)
    var scrollAccum by remember { mutableFloatStateOf(0f) }
    var isDragging by remember { mutableStateOf(false) }
    var lastDirection by remember { mutableIntStateOf(0) }

    Surface(
        color = if (isDragging) colors.surfaceVariant else colors.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = if (isDragging) 1.5.dp else 1.dp,
            color = if (isDragging) colors.primary else colors.outline
        ),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .pointerInput(pxPerNotch) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    isDragging = true
                    scrollAccum = 0f
                    var lastX = down.position.x
                    do {
                        val event = awaitPointerEvent()
                        val active = event.changes.firstOrNull { it.id == down.id && it.pressed }
                            ?: event.changes.firstOrNull { it.pressed }
                        if (active != null) {
                            val curX = active.position.x
                            val dx = curX - lastX
                            lastX = curX
                            scrollAccum += dx / pxPerNotch
                            val hSteps = scrollAccum.toInt()
                            if (hSteps != 0) {
                                scrollAccum -= hSteps
                                lastDirection = if (hSteps > 0) 1 else -1
                                onHorizontalScrollWheel(hSteps.coerceIn(-8, 8))
                            }
                            active.consume()
                        }
                    } while (event.changes.any { it.pressed })
                    isDragging = false
                    lastDirection = 0
                    scrollAccum = 0f
                }
            }
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "◄",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (isDragging && lastDirection < 0) colors.primary else colors.onSurfaceVariant
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = "Horizontal scroll area",
                    tint = if (isDragging) colors.primary else colors.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "HORIZONTAL SCROLL",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isDragging) colors.primary else colors.onSurfaceVariant
                )
            }
            Text(
                text = "►",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (isDragging && lastDirection > 0) colors.primary else colors.onSurfaceVariant
            )
        }
    }
}
