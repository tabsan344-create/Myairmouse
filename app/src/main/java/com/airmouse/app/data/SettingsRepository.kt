package com.airmouse.app.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.airMouseDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "airmouse_settings"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val HORIZONTAL_SENSITIVITY = floatPreferencesKey("horizontal_sensitivity")
        val VERTICAL_SENSITIVITY = floatPreferencesKey("vertical_sensitivity")
        val CURSOR_ACCELERATION = floatPreferencesKey("cursor_acceleration")
        val DEAD_ZONE = floatPreferencesKey("dead_zone_rad_s")
        val MOTION_SMOOTHING = floatPreferencesKey("motion_smoothing")
        val SCROLL_SENSITIVITY = floatPreferencesKey("scroll_sensitivity")
        val INVERT_HORIZONTAL_SCROLL = booleanPreferencesKey("invert_horizontal_scroll")
        val HSCROLL_VIA_SHIFT_WHEEL = booleanPreferencesKey("hscroll_via_shift_wheel")
        val WRIST_TILT_SCROLL = booleanPreferencesKey("wrist_tilt_scroll")
        val HOLDING_ORIENTATION = stringPreferencesKey("holding_orientation")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val AUTO_RECONNECT = booleanPreferencesKey("auto_reconnect")
        val GYRO_BIAS_X = floatPreferencesKey("gyro_bias_x")
        val GYRO_BIAS_Y = floatPreferencesKey("gyro_bias_y")
        val GYRO_BIAS_Z = floatPreferencesKey("gyro_bias_z")
        val IS_CALIBRATED = booleanPreferencesKey("is_calibrated")
    }

    val settingsFlow: Flow<AirMouseSettings> = context.airMouseDataStore.data.map { prefs ->
        val orientationName = prefs[Keys.HOLDING_ORIENTATION] ?: HoldingOrientation.AUTO.name
        val orientation = HoldingOrientation.entries.firstOrNull { it.name == orientationName }
            ?: HoldingOrientation.AUTO

        AirMouseSettings(
            horizontalSensitivity = prefs[Keys.HORIZONTAL_SENSITIVITY] ?: 1.0f,
            verticalSensitivity = prefs[Keys.VERTICAL_SENSITIVITY] ?: 1.0f,
            cursorAcceleration = prefs[Keys.CURSOR_ACCELERATION] ?: 0.45f,
            deadZoneRadPerSec = prefs[Keys.DEAD_ZONE] ?: 0.025f,
            motionSmoothing = prefs[Keys.MOTION_SMOOTHING] ?: 0.35f,
            scrollSensitivity = prefs[Keys.SCROLL_SENSITIVITY] ?: 1.0f,
            invertHorizontalScroll = prefs[Keys.INVERT_HORIZONTAL_SCROLL] ?: false,
            horizontalScrollViaShiftWheel = prefs[Keys.HSCROLL_VIA_SHIFT_WHEEL] ?: false,
            wristTiltScrollEnabled = prefs[Keys.WRIST_TILT_SCROLL] ?: false,
            holdingOrientation = orientation,
            hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            darkThemeEnabled = prefs[Keys.DARK_THEME] ?: true,
            autoReconnectEnabled = prefs[Keys.AUTO_RECONNECT] ?: true,
            gyroBiasX = prefs[Keys.GYRO_BIAS_X] ?: 0f,
            gyroBiasY = prefs[Keys.GYRO_BIAS_Y] ?: 0f,
            gyroBiasZ = prefs[Keys.GYRO_BIAS_Z] ?: 0f,
            isCalibrated = prefs[Keys.IS_CALIBRATED] ?: false
        )
    }

    suspend fun updateHorizontalSensitivity(value: Float) {
        context.airMouseDataStore.edit { it[Keys.HORIZONTAL_SENSITIVITY] = value.coerceIn(0.2f, 3.5f) }
    }

    suspend fun updateVerticalSensitivity(value: Float) {
        context.airMouseDataStore.edit { it[Keys.VERTICAL_SENSITIVITY] = value.coerceIn(0.2f, 3.5f) }
    }

    suspend fun updateCursorAcceleration(value: Float) {
        context.airMouseDataStore.edit { it[Keys.CURSOR_ACCELERATION] = value.coerceIn(0f, 1.5f) }
    }

    suspend fun updateDeadZone(value: Float) {
        context.airMouseDataStore.edit { it[Keys.DEAD_ZONE] = value.coerceIn(0f, 0.15f) }
    }

    suspend fun updateMotionSmoothing(value: Float) {
        context.airMouseDataStore.edit { it[Keys.MOTION_SMOOTHING] = value.coerceIn(0f, 0.85f) }
    }

    suspend fun updateScrollSensitivity(value: Float) {
        context.airMouseDataStore.edit { it[Keys.SCROLL_SENSITIVITY] = value.coerceIn(0.25f, 3.0f) }
    }

    suspend fun updateInvertHorizontalScroll(inverted: Boolean) {
        context.airMouseDataStore.edit { it[Keys.INVERT_HORIZONTAL_SCROLL] = inverted }
    }

    suspend fun updateHorizontalScrollViaShiftWheel(enabled: Boolean) {
        context.airMouseDataStore.edit { it[Keys.HSCROLL_VIA_SHIFT_WHEEL] = enabled }
    }

    suspend fun updateWristTiltScroll(enabled: Boolean) {
        context.airMouseDataStore.edit { it[Keys.WRIST_TILT_SCROLL] = enabled }
    }

    suspend fun updateHoldingOrientation(orientation: HoldingOrientation) {
        context.airMouseDataStore.edit { it[Keys.HOLDING_ORIENTATION] = orientation.name }
    }

    suspend fun updateHapticFeedback(enabled: Boolean) {
        context.airMouseDataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
    }

    suspend fun updateDarkTheme(enabled: Boolean) {
        context.airMouseDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun updateAutoReconnect(enabled: Boolean) {
        context.airMouseDataStore.edit { it[Keys.AUTO_RECONNECT] = enabled }
    }

    suspend fun saveCalibrationBias(bx: Float, by: Float, bz: Float) {
        context.airMouseDataStore.edit {
            it[Keys.GYRO_BIAS_X] = bx
            it[Keys.GYRO_BIAS_Y] = by
            it[Keys.GYRO_BIAS_Z] = bz
            it[Keys.IS_CALIBRATED] = true
        }
    }

    suspend fun resetDefaults() {
        context.airMouseDataStore.edit { prefs ->
            val bx = prefs[Keys.GYRO_BIAS_X] ?: 0f
            val by = prefs[Keys.GYRO_BIAS_Y] ?: 0f
            val bz = prefs[Keys.GYRO_BIAS_Z] ?: 0f
            val cal = prefs[Keys.IS_CALIBRATED] ?: false
            prefs.clear()
            prefs[Keys.GYRO_BIAS_X] = bx
            prefs[Keys.GYRO_BIAS_Y] = by
            prefs[Keys.GYRO_BIAS_Z] = bz
            prefs[Keys.IS_CALIBRATED] = cal
        }
    }
}
