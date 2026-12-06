package com.airmouse.app.sensor

import com.airmouse.app.data.AirMouseSettings
import com.airmouse.app.data.HoldingOrientation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CursorMotionProcessorTest {

    @Test
    fun deadZone_suppressesMicroTremor() {
        val processor = CursorMotionProcessor()
        val settings = AirMouseSettings(
            deadZoneRadPerSec = 0.04f,
            motionSmoothing = 0f
        )
        val delta = processor.processGyroSample(
            rawWx = 0.01f,
            rawWy = -0.015f,
            rawWz = 0f,
            dtSeconds = 0.016f,
            settings = settings,
            displayRotationDegrees = 0
        )
        assertEquals(0, delta.dx)
        assertEquals(0, delta.dy)
    }

    @Test
    fun wristRotation_mapsToExpectedCursorDirections() {
        val processor = CursorMotionProcessor()
        val settings = AirMouseSettings(
            horizontalSensitivity = 1.0f,
            verticalSensitivity = 1.0f,
            cursorAcceleration = 0f,
            deadZoneRadPerSec = 0f,
            motionSmoothing = 0f,
            holdingOrientation = HoldingOrientation.PORTRAIT
        )

        val leftDelta = processor.processGyroSample(
            rawWx = 0f,
            rawWy = 1.2f,
            rawWz = 0f,
            dtSeconds = 0.016f,
            settings = settings,
            displayRotationDegrees = 0
        )
        assertTrue("Expected negative dx for left wrist turn, got ${leftDelta.dx}", leftDelta.dx < 0)

        processor.resetAccumulators()

        val upDelta = processor.processGyroSample(
            rawWx = 1.2f,
            rawWy = 0f,
            rawWz = 0f,
            dtSeconds = 0.016f,
            settings = settings,
            displayRotationDegrees = 0
        )
        assertTrue("Expected negative dy for upward wrist tilt, got ${upDelta.dy}", upDelta.dy < 0)
    }

    @Test
    fun outputDeltas_areClampedToSignedHidRange() {
        val processor = CursorMotionProcessor()
        val settings = AirMouseSettings(
            horizontalSensitivity = 3.5f,
            verticalSensitivity = 3.5f,
            cursorAcceleration = 1.5f,
            deadZoneRadPerSec = 0f,
            motionSmoothing = 0f
        )
        val delta = processor.processGyroSample(
            rawWx = 12f,
            rawWy = -12f,
            rawWz = 0f,
            dtSeconds = 0.03f,
            settings = settings,
            displayRotationDegrees = 0
        )
        assertTrue(delta.dx in -127..127)
        assertTrue(delta.dy in -127..127)
    }
}
