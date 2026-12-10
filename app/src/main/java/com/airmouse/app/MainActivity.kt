package com.airmouse.app

import android.bluetooth.BluetoothAdapter
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Mouse
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Slideshow
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.airmouse.app.hid.BluetoothPermissionHelper
import com.airmouse.app.ui.AirMouseViewModel
import com.airmouse.app.ui.screens.BluetoothScreen
import com.airmouse.app.ui.screens.GyroPadScreen
import com.airmouse.app.ui.screens.MainScreen
import com.airmouse.app.ui.screens.PresentationScreen
import com.airmouse.app.ui.screens.SettingsScreen
import com.airmouse.app.ui.theme.AirMouseTheme

private enum class AirMouseTab(
    val label: String,
    val icon: ImageVector
) {
    GYRO("Gyro", Icons.Rounded.TouchApp),
    MOUSE("Mouse", Icons.Rounded.Mouse),
    PRESENT("Present", Icons.Rounded.Slideshow),
    BLUETOOTH("Bluetooth", Icons.Rounded.Bluetooth),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {

    private val viewModel: AirMouseViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(uiState.keepScreenAwake) {
                if (uiState.keepScreenAwake) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) {
                viewModel.onPermissionsResult()
            }

            val enableBluetoothLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) {
                viewModel.refreshBluetooth()
            }

            val discoverableLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.StartActivityForResult()
            ) {
                viewModel.refreshBluetooth()
            }

            LaunchedEffect(Unit) {
                if (!BluetoothPermissionHelper.hasAllPermissions(this@MainActivity)) {
                    permissionLauncher.launch(BluetoothPermissionHelper.requiredPermissions())
                }
            }

            AirMouseTheme(darkTheme = uiState.settings.darkThemeEnabled) {
                AirMouseRootScaffold(
                    viewModel = viewModel,
                    onRequestPermissions = {
                        permissionLauncher.launch(BluetoothPermissionHelper.requiredPermissions())
                    },
                    onEnableBluetooth = {
                        enableBluetoothLauncher.launch(
                            Intent(BluetoothAdapter.ACTION_REQUEST_ENABLE)
                        )
                    },
                    onMakeDiscoverable = {
                        val intent = Intent(BluetoothAdapter.ACTION_REQUEST_DISCOVERABLE).apply {
                            putExtra(BluetoothAdapter.EXTRA_DISCOVERABLE_DURATION, 120)
                        }
                        discoverableLauncher.launch(intent)
                    }
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        viewModel.onForegroundStart()
    }

    override fun onStop() {
        super.onStop()
        viewModel.onForegroundStop()
    }
}

@Composable
private fun AirMouseRootScaffold(
    viewModel: AirMouseViewModel,
    onRequestPermissions: () -> Unit,
    onEnableBluetooth: () -> Unit,
    onMakeDiscoverable: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var activeTab by remember { mutableStateOf(AirMouseTab.GYRO) }

    LaunchedEffect(activeTab) {
        viewModel.setGyroTouchGateRequired(activeTab == AirMouseTab.GYRO)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                AirMouseTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label
                            )
                        },
                        label = { Text(tab.label, maxLines = 1, softWrap = false) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (activeTab) {
                AirMouseTab.GYRO -> GyroPadScreen(
                    uiState = uiState,
                    onOpenBluetooth = { activeTab = AirMouseTab.BLUETOOTH },
                    onReconnect = { viewModel.reconnectLastDevice() },
                    onTogglePause = viewModel::setPaused,
                    onRecenter = viewModel::recenterPointer,
                    onLeftClick = viewModel::sendQuickLeftClick,
                    onRightPressChanged = viewModel::setRightButtonPressed,
                    onScrollWheel = viewModel::sendScrollWheel,
                    onHorizontalScrollWheel = viewModel::sendHorizontalScrollWheel,
                    onZoomWheel = viewModel::sendZoomWheel,
                    onToggleLaser = viewModel::togglePowerPointLaser,
                    onGyroTouchEngaged = viewModel::setGyroTouchHeld
                )

                AirMouseTab.MOUSE -> MainScreen(
                    uiState = uiState,
                    onOpenBluetooth = { activeTab = AirMouseTab.BLUETOOTH },
                    onReconnect = { viewModel.reconnectLastDevice() },
                    onDisconnect = { viewModel.disconnectHost() },
                    onToggleAirPointer = viewModel::toggleAirPointer,
                    onTogglePause = viewModel::setPaused,
                    onRecenter = viewModel::recenterPointer,
                    onLeftPressChanged = viewModel::setLeftButtonPressed,
                    onToggleDragLock = viewModel::toggleDragLock,
                    onRightPressChanged = viewModel::setRightButtonPressed,
                    onMiddlePressChanged = viewModel::setMiddleButtonPressed,
                    onScrollWheel = viewModel::sendScrollWheel,
                    onHorizontalScrollWheel = viewModel::sendHorizontalScrollWheel,
                    onSensitivityChanged = viewModel::updateUnifiedSensitivity
                )

                AirMouseTab.PRESENT -> PresentationScreen(
                    uiState = uiState,
                    onAction = viewModel::sendPresentationAction,
                    onToggleAirPointer = viewModel::toggleAirPointer,
                    onRecenter = viewModel::recenterPointer,
                    onLeftClick = viewModel::sendQuickLeftClick
                )

                AirMouseTab.BLUETOOTH -> BluetoothScreen(
                    uiState = uiState,
                    onRequestPermissions = onRequestPermissions,
                    onEnableBluetooth = onEnableBluetooth,
                    onMakeDiscoverable = onMakeDiscoverable,
                    onRegisterHid = viewModel::registerHidApp,
                    onSelectProfileMode = viewModel::setHidProfileMode,
                    onConnectDevice = viewModel::connectToAddress,
                    onDisconnect = viewModel::disconnectHost,
                    onReconnectLast = viewModel::reconnectLastDevice,
                    onRefresh = viewModel::refreshBluetooth
                )

                AirMouseTab.SETTINGS -> SettingsScreen(
                    uiState = uiState,
                    onHorizontalSensitivity = viewModel::updateHorizontalSensitivity,
                    onVerticalSensitivity = viewModel::updateVerticalSensitivity,
                    onAcceleration = viewModel::updateCursorAcceleration,
                    onDeadZone = viewModel::updateDeadZone,
                    onSmoothing = viewModel::updateMotionSmoothing,
                    onScrollSensitivity = viewModel::updateScrollSensitivity,
                    onInvertHorizontalScroll = viewModel::updateInvertHorizontalScroll,
                    onHorizontalScrollViaShiftWheel = viewModel::updateHorizontalScrollViaShiftWheel,
                    onWristTiltScroll = viewModel::updateWristTiltScroll,
                    onHoldingOrientation = viewModel::updateHoldingOrientation,
                    onHapticFeedback = viewModel::updateHapticFeedback,
                    onDarkTheme = viewModel::updateDarkTheme,
                    onAutoReconnect = viewModel::updateAutoReconnect,
                    onStartCalibration = viewModel::startCalibration,
                    onResetDefaults = viewModel::resetSettingsDefaults
                )
            }
        }
    }
}
