package com.irfan.sokha.vault

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import kotlin.math.floor

object TotpGenerator {
    fun generate(secretBase32: String, timeSeconds: Long = System.currentTimeMillis() / 1000, digits: Int = 6, period: Int = 30): String {
        val key = base32Decode(secretBase32.replace(" ", "").uppercase())
        val counter = floor(timeSeconds.toDouble() / period).toLong()
        val msg = ByteArray(8)
        var c = counter
        for (i in 7 downTo 0) { msg[i] = (c and 0xff).toByte(); c = c shr 8 }
        val mac = Mac.getInstance("HmacSHA1")
        mac.init(SecretKeySpec(key, "HmacSHA1"))
        val hash = mac.doFinal(msg)
        val offset = hash.last().toInt() and 0x0f
        val code = ((hash[offset].toInt() and 0x7f) shl 24) or
            ((hash[offset + 1].toInt() and 0xff) shl 16) or
            ((hash[offset + 2].toInt() and 0xff) shl 8) or
            (hash[offset + 3].toInt() and 0xff)
        val otp = code % (10.toDouble().pow(digits.toDouble())).toInt()
        return otp.toString().padStart(digits, '0')
    }

    private fun base32Decode(s: String): ByteArray {
        val alphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZ234567"
        var bits = 0
        var value = 0
        val out = ArrayList<Byte>()
        for (ch in s) {
            val idx = alphabet.indexOf(ch)
            if (idx < 0) continue
            value = (value shl 5) or idx
            bits += 5
            if (bits >= 8) {
                bits -= 8
                out.add(((value shr bits) and 0xff).toByte())
            }
        }
        return out.toByteArray()
    }
}

private fun Double.pow(e: Double): Double = Math.pow(this, e)