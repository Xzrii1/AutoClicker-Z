package com.autoclicker.pro.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.autoclicker.pro.data.ScriptRepository
import com.autoclicker.pro.domain.AntiDetectConfig
import com.autoclicker.pro.domain.EngineState
import com.autoclicker.pro.domain.GestureAction
import com.autoclicker.pro.domain.GestureType
import com.autoclicker.pro.domain.ScriptProfile
import com.autoclicker.pro.engine.GestureExecutionEngine
import com.autoclicker.pro.service.ServiceBridge
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

fun defaultDraftProfile(): ScriptProfile = ScriptProfile(
    name = "Profil Baru",
    globalLoopCount = 0,
    startDelaySeconds = 0,
    autoStopMinutes = 0,
    stopOnScreenOff = true,
    stopOnIncomingCall = true,
    stopOnVolumeDown = true,
    antiDetect = AntiDetectConfig(),
    actions = listOf(
        GestureAction(
            stepOrder = 1,
            type = GestureType.CLICK,
            startX = 540f, startY = 1200f, endX = 540f, endY = 1200f,
            durationMs = 50L, delayAfterMs = 100L, repeatCount = 1
        )
    )
)

class MainViewModel constructor(
    private val repository: ScriptRepository,
    private val engine: GestureExecutionEngine,
    private val context: Context
) : ViewModel() {

    private val _draft = MutableStateFlow(defaultDraftProfile())
    val draft: StateFlow<ScriptProfile> = _draft.asStateFlow()

    private val _darkMode = MutableStateFlow(true)
    val darkMode: StateFlow<Boolean> = _darkMode.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _defaultClickDuration = MutableStateFlow(50L)
    val defaultClickDuration: StateFlow<Long> = _defaultClickDuration.asStateFlow()
    private val _defaultSwipeDuration = MutableStateFlow(300L)
    val defaultSwipeDuration: StateFlow<Long> = _defaultSwipeDuration.asStateFlow()
    private val _defaultDelay = MutableStateFlow(100L)
    val defaultDelay: StateFlow<Long> = _defaultDelay.asStateFlow()

    val savedProfiles: StateFlow<List<ScriptProfile>> = repository.observeProfiles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val engineState: StateFlow<EngineState> = engine.state

    init {
        ServiceBridge.onSaveProfile = { profile -> saveFullProfile(profile) }
        ServiceBridge.onLoadProfiles = { /* list refreshes automatically */ }
    }

    fun clearMessage() { _message.value = null }
    fun toggleDarkMode() { _darkMode.value = !_darkMode.value }

    fun updateDraft(transform: (ScriptProfile) -> ScriptProfile) {
        _draft.value = transform(_draft.value)
    }

    fun setName(name: String) = updateDraft { it.copy(name = name.ifBlank { it.name }) }
    fun setLoopCount(v: Int) = updateDraft { it.copy(globalLoopCount = v.coerceAtLeast(0)) }
    fun setStartDelay(v: Int) = updateDraft { it.copy(startDelaySeconds = v.coerceIn(0, 3600)) }
    fun setAutoStop(v: Int) = updateDraft { it.copy(autoStopMinutes = v.coerceAtLeast(0)) }
    fun setStopOnScreenOff(v: Boolean) = updateDraft { it.copy(stopOnScreenOff = v) }
    fun setStopOnIncomingCall(v: Boolean) = updateDraft { it.copy(stopOnIncomingCall = v) }
    fun setStopOnVolumeDown(v: Boolean) = updateDraft { it.copy(stopOnVolumeDown = v) }
    fun setAntiDetect(transform: (AntiDetectConfig) -> AntiDetectConfig) = updateDraft { it.copy(antiDetect = transform(it.antiDetect)) }

    fun setDefaultClickDuration(ms: Long) { _defaultClickDuration.value = ms.coerceAtLeast(1L) }
    fun setDefaultSwipeDuration(ms: Long) { _defaultSwipeDuration.value = ms.coerceAtLeast(1L) }
    fun setDefaultDelay(ms: Long) { _defaultDelay.value = ms.coerceAtLeast(1L) }

    fun resetDefaults() {
        _draft.value = defaultDraftProfile()
        _defaultClickDuration.value = 50L
        _defaultSwipeDuration.value = 300L
        _defaultDelay.value = 100L
        _message.value = "Reset ke pengaturan default"
    }

    fun addClick(x: Float, y: Float) {
        addAction(
            GestureAction(
                stepOrder = _draft.value.actions.size + 1,
                type = GestureType.CLICK,
                startX = x, startY = y, endX = x, endY = y,
                durationMs = _defaultClickDuration.value,
                delayAfterMs = _defaultDelay.value,
                repeatCount = 1
            )
        )
    }

    fun addSwipe(x1: Float, y1: Float, x2: Float, y2: Float) {
        addAction(
            GestureAction(
                stepOrder = _draft.value.actions.size + 1,
                type = GestureType.SWIPE,
                startX = x1, startY = y1, endX = x2, endY = y2,
                durationMs = _defaultSwipeDuration.value,
                delayAfterMs = _defaultDelay.value,
                repeatCount = 1
            )
        )
    }

    fun addAction(action: GestureAction) = updateDraft { p ->
        p.copy(actions = (p.actions + action).mapIndexed { i, a -> a.copy(stepOrder = i + 1) })
    }

    fun updateAction(action: GestureAction) = updateDraft { p ->
        p.copy(actions = p.actions.map { if (it.id == action.id) action else it }.mapIndexed { i, a -> a.copy(stepOrder = i + 1) })
    }

    fun updateActionAt(index: Int, transform: (GestureAction) -> GestureAction) {
        val list = _draft.value.actions
        if (index !in list.indices) return
        updateDraft { p -> p.copy(actions = p.actions.toMutableList().also { it[index] = transform(it[index]) }.mapIndexed { i, a -> a.copy(stepOrder = i + 1) }) }
    }

    fun removeActionAt(index: Int) = updateDraft { p ->
        p.copy(actions = p.actions.filterIndexed { i, _ -> i != index }.mapIndexed { i, a -> a.copy(stepOrder = i + 1) })
    }

    fun removeLastAction() = updateDraft { p ->
        if (p.actions.isEmpty()) p else p.copy(actions = p.actions.dropLast(1).mapIndexed { i, a -> a.copy(stepOrder = i + 1) })
    }

    fun saveFullProfile(profile: ScriptProfile = _draft.value) {
        viewModelScope.launch {
            repository.saveFullProfile(profile)
            _message.value = "Profil tersimpan"
        }
    }

    fun persistCurrentProfile(name: String = _draft.value.name) {
        val profile = _draft.value.copy(name = name.ifBlank { "Profil ${System.currentTimeMillis() / 1000}" })
        viewModelScope.launch {
            val id = repository.saveFullProfile(profile)
            _draft.value = profile.copy(id = id)
            _message.value = "Profil tersimpan"
        }
    }

    fun persistCurrentProfileAsync(onSaved: (Long) -> Unit = {}) {
        val profile = _draft.value.copy(name = _draft.value.name.ifBlank { "Profil Baru" })
        viewModelScope.launch {
            val id = repository.saveFullProfile(profile)
            _draft.value = profile.copy(id = id)
            _message.value = "Profil tersimpan"
            onSaved(id)
        }
    }

    fun loadProfile(id: Long, onLoaded: (ScriptProfile) -> Unit = {}) {
        viewModelScope.launch {
            val p = repository.loadProfile(id)
            if (p != null) {
                _draft.value = p.copy(actions = p.actions.mapIndexed { i, a -> a.copy(stepOrder = i + 1) })
                _message.value = "Profil dimuat"
                onLoaded(p)
            }
        }
    }

    fun duplicateProfile(id: Long, newName: String? = null) {
        viewModelScope.launch {
            val src = repository.loadProfile(id) ?: return@launch
            repository.duplicateProfile(id, newName ?: "${src.name} (Salinan)")
            _message.value = "Profil diduplikasi"
        }
    }

    fun renameProfile(id: Long, newName: String) {
        viewModelScope.launch {
            if (newName.isBlank()) return@launch
            repository.renameProfile(id, newName)
            _message.value = "Profil diganti nama"
        }
    }

    fun deleteProfile(id: Long) {
        viewModelScope.launch {
            repository.deleteProfile(id)
            _message.value = "Profil dihapus"
        }
    }

    fun exportProfiles(uri: Uri, ids: List<Long>? = null) {
        viewModelScope.launch {
            val profiles = repository.getProfiles()
            val exportIds = ids ?: profiles.map { it.id }
            val result = repository.exportProfiles(exportIds, uri)
            _message.value = result.fold({ "Export $it profil" }, { "Export gagal: ${it.message}" })
        }
    }

    fun importProfiles(uri: Uri) {
        viewModelScope.launch {
            val result = repository.importProfiles(uri)
            _message.value = result.fold({ "Import $it profil" }, { "Import gagal: ${it.message}" })
        }
    }

    fun getDraftProfile(): ScriptProfile = _draft.value
    fun appContext(): Context = context
}
