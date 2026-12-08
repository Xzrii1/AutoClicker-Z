package com.autoclicker.pro.engine

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.os.Build
import com.autoclicker.pro.domain.EngineState
import com.autoclicker.pro.domain.GestureAction
import com.autoclicker.pro.domain.GestureType
import com.autoclicker.pro.domain.HumanizerMath
import com.autoclicker.pro.domain.ScriptProfile
import com.autoclicker.pro.service.OverlayManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

@Singleton
class GestureExecutionEngine @Inject constructor(
    private val overlayManager: OverlayManager
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var job: Job? = null
    private var service: AccessibilityService? = null
    private var activeProfile: ScriptProfile? = null

    private val _state = MutableStateFlow<EngineState>(EngineState.Idle)
    val state: StateFlow<EngineState> = _state.asStateFlow()

    private val _activeProfileState = MutableStateFlow<ScriptProfile?>(null)
    val activeProfileState: StateFlow<ScriptProfile?> = _activeProfileState.asStateFlow()

    fun attachService(svc: AccessibilityService?) {
        service = svc
        if (svc == null) {
            stopInternal("Layanan aksesibilitas terputus")
        }
    }

    fun setActiveProfile(profile: ScriptProfile?) {
        activeProfile = profile
        _activeProfileState.value = profile
    }

    fun getActiveProfile(): ScriptProfile? = activeProfile

    fun isRunning(): Boolean = _state.value is EngineState.Running || _state.value is EngineState.Countdown

    fun start(profile: ScriptProfile) {
        val svc = service ?: run {
            _state.value = EngineState.Stopped("Layanan aksesibilitas belum aktif")
            return
        }
        if (profile.actions.isEmpty()) {
            _state.value = EngineState.Stopped("Tidak ada aksi untuk dijalankan")
            return
        }
        stopJobOnly()
        val safeProfile = sanitizeProfile(profile)
        activeProfile = safeProfile
        _activeProfileState.value = safeProfile
        job = scope.launch { runProfile(svc, safeProfile) }
    }

    fun pause() {
        if (_state.value is EngineState.Running || _state.value is EngineState.Countdown) {
            stopJobOnly()
            _state.value = EngineState.Paused
            overlayManager.setTargetNodesTouchable(true)
        }
    }

    fun resume() {
        val profile = activeProfile ?: return
        if (_state.value is EngineState.Paused) {
            start(profile)
        }
    }

    fun stop(reason: String = "Dihentikan pengguna") {
        stopInternal(reason)
    }

    fun emergencyStop(reason: String) {
        stopInternal(reason)
    }

    private fun stopInternal(reason: String) {
        stopJobOnly()
        overlayManager.setTargetNodesTouchable(true)
        _state.value = EngineState.Stopped(reason)
    }

    private fun stopJobOnly() {
        job?.cancel()
        job = null
    }

    private fun sanitizeProfile(profile: ScriptProfile): ScriptProfile = profile.copy(
        globalLoopCount = profile.globalLoopCount.coerceAtLeast(0),
        startDelaySeconds = profile.startDelaySeconds.coerceIn(0, 3600),
        autoStopMinutes = profile.autoStopMinutes.coerceAtLeast(0),
        antiDetect = profile.antiDetect.copy(
            randomDelayMaxMs = profile.antiDetect.randomDelayMaxMs.coerceIn(0L, 10000L),
            randomDurationMaxMs = profile.antiDetect.randomDurationMaxMs.coerceIn(0L, 5000L),
            randomPositionRadiusPx = profile.antiDetect.randomPositionRadiusPx.coerceIn(0, 200)
        ),
        actions = profile.actions.mapIndexed { i, a ->
            val isClick = a.type == GestureType.CLICK
            a.copy(
                stepOrder = i + 1,
                endX = if (isClick) a.startX else a.endX,
                endY = if (isClick) a.startY else a.endY,
                durationMs = a.durationMs.coerceAtLeast(1L),
                delayAfterMs = a.delayAfterMs.coerceAtLeast(1L),
                repeatCount = a.repeatCount.coerceAtLeast(1)
            )
        }
    )

    private suspend fun runProfile(svc: AccessibilityService, profile: ScriptProfile) {
        val startDelay = profile.startDelaySeconds.coerceIn(0, 3600)
        if (startDelay > 0) {
            for (remaining in startDelay downTo 1) {
                _state.value = EngineState.Countdown(remaining)
                delay(1000L)
            }
        }
        val totalCycles = profile.globalLoopCount.coerceAtLeast(0)
        val autoStopAt = if (profile.autoStopMinutes > 0) System.currentTimeMillis() + profile.autoStopMinutes * 60_000L else Long.MAX_VALUE
        var cycle = 0
        while (true) {
            if (totalCycles > 0 && cycle >= totalCycles) break
            cycle++
            val actions = profile.actions.sortedBy { it.stepOrder }
            for (action in actions) {
                if (System.currentTimeMillis() >= autoStopAt) {
                    stopInternal("Auto-stop timer tercapai")
                    return
                }
                val repeat = action.repeatCount.coerceAtLeast(1)
                for (r in 0 until repeat) {
                    if (System.currentTimeMillis() >= autoStopAt) {
                        stopInternal("Auto-stop timer tercapai")
                        return
                    }
                    _state.value = EngineState.Running(cycle, totalCycles, action.stepOrder)
                    overlayManager.highlightStep(action.stepOrder)
                    val ok = dispatchAction(svc, profile, action)
                    if (!ok) {
                        overlayManager.setTargetNodesTouchable(true)
                        if (_state.value is EngineState.Running || _state.value is EngineState.Countdown) {
                            _state.value = EngineState.Stopped("Gestur dibatalkan sistem")
                        }
                        return
                    }
                    val delayMs = HumanizerMath.jitterDelay(action.delayAfterMs.coerceAtLeast(1L), profile.antiDetect)
                    delay(delayMs)
                }
            }
            if (totalCycles == 0) continue else if (cycle >= totalCycles) break
        }
        overlayManager.setTargetNodesTouchable(true)
        _state.value = EngineState.Stopped("Selesai")
    }

    private suspend fun dispatchAction(
        svc: AccessibilityService,
        profile: ScriptProfile,
        action: GestureAction
    ): Boolean {
        val metrics = svc.resources.displayMetrics
        val width = metrics.widthPixels.coerceAtLeast(1)
        val height = metrics.heightPixels.coerceAtLeast(1)
        val (sx, sy) = HumanizerMath.randomizePoint(action.startX, action.startY, profile.antiDetect, width, height)
        val (ex, ey) = if (action.type == GestureType.CLICK) sx to sy
        else HumanizerMath.randomizePoint(action.endX, action.endY, profile.antiDetect, width, height)
        val duration = HumanizerMath.jitterDuration(action.durationMs.coerceAtLeast(1L), profile.antiDetect)

        val path = if (action.type == GestureType.CLICK) {
            Path().apply { moveTo(sx, sy) }
        } else {
            HumanizerMath.buildSwipePath(sx, sy, ex, ey)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, duration)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()

        overlayManager.setTargetNodesTouchable(false)
        return suspendCancellableCoroutine { cont ->
            cont.invokeOnCancellation {
                overlayManager.setTargetNodesTouchable(true)
            }
            try {
                val dispatched = svc.dispatchGesture(gesture, object : AccessibilityService.GestureResultCallback() {
                    override fun onCompleted(gestureDescription: GestureDescription?) {
                        overlayManager.setTargetNodesTouchable(true)
                        if (cont.isActive) cont.resume(true)
                    }

                    override fun onCancelled(gestureDescription: GestureDescription?) {
                        overlayManager.setTargetNodesTouchable(true)
                        if (cont.isActive) cont.resume(false)
                    }
                }, null)
                if (!dispatched) {
                    overlayManager.setTargetNodesTouchable(true)
                    if (cont.isActive) cont.resume(false)
                }
            } catch (t: Throwable) {
                overlayManager.setTargetNodesTouchable(true)
                throw t
            }
        }
    }
}
