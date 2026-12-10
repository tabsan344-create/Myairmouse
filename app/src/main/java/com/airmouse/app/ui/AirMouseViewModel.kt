package com.airmouse.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.airmouse.app.data.AirMouseSettings
import com.airmouse.app.data.HoldingOrientation
import com.airmouse.app.data.SettingsRepository
import com.airmouse.app.hid.BluetoothHidController
import com.airmouse.app.hid.BluetoothHidUiState
import com.airmouse.app.hid.HidConnectionState
import com.airmouse.app.hid.HidProfileMode
import com.airmouse.app.hid.HidReportDescriptor
import com.airmouse.app.hid.PresentationAction
import com.airmouse.app.sensor.AirPointerEngine
import com.airmouse.app.sensor.AirPointerUiState
import com.airmouse.app.util.BatteryMonitor
import com.airmouse.app.util.BatteryStatus
import com.airmouse.app.util.HapticFeedbackHelper
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AirMouseUiState(
    val bluetooth: BluetoothHidUiState = BluetoothHidUiState(),
    val pointer: AirPointerUiState = AirPointerUiState(),
    val settings: AirMouseSettings = AirMouseSettings(),
    val battery: BatteryStatus = BatteryStatus(),
    val isDragLocked: Boolean = false
) {
    val isConnected: Boolean
        get() = bluetooth.connectionState == HidConnectionState.CONNECTED

    val keepScreenAwake: Boolean
        get() = isConnected && pointer.isTrackingEnabled && !pointer.isPaused
}

class AirMouseViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsRepository = SettingsRepository(application)
    private val hidController = BluetoothHidController(application)
    private val batteryMonitor = BatteryMonitor(application)
    private val haptics = HapticFeedbackHelper(application)
    private val isDragLockedFlow = MutableStateFlow(false)

    private val airPointerEngine = AirPointerEngine(
        context = application,
        onCursorDelta = { dx, dy, wheel ->
            hidController.sendMouseMovement(dx, dy, wheel)
        },
        onCalibrationComplete = { bx, by, bz ->
            viewModelScope.launch {
                settingsRepository.saveCalibrationBias(bx, by, bz)
                haptics.heavyClick(uiState.value.settings.hapticFeedbackEnabled)
            }
        }
    )

    val uiState: StateFlow<AirMouseUiState> = combine(
        hidController.state,
        airPointerEngine.state,
        settingsRepository.settingsFlow,
        batteryMonitor.status,
        isDragLockedFlow
    ) { bt, ptr, settings, battery, dragLocked ->
        AirMouseUiState(
            bluetooth = bt,
            pointer = ptr,
            settings = settings,
            battery = battery,
            isDragLocked = dragLocked
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AirMouseUiState()
    )

    init {
        hidController.initialize()
        batteryMonitor.start()
        viewModelScope.launch {
            settingsRepository.settingsFlow.collect { settings ->
                airPointerEngine.updateSettings(settings)
                hidController.setAutoReconnect(settings.autoReconnectEnabled)
            }
        }
    }

    fun onForegroundStart() {
        hidController.refreshCapabilitiesAndPermissions()
        batteryMonitor.start()
        airPointerEngine.start()
    }

    fun onForegroundStop() {
        airPointerEngine.setTouchHeld(false)
        hidController.releaseAllInputs()
        isDragLockedFlow.value = false
        airPointerEngine.stop()
        batteryMonitor.stop()
    }

    fun onPermissionsResult() {
        hidController.refreshCapabilitiesAndPermissions()
    }

    fun refreshBluetooth() {
        hidController.refreshCapabilitiesAndPermissions()
    }

    fun registerHidApp() {
        hidController.registerHidApp()
    }

    fun setHidProfileMode(mode: HidProfileMode) {
        hidController.setProfileMode(mode)
    }

    fun connectToAddress(address: String) {
        hidController.connectToAddress(address)
    }

    fun reconnectLastDevice() {
        hidController.reconnectLastDevice()
    }

    fun disconnectHost() {
        isDragLockedFlow.value = false
        hidController.disconnect()
    }

    fun toggleAirPointer(enabled: Boolean) {
        haptics.click(uiState.value.settings.hapticFeedbackEnabled)
        airPointerEngine.setTrackingEnabled(enabled)
    }

    fun setPaused(paused: Boolean) {
        haptics.click(uiState.value.settings.hapticFeedbackEnabled)
        airPointerEngine.setPaused(paused)
    }

    fun setGyroTouchGateRequired(required: Boolean) {
        airPointerEngine.setTouchGateRequired(required)
    }

    fun setGyroTouchHeld(held: Boolean) {
        airPointerEngine.setTouchHeld(held)
    }

    fun recenterPointer() {
        haptics.heavyClick(uiState.value.settings.hapticFeedbackEnabled)
        airPointerEngine.recenter()
    }

    fun startCalibration() {
        haptics.click(uiState.value.settings.hapticFeedbackEnabled)
        airPointerEngine.startCalibration()
    }

    fun setLeftButtonPressed(pressed: Boolean) {
        if (pressed) {
            haptics.click(uiState.value.settings.hapticFeedbackEnabled)
            isDragLockedFlow.value = false
        }
        hidController.setButtonPressed(HidReportDescriptor.BUTTON_LEFT, pressed)
    }

    fun sendQuickLeftClick() {
        haptics.click(uiState.value.settings.hapticFeedbackEnabled)
        isDragLockedFlow.value = false
        hidController.sendClick(HidReportDescriptor.BUTTON_LEFT)
    }

    fun toggleDragLock() {
        haptics.heavyClick(uiState.value.settings.hapticFeedbackEnabled)
        val locked = hidController.toggleButtonLock(HidReportDescriptor.BUTTON_LEFT)
        isDragLockedFlow.value = locked
    }

    fun setRightButtonPressed(pressed: Boolean) {
        if (pressed) haptics.click(uiState.value.settings.hapticFeedbackEnabled)
        hidController.setButtonPressed(HidReportDescriptor.BUTTON_RIGHT, pressed)
    }

    fun setMiddleButtonPressed(pressed: Boolean) {
        if (pressed) haptics.click(uiState.value.settings.hapticFeedbackEnabled)
        hidController.setButtonPressed(HidReportDescriptor.BUTTON_MIDDLE, pressed)
    }

    fun sendScrollWheel(wheelSteps: Int) {
        if (wheelSteps != 0) {
            hidController.sendMouseMovement(0, 0, wheelSteps, 0)
        }
    }

    fun sendHorizontalScrollWheel(hWheelSteps: Int) {
        if (hWheelSteps != 0) {
            val s = uiState.value.settings
            val directedSteps = if (s.invertHorizontalScroll) -hWheelSteps else hWheelSteps
            hidController.sendHorizontalScrollSteps(
                hWheelSteps = directedSteps,
                viaShiftWheel = s.horizontalScrollViaShiftWheel
            )
        }
    }

    fun sendTouchCursorDelta(dx: Int, dy: Int) {
        if (dx != 0 || dy != 0) {
            hidController.sendMouseMovement(dx, dy, 0)
        }
    }

    fun sendZoomWheel(wheelSteps: Int) {
        if (wheelSteps != 0) {
            hidController.sendZoomSteps(wheelSteps)
        }
    }

    fun togglePowerPointLaser() {
        haptics.click(uiState.value.settings.hapticFeedbackEnabled)
        hidController.togglePowerPointLaser()
    }

    fun sendPresentationAction(action: PresentationAction) {
        haptics.click(uiState.value.settings.hapticFeedbackEnabled)
        hidController.sendPresentationAction(action)
    }

    fun updateHorizontalSensitivity(value: Float) {
        viewModelScope.launch { settingsRepository.updateHorizontalSensitivity(value) }
    }

    fun updateVerticalSensitivity(value: Float) {
        viewModelScope.launch { settingsRepository.updateVerticalSensitivity(value) }
    }

    fun updateUnifiedSensitivity(value: Float) {
        viewModelScope.launch {
            settingsRepository.updateHorizontalSensitivity(value)
            settingsRepository.updateVerticalSensitivity(value)
        }
    }

    fun updateCursorAcceleration(value: Float) {
        viewModelScope.launch { settingsRepository.updateCursorAcceleration(value) }
    }

    fun updateDeadZone(value: Float) {
        viewModelScope.launch { settingsRepository.updateDeadZone(value) }
    }

    fun updateMotionSmoothing(value: Float) {
        viewModelScope.launch { settingsRepository.updateMotionSmoothing(value) }
    }

    fun updateScrollSensitivity(value: Float) {
        viewModelScope.launch { settingsRepository.updateScrollSensitivity(value) }
    }

    fun updateInvertHorizontalScroll(inverted: Boolean) {
        viewModelScope.launch { settingsRepository.updateInvertHorizontalScroll(inverted) }
    }

    fun updateHorizontalScrollViaShiftWheel(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateHorizontalScrollViaShiftWheel(enabled) }
    }

    fun updateWristTiltScroll(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateWristTiltScroll(enabled) }
    }

    fun updateHoldingOrientation(orientation: HoldingOrientation) {
        viewModelScope.launch { settingsRepository.updateHoldingOrientation(orientation) }
    }

    fun updateHapticFeedback(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateHapticFeedback(enabled) }
    }

    fun updateDarkTheme(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateDarkTheme(enabled) }
    }

    fun updateAutoReconnect(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.updateAutoReconnect(enabled) }
    }

    fun resetSettingsDefaults() {
        viewModelScope.launch { settingsRepository.resetDefaults() }
    }

    override fun onCleared() {
        super.onCleared()
        airPointerEngine.cleanup()
        hidController.cleanup()
        batteryMonitor.stop()
    }
}
