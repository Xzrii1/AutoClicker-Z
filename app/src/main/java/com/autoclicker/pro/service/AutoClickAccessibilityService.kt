package com.autoclicker.pro.service

import android.accessibilityservice.AccessibilityService
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import com.autoclicker.pro.domain.EngineState
import com.autoclicker.pro.domain.GestureAction
import com.autoclicker.pro.domain.GestureType
import com.autoclicker.pro.data.ScriptRepository
import com.autoclicker.pro.domain.ScriptProfile
import com.autoclicker.pro.engine.GestureExecutionEngine
import com.autoclicker.pro.engine.HardwareSafetyObserver
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@AndroidEntryPoint
class AutoClickAccessibilityService : AccessibilityService() {

    @Inject lateinit var engine: GestureExecutionEngine
    @Inject lateinit var overlayManager: OverlayManager
    @Inject lateinit var hardwareSafetyObserver: HardwareSafetyObserver
    @Inject lateinit var repository: ScriptRepository

    private var currentProfile: ScriptProfile = defaultProfile()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onServiceConnected() {
        super.onServiceConnected()
        engine.attachService(this)
        hardwareSafetyObserver.register()
        startForegroundNotification()
        wireOverlayCallbacks()
        // Engine state -> overlay sync
        mainHandler.post { syncOverlay() }
        serviceScope.launch { engine.state.collect { syncOverlay() } }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        overlayManager.hide()
        hardwareSafetyObserver.unregister()
        engine.emergencyStop("Layanan dimatikan")
        engine.attachService(null)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    override fun onKeyEvent(event: KeyEvent): Boolean {
        if (event.keyCode == KeyEvent.KEYCODE_VOLUME_DOWN && event.action == KeyEvent.ACTION_DOWN) {
            val profile = engine.getActiveProfile() ?: currentProfile
            if (profile.stopOnVolumeDown && _runningState()) {
                engine.emergencyStop("Tombol Volume Bawah ditekan")
                return true
            }
        }
        return super.onKeyEvent(event)
    }

    private fun _runningState(): Boolean = engine.state.value is EngineState.Running

    private fun wireOverlayCallbacks() {
        overlayManager.onPlayPause = {
            when (engine.state.value) {
                is EngineState.Running, is EngineState.Countdown -> engine.pause()
                is EngineState.Paused -> engine.resume()
                else -> startEngine()
            }
            syncOverlay()
        }
        overlayManager.onAddClick = { x, y ->
            val action = GestureAction(
                id = generateTempId(),
                profileId = currentProfile.id,
                stepOrder = currentProfile.actions.size + 1,
                type = GestureType.CLICK,
                startX = x, startY = y, endX = x, endY = y,
                durationMs = 50L, delayAfterMs = 100L, repeatCount = 1
            )
            currentProfile = currentProfile.copy(actions = currentProfile.actions + action)
            overlayManager.markUnsaved()
            syncOverlay()
        }
        overlayManager.onAddSwipe = { x1, y1, x2, y2 ->
            val action = GestureAction(
                id = generateTempId(),
                profileId = currentProfile.id,
                stepOrder = currentProfile.actions.size + 1,
                type = GestureType.SWIPE,
                startX = x1, startY = y1, endX = x2, endY = y2,
                durationMs = 300L, delayAfterMs = 100L, repeatCount = 1
            )
            currentProfile = currentProfile.copy(actions = currentProfile.actions + action)
            overlayManager.markUnsaved()
            syncOverlay()
        }
        overlayManager.onRemoveLast = {
            if (currentProfile.actions.isNotEmpty()) {
                currentProfile = currentProfile.copy(actions = currentProfile.actions.dropLast(1))
                overlayManager.markUnsaved()
                syncOverlay()
            }
        }
        overlayManager.onSave = { name -> saveCurrentProfile(name) }
        overlayManager.onLoad = { loadProfilesFromRepository() }
        overlayManager.onLoadProfile = { id -> loadSavedProfile(id) }
        overlayManager.onClose = { overlayManager.hide(); ServiceBridge.onOverlayClosed?.invoke() }
        overlayManager.onActionUpdated = { updated ->
            val sourceIndex = (updated.stepOrder - 1).coerceAtLeast(0)
            currentProfile = currentProfile.copy(
                actions = currentProfile.actions.mapIndexed { i, a ->
                    if (i == sourceIndex) updated else a
                }.mapIndexed { i, a -> a.copy(stepOrder = i + 1) }
            )
            overlayManager.markUnsaved()
            syncOverlay()
        }
        overlayManager.onActionDeleted = { id ->
            currentProfile = currentProfile.copy(actions = currentProfile.actions.filter { it.id != id })
            currentProfile = currentProfile.copy(
                actions = currentProfile.actions.mapIndexed { i, a -> a.copy(stepOrder = i + 1) }
            )
            overlayManager.markUnsaved()
            syncOverlay()
        }
    }


    private fun saveCurrentProfile(customName: String = currentProfile.name.ifBlank { "Profil Baru" }) {
        val normalized = currentProfile.copy(
            name = customName.trim().ifBlank { currentProfile.name.ifBlank { "Profil Baru" } },
            globalLoopCount = currentProfile.globalLoopCount.coerceAtLeast(0),
            startDelaySeconds = currentProfile.startDelaySeconds.coerceIn(0, 3600),
            autoStopMinutes = currentProfile.autoStopMinutes.coerceAtLeast(0),
            updatedAt = System.currentTimeMillis(),
            actions = currentProfile.actions.mapIndexed { i, a ->
                a.copy(stepOrder = i + 1, durationMs = a.durationMs.coerceAtLeast(1L), delayAfterMs = a.delayAfterMs.coerceAtLeast(1L), repeatCount = a.repeatCount.coerceAtLeast(1))
            }
        )
        val snapshot = normalized
        serviceScope.launch {
            val id = repository.saveFullProfile(snapshot)
            currentProfile = repository.loadProfile(id) ?: snapshot.copy(id = id)
            overlayManager.markSaved(currentProfile.name)
            syncOverlay()
        }
    }

    private fun loadProfilesFromRepository() {
        serviceScope.launch {
            val profiles = repository.getProfiles()
            overlayManager.setSavedProfiles(profiles)
        }
    }

    private fun loadSavedProfile(id: Long) {
        serviceScope.launch {
            val profile = repository.loadProfile(id) ?: return@launch
            currentProfile = profile.copy(actions = profile.actions.mapIndexed { i, a -> a.copy(stepOrder = i + 1) })
            engine.setActiveProfile(currentProfile)
            overlayManager.revealTargetNodes()
            overlayManager.markSaved(currentProfile.name)
            syncOverlay()
        }
    }

    private fun generateTempId(): Long = -(System.nanoTime().and(Long.MAX_VALUE))

    fun showOverlay(profile: ScriptProfile = currentProfile) {
        currentProfile = profile
        syncOverlay(show = true)
    }

    fun updateOverlayProfile(profile: ScriptProfile) {
        currentProfile = profile
        syncOverlay()
    }

    fun startProfile(profile: ScriptProfile) {
        currentProfile = profile
        engine.setActiveProfile(profile)
        startEngine()
    }

    fun stopEngine(reason: String = "Dihentikan pengguna") {
        engine.emergencyStop(reason)
        syncOverlay()
    }

    private fun startEngine() {
        currentProfile = currentProfile.copy(
            actions = currentProfile.actions.mapIndexed { i, a -> a.copy(stepOrder = i + 1, durationMs = a.durationMs.coerceAtLeast(1L), delayAfterMs = a.delayAfterMs.coerceAtLeast(1L), repeatCount = a.repeatCount.coerceAtLeast(1)) }
        )
        engine.start(currentProfile)
        syncOverlay()
    }

    private fun syncOverlay(show: Boolean = false) {
        val state = engine.state.value
        val profile = currentProfile
        if (show) {
            if (!overlayManager.isShowing) overlayManager.show(profile, state) else overlayManager.update(profile, state)
        } else if (overlayManager.isShowing) {
            overlayManager.update(profile, state)
        }
    }

    private fun startForegroundNotification() {
        try {
            val channelId = "autoclicker_service"
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val nm = getSystemService(NotificationManager::class.java)
                if (nm?.getNotificationChannel(channelId) == null) {
                    nm?.createNotificationChannel(
                        NotificationChannel(channelId, "Auto Clicker Service", NotificationManager.IMPORTANCE_LOW)
                    )
                }
            }
            val notification: Notification = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Notification.Builder(this, channelId)
                    .setContentTitle("Clicker Bot Zrexx")
                    .setContentText("Layanan aktif")
                    .setSmallIcon(android.R.drawable.ic_menu_manage)
                    .build()
            } else {
                @Suppress("DEPRECATION")
                Notification.Builder(this)
                    .setContentTitle("Clicker Bot Zrexx")
                    .setContentText("Layanan aktif")
                    .setSmallIcon(android.R.drawable.ic_menu_manage)
                    .build()
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(1001, notification, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            } else {
                startForeground(1001, notification)
            }
        } catch (_: Throwable) {
        }
    }

    companion object {
        var instance: AutoClickAccessibilityService? = null
            private set
    }

    init {
        instance = this
    }

    private fun defaultProfile(): ScriptProfile = ScriptProfile(name = "Sesi Overlay", actions = emptyList())
}

object ServiceBridge {
    var onSaveProfile: ((ScriptProfile) -> Unit)? = null
    var onLoadProfiles: (() -> Unit)? = null
    var onOverlayClosed: (() -> Unit)? = null
}
