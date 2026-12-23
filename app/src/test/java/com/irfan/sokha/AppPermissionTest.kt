package com.irfan.sokha

import com.irfan.sokha.permissions.AppPermissionPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppPermissionTest {
    @Test
    fun gate() {
        val allowed = setOf("com.example.app")
        assertTrue(AppPermissionPolicy.isAllowed("com.example.app", allowed))
        assertFalse(AppPermissionPolicy.isAllowed("com.blocked.app", allowed))
    }
}