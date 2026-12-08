package com.autoclicker.pro.domain

import kotlinx.serialization.Serializable

enum class GestureType { CLICK, SWIPE }

@Serializable
data class GestureAction(
    val id: Long = 0L,
    val profileId: Long = 0L,
    val stepOrder: Int,
    val type: GestureType,
    val startX: Float,
    val startY: Float,
    val endX: Float,
    val endY: Float,
    val durationMs: Long = 50L,
    val delayAfterMs: Long = 100L,
    val repeatCount: Int = 1
)

@Serializable
data class AntiDetectConfig(
    val enabled: Boolean = false,
    val randomDelayMaxMs: Long = 0L,
    val randomDurationMaxMs: Long = 0L,
    val randomPositionRadiusPx: Int = 0
)

@Serializable
data class ScriptProfile(
    val id: Long = 0L,
    val name: String,
    val globalLoopCount: Int = 0,
    val startDelaySeconds: Int = 0,
    val autoStopMinutes: Int = 0,
    val stopOnScreenOff: Boolean = true,
    val stopOnIncomingCall: Boolean = true,
    val stopOnVolumeDown: Boolean = true,
    val antiDetect: AntiDetectConfig = AntiDetectConfig(),
    val actions: List<GestureAction> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)

sealed interface EngineState {
    data object Idle : EngineState
    data class Countdown(val remainingSeconds: Int) : EngineState
    data class Running(val currentCycle: Int, val totalCycles: Int, val activeStepOrder: Int) : EngineState
    data object Paused : EngineState
    data class Stopped(val reason: String) : EngineState
}
