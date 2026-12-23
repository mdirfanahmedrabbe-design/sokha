package com.irfan.sokha

import com.irfan.sokha.planning.PlanPolicy
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanReplanTest {
    @Test
    fun replanOnceWhenUnchanged() {
        assertTrue(PlanPolicy.shouldReplan(0, false))
        assertTrue(!PlanPolicy.shouldReplan(1, false))
    }
}