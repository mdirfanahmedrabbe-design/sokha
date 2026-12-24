package com.irfan.sokha.overlay

enum class WorkOverlayState {
    IDLE,
    BLOCKED,
    HANDED_OVER,
    PAUSED,
    CLOSED,
}

object WorkOverlayPolicy {
    fun startJob(): WorkOverlayState = WorkOverlayState.BLOCKED

    fun handOver(state: WorkOverlayState): WorkOverlayState =
        if (state == WorkOverlayState.BLOCKED || state == WorkOverlayState.PAUSED) WorkOverlayState.HANDED_OVER else state

    fun resume(state: WorkOverlayState): WorkOverlayState =
        if (state == WorkOverlayState.HANDED_OVER || state == WorkOverlayState.PAUSED) WorkOverlayState.BLOCKED else state

    fun pause(state: WorkOverlayState): WorkOverlayState =
        if (state == WorkOverlayState.BLOCKED) WorkOverlayState.PAUSED else state

    fun close(state: WorkOverlayState): WorkOverlayState = WorkOverlayState.CLOSED

    fun isBlocked(state: WorkOverlayState): Boolean = state == WorkOverlayState.BLOCKED
    fun isHandedOver(state: WorkOverlayState): Boolean = state == WorkOverlayState.HANDED_OVER
    fun isPaused(state: WorkOverlayState): Boolean = state == WorkOverlayState.PAUSED
    fun isClosed(state: WorkOverlayState): Boolean = state == WorkOverlayState.CLOSED

    fun emergencyStop(state: WorkOverlayState): WorkOverlayState = WorkOverlayState.CLOSED
}