package com.irfan.sokha.job

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Single shared control surface for a running autonomous job.
 * The step loop in SokhaEngine reads this between steps.
 */
object JobControl {
    data class State(
        val paused: Boolean = false,
        val stopped: Boolean = false,
        val fastMode: Boolean = false,
        val dropCurrentStep: Boolean = false,
        val handedOver: Boolean = false,
        val active: Boolean = false,
    )

    private val _state = MutableStateFlow(State())
    val state: StateFlow<State> = _state.asStateFlow()

    fun reset() { _state.value = State(active = true) }

    fun end() { _state.value = State(active = false) }

    fun pause() { _state.update { it.copy(paused = true) } }
    fun resume() { _state.update { it.copy(paused = false, handedOver = false) } }
    fun stop() { _state.update { it.copy(stopped = true, paused = false) } }
    fun dropCurrentStep() { _state.update { it.copy(dropCurrentStep = true) } }
    fun setFastMode(v: Boolean) { _state.update { it.copy(fastMode = v) } }
    fun handOver() { _state.update { it.copy(handedOver = true, paused = true) } }

    fun isStopped(): Boolean = _state.value.stopped
    fun isPaused(): Boolean = _state.value.paused
    fun isFastMode(): Boolean = _state.value.fastMode
    fun isHandedOver(): Boolean = _state.value.handedOver
    fun isActive(): Boolean = _state.value.active

    fun consumeDrop(): Boolean {
        val v = _state.value.dropCurrentStep
        if (v) _state.update { it.copy(dropCurrentStep = false) }
        return v
    }

    suspend fun waitIfPaused() {
        while (_state.value.paused && !_state.value.stopped) {
            delay(200)
        }
    }
}
