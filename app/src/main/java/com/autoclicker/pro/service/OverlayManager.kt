package com.autoclicker.pro.service

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.KeyEvent
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SwipeRight
import androidx.compose.material.icons.filled.UnfoldLess
import androidx.compose.material.icons.filled.UnfoldMore
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.autoclicker.pro.domain.EngineState
import com.autoclicker.pro.domain.GestureAction
import com.autoclicker.pro.domain.GestureType
import com.autoclicker.pro.domain.ScriptProfile
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class OverlayManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    private var barView: ComposeView? = null
    private var barLp: WindowManager.LayoutParams? = null
    private var barLifecycle: OverlayLifecycleOwner? = null

    private var nodesContainer: FrameLayout? = null
    private var nodesLp: WindowManager.LayoutParams? = null
    private var nodesLifecycle: OverlayLifecycleOwner? = null

    private val nodeViews = mutableMapOf<Long, NodeHandle>()
    private var touchable = true

    var onPlayPause: (() -> Unit)? = null
    var onAddClick: ((Float, Float) -> Unit)? = null
    var onAddSwipe: ((Float, Float, Float, Float) -> Unit)? = null
    var onRemoveLast: (() -> Unit)? = null
    var onSave: ((String) -> Unit)? = null
    var onLoad: (() -> Unit)? = null
    var onLoadProfile: ((Long) -> Unit)? = null
    var onClose: (() -> Unit)? = null
    var onActionUpdated: ((GestureAction) -> Unit)? = null
    var onActionDeleted: ((Long) -> Unit)? = null

    private val _collapsed = mutableStateOf(false)
    private val _hideTargetNodes = mutableStateOf(false)
    private val _engineState = mutableStateOf<EngineState>(EngineState.Idle)
    private val _actions = mutableStateOf<List<GestureAction>>(emptyList())
    private val _profileName = mutableStateOf("Profil Baru")
    private val _isSaved = mutableStateOf(false)
    private val _showSavePanel = mutableStateOf(false)
    private val _highlightStep = mutableStateOf<Int?>(null)
    private val _editingAction = mutableStateOf<GestureAction?>(null)
    private val _savedProfiles = mutableStateOf<List<ScriptProfile>>(emptyList())
    private val _showSavedProfiles = mutableStateOf(false)

    val isShowing: Boolean get() = barView != null

    fun show(profile: ScriptProfile, engineState: EngineState) {
        if (isShowing) {
            _hideTargetNodes.value = false
            _profileName.value = profile.name.ifBlank { "Profil Baru" }
            _isSaved.value = profile.id != 0L
            _showSavePanel.value = false
            update(profile, engineState)
            return
        }
        _hideTargetNodes.value = false
        _actions.value = profile.actions
        _engineState.value = engineState
        _profileName.value = profile.name.ifBlank { "Profil Baru" }
        _isSaved.value = profile.id != 0L
        _showSavePanel.value = false
        createNodesLayer()
        createBar()
        renderNodes()
    }

    fun hide() {
        removeNodes()
        removeBar()
        _editingAction.value = null
        _highlightStep.value = null
    }

    fun update(profile: ScriptProfile, engineState: EngineState) {
        _actions.value = profile.actions
        _engineState.value = engineState
        if (isShowing) {
            renderNodes()
            barView?.let { it.setContent { ControlBarContent(barDragModifier()) } }
        }
    }

    fun setSavedProfiles(profiles: List<ScriptProfile>) {
        _savedProfiles.value = profiles
        _showSavedProfiles.value = true
        barView?.setContent { ControlBarContent(barDragModifier()) }
    }

    fun markSaved(name: String? = null, idPresent: Boolean = true) {
        name?.let { _profileName.value = it.ifBlank { "Profil Baru" } }
        _isSaved.value = idPresent
        _showSavePanel.value = false
        syncBarFocus()
    }

    fun markUnsaved() {
        _isSaved.value = false
    }

    fun revealTargetNodes() {
        _hideTargetNodes.value = false
        renderNodes()
    }

    fun setTargetNodesTouchable(enabled: Boolean) {
        touchable = enabled
        nodeViews.values.forEach { h -> applyTouchableFlag(h.lp, enabled); runCatching { wm.updateViewLayout(h.view, h.lp) } }
        _editingAction.value?.let { if (!enabled) { _editingAction.value = null; syncBarFocus() } }
    }

    fun highlightStep(stepOrder: Int?) {
        _highlightStep.value = stepOrder
        renderNodes()
    }

    private fun createBar() {
        val lp = baseLayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            Gravity.TOP or Gravity.START
        ).apply {
            x = 24
            y = 240
            flags = flags or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        }
        val owner = OverlayLifecycleOwner()
        val view = ComposeView(context).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setContent { ControlBarContent(barDragModifier()) }
        }
        owner.onCreate()
        owner.onResume()
        wm.addView(view, lp)
        barView = view
        barLp = lp
        barLifecycle = owner
    }

    private fun removeBar() {
        barView?.let { v ->
            barLifecycle?.onPause()
            barLifecycle?.onDestroy()
            runCatching { wm.removeView(v) }
        }
        barView = null
        barLp = null
        barLifecycle = null
    }

    private fun createNodesLayer() {
        val lp = baseLayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            Gravity.TOP or Gravity.START
        ).apply {
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        }
        val owner = OverlayLifecycleOwner()
        val container = FrameLayout(context)
        container.setViewTreeLifecycleOwner(owner)
        container.setViewTreeSavedStateRegistryOwner(owner)
        container.setViewTreeViewModelStoreOwner(owner)
        owner.onCreate()
        owner.onResume()
        wm.addView(container, lp)
        nodesContainer = container
        nodesLp = lp
        nodesLifecycle = owner
    }

    private fun removeNodes() {
        nodeViews.values.forEach { h -> runCatching { wm.removeView(h.view) } }
        nodeViews.clear()
        nodesContainer?.let { c ->
            nodesLifecycle?.onPause()
            nodesLifecycle?.onDestroy()
            runCatching { wm.removeView(c) }
        }
        nodesContainer = null
        nodesLp = null
        nodesLifecycle = null
    }

    private fun renderNodes() {
        val existing = nodeViews.keys.toSet()
        if (_hideTargetNodes.value) {
            existing.forEach { k ->
                nodeViews.remove(k)?.let { h -> runCatching { wm.removeView(h.view) } }
            }
            renderConnector()
            return
        }
        val actions = _actions.value
        val wanted = mutableSetOf<Long>()
        actions.forEachIndexed { index, action ->
            val order = index + 1
            val keyBase = order.toLong() * 10
            when (action.type) {
                GestureType.CLICK -> {
                    val key = keyBase + 1
                    wanted.add(key)
                    upsertNode(key, action, isEnd = false, label = order.toString())
                }
                GestureType.SWIPE -> {
                    val k1 = keyBase + 1
                    val k2 = keyBase + 2
                    wanted.add(k1); wanted.add(k2)
                    upsertNode(k1, action, isEnd = false, label = "${order}A")
                    upsertNode(k2, action, isEnd = true, label = "${order}B")
                }
            }
        }
        (existing - wanted).forEach { k -> nodeViews.remove(k)?.let { runCatching { wm.removeView(it.view) } } }
        // swipe connector line view
        renderConnector()
    }

    private fun renderConnector() {
        val container = nodesContainer ?: return
        container.removeAllViews()
        if (_hideTargetNodes.value) return
        val actions = _actions.value
        val highlight = _highlightStep.value
        val connector = ComposeView(context).apply {
            setViewTreeLifecycleOwner(nodesLifecycle!!)
            setViewTreeSavedStateRegistryOwner(nodesLifecycle!!)
            setViewTreeViewModelStoreOwner(nodesLifecycle!!)
            setContent {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    actions.filter { it.type == GestureType.SWIPE }.forEach { a ->
                        val color = if (highlight == a.stepOrder) Color(0xFFFF5500) else Color(0x88FF5500)
                        val dx = a.endX - a.startX
                        val dy = a.endY - a.startY
                        val len = kotlin.math.hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
                        val ux = dx / len
                        val uy = dy / len
                        val px = -uy
                        val py = ux
                        val nodeRadius = 23.dp.toPx()
                        val ah = 16f
                        val tip = Offset(a.endX - ux * nodeRadius, a.endY - uy * nodeRadius)
                        val l = Offset(tip.x - ux * ah + px * ah * 0.45f, tip.y - uy * ah + py * ah * 0.45f)
                        val r = Offset(tip.x - ux * ah - px * ah * 0.45f, tip.y - uy * ah - py * ah * 0.45f)
                        drawLine(color = color, start = Offset(a.startX, a.startY), end = tip, strokeWidth = 4f)
                        drawLine(color, tip, l, strokeWidth = 3f)
                        drawLine(color, tip, r, strokeWidth = 3f)
                    }
                }
            }
        }
        container.addView(connector, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    }

    private fun upsertNode(key: Long, action: GestureAction, isEnd: Boolean, label: String) {
        val sizePx = dp(46)
        val x = (if (isEnd) action.endX else action.startX).roundToInt() - sizePx / 2
        val y = (if (isEnd) action.endY else action.startY).roundToInt() - sizePx / 2
        val existing = nodeViews[key]
        if (existing != null) {
            if (!existing.dragging) {
                existing.lp.x = x
                existing.lp.y = y
            }
            existing.action = action
            existing.isEnd = isEnd
            existing.label = label
            existing.view.setContent { NodeContent(key, label, _highlightStep.value == action.stepOrder, onClick = { _editingAction.value = action; syncBarFocus() }) }
            if (!existing.dragging) runCatching { wm.updateViewLayout(existing.view, existing.lp) }
            applyTouchableFlag(existing.lp, touchable)
            runCatching { wm.updateViewLayout(existing.view, existing.lp) }
            return
        }
        val lp = baseLayoutParams(sizePx, sizePx, Gravity.TOP or Gravity.START).apply {
            this.x = x
            this.y = y
            flags = flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            if (!touchable) flags = flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        val owner = OverlayLifecycleOwner()
        val view = ComposeView(context).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setContent { NodeContent(key, label, _highlightStep.value == action.stepOrder, onClick = { _editingAction.value = action; syncBarFocus() }) }
        }
        owner.onCreate(); owner.onResume()
        wm.addView(view, lp)
        nodeViews[key] = NodeHandle(key, view, lp, owner, action, isEnd, label)
    }

    private fun updateActionPositionFromHandle(h: NodeHandle, commit: Boolean = false) {
        val sizePx = dp(46)
        val cx = h.lp.x + sizePx / 2f
        val cy = h.lp.y + sizePx / 2f
        val updated = if (h.isEnd) h.action.copy(endX = cx, endY = cy) else {
            if (h.action.type == GestureType.CLICK) h.action.copy(startX = cx, startY = cy, endX = cx, endY = cy)
            else h.action.copy(startX = cx, startY = cy)
        }
        h.action = updated
        val order = (h.key / 10).toInt()
        val list = _actions.value.toMutableList()
        val index = order - 1
        if (index in list.indices) {
            val committed = updated.copy(stepOrder = order)
            list[index] = committed
            _actions.value = list
            if (commit) {
                markUnsaved()
                onActionUpdated?.invoke(committed)
            }
        } else if (commit) {
            onActionUpdated?.invoke(updated)
        }
    }

    private fun syncBarFocus() {
        val lp = barLp ?: return
        val focusable = _editingAction.value != null || _showSavePanel.value
        lp.flags = if (focusable) {
            lp.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        } else {
            lp.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        runCatching { wm.updateViewLayout(barView, lp) }
    }

    private fun nodeDragModifier(key: Long, onClick: () -> Unit): Modifier = Modifier
        .pointerInput(key) {
            detectTapGestures(onTap = { onClick() })
        }
        .pointerInput(key) {
            detectDragGestures(
                onDragStart = {
                    nodeViews[key]?.dragging = true
                    markUnsaved()
                },
                onDragEnd = {
                    val h = nodeViews[key] ?: return@detectDragGestures
                    h.dragging = false
                    updateActionPositionFromHandle(h, commit = true)
                },
                onDragCancel = {
                    val h = nodeViews[key] ?: return@detectDragGestures
                    h.dragging = false
                    renderNodes()
                },
                onDrag = { change, dragAmount ->
                    change.consume()
                    val h = nodeViews[key] ?: return@detectDragGestures
                    h.dragging = true
                    h.lp.x += dragAmount.x.roundToInt()
                    h.lp.y += dragAmount.y.roundToInt()
                    runCatching { wm.updateViewLayout(h.view, h.lp) }
                    updateActionPositionFromHandle(h)
                    renderConnector()
                }
            )
        }

    @Composable
    private fun NodeContent(key: Long, label: String, highlight: Boolean, onClick: () -> Unit) {
        val color = if (highlight) Color(0xFFFF7733) else Color(0xFFFF5500)
        Box(
            modifier = nodeDragModifier(key, onClick)
                .size(46.dp)
                .clip(CircleShape)
                .background(Color(0x33FF5500))
                .border(2.dp, color, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val c = Offset(size.width / 2f, size.height / 2f)
                drawLine(Color(0xAAFFFFFF), Offset(c.x - 8f, c.y), Offset(c.x + 8f, c.y), strokeWidth = 1.5f)
                drawLine(Color(0xAAFFFFFF), Offset(c.x, c.y - 8f), Offset(c.x, c.y + 8f), strokeWidth = 1.5f)
            }
            Text(
                text = label,
                color = Color.White,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp)
            )
        }
    }

    private fun barDragModifier(): Modifier = Modifier.pointerInput(Unit) {
        detectDragGestures { change, dragAmount ->
            change.consume()
            val lp = barLp ?: return@detectDragGestures
            lp.x += dragAmount.x.roundToInt()
            lp.y += dragAmount.y.roundToInt()
            runCatching { wm.updateViewLayout(barView, lp) }
        }
    }

    @Composable
    private fun ControlBarContent(dragModifier: Modifier = Modifier) {
        val collapsed by _collapsed
        val hideTargetNodes by _hideTargetNodes
        val state by _engineState
        val editing by _editingAction
        val profileName by _profileName
        val isSaved by _isSaved
        val showSavePanel by _showSavePanel
        val savedProfiles by _savedProfiles
        val showSavedProfiles by _showSavedProfiles
        val running = state is EngineState.Running || state is EngineState.Countdown
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = dragModifier
                    .width(if (collapsed) 52.dp else 52.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xEE16191E))
                    .border(1.dp, Color(0xFF3A414D), RoundedCornerShape(8.dp))
                    .padding(6.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    BarIcon(if (collapsed) Icons.Filled.UnfoldMore else Icons.Filled.UnfoldLess, "Collapse") { _collapsed.value = !collapsed }
                    if (!collapsed) {
                        BarIcon(if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow, "PlayPause", tint = if (running) Color(0xFFFFCC00) else Color(0xFF00C853)) { onPlayPause?.invoke() }
                        BarIcon(
                            if (hideTargetNodes) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            if (hideTargetNodes) "ShowTargetNodes" else "HideTargetNodes"
                        ) { _hideTargetNodes.value = !hideTargetNodes; renderNodes() }
                        BarIcon(Icons.Filled.Add, "AddClick", tint = Color(0xFFFF5500)) {
                            val c = centerPoint(); onAddClick?.invoke(c.first, c.second)
                        }
                        BarIcon(Icons.Filled.SwipeRight, "AddSwipe", tint = Color(0xFFFF5500)) {
                            val c = centerPoint(); onAddSwipe?.invoke(c.first - 120f, c.second, c.first + 120f, c.second)
                        }
                        BarIcon(Icons.Filled.Remove, "RemoveLast", tint = Color(0xFFE53935)) { onRemoveLast?.invoke() }
                        BarIcon(Icons.Filled.Save, "Save", tint = if (_isSaved.value) Color(0xFFF3F4F6) else Color(0xFFFF5500)) {
                            _showSavePanel.value = !_showSavePanel.value
                            if (_showSavePanel.value && _profileName.value.isBlank()) _profileName.value = "Profil Baru"
                            syncBarFocus()
                        }
                        BarIcon(Icons.Filled.FolderOpen, "Load", tint = Color(0xFFF3F4F6)) { _showSavedProfiles.value = true; onLoad?.invoke(); barView?.setContent { ControlBarContent(barDragModifier()) } }
                        BarIcon(Icons.Filled.Close, "Close", tint = Color(0xFFE53935)) { onClose?.invoke() }
                    }
                }
            }
            val status = when (val s = state) {
                is EngineState.Idle -> "IDLE"
                is EngineState.Countdown -> "CD ${s.remainingSeconds}s"
                is EngineState.Running -> "RUN ${s.currentCycle}/${if (s.totalCycles == 0) "Inf" else s.totalCycles}"
                is EngineState.Paused -> "PAUSED"
                is EngineState.Stopped -> "STOP"
            }
            Box(
                modifier = Modifier
                    .width(52.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color(0xCC16191E))
                    .border(1.dp, Color(0xFF3A414D), RoundedCornerShape(6.dp))
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(status, color = Color(0xFFF3F4F6), fontSize = 8.sp, fontFamily = FontFamily.Monospace, textAlign = TextAlign.Center)
            }
            if (editing != null && !collapsed) {
                EditPanel(editing!!)
            }
            if (showSavePanel && !collapsed) {
                SavePanel(
                    name = profileName,
                    saved = isSaved,
                    onNameChange = { _profileName.value = it.take(80); _isSaved.value = false },
                    onCancel = { _showSavePanel.value = false; syncBarFocus() },
                    onSave = {
                        val finalName = _profileName.value.trim().ifBlank { "Profil Baru" }
                        _profileName.value = finalName
                        onSave?.invoke(finalName)
                    }
                )
            }
            if (showSavedProfiles && !collapsed) {
                Box(
                    modifier = Modifier
                        .width(180.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xF216191E))
                        .border(1.dp, Color(0xFF3A414D), RoundedCornerShape(8.dp))
                        .padding(8.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("PROFIL", color = Color(0xFFF3F4F6), fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                            Text("X", color = Color(0xFF8E95A2), fontSize = 10.sp, modifier = Modifier.clickable { _showSavedProfiles.value = false }.padding(4.dp))
                        }
                        if (savedProfiles.isEmpty()) {
                            Text("Belum ada profil tersimpan.", color = Color(0xFF8E95A2), fontSize = 10.sp)
                        }
                        savedProfiles.forEach { p ->
                            SmallBtn(p.name, Color(0xFF1E2229), Modifier.padding(vertical = 2.dp)) {
                                onLoadProfile?.invoke(p.id)
                                _showSavedProfiles.value = false
                            }
                        }
                    }
                }
            }
        }
    }

    @Composable
    private fun SavePanel(
        name: String,
        saved: Boolean,
        onNameChange: (String) -> Unit,
        onCancel: () -> Unit,
        onSave: () -> Unit
    ) {
        Box(
            modifier = Modifier
                .width(170.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xF216191E))
                .border(1.dp, Color(0xFF3A414D), RoundedCornerShape(8.dp))
                .padding(8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("SIMPAN PROFIL", color = Color(0xFFF3F4F6), fontSize = 11.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, modifier = Modifier.weight(1f))
                    Text(if (saved) "TERSIMPAN" else "BELUM", color = if (saved) Color(0xFF00C853) else Color(0xFFFF5500), fontSize = 8.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                }
                Text("NAMA PROFIL", color = Color(0xFF8E95A2), fontSize = 9.sp, fontFamily = FontFamily.SansSerif)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .background(Color(0xFF1E2229))
                        .border(1.dp, Color(0xFF2A303A), RoundedCornerShape(4.dp))
                        .padding(horizontal = 6.dp, vertical = 6.dp)
                ) {
                    BasicTextField(
                        value = name,
                        onValueChange = onNameChange,
                        textStyle = TextStyle(color = Color(0xFFF3F4F6), fontSize = 12.sp, fontFamily = FontFamily.SansSerif),
                        cursorBrush = SolidColor(Color(0xFFFF5500)),
                        singleLine = true
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallBtn(if (saved) "UPDATE" else "SIMPAN", Color(0xFFFF5500), Modifier.weight(1f)) { onSave() }
                    SmallBtn("BATAL", Color(0xFF1E2229), Modifier.weight(1f)) { onCancel() }
                }
                Text(
                    if (saved) "STATUS: TERSIMPAN" else "STATUS: BELUM TERSIMPAN",
                    color = if (saved) Color(0xFF00C853) else Color(0xFF8E95A2),
                    fontSize = 8.sp,
                    fontFamily = FontFamily.Monospace
                )
            }
        }
    }

    @Composable
    private fun EditPanel(action: GestureAction) {
        var delayText by remember(action.id, action.stepOrder, action.delayAfterMs) { mutableStateOf(action.delayAfterMs.toString()) }
        var durText by remember(action.id, action.stepOrder, action.durationMs) { mutableStateOf(action.durationMs.toString()) }
        var repText by remember(action.id, action.stepOrder, action.repeatCount) { mutableStateOf(action.repeatCount.toString()) }
        Box(
            modifier = Modifier
                .width(170.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0xF216191E))
                .border(1.dp, Color(0xFF3A414D), RoundedCornerShape(8.dp))
                .padding(8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("#${action.stepOrder} ${action.type}", color = Color(0xFFF3F4F6), fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("X", color = Color(0xFF8E95A2), fontSize = 11.sp, modifier = Modifier.clickable { _editingAction.value = null; syncBarFocus(); barView?.setContent { ControlBarContent(barDragModifier()) } }.padding(4.dp))
                }
                MiniField("Delay ms", delayText) { delayText = it.filter(Char::isDigit).take(6) }
                MiniField("Durasi ms", durText) { durText = it.filter(Char::isDigit).take(6) }
                MiniField("Repeat", repText) { repText = it.filter(Char::isDigit).take(4) }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallBtn("SIMPAN", Color(0xFFFF5500), Modifier.weight(1f)) {
                        val updated = action.copy(
                            delayAfterMs = delayText.toLongOrNull()?.coerceAtLeast(1L) ?: action.delayAfterMs,
                            durationMs = durText.toLongOrNull()?.coerceAtLeast(1L) ?: action.durationMs,
                            repeatCount = repText.toIntOrNull()?.coerceAtLeast(1) ?: action.repeatCount
                        )
                        onActionUpdated?.invoke(updated)
                        _editingAction.value = null
                        syncBarFocus()
                        barView?.setContent { ControlBarContent(barDragModifier()) }
                    }
                    SmallBtn("HAPUS", Color(0xFFE53935), Modifier.weight(1f)) {
                        onActionDeleted?.invoke(action.id)
                        _editingAction.value = null
                        syncBarFocus()
                        barView?.setContent { ControlBarContent(barDragModifier()) }
                    }
                }
            }
        }
    }

    @Composable
    private fun MiniField(label: String, value: String, onValue: (String) -> Unit) {
        Column {
            Text(label, color = Color(0xFF8E95A2), fontSize = 9.sp, fontFamily = FontFamily.SansSerif)
            Box(
                modifier = Modifier
                    .padding(top = 2.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color(0xFF1E2229))
                    .border(1.dp, Color(0xFF2A303A), RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                BasicTextField(
                    value = value,
                    onValueChange = onValue,
                    textStyle = TextStyle(color = Color(0xFFF3F4F6), fontSize = 12.sp, fontFamily = FontFamily.Monospace),
                    cursorBrush = SolidColor(Color(0xFFFF5500)),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
            }
        }
    }

    @Composable
    private fun SmallBtn(text: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
        Box(
            modifier = modifier
                .clip(RoundedCornerShape(4.dp))
                .background(color)
                .clickable { onClick() }
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(text, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.SansSerif)
        }
    }

    @Composable
    private fun BarIcon(icon: ImageVector, desc: String, tint: Color = Color(0xFFF3F4F6), onClick: () -> Unit) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(Color(0xFF1E2229))
                .border(1.dp, Color(0xFF2A303A), RoundedCornerShape(6.dp))
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = desc, tint = tint, modifier = Modifier.size(20.dp))
        }
    }

    private fun centerPoint(): Pair<Float, Float> {
        val dm = context.resources.displayMetrics
        return (dm.widthPixels / 2f) to (dm.heightPixels / 2f)
    }

    private fun dp(value: Int): Int = (value * context.resources.displayMetrics.density).roundToInt()

    private fun baseLayoutParams(w: Int, h: Int, gravity: Int): WindowManager.LayoutParams {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        return WindowManager.LayoutParams(w, h, type, WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT).apply {
            this.gravity = gravity
        }
    }

    private fun applyTouchableFlag(lp: WindowManager.LayoutParams, enabled: Boolean) {
        lp.flags = if (enabled) {
            lp.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        } else {
            lp.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
    }

    private data class NodeHandle(
        val key: Long,
        val view: ComposeView,
        val lp: WindowManager.LayoutParams,
        val owner: OverlayLifecycleOwner,
        var action: GestureAction,
        var isEnd: Boolean,
        var label: String,
        var dragging: Boolean = false
    )
}

class OverlayLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner, ViewModelStoreOwner {
    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry
    override val viewModelStore: ViewModelStore get() = store

    fun onCreate() {
        savedStateController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    fun onResume() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    }

    fun onPause() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
    }

    fun onDestroy() {
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
    }
}
