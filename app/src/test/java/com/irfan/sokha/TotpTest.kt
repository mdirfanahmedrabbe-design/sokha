package com.irfan.sokha

import com.irfan.sokha.vault.TotpGenerator
import org.junit.Assert.assertEquals
import org.junit.Test

class TotpTest {
    @Test
    fun rfcVector() {
        val secret = "GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ"
        assertEquals("94287082", TotpGenerator.generate(secret, 59, 8, 30))
    }
}