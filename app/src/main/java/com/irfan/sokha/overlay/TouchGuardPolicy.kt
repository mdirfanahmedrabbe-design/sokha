package com.irfan.sokha.overlay

object TouchGuardPolicy {
    fun shouldConsumeTouch(guardActive: Boolean, handedOver: Boolean, injected: Boolean): Boolean {
        if (!guardActive) return false
        if (handedOver) return false
        if (injected) return false
        return true
    }

    fun shouldLetThrough(guardActive: Boolean, handedOver: Boolean, injected: Boolean): Boolean =
        !shouldConsumeTouch(guardActive, handedOver, injected)
}