package com.airmouse.app.sensor

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.sqrt

data class Quaternion(
    val w: Float = 1f,
    val x: Float = 0f,
    val y: Float = 0f,
    val z: Float = 0f
) {
    fun normalized(): Quaternion {
        val norm = sqrt(w * w + x * x + y * y + z * z)
        if (norm < 1e-6f) return IDENTITY
        return Quaternion(w / norm, x / norm, y / norm, z / norm)
    }

    fun conjugate(): Quaternion = Quaternion(w, -x, -y, -z)

    operator fun times(other: Quaternion): Quaternion {
        return Quaternion(
            w = w * other.w - x * other.x - y * other.y - z * other.z,
            x = w * other.x + x * other.w + y * other.z - z * other.y,
            y = w * other.y - x * other.z + y * other.w + z * other.x,
            z = w * other.z + x * other.y - y * other.x + z * other.w
        )
    }

    fun rotateVector(vx: Float, vy: Float, vz: Float): Triple<Float, Float, Float> {
        val qVec = Quaternion(0f, vx, vy, vz)
        val rotated = this * qVec * this.conjugate()
        return Triple(rotated.x, rotated.y, rotated.z)
    }

    fun toRollRadians(): Float {
        val sinR = 2f * (w * z + x * y)
        val cosR = 1f - 2f * (y * y + z * z)
        return atan2(sinR, cosR)
    }

    fun toPitchRadians(): Float {
        val sinP = (2f * (w * x - y * z)).coerceIn(-1f, 1f)
        return asin(sinP)
    }

    fun toYawRadians(): Float {
        val sinY = 2f * (w * y + z * x)
        val cosY = 1f - 2f * (x * x + y * y)
        return atan2(sinY, cosY)
    }

    companion object {
        val IDENTITY = Quaternion(1f, 0f, 0f, 0f)

        fun fromRotationVector(values: FloatArray): Quaternion {
            val qx = values.getOrElse(0) { 0f }
            val qy = values.getOrElse(1) { 0f }
            val qz = values.getOrElse(2) { 0f }
            val qw = if (values.size >= 4) {
                values[3]
            } else {
                val t = 1f - (qx * qx + qy * qy + qz * qz)
                if (t > 0f) sqrt(t) else 0f
            }
            return Quaternion(qw, qx, qy, qz).normalized()
        }
    }
}
