package com.airmouse.app.data

enum class HoldingOrientation(val label: String, val degreesOffset: Int) {
    AUTO("Auto (Follow Screen)", 0),
    PORTRAIT("Portrait (Standard)", 0),
    LANDSCAPE_LEFT("Landscape Left", 90),
    LANDSCAPE_RIGHT("Landscape Right", -90)
}

enum class CalibrationState {
    UNCALIBRATED,
    CALIBRATING,
    CALIBRATED
}

data class AirMouseSettings(
    val horizontalSensitivity: Float = 1.0f,
    val verticalSensitivity: Float = 1.0f,
    val cursorAcceleration: Float = 0.45f,
    val deadZoneRadPerSec: Float = 0.025f,
    val motionSmoothing: Float = 0.35f,
    val scrollSensitivity: Float = 1.0f,
    val invertHorizontalScroll: Boolean = false,
    val horizontalScrollViaShiftWheel: Boolean = false,
    val wristTiltScrollEnabled: Boolean = false,
    val holdingOrientation: HoldingOrientation = HoldingOrientation.AUTO,
    val hapticFeedbackEnabled: Boolean = true,
    val darkThemeEnabled: Boolean = true,
    val autoReconnectEnabled: Boolean = true,
    val gyroBiasX: Float = 0f,
    val gyroBiasY: Float = 0f,
    val gyroBiasZ: Float = 0f,
    val isCalibrated: Boolean = false
)
