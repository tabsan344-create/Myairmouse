package com.airmouse.app.util

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BatteryStatus(
    val levelPercent: Int = 100,
    val isCharging: Boolean = false
)

class BatteryMonitor(context: Context) {

    private val appContext = context.applicationContext
    private var isRegistered = false

    private val _status = MutableStateFlow(readCurrentBattery())
    val status: StateFlow<BatteryStatus> = _status.asStateFlow()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            intent ?: return
            _status.value = parseBatteryIntent(intent)
        }
    }

    fun start() {
        if (isRegistered) return
        val sticky = appContext.registerReceiver(
            receiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        )
        if (sticky != null) {
            _status.value = parseBatteryIntent(sticky)
        }
        isRegistered = true
    }

    fun stop() {
        if (!isRegistered) return
        runCatching { appContext.unregisterReceiver(receiver) }
        isRegistered = false
    }

    private fun readCurrentBattery(): BatteryStatus {
        val bm = appContext.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val pct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            ?.takeIf { it in 0..100 } ?: 100
        val charging = bm?.isCharging ?: false
        return BatteryStatus(levelPercent = pct, isCharging = charging)
    }

    private fun parseBatteryIntent(intent: Intent): BatteryStatus {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 100
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        return BatteryStatus(levelPercent = pct.coerceIn(0, 100), isCharging = charging)
    }
}
