package com.irfan.sokha.battery

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager

class BatteryCare(private val context: Context) {
    private val appContext = context.applicationContext

    fun levelPercent(): Int {
        val i = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = i?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        if (level < 0 || scale <= 0) return -1
        return (level * 100 / scale)
    }

    fun isCharging(): Boolean {
        val i = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val status = i?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        return status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
    }

    fun temperatureC(): Float? {
        val i = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val t = i?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1) ?: -1
        if (t < 0) return null
        return t / 10f
    }

    fun shouldPauseHeavyWork(): Boolean =
        BatteryCarePolicy.shouldPauseHeavyWork(levelPercent(), isCharging())

    fun statusLine(): String = BatteryCarePolicy.statusLine(levelPercent(), isCharging(), temperatureC())
    fun level(): Int = levelPercent()
    fun batteryLevel(): Int = levelPercent()
    fun charging(): Boolean = isCharging()
    fun temperature(): Float? = temperatureC()
}

typealias Battery = BatteryCare
