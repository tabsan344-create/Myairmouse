package com.airmouse.app.hid

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothHidDevice
import android.bluetooth.BluetoothHidDeviceAppSdpSettings
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

@SuppressLint("MissingPermission")
class BluetoothHidController(
    private val context: Context
) {
    companion object {
        private const val TAG = "AirMouseHID"
        private const val PROXY_BIND_TIMEOUT_MS = 3500L
        private const val KEY_TAP_HOLD_MS = 45L
        private const val MAX_AUTO_RECONNECT_ATTEMPTS = 2
    }

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val callbackExecutor = Executors.newSingleThreadExecutor()

    private val bluetoothManager: BluetoothManager? =
        appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager?.adapter

    private var hidDevice: BluetoothHidDevice? = null
    private var connectedHost: BluetoothDevice? = null
    private var lastAttemptedHost: BluetoothDevice? = null
    private var isReceiverRegistered = false
    private var autoReconnectEnabled = true
    private var proxyBindTimeoutJob: Job? = null
    private var reconnectJob: Job? = null
    private var profileSwitchJob: Job? = null
    private var zoomModifierReleaseJob: Job? = null
    private var userInitiatedDisconnect = false
    private var isZoomCtrlHeld = false
    private var autoReconnectAttempts = 0

    private val activeButtons = AtomicInteger(0)

    private val _state = MutableStateFlow(BluetoothHidUiState())
    val state: StateFlow<BluetoothHidUiState> = _state.asStateFlow()

    private val bluetoothReceiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            when (intent?.action) {
                BluetoothAdapter.ACTION_STATE_CHANGED -> {
                    val btState = intent.getIntExtra(
                        BluetoothAdapter.EXTRA_STATE,
                        BluetoothAdapter.ERROR
                    )
                    handleAdapterStateChanged(btState)
                }

                BluetoothAdapter.ACTION_SCAN_MODE_CHANGED -> {
                    val scanMode = intent.getIntExtra(
                        BluetoothAdapter.EXTRA_SCAN_MODE,
                        BluetoothAdapter.SCAN_MODE_NONE
                    )
                    _state.update {
                        it.copy(
                            isDiscoverable = scanMode == BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE
                        )
                    }
                }

                BluetoothDevice.ACTION_BOND_STATE_CHANGED -> {
                    refreshPairedDevices()
                }
            }
        }
    }

    private val profileListener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile?) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            proxyBindTimeoutJob?.cancel()
            val hid = proxy as? BluetoothHidDevice
            if (hid == null) {
                _state.update {
                    it.copy(
                        hidSupportStatus = HidSupportStatus.UNSUPPORTED_HARDWARE,
                        lastErrorMessage = "Device returned an invalid Bluetooth HID Device proxy."
                    )
                }
                return
            }
            hidDevice = hid
            _state.update {
                it.copy(
                    hidSupportStatus = HidSupportStatus.SUPPORTED,
                    lastErrorMessage = null
                )
            }
            registerHidApp()
        }

        override fun onServiceDisconnected(profile: Int) {
            if (profile != BluetoothProfile.HID_DEVICE) return
            Log.w(TAG, "Bluetooth HID profile service disconnected")
            releaseButtonsLocally()
            hidDevice = null
            connectedHost = null
            _state.update {
                it.copy(
                    registrationState = HidRegistrationState.UNREGISTERED,
                    connectionState = HidConnectionState.DISCONNECTED,
                    connectedDeviceName = null,
                    connectedDeviceAddress = null,
                    lastErrorMessage = "Bluetooth HID system service disconnected."
                )
            }
        }
    }

    private val hidCallback = object : BluetoothHidDevice.Callback() {
        override fun onAppStatusChanged(pluggedDevice: BluetoothDevice?, registered: Boolean) {
            scope.launch {
                if (registered) {
                    _state.update {
                        it.copy(
                            registrationState = HidRegistrationState.REGISTERED,
                            lastErrorMessage = null
                        )
                    }
                    refreshPairedDevices()
                    if (pluggedDevice != null && autoReconnectEnabled && !userInitiatedDisconnect) {
                        delay(750L)
                        if (_state.value.connectionState == HidConnectionState.DISCONNECTED &&
                            _state.value.registrationState == HidRegistrationState.REGISTERED
                        ) {
                            connectToDevice(pluggedDevice)
                        }
                    }
                } else {
                    releaseButtonsLocally()
                    connectedHost = null
                    _state.update {
                        it.copy(
                            registrationState = HidRegistrationState.UNREGISTERED,
                            connectionState = HidConnectionState.DISCONNECTED,
                            connectedDeviceName = null,
                            connectedDeviceAddress = null
                        )
                    }
                }
            }
        }

        override fun onConnectionStateChanged(device: BluetoothDevice?, state: Int) {
            scope.launch {
                when (state) {
                    BluetoothProfile.STATE_CONNECTED -> {
                        reconnectJob?.cancel()
                        autoReconnectAttempts = 0
                        userInitiatedDisconnect = false
                        connectedHost = device
                        lastAttemptedHost = device
                        activeButtons.set(0)
                        val hostName = safeDeviceName(device)
                        _state.update {
                            it.copy(
                                connectionState = HidConnectionState.CONNECTED,
                                connectedDeviceName = hostName,
                                connectedDeviceAddress = device?.address,
                                activeButtonsMask = 0,
                                lastErrorMessage = null
                            )
                        }
                        refreshPairedDevices()
                        sendRawMouseReport(0, 0, 0, 0)
                    }

                    BluetoothProfile.STATE_CONNECTING -> {
                        _state.update {
                            it.copy(
                                connectionState = HidConnectionState.CONNECTING,
                                connectedDeviceName = safeDeviceName(device),
                                connectedDeviceAddress = device?.address,
                                lastErrorMessage = null
                            )
                        }
                    }

                    BluetoothProfile.STATE_DISCONNECTING -> {
                        releaseAllInputs()
                        _state.update {
                            it.copy(connectionState = HidConnectionState.DISCONNECTING)
                        }
                    }

                    BluetoothProfile.STATE_DISCONNECTED -> {
                        val prevState = _state.value.connectionState
                        val wasFullyConnected = prevState == HidConnectionState.CONNECTED
                        val wasConnecting = prevState == HidConnectionState.CONNECTING
                        releaseButtonsLocally()
                        connectedHost = null
                        val hostName = safeDeviceName(device)
                        val errorMsg = when {
                            userInitiatedDisconnect -> null
                            wasConnecting ->
                                "Connection to $hostName closed during HID handshake. On Windows 11: Remove this phone in Windows Bluetooth settings, keep AirMouse open (Registered), tap Make Discoverable, and re-pair — or try Mouse-Only profile."
                            wasFullyConnected ->
                                "Connection to $hostName closed."
                            else -> _state.value.lastErrorMessage
                        }
                        _state.update {
                            it.copy(
                                connectionState = HidConnectionState.DISCONNECTED,
                                connectedDeviceName = null,
                                connectedDeviceAddress = null,
                                activeButtonsMask = 0,
                                lastErrorMessage = errorMsg
                            )
                        }
                        refreshPairedDevices()
                        val target = device ?: lastAttemptedHost
                        if (wasFullyConnected &&
                            autoReconnectEnabled &&
                            !userInitiatedDisconnect &&
                            target != null &&
                            autoReconnectAttempts < MAX_AUTO_RECONNECT_ATTEMPTS
                        ) {
                            autoReconnectAttempts++
                            scheduleAutoReconnect(target)
                        }
                    }
                }
            }
        }

        override fun onGetReport(device: BluetoothDevice?, type: Byte, id: Byte, bufferSize: Int) {
            val hid = hidDevice ?: return
            if (device == null) return
            val payload = when (id.toInt() and 0xFF) {
                HidReportDescriptor.REPORT_ID_MOUSE ->
                    HidReportDescriptor.buildMouseReport(activeButtons.get(), 0, 0, 0)
                HidReportDescriptor.REPORT_ID_KEYBOARD ->
                    HidReportDescriptor.EMPTY_KEYBOARD_REPORT
                else -> {
                    hid.reportError(device, BluetoothHidDevice.ERROR_RSP_INVALID_RPT_ID)
                    return
                }
            }
            hid.replyReport(device, type, id, payload)
        }

        override fun onSetReport(device: BluetoothDevice?, type: Byte, id: Byte, data: ByteArray?) {
            Log.d(TAG, "onSetReport: type=$type id=$id len=${data?.size ?: 0}")
        }

        override fun onSetProtocol(device: BluetoothDevice?, protocol: Byte) {
            Log.d(TAG, "onSetProtocol: protocol=$protocol")
        }

        override fun onInterruptData(device: BluetoothDevice?, reportId: Byte, data: ByteArray?) {
            Log.d(TAG, "onInterruptData: reportId=$reportId len=${data?.size ?: 0}")
        }

        override fun onVirtualCableUnplug(device: BluetoothDevice?) {
            scope.launch {
                releaseButtonsLocally()
                connectedHost = null
                _state.update {
                    it.copy(
                        connectionState = HidConnectionState.DISCONNECTED,
                        connectedDeviceName = null,
                        connectedDeviceAddress = null,
                        lastErrorMessage = "Host laptop unplugged virtual HID cable. Reconnect when ready."
                    )
                }
                refreshPairedDevices()
            }
        }
    }

    fun initialize() {
        registerReceiverIfNeeded()
        refreshCapabilitiesAndPermissions()
    }

    fun setAutoReconnect(enabled: Boolean) {
        autoReconnectEnabled = enabled
        if (!enabled) {
            reconnectJob?.cancel()
        }
    }

    fun refreshCapabilitiesAndPermissions() {
        val hasPerms = BluetoothPermissionHelper.hasAllPermissions(appContext)
        val adapter = bluetoothAdapter

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            _state.update {
                it.copy(
                    isBluetoothAvailable = adapter != null,
                    isBluetoothEnabled = adapter?.isEnabled == true,
                    hasPermissions = hasPerms,
                    hidSupportStatus = HidSupportStatus.UNSUPPORTED_API_LEVEL,
                    lastErrorMessage = "Android 9 (API 28) or higher is required for native Bluetooth HID Device mode."
                )
            }
            return
        }

        if (adapter == null) {
            _state.update {
                it.copy(
                    isBluetoothAvailable = false,
                    isBluetoothEnabled = false,
                    hasPermissions = hasPerms,
                    hidSupportStatus = HidSupportStatus.BLUETOOTH_UNAVAILABLE,
                    lastErrorMessage = "No Bluetooth radio found on this device."
                )
            }
            return
        }

        val enabled = adapter.isEnabled
        val discoverable = if (hasPerms && enabled) {
            runCatching {
                adapter.scanMode == BluetoothAdapter.SCAN_MODE_CONNECTABLE_DISCOVERABLE
            }.getOrDefault(false)
        } else {
            false
        }

        _state.update {
            it.copy(
                isBluetoothAvailable = true,
                isBluetoothEnabled = enabled,
                hasPermissions = hasPerms,
                isDiscoverable = discoverable
            )
        }

        if (!hasPerms) {
            _state.update {
                it.copy(lastErrorMessage = "Grant Bluetooth permissions to register as a wireless mouse.")
            }
            return
        }

        if (!enabled) {
            _state.update {
                it.copy(
                    registrationState = HidRegistrationState.UNREGISTERED,
                    connectionState = HidConnectionState.DISCONNECTED,
                    connectedDeviceName = null,
                    connectedDeviceAddress = null,
                    pairedDevices = emptyList(),
                    lastErrorMessage = "Bluetooth is turned off. Enable Bluetooth to connect."
                )
            }
            return
        }

        refreshPairedDevices()

        if (hidDevice == null) {
            bindHidProfileProxy()
        } else if (_state.value.registrationState == HidRegistrationState.UNREGISTERED ||
            _state.value.registrationState == HidRegistrationState.FAILED
        ) {
            registerHidApp()
        }
    }

    private fun handleAdapterStateChanged(btState: Int) {
        when (btState) {
            BluetoothAdapter.STATE_ON -> refreshCapabilitiesAndPermissions()
            BluetoothAdapter.STATE_OFF, BluetoothAdapter.STATE_TURNING_OFF -> {
                releaseButtonsLocally()
                reconnectJob?.cancel()
                hidDevice = null
                connectedHost = null
                _state.update {
                    it.copy(
                        isBluetoothEnabled = false,
                        isDiscoverable = false,
                        registrationState = HidRegistrationState.UNREGISTERED,
                        connectionState = HidConnectionState.DISCONNECTED,
                        connectedDeviceName = null,
                        connectedDeviceAddress = null,
                        pairedDevices = emptyList(),
                        lastErrorMessage = "Bluetooth was disabled."
                    )
                }
            }
        }
    }

    private fun bindHidProfileProxy() {
        val adapter = bluetoothAdapter ?: return
        if (!BluetoothPermissionHelper.hasAllPermissions(appContext)) return

        _state.update { it.copy(hidSupportStatus = HidSupportStatus.CHECKING) }
        proxyBindTimeoutJob?.cancel()
        proxyBindTimeoutJob = scope.launch {
            delay(PROXY_BIND_TIMEOUT_MS)
            if (hidDevice == null) {
                _state.update {
                    it.copy(
                        hidSupportStatus = HidSupportStatus.UNSUPPORTED_HARDWARE,
                        lastErrorMessage = "This device's Bluetooth stack did not respond to BluetoothHidDevice profile binding. Some OEM ROMs disable Bluetooth HID Device mode."
                    )
                }
            }
        }

        val initiated = runCatching {
            adapter.getProfileProxy(appContext, profileListener, BluetoothProfile.HID_DEVICE)
        }.getOrElse { false }

        if (!initiated) {
            proxyBindTimeoutJob?.cancel()
            _state.update {
                it.copy(
                    hidSupportStatus = HidSupportStatus.UNSUPPORTED_HARDWARE,
                    lastErrorMessage = "Bluetooth HID Device profile is not supported by this phone or Android build."
                )
            }
        }
    }

    fun setProfileMode(mode: HidProfileMode) {
        if (_state.value.profileMode == mode) return
        _state.update { it.copy(profileMode = mode, lastErrorMessage = null) }
        val hid = hidDevice ?: return
        if (!BluetoothPermissionHelper.hasAllPermissions(appContext)) return

        profileSwitchJob?.cancel()
        reconnectJob?.cancel()
        userInitiatedDisconnect = true
        releaseAllInputs()
        connectedHost?.let { host -> runCatching { hid.disconnect(host) } }
        connectedHost = null

        profileSwitchJob = scope.launch {
            runCatching { hid.unregisterApp() }
            _state.update {
                it.copy(
                    registrationState = HidRegistrationState.UNREGISTERED,
                    connectionState = HidConnectionState.DISCONNECTED,
                    connectedDeviceName = null,
                    connectedDeviceAddress = null
                )
            }
            delay(350L)
            userInitiatedDisconnect = false
            registerHidApp()
        }
    }

    fun registerHidApp() {
        val hid = hidDevice ?: run {
            refreshCapabilitiesAndPermissions()
            return
        }
        if (!BluetoothPermissionHelper.hasAllPermissions(appContext)) return
        val currentReg = _state.value.registrationState
        if (currentReg == HidRegistrationState.REGISTERING || currentReg == HidRegistrationState.REGISTERED) {
            return
        }

        _state.update { it.copy(registrationState = HidRegistrationState.REGISTERING, lastErrorMessage = null) }

        val mode = _state.value.profileMode
        val subclass = if (mode == HidProfileMode.MOUSE_ONLY) {
            BluetoothHidDevice.SUBCLASS1_MOUSE
        } else {
            BluetoothHidDevice.SUBCLASS1_COMBO
        }
        val descriptor = if (mode == HidProfileMode.MOUSE_ONLY) {
            HidReportDescriptor.MOUSE_ONLY_DESCRIPTOR
        } else {
            HidReportDescriptor.DESCRIPTOR
        }

        val sdp = BluetoothHidDeviceAppSdpSettings(
            "AirMouse",
            if (mode == HidProfileMode.MOUSE_ONLY) "Wireless Air Mouse" else "Bluetooth Air Mouse & Presenter",
            "AirMouse",
            subclass,
            descriptor
        )

        val accepted = try {
            // Use default QoS (null) for widest Windows 11 Bluetooth L2CAP compatibility
            hid.registerApp(sdp, null, null, callbackExecutor, hidCallback)
        } catch (se: SecurityException) {
            _state.update {
                it.copy(
                    registrationState = HidRegistrationState.FAILED,
                    lastErrorMessage = "Permission denied while registering Bluetooth HID profile."
                )
            }
            return
        } catch (e: Exception) {
            false
        }

        if (!accepted) {
            _state.update {
                it.copy(
                    registrationState = HidRegistrationState.FAILED,
                    lastErrorMessage = "Android rejected Bluetooth HID app registration. Try toggling Bluetooth off and on."
                )
            }
        }
    }

    fun refreshPairedDevices() {
        val adapter = bluetoothAdapter ?: return
        if (!BluetoothPermissionHelper.hasAllPermissions(appContext) || !adapter.isEnabled) {
            _state.update { it.copy(pairedDevices = emptyList()) }
            return
        }
        val bonded = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
        val connectedAddr = connectedHost?.address
        val devices = bonded.map { device ->
            PairedHostDevice(
                name = safeDeviceName(device),
                address = device.address,
                isConnected = device.address == connectedAddr &&
                    _state.value.connectionState == HidConnectionState.CONNECTED,
                majorDeviceClass = device.bluetoothClass?.majorDeviceClass ?: 0
            )
        }.sortedByDescending { it.isConnected }
        _state.update { it.copy(pairedDevices = devices) }
    }

    fun connectToAddress(address: String) {
        val adapter = bluetoothAdapter ?: return
        if (!BluetoothPermissionHelper.hasAllPermissions(appContext)) return
        val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull()
        if (device == null) {
            _state.update { it.copy(lastErrorMessage = "Unable to locate Bluetooth device $address.") }
            return
        }
        connectToDevice(device)
    }

    fun connectToDevice(device: BluetoothDevice) {
        val hid = hidDevice
        if (hid == null) {
            _state.update { it.copy(lastErrorMessage = "Bluetooth HID service is not ready yet.") }
            refreshCapabilitiesAndPermissions()
            return
        }
        if (_state.value.registrationState != HidRegistrationState.REGISTERED) {
            _state.update { it.copy(lastErrorMessage = "Registering HID profile first...") }
            registerHidApp()
            return
        }
        if (!BluetoothPermissionHelper.hasAllPermissions(appContext)) return

        reconnectJob?.cancel()
        userInitiatedDisconnect = false
        lastAttemptedHost = device
        _state.update {
            it.copy(
                connectionState = HidConnectionState.CONNECTING,
                connectedDeviceName = safeDeviceName(device),
                connectedDeviceAddress = device.address,
                lastErrorMessage = null
            )
        }

        val initiated = runCatching { hid.connect(device) }.getOrElse { false }
        if (!initiated) {
            _state.update {
                it.copy(
                    connectionState = HidConnectionState.DISCONNECTED,
                    connectedDeviceName = null,
                    connectedDeviceAddress = null,
                    lastErrorMessage = "Failed to initiate HID connection to ${safeDeviceName(device)}. Ensure the laptop is awake with Bluetooth enabled."
                )
            }
        }
    }

    fun reconnectLastDevice() {
        val target = connectedHost ?: lastAttemptedHost ?: run {
            val adapter = bluetoothAdapter
            if (adapter != null && BluetoothPermissionHelper.hasAllPermissions(appContext)) {
                adapter.bondedDevices?.firstOrNull()
            } else {
                null
            }
        }
        if (target == null) {
            _state.update {
                it.copy(lastErrorMessage = "No paired Windows 11 laptop found. Pair your phone in Windows Bluetooth settings first.")
            }
            return
        }
        connectToDevice(target)
    }

    fun disconnect() {
        userInitiatedDisconnect = true
        reconnectJob?.cancel()
        releaseAllInputs()
        val host = connectedHost
        val hid = hidDevice
        if (host != null && hid != null && BluetoothPermissionHelper.hasAllPermissions(appContext)) {
            runCatching { hid.disconnect(host) }
        }
        connectedHost = null
        _state.update {
            it.copy(
                connectionState = HidConnectionState.DISCONNECTED,
                connectedDeviceName = null,
                connectedDeviceAddress = null
            )
        }
        refreshPairedDevices()
    }

    private fun scheduleAutoReconnect(device: BluetoothDevice) {
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            delay(1800L)
            if (autoReconnectEnabled &&
                !userInitiatedDisconnect &&
                _state.value.connectionState == HidConnectionState.DISCONNECTED &&
                _state.value.registrationState == HidRegistrationState.REGISTERED
            ) {
                connectToDevice(device)
            }
        }
    }

    fun setButtonPressed(buttonBit: Int, pressed: Boolean) {
        val newMask = activeButtons.updateAndGet { current ->
            if (pressed) current or buttonBit else current and buttonBit.inv()
        }
        _state.update { it.copy(activeButtonsMask = newMask) }
        sendRawMouseReport(newMask, 0, 0, 0)
    }

    fun toggleButtonLock(buttonBit: Int): Boolean {
        var nowPressed = false
        val newMask = activeButtons.updateAndGet { current ->
            nowPressed = (current and buttonBit) == 0
            if (nowPressed) current or buttonBit else current and buttonBit.inv()
        }
        _state.update { it.copy(activeButtonsMask = newMask) }
        sendRawMouseReport(newMask, 0, 0, 0)
        return nowPressed
    }

    fun sendClick(buttonBit: Int) {
        scope.launch {
            setButtonPressed(buttonBit, true)
            delay(35L)
            setButtonPressed(buttonBit, false)
        }
    }

    fun sendMouseMovement(dx: Int, dy: Int, wheel: Int = 0, hWheel: Int = 0) {
        if (dx == 0 && dy == 0 && wheel == 0 && hWheel == 0) return
        sendRawMouseReport(activeButtons.get(), dx, dy, wheel, hWheel)
    }

    fun sendZoomSteps(wheelSteps: Int) {
        if (wheelSteps == 0) return
        val host = connectedHost ?: return
        val hid = hidDevice ?: return
        if (_state.value.connectionState != HidConnectionState.CONNECTED) return
        if (!BluetoothPermissionHelper.hasAllPermissions(appContext)) return

        if (_state.value.profileMode == HidProfileMode.COMBO) {
            if (!isZoomCtrlHeld) {
                val ctrlPress = HidReportDescriptor.buildKeyboardReport(
                    modifier = HidReportDescriptor.MODIFIER_LEFT_CTRL,
                    keyCode = 0x00
                )
                val ctrlSent = runCatching {
                    hid.sendReport(host, HidReportDescriptor.REPORT_ID_KEYBOARD, ctrlPress)
                }.getOrDefault(false)
                if (ctrlSent) {
                    isZoomCtrlHeld = true
                    incrementReportsCount()
                }
            }
            sendRawMouseReport(activeButtons.get(), 0, 0, wheelSteps)
            zoomModifierReleaseJob?.cancel()
            zoomModifierReleaseJob = scope.launch {
                delay(240L)
                releaseZoomCtrlModifier()
            }
        } else {
            sendRawMouseReport(activeButtons.get(), 0, 0, wheelSteps)
        }
    }

    private fun releaseZoomCtrlModifier() {
        if (!isZoomCtrlHeld) return
        isZoomCtrlHeld = false
        val host = connectedHost ?: return
        val hid = hidDevice ?: return
        if (!BluetoothPermissionHelper.hasAllPermissions(appContext)) return
        val ok = runCatching {
            hid.sendReport(
                host,
                HidReportDescriptor.REPORT_ID_KEYBOARD,
                HidReportDescriptor.EMPTY_KEYBOARD_REPORT
            )
        }.getOrDefault(false)
        if (ok) {
            incrementReportsCount()
        }
    }

    fun togglePowerPointLaser() {
        sendKeyboardTap(HidReportDescriptor.MODIFIER_LEFT_CTRL, HidReportDescriptor.KEY_L)
    }

    fun sendPresentationAction(action: PresentationAction) {
        val (modifier, keyCode) = when (action) {
            PresentationAction.NEXT_SLIDE ->
                HidReportDescriptor.MODIFIER_NONE to HidReportDescriptor.KEY_PAGE_DOWN
            PresentationAction.PREVIOUS_SLIDE ->
                HidReportDescriptor.MODIFIER_NONE to HidReportDescriptor.KEY_PAGE_UP
            PresentationAction.START_PRESENTATION ->
                HidReportDescriptor.MODIFIER_NONE to HidReportDescriptor.KEY_F5
            PresentationAction.START_CURRENT_SLIDE ->
                HidReportDescriptor.MODIFIER_LEFT_SHIFT to HidReportDescriptor.KEY_F5
            PresentationAction.END_PRESENTATION ->
                HidReportDescriptor.MODIFIER_NONE to HidReportDescriptor.KEY_ESCAPE
            PresentationAction.BLACK_SCREEN ->
                HidReportDescriptor.MODIFIER_NONE to HidReportDescriptor.KEY_B
        }
        sendKeyboardTap(modifier, keyCode)
    }

    fun sendKeyboardTap(modifier: Byte, keyCode: Byte) {
        val host = connectedHost ?: return
        val hid = hidDevice ?: return
        if (!BluetoothPermissionHelper.hasAllPermissions(appContext)) return

        scope.launch {
            val pressReport = HidReportDescriptor.buildKeyboardReport(modifier, keyCode)
            val sentPress = runCatching {
                hid.sendReport(host, HidReportDescriptor.REPORT_ID_KEYBOARD, pressReport)
            }.getOrDefault(false)
            if (sentPress) {
                incrementReportsCount()
                delay(KEY_TAP_HOLD_MS)
                runCatching {
                    hid.sendReport(
                        host,
                        HidReportDescriptor.REPORT_ID_KEYBOARD,
                        HidReportDescriptor.EMPTY_KEYBOARD_REPORT
                    )
                }
                incrementReportsCount()
            }
        }
    }

    fun releaseAllInputs() {
        zoomModifierReleaseJob?.cancel()
        isZoomCtrlHeld = false
        val hadButtons = activeButtons.getAndSet(0) != 0
        _state.update { it.copy(activeButtonsMask = 0) }
        val host = connectedHost ?: return
        val hid = hidDevice ?: return
        if (!BluetoothPermissionHelper.hasAllPermissions(appContext)) return
        if (hadButtons) {
            runCatching {
                hid.sendReport(host, HidReportDescriptor.REPORT_ID_MOUSE, HidReportDescriptor.EMPTY_MOUSE_REPORT)
            }
        }
        runCatching {
            hid.sendReport(host, HidReportDescriptor.REPORT_ID_KEYBOARD, HidReportDescriptor.EMPTY_KEYBOARD_REPORT)
        }
    }

    private fun releaseButtonsLocally() {
        activeButtons.set(0)
        _state.update { it.copy(activeButtonsMask = 0) }
    }

    private fun sendRawMouseReport(buttonsMask: Int, dx: Int, dy: Int, wheel: Int, hWheel: Int = 0) {
        val host = connectedHost ?: return
        val hid = hidDevice ?: return
        if (_state.value.connectionState != HidConnectionState.CONNECTED) return
        if (!BluetoothPermissionHelper.hasAllPermissions(appContext)) return

        val report = HidReportDescriptor.buildMouseReport(buttonsMask, dx, dy, wheel, hWheel)
        val ok = runCatching {
            hid.sendReport(host, HidReportDescriptor.REPORT_ID_MOUSE, report)
        }.getOrDefault(false)

        if (ok) {
            incrementReportsCount()
        }
    }

    private fun incrementReportsCount() {
        _state.update { it.copy(reportsSentCount = it.reportsSentCount + 1L) }
    }

    private fun safeDeviceName(device: BluetoothDevice?): String {
        if (device == null) return "Unknown Device"
        return runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() } ?: device.address
    }

    private fun registerReceiverIfNeeded() {
        if (isReceiverRegistered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothAdapter.ACTION_STATE_CHANGED)
            addAction(BluetoothAdapter.ACTION_SCAN_MODE_CHANGED)
            addAction(BluetoothDevice.ACTION_BOND_STATE_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            appContext.registerReceiver(bluetoothReceiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            appContext.registerReceiver(bluetoothReceiver, filter)
        }
        isReceiverRegistered = true
    }

    fun cleanup() {
        reconnectJob?.cancel()
        profileSwitchJob?.cancel()
        proxyBindTimeoutJob?.cancel()
        releaseAllInputs()
        val hid = hidDevice
        if (hid != null && BluetoothPermissionHelper.hasAllPermissions(appContext)) {
            runCatching {
                connectedHost?.let { hid.disconnect(it) }
                hid.unregisterApp()
            }
            bluetoothAdapter?.closeProfileProxy(BluetoothProfile.HID_DEVICE, hid)
        }
        hidDevice = null
        connectedHost = null
        if (isReceiverRegistered) {
            runCatching { appContext.unregisterReceiver(bluetoothReceiver) }
            isReceiverRegistered = false
        }
        callbackExecutor.shutdownNow()
        scope.cancel()
    }
}
