package com.airmouse.app.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.view.Surface
import android.view.WindowManager
import com.airmouse.app.data.AirMouseSettings
import com.airmouse.app.data.CalibrationState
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class AirPointerUiState(
    val hasGyroscope: Boolean = true,
    val hasRotationVector: Boolean = true,
    val isTrackingEnabled: Boolean = true,
    val isPaused: Boolean = false,
    val isTouchGateRequired: Boolean = true,
    val isTouchHeld: Boolean = false,
    val calibrationState: CalibrationState = CalibrationState.UNCALIBRATED,
    val calibrationProgress: Float = 0f,
    val lastDx: Int = 0,
    val lastDy: Int = 0,
    val sensorError: String? = null
) {
    val isActivelySteering: Boolean
        get() = isTrackingEnabled && !isPaused && (!isTouchGateRequired || isTouchHeld)
}

class AirPointerEngine(
    context: Context,
    private val onCursorDelta: (dx: Int, dy: Int, wheel: Int) -> Unit,
    private val onCalibrationComplete: (bx: Float, by: Float, bz: Float) -> Unit
) : SensorEventListener {

    companion object {
        private const val REPORT_INTERVAL_MS = 16L
        private const val CALIBRATION_SAMPLE_TARGET = 90
    }

    private val appContext = context.applicationContext
    private val sensorManager =
        appContext.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val windowManager =
        appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private val gyroscopeSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private val rotationSensor: Sensor? =
        sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
            ?: sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

    private val processor = CursorMotionProcessor()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var currentSettings = AirMouseSettings()
    private var isListening = false
    private var lastGyroTimestampNs = 0L

    private val pendingLock = Any()
    private var pendingDx = 0
    private var pendingDy = 0
    private var pendingWheel = 0
    private var reportLoopJob: Job? = null

    private var isCalibrating = false
    private var calSamplesCount = 0
    private var calSumX = 0.0
    private var calSumY = 0.0
    private var calSumZ = 0.0

    private val _state = MutableStateFlow(
        AirPointerUiState(
            hasGyroscope = gyroscopeSensor != null,
            hasRotationVector = rotationSensor != null,
            sensorError = if (gyroscopeSensor == null) {
                "No gyroscope sensor detected on this device. Air Pointer requires a hardware gyroscope."
            } else {
                null
            }
        )
    )
    val state: StateFlow<AirPointerUiState> = _state.asStateFlow()

    fun updateSettings(settings: AirMouseSettings) {
        val biasChanged = settings.gyroBiasX != currentSettings.gyroBiasX ||
            settings.gyroBiasY != currentSettings.gyroBiasY ||
            settings.gyroBiasZ != currentSettings.gyroBiasZ
        currentSettings = settings
        if (biasChanged || settings.isCalibrated) {
            processor.syncCalibratedBias(settings.gyroBiasX, settings.gyroBiasY, settings.gyroBiasZ)
        }
        if (!isCalibrating) {
            _state.update {
                it.copy(
                    calibrationState = if (settings.isCalibrated) {
                        CalibrationState.CALIBRATED
                    } else {
                        CalibrationState.UNCALIBRATED
                    }
                )
            }
        }
    }

    fun start() {
        if (gyroscopeSensor == null) return
        if (!isListening) {
            lastGyroTimestampNs = 0L
            val gyroRegistered = sensorManager.registerListener(
                this,
                gyroscopeSensor,
                SensorManager.SENSOR_DELAY_GAME
            )
            rotationSensor?.let {
                sensorManager.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
            }
            if (!gyroRegistered) {
                _state.update {
                    it.copy(sensorError = "Failed to register gyroscope sensor listener.")
                }
                return
            }
            isListening = true
            _state.update { it.copy(sensorError = null) }
        }
        startReportLoop()
    }

    fun stop() {
        if (isListening) {
            sensorManager.unregisterListener(this)
            isListening = false
        }
        reportLoopJob?.cancel()
        reportLoopJob = null
        lastGyroTimestampNs = 0L
        synchronized(pendingLock) {
            pendingDx = 0
            pendingDy = 0
            pendingWheel = 0
        }
        processor.resetAccumulators()
    }

    fun setTrackingEnabled(enabled: Boolean) {
        _state.update { it.copy(isTrackingEnabled = enabled) }
        if (!enabled) {
            processor.resetAccumulators()
            synchronized(pendingLock) {
                pendingDx = 0
                pendingDy = 0
                pendingWheel = 0
            }
        }
    }

    fun setPaused(paused: Boolean) {
        _state.update { it.copy(isPaused = paused) }
        if (paused) {
            processor.resetAccumulators()
        }
    }

    fun setTouchGateRequired(required: Boolean) {
        _state.update {
            it.copy(
                isTouchGateRequired = required,
                isTouchHeld = if (required) it.isTouchHeld else false
            )
        }
        if (required && !_state.value.isTouchHeld) {
            clearPendingMotion()
        }
    }

    fun setTouchHeld(held: Boolean) {
        if (_state.value.isTouchHeld == held) return
        _state.update { it.copy(isTouchHeld = held) }
        if (held) {
            processor.resetAccumulators()
        } else {
            clearPendingMotion()
        }
    }

    private fun clearPendingMotion() {
        processor.resetAccumulators()
        synchronized(pendingLock) {
            pendingDx = 0
            pendingDy = 0
            pendingWheel = 0
        }
    }

    fun recenter() {
        processor.recenter()
        synchronized(pendingLock) {
            pendingDx = 0
            pendingDy = 0
            pendingWheel = 0
        }
    }

    fun startCalibration() {
        if (gyroscopeSensor == null) return
        if (!isListening) start()
        isCalibrating = true
        calSamplesCount = 0
        calSumX = 0.0
        calSumY = 0.0
        calSumZ = 0.0
        _state.update {
            it.copy(
                calibrationState = CalibrationState.CALIBRATING,
                calibrationProgress = 0f
            )
        }
    }

    private fun startReportLoop() {
        if (reportLoopJob?.isActive == true) return
        reportLoopJob = scope.launch {
            while (isActive) {
                delay(REPORT_INTERVAL_MS)
                val dx: Int
                val dy: Int
                val wheel: Int
                synchronized(pendingLock) {
                    dx = pendingDx.coerceIn(-127, 127)
                    dy = pendingDy.coerceIn(-127, 127)
                    wheel = pendingWheel.coerceIn(-127, 127)
                    pendingDx = 0
                    pendingDy = 0
                    pendingWheel = 0
                }
                if (dx != 0 || dy != 0 || wheel != 0) {
                    onCursorDelta(dx, dy, wheel)
                    _state.update { it.copy(lastDx = dx, lastDy = dy) }
                } else if (_state.value.lastDx != 0 || _state.value.lastDy != 0) {
                    _state.update { it.copy(lastDx = 0, lastDy = 0) }
                }
            }
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        event ?: return
        when (event.sensor.type) {
            Sensor.TYPE_GAME_ROTATION_VECTOR,
            Sensor.TYPE_ROTATION_VECTOR -> {
                val q = Quaternion.fromRotationVector(event.values)
                processor.updateOrientation(q)
            }

            Sensor.TYPE_GYROSCOPE -> {
                val wx = event.values[0]
                val wy = event.values[1]
                val wz = event.values[2]

                if (isCalibrating) {
                    calSumX += wx
                    calSumY += wy
                    calSumZ += wz
                    calSamplesCount++
                    val progress = (calSamplesCount.toFloat() / CALIBRATION_SAMPLE_TARGET)
                        .coerceIn(0f, 1f)
                    _state.update { it.copy(calibrationProgress = progress) }
                    if (calSamplesCount >= CALIBRATION_SAMPLE_TARGET) {
                        val bx = (calSumX / calSamplesCount).toFloat()
                        val by = (calSumY / calSamplesCount).toFloat()
                        val bz = (calSumZ / calSamplesCount).toFloat()
                        isCalibrating = false
                        processor.syncCalibratedBias(bx, by, bz)
                        processor.recenter()
                        _state.update {
                            it.copy(
                                calibrationState = CalibrationState.CALIBRATED,
                                calibrationProgress = 1f
                            )
                        }
                        onCalibrationComplete(bx, by, bz)
                    }
                    return
                }

                val uiState = _state.value
                if (!uiState.isActivelySteering) {
                    lastGyroTimestampNs = event.timestamp
                    return
                }

                val prevTs = lastGyroTimestampNs
                lastGyroTimestampNs = event.timestamp
                if (prevTs == 0L) return

                val dtSec = (event.timestamp - prevTs) / 1_000_000_000f
                val displayDeg = currentDisplayRotationDegrees()
                val delta = processor.processGyroSample(
                    rawWx = wx,
                    rawWy = wy,
                    rawWz = wz,
                    dtSeconds = dtSec,
                    settings = currentSettings,
                    displayRotationDegrees = displayDeg
                )

                if (delta.dx != 0 || delta.dy != 0 || delta.wheel != 0) {
                    synchronized(pendingLock) {
                        pendingDx = (pendingDx + delta.dx).coerceIn(-127, 127)
                        pendingDy = (pendingDy + delta.dy).coerceIn(-127, 127)
                        pendingWheel = (pendingWheel + delta.wheel).coerceIn(-127, 127)
                    }
                }
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {
        // Handled via adaptive bias filter
    }

    @Suppress("DEPRECATION")
    private fun currentDisplayRotationDegrees(): Int {
        val rotation = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching { appContext.display?.rotation }.getOrNull()
                ?: windowManager.defaultDisplay.rotation
        } else {
            windowManager.defaultDisplay.rotation
        }
        return when (rotation) {
            Surface.ROTATION_90 -> 90
            Surface.ROTATION_180 -> 180
            Surface.ROTATION_270 -> -90
            else -> 0
        }
    }

    fun cleanup() {
        stop()
        scope.cancel()
    }
}
