package com.mirrly.bench.core

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager

object HardwareSensorReader {

    fun capture(context: Context): HardwareSnapshot {
        val nativeSnap = try {
            BenchmarkJsonParser.parseHardwareSnapshot(NativeBenchBridge.readHardwareSnapshot())
        } catch (_: Throwable) {
            HardwareSnapshot()
        }

        val bm = context.getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager

        val voltageMv = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, nativeSnap.batteryVoltageMv)
            ?.takeIf { it > 0 } ?: nativeSnap.batteryVoltageMv
        val levelPct = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
            ?.takeIf { it in 0..100 }
            ?: intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, nativeSnap.batteryLevelPct)
            ?: nativeSnap.batteryLevelPct
        val tempTenths = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val battTempC = if (tempTenths > 0) tempTenths / 10.0 else nativeSnap.batteryTempC

        val rawCurrentUa = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: 0
        val currentMa = if (kotlin.math.abs(rawCurrentUa) > 10_000) rawCurrentUa / 1000 else rawCurrentUa

        val status = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL ||
            nativeSnap.isCharging

        val thermalCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            pm?.currentThermalStatus ?: 0
        } else {
            0
        }

        return nativeSnap.copy(
            batteryTempC = battTempC,
            batteryVoltageMv = voltageMv,
            batteryCurrentMa = currentMa,
            batteryLevelPct = levelPct,
            isCharging = charging,
            thermalStatusCode = thermalCode
        )
    }
}
