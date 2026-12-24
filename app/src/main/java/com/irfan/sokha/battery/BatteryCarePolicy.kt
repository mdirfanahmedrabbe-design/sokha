package com.irfan.sokha.battery

object BatteryCarePolicy {
    const val LOW_THRESHOLD = 20

    fun shouldPauseHeavyWork(levelPercent: Int, charging: Boolean = false): Boolean {
        return levelPercent < LOW_THRESHOLD
    }

    fun isLowBattery(levelPercent: Int): Boolean = levelPercent < LOW_THRESHOLD

    fun statusLine(levelPercent: Int, charging: Boolean, temperatureC: Float? = null): String {
        val chargeText = if (charging) "চার্জ হচ্ছে" else "চার্জ হচ্ছে না"
        val tempText = if (temperatureC != null) ", তাপমাত্রা ${temperatureC}°C" else ""
        return "ব্যাটারি ${levelPercent}% ($chargeText$tempText)"
    }

    fun pauseHeavyWork(levelPercent: Int, charging: Boolean = false): Boolean = shouldPauseHeavyWork(levelPercent, charging)
    fun shouldPause(levelPercent: Int, charging: Boolean = false): Boolean = shouldPauseHeavyWork(levelPercent, charging)
}
