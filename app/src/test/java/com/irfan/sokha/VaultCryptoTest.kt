package com.irfan.sokha

import com.irfan.sokha.vault.VaultCrypto
import org.junit.Assert.assertEquals
import org.junit.Test

class VaultCryptoTest {
    @Test
    fun roundTrip() {
        val key = ByteArray(32) { it.toByte() }
        val plain = "secret password 123"
        val blob = VaultCrypto.encrypt(plain, key)
        assertEquals(plain, VaultCrypto.decrypt(blob, key))
    }
}