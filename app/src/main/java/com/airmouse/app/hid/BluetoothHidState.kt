package com.airmouse.app.hid

enum class HidSupportStatus {
    CHECKING,
    SUPPORTED,
    UNSUPPORTED_API_LEVEL,
    UNSUPPORTED_HARDWARE,
    BLUETOOTH_UNAVAILABLE
}

enum class HidRegistrationState {
    UNREGISTERED,
    REGISTERING,
    REGISTERED,
    FAILED
}

enum class HidConnectionState {
    DISCONNECTED,
    CONNECTING,
    CONNECTED,
    DISCONNECTING
}

enum class HidProfileMode {
    COMBO,
    MOUSE_ONLY
}

enum class PresentationAction(val label: String) {
    NEXT_SLIDE("Next Slide"),
    PREVIOUS_SLIDE("Previous Slide"),
    START_PRESENTATION("Start From Beginning"),
    START_CURRENT_SLIDE("Start Current Slide"),
    END_PRESENTATION("End Presentation"),
    BLACK_SCREEN("Black Screen")
}

data class PairedHostDevice(
    val name: String,
    val address: String,
    val isConnected: Boolean,
    val majorDeviceClass: Int
)

data class BluetoothHidUiState(
    val isBluetoothAvailable: Boolean = false,
    val isBluetoothEnabled: Boolean = false,
    val hasPermissions: Boolean = false,
    val hidSupportStatus: HidSupportStatus = HidSupportStatus.CHECKING,
    val registrationState: HidRegistrationState = HidRegistrationState.UNREGISTERED,
    val profileMode: HidProfileMode = HidProfileMode.COMBO,
    val connectionState: HidConnectionState = HidConnectionState.DISCONNECTED,
    val isDiscoverable: Boolean = false,
    val connectedDeviceName: String? = null,
    val connectedDeviceAddress: String? = null,
    val pairedDevices: List<PairedHostDevice> = emptyList(),
    val lastErrorMessage: String? = null,
    val activeButtonsMask: Int = 0,
    val reportsSentCount: Long = 0L
)
