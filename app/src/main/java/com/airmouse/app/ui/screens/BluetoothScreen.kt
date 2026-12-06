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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.airmouse.app.hid.HidConnectionState
import com.airmouse.app.hid.HidProfileMode
import com.airmouse.app.hid.HidRegistrationState
import com.airmouse.app.hid.HidSupportStatus
import com.airmouse.app.ui.AirMouseUiState

@Composable
fun BluetoothScreen(
    uiState: AirMouseUiState,
    onRequestPermissions: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onMakeDiscoverable: () -> Unit,
    onRegisterHid: () -> Unit,
    onSelectProfileMode: (HidProfileMode) -> Unit,
    onConnectDevice: (String) -> Unit,
    onDisconnect: () -> Unit,
    onReconnectLast: () -> Unit,
    onRefresh: () -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val bt = uiState.bluetooth

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Bluetooth HID Diagnostics",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.onSurface
                        )
                        OutlinedButton(onClick = onRefresh, shape = RoundedCornerShape(12.dp)) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Refresh")
                        }
                    }

                    StatusRow(
                        label = "Bluetooth Radio",
                        value = when {
                            !bt.isBluetoothAvailable -> "Unavailable"
                            bt.isBluetoothEnabled -> "Enabled"
                            else -> "Disabled"
                        },
                        isHealthy = bt.isBluetoothAvailable && bt.isBluetoothEnabled
                    )
                    HorizontalDivider(color = colors.outline.copy(alpha = 0.5f))

                    StatusRow(
                        label = "HID Device Profile",
                        value = when (bt.hidSupportStatus) {
                            HidSupportStatus.CHECKING -> "Checking..."
                            HidSupportStatus.SUPPORTED -> "Supported"
                            HidSupportStatus.UNSUPPORTED_API_LEVEL -> "Unsupported (Requires Android 9+)"
                            HidSupportStatus.UNSUPPORTED_HARDWARE -> "Unsupported by Device ROM"
                            HidSupportStatus.BLUETOOTH_UNAVAILABLE -> "No Bluetooth Hardware"
                        },
                        isHealthy = bt.hidSupportStatus == HidSupportStatus.SUPPORTED
                    )
                    HorizontalDivider(color = colors.outline.copy(alpha = 0.5f))

                    StatusRow(
                        label = "HID App Registration",
                        value = when (bt.registrationState) {
                            HidRegistrationState.REGISTERED ->
                                if (bt.profileMode == HidProfileMode.MOUSE_ONLY) {
                                    "Registered (Mouse-Only)"
                                } else {
                                    "Registered (Mouse + Keyboard)"
                                }
                            HidRegistrationState.REGISTERING -> "Registering..."
                            HidRegistrationState.FAILED -> "Registration Failed"
                            HidRegistrationState.UNREGISTERED -> "Not Registered"
                        },
                        isHealthy = bt.registrationState == HidRegistrationState.REGISTERED
                    )
                    HorizontalDivider(color = colors.outline.copy(alpha = 0.5f))

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "HID Profile Mode",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val isCombo = bt.profileMode == HidProfileMode.COMBO
                            if (isCombo) {
                                Button(
                                    onClick = { onSelectProfileMode(HidProfileMode.COMBO) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Combo (Mouse+KB)", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { onSelectProfileMode(HidProfileMode.MOUSE_ONLY) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Mouse-Only", maxLines = 1)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = { onSelectProfileMode(HidProfileMode.COMBO) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Combo (Mouse+KB)", maxLines = 1)
                                }
                                Button(
                                    onClick = { onSelectProfileMode(HidProfileMode.MOUSE_ONLY) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Mouse-Only", maxLines = 1)
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = colors.outline.copy(alpha = 0.5f))

                    StatusRow(
                        label = "Discoverable / Pairing",
                        value = if (bt.isDiscoverable) "Visible to Windows 11" else "Hidden",
                        isHealthy = bt.isDiscoverable
                    )
                    HorizontalDivider(color = colors.outline.copy(alpha = 0.5f))

                    StatusRow(
                        label = "Connected Host",
                        value = when (bt.connectionState) {
                            HidConnectionState.CONNECTED -> "${bt.connectedDeviceName} (${bt.connectedDeviceAddress})"
                            HidConnectionState.CONNECTING -> "Connecting to ${bt.connectedDeviceName ?: "host"}..."
                            HidConnectionState.DISCONNECTING -> "Disconnecting..."
                            HidConnectionState.DISCONNECTED -> "None"
                        },
                        isHealthy = bt.connectionState == HidConnectionState.CONNECTED
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (!bt.hasPermissions) {
                            Button(
                                onClick = onRequestPermissions,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Grant Bluetooth Permission")
                            }
                        } else if (!bt.isBluetoothEnabled) {
                            Button(
                                onClick = onEnableBluetooth,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Enable Bluetooth")
                            }
                        } else {
                            FilledTonalButton(
                                onClick = onMakeDiscoverable,
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.BluetoothSearching,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Make Discoverable", maxLines = 1)
                            }

                            if (bt.connectionState == HidConnectionState.CONNECTED) {
                                OutlinedButton(
                                    onClick = onDisconnect,
                                    modifier = Modifier.weight(0.8f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Disconnect")
                                }
                            } else {
                                Button(
                                    onClick = {
                                        if (bt.registrationState != HidRegistrationState.REGISTERED) {
                                            onRegisterHid()
                                        } else {
                                            onReconnectLast()
                                        }
                                    },
                                    enabled = bt.hidSupportStatus == HidSupportStatus.SUPPORTED,
                                    modifier = Modifier.weight(0.8f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(
                                        if (bt.registrationState != HidRegistrationState.REGISTERED) {
                                            "Register HID"
                                        } else {
                                            "Reconnect"
                                        },
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (!bt.lastErrorMessage.isNullOrBlank()) {
            item {
                Surface(
                    color = colors.error.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, colors.error.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = "Error",
                            tint = colors.error
                        )
                        Text(
                            text = bt.lastErrorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.onSurface
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Paired Devices (${bt.pairedDevices.size})",
                style = MaterialTheme.typography.titleMedium,
                color = colors.onBackground,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (bt.pairedDevices.isEmpty()) {
            item {
                Surface(
                    color = colors.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, colors.outline)
                ) {
                    Text(
                        text = "No paired Windows 11 laptops found yet. Tap \"Make Discoverable\" above, then add this phone in Windows 11 Bluetooth settings.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(bt.pairedDevices, key = { it.address }) { device ->
                Surface(
                    color = colors.surface,
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(
                        width = if (device.isConnected) 1.5.dp else 1.dp,
                        color = if (device.isConnected) colors.secondary else colors.outline
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (device.isConnected) {
                                    Icons.Rounded.BluetoothConnected
                                } else {
                                    Icons.Rounded.Computer
                                },
                                contentDescription = null,
                                tint = if (device.isConnected) colors.secondary else colors.primary
                            )
                            Column {
                                Text(
                                    text = device.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = colors.onSurface
                                )
                                Text(
                                    text = "${device.address} · ${if (device.isConnected) "HID Connected" else "Paired"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (device.isConnected) colors.secondary else colors.onSurfaceVariant
                                )
                            }
                        }

                        if (device.isConnected) {
                            OutlinedButton(
                                onClick = onDisconnect,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Disconnect")
                            }
                        } else {
                            Button(
                                onClick = { onConnectDevice(device.address) },
                                enabled = bt.hidSupportStatus == HidSupportStatus.SUPPORTED &&
                                    bt.registrationState == HidRegistrationState.REGISTERED,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("Connect")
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Bluetooth, contentDescription = null, tint = colors.primary)
                        Text(
                            text = "Windows 11 Pairing Guide",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.onSurface
                        )
                    }
                    Text(
                        text = "1. If this phone was previously paired to your PC (e.g. for files or Phone Link), first Remove/Forget it on BOTH Windows 11 and Android Bluetooth settings.\n" +
                            "2. Keep AirMouse open so HID App Registration says Registered.\n" +
                            "3. Tap \"Make Discoverable\" above.\n" +
                            "4. On Windows 11: Settings → Bluetooth & devices → Add device → Bluetooth, select your phone, and confirm the PIN.\n" +
                            "5. If Windows closes the connection during handshake, switch HID Profile Mode above to \"Mouse-Only\", then Remove & re-pair once.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun StatusRow(
    label: String,
    value: String,
    isHealthy: Boolean
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = if (isHealthy) colors.secondary else colors.onSurface
        )
    }
}
