package com.airmouse.app.sensor

import com.airmouse.app.data.AirMouseSettings
import com.airmouse.app.data.HoldingOrientation
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sign
import kotlin.math.sin
import kotlin.math.sqrt

data class CursorDelta(
    val dx: Int,
    val dy: Int,
    val wheel: Int = 0
)

class CursorMotionProcessor {

    companion object {
        private const val BASE_COUNTS_PER_RADIAN = 520f
        private const val MIN_DT_SEC = 0.001f
        private const val MAX_DT_SEC = 0.05f
        private const val ROLL_SCROLL_THRESHOLD_RAD = 0.30f
        private const val ROLL_SCROLL_RATE = 14f
        private const val ADAPTIVE_BIAS_SPEED_THRESHOLD = 0.014f
        private const val ADAPTIVE_BIAS_ALPHA = 0.015f
    }

    private var neutralQuaternion: Quaternion = Quaternion.IDENTITY
    private var currentQuaternion: Quaternion = Quaternion.IDENTITY
    private var hasNeutralReference = false

    private var filteredOmegaX = 0f
    private var filteredOmegaY = 0f

    private var accumX = 0f
    private var accumY = 0f
    private var accumWheel = 0f

    private var adaptiveBiasX = 0f
    private var adaptiveBiasY = 0f
    private var adaptiveBiasZ = 0f
    private var adaptiveInitialized = false

    fun updateOrientation(rotationVector: Quaternion) {
        currentQuaternion = rotationVector.normalized()
        if (!hasNeutralReference) {
            neutralQuaternion = currentQuaternion
            hasNeutralReference = true
        }
    }

    fun recenter() {
        neutralQuaternion = currentQuaternion
        hasNeutralReference = true
        filteredOmegaX = 0f
        filteredOmegaY = 0f
        accumX = 0f
        accumY = 0f
        accumWheel = 0f
    }

    fun resetAccumulators() {
        filteredOmegaX = 0f
        filteredOmegaY = 0f
        accumX = 0f
        accumY = 0f
        accumWheel = 0f
    }

    fun syncCalibratedBias(bx: Float, by: Float, bz: Float) {
        adaptiveBiasX = bx
        adaptiveBiasY = by
        adaptiveBiasZ = bz
        adaptiveInitialized = true
    }

    fun processGyroSample(
        rawWx: Float,
        rawWy: Float,
        rawWz: Float,
        dtSeconds: Float,
        settings: AirMouseSettings,
        displayRotationDegrees: Int
    ): CursorDelta {
        val dt = dtSeconds.coerceIn(MIN_DT_SEC, MAX_DT_SEC)

        if (!adaptiveInitialized) {
            adaptiveBiasX = settings.gyroBiasX
            adaptiveBiasY = settings.gyroBiasY
            adaptiveBiasZ = settings.gyroBiasZ
            adaptiveInitialized = true
        }

        var wx = rawWx - adaptiveBiasX
        var wy = rawWy - adaptiveBiasY
        var wz = rawWz - adaptiveBiasZ

        val rawMag = sqrt(wx * wx + wy * wy + wz * wz)
        if (rawMag < ADAPTIVE_BIAS_SPEED_THRESHOLD) {
            adaptiveBiasX += (rawWx - adaptiveBiasX) * ADAPTIVE_BIAS_ALPHA
            adaptiveBiasY += (rawWy - adaptiveBiasY) * ADAPTIVE_BIAS_ALPHA
            adaptiveBiasZ += (rawWz - adaptiveBiasZ) * ADAPTIVE_BIAS_ALPHA
            wx = rawWx - adaptiveBiasX
            wy = rawWy - adaptiveBiasY
            wz = rawWz - adaptiveBiasZ
        }

        val angleDeg = when (settings.holdingOrientation) {
            HoldingOrientation.AUTO -> displayRotationDegrees
            HoldingOrientation.PORTRAIT -> 0
            HoldingOrientation.LANDSCAPE_LEFT -> 90
            HoldingOrientation.LANDSCAPE_RIGHT -> -90
        }
        val (orientedWx, orientedWy) = rotate2D(wx, wy, angleDeg)

        val (ux, uy, uz) = if (hasNeutralReference) {
            currentQuaternion.conjugate().rotateVector(0f, 0f, 1f)
        } else {
            Triple(0f, 1f, 0f)
        }
        val (orientedUx, orientedUy) = rotate2D(ux, uy, angleDeg)
        val rollOffset = if (hasNeutralReference) {
            kotlin.math.atan2(-orientedUx, sqrt(orientedUy * orientedUy + uz * uz))
        } else {
            0f
        }
        val compRad = (-rollOffset).coerceIn(-0.61f, 0.61f)
        val cosC = cos(compRad)
        val sinC = sin(compRad)
        val pitchRate = orientedWx * cosC - orientedWy * sinC
        val yawRate = if (hasNeutralReference) {
            wx * ux + wy * uy + wz * uz
        } else {
            orientedWx * sinC + orientedWy * cosC + wz * 0.85f
        }

        val speed = sqrt(pitchRate * pitchRate + yawRate * yawRate)
        val deadZone = settings.deadZoneRadPerSec
        val cleanPitch: Float
        val cleanYaw: Float
        if (speed <= deadZone || speed < 1e-6f) {
            cleanPitch = 0f
            cleanYaw = 0f
        } else {
            val scale = (speed - deadZone) / speed
            cleanPitch = pitchRate * scale
            cleanYaw = yawRate * scale
        }

        val alpha = (1f - settings.motionSmoothing).coerceIn(0.15f, 1.0f)
        filteredOmegaX = if (cleanPitch == 0f && abs(filteredOmegaX) < 0.002f) {
            0f
        } else {
            filteredOmegaX + alpha * (cleanPitch - filteredOmegaX)
        }
        filteredOmegaY = if (cleanYaw == 0f && abs(filteredOmegaY) < 0.002f) {
            0f
        } else {
            filteredOmegaY + alpha * (cleanYaw - filteredOmegaY)
        }

        val filteredSpeed = sqrt(filteredOmegaX * filteredOmegaX + filteredOmegaY * filteredOmegaY)
        val accelMultiplier = 1f + settings.cursorAcceleration * filteredSpeed.pow(1.35f)

        val deltaXFloat = -filteredOmegaY * dt * BASE_COUNTS_PER_RADIAN *
            settings.horizontalSensitivity * accelMultiplier
        val deltaYFloat = -filteredOmegaX * dt * BASE_COUNTS_PER_RADIAN *
            settings.verticalSensitivity * accelMultiplier

        accumX += deltaXFloat
        accumY += deltaYFloat

        val dx = accumX.toInt().coerceIn(-127, 127)
        val dy = accumY.toInt().coerceIn(-127, 127)
        accumX -= dx
        accumY -= dy

        var wheel = 0
        if (settings.wristTiltScrollEnabled && abs(rollOffset) > ROLL_SCROLL_THRESHOLD_RAD) {
            val excess = abs(rollOffset) - ROLL_SCROLL_THRESHOLD_RAD
            val direction = sign(rollOffset)
            accumWheel += direction * excess * ROLL_SCROLL_RATE * settings.scrollSensitivity * dt
            wheel = accumWheel.toInt().coerceIn(-127, 127)
            accumWheel -= wheel
        } else {
            accumWheel = 0f
        }

        return CursorDelta(dx = dx, dy = dy, wheel = wheel)
    }

    private fun rotate2D(x: Float, y: Float, degrees: Int): Pair<Float, Float> {
        if (degrees == 0) return x to y
        val rad = (degrees * PI / 180.0).toFloat()
        val c = cos(rad)
        val s = sin(rad)
        return (x * c - y * s) to (x * s + y * c)
    }
}
