package com.autoclicker.pro.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.autoclicker.pro.R
import com.autoclicker.pro.data.ScriptRepository
import com.autoclicker.pro.domain.EngineState
import com.autoclicker.pro.domain.GestureType
import com.autoclicker.pro.engine.GestureExecutionEngine
import com.autoclicker.pro.domain.ScriptProfile
import com.autoclicker.pro.service.AutoClickAccessibilityService
import com.autoclicker.pro.service.ServiceBridge
import com.autoclicker.pro.util.SystemHelpers
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var repository: ScriptRepository
    @Inject lateinit var engine: GestureExecutionEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        hideNavigationBars()
        window.decorView.post { hideNavigationBars() }
        setContent {
            val viewModel = remember { MainViewModel(repository, engine, applicationContext) }
            val darkMode by viewModel.darkMode.collectAsState()
            AutoClickerTheme(darkTheme = darkMode) {
                DashboardScreen(viewModel = viewModel)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        hideNavigationBars()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideNavigationBars()
    }

    private fun hideNavigationBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.navigationBars())
    }
}

@Composable
fun AutoClickerTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    val colors = if (darkTheme) DarkThemeColors else LightThemeColors
    val scheme = if (darkTheme) {
        darkColorScheme(
            background = colors.background, surface = colors.surface, surfaceVariant = colors.surfaceVariant,
            primary = colors.primary, onPrimary = colors.onPrimary, error = colors.danger,
            onSurface = colors.textPrimary, onBackground = colors.textPrimary, onSurfaceVariant = colors.textSecondary,
            outline = colors.border
        )
    } else {
        lightColorScheme(
            background = colors.background, surface = colors.surface, surfaceVariant = colors.surfaceVariant,
            primary = colors.primary, onPrimary = colors.onPrimary, error = colors.danger,
            onSurface = colors.textPrimary, onBackground = colors.textPrimary, onSurfaceVariant = colors.textSecondary,
            outline = colors.border
        )
    }
    CompositionLocalProvider(LocalAppColors provides colors) {
        MaterialTheme(
            colorScheme = scheme,
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes.copy(extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(8.dp), medium = RoundedCornerShape(8.dp), large = RoundedCornerShape(8.dp)),
            content = content
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(viewModel: MainViewModel) {
    val c = LocalAppColors.current
    val context = LocalContext.current
    val draft by viewModel.draft.collectAsState()
    val darkMode by viewModel.darkMode.collectAsState()
    val savedProfiles by viewModel.savedProfiles.collectAsState()
    val engineState by viewModel.engineState.collectAsState()
    val message by viewModel.message.collectAsState()

    val defaultClickDuration by viewModel.defaultClickDuration.collectAsState()
    val defaultSwipeDuration by viewModel.defaultSwipeDuration.collectAsState()
    val defaultDelay by viewModel.defaultDelay.collectAsState()

    var permVersion by remember { mutableIntStateOf(0) }
    var showProfiles by remember { mutableStateOf(false) }
    var showRestrictedGuide by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ScriptProfile?>(null) }
    var renameText by remember { mutableStateOf("") }

    val snackbarHostState = remember { SnackbarHostState() }

    // re-check permissions on resume
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val obs = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) permVersion++ }
        lifecycleOwner.lifecycle.addObserver(obs)
        ServiceBridge.onOverlayClosed = { permVersion++ }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(obs)
            ServiceBridge.onOverlayClosed = null
        }
    }

    val serviceRunning = remember(permVersion, engineState) {
        AutoClickAccessibilityService.instance != null &&
            (engineState is EngineState.Running || engineState is EngineState.Countdown || engineState is EngineState.Paused)
    }
    val overlayShown = remember(permVersion, engineState) {
        AutoClickAccessibilityService.instance?.overlayManager?.isShowing == true
    }
    val accessibilityOn = remember(permVersion) { SystemHelpers.isAccessibilityServiceEnabled(context) }
    val overlayOn = remember(permVersion) { SystemHelpers.canDrawOverlays(context) }
    val notifOn = remember(permVersion) { SystemHelpers.hasPostNotificationPermission(context) }
    val badgeActive = accessibilityOn && overlayOn && (serviceRunning || AutoClickAccessibilityService.instance != null)

    val createDocLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let { viewModel.exportProfiles(it) }
    }
    val openDocLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.importProfiles(it) }
    }
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permVersion++ }

    LaunchedEffect(message) {
        message?.let { snackbarHostState.showSnackbar(it); viewModel.clearMessage() }
    }

    fun showToast(msg: String) { Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }

    fun ensurePermissionsAndShowOverlay(profile: ScriptProfile): Boolean {
        if (!SystemHelpers.canDrawOverlays(context)) {
            showToast("Izin tampil di atas aplikasi lain diperlukan")
            runCatching { context.startActivity(SystemHelpers.overlaySettingsIntent(context)) }
            return false
        }
        if (!SystemHelpers.isAccessibilityServiceEnabled(context)) {
            showToast("Aktifkan layanan aksesibilitas Clicker Bot Zrexx")
            runCatching { context.startActivity(SystemHelpers.accessibilitySettingsIntent()) }
            if (SystemHelpers.needsRestrictedSettingsGuide()) showRestrictedGuide = true
            return false
        }
        if (Build.VERSION.SDK_INT >= 33 && !SystemHelpers.hasPostNotificationPermission(context)) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        val svc = AutoClickAccessibilityService.instance
        if (svc == null) {
            showToast("Menunggu layanan aktif. Aktifkan Clicker Bot Zrexx di aksesibilitas")
            runCatching { context.startActivity(SystemHelpers.accessibilitySettingsIntent()) }
            return false
        }
        val profileToShow = profile.copy(
            actions = profile.actions.mapIndexed { i, a -> a.copy(stepOrder = i + 1, durationMs = a.durationMs.coerceAtLeast(1L), delayAfterMs = a.delayAfterMs.coerceAtLeast(1L), repeatCount = a.repeatCount.coerceAtLeast(1)) }
        )
        svc.showOverlay(profileToShow)
        permVersion++
        return true
    }

    fun hideOverlayOnly() {
        AutoClickAccessibilityService.instance?.overlayManager?.hide()
        permVersion++
    }

    Scaffold(
        containerColor = c.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            "CLICKER BOT ZREXX",
                            color = c.textPrimary,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.3).sp,
                            fontFamily = FontFamily.SansSerif,
                            fontSize = 17.sp
                        )
                    },
                    actions = {
                        Badge(active = badgeActive)
                        IconBtn(if (darkMode) Icons.Filled.LightMode else Icons.Filled.DarkMode, "Toggle tema") { viewModel.toggleDarkMode() }
                        IconBtn(Icons.Filled.Info, "Tentang") { showAbout = true }
                        IconBtn(Icons.Filled.FolderOpen, "Profil Tersimpan") { showProfiles = true }
                        IconBtn(Icons.Filled.CloudUpload, "Import JSON") { openDocLauncher.launch(arrayOf("application/json", "text/json", "*/*")) }
                        IconBtn(Icons.Filled.CloudDownload, "Export JSON") { createDocLauncher.launch("autoclicker_profiles.json") }
                        IconBtn(Icons.Filled.RestartAlt, "Reset Default") { viewModel.resetDefaults() }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = c.background, titleContentColor = c.textPrimary, actionIconContentColor = c.textSecondary)
                )
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
            }
        },
        bottomBar = {
            Column {
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                Box(modifier = Modifier.padding(12.dp).fillMaxWidth()) {
                    Button(
                        onClick = { if (overlayShown) hideOverlayOnly() else ensurePermissionsAndShowOverlay(draft) },
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (overlayShown) c.danger else c.primary,
                            contentColor = c.onPrimary
                        ),
                        border = BorderStroke(1.dp, (if (overlayShown) c.danger else c.primary).copy(alpha = 0.8f))
                    ) {
                        Text(
                            if (overlayShown) "SEMBUNYIKAN OVERLAY" else "TAMPILKAN OVERLAY",
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.SansSerif,
                            letterSpacing = (-0.3).sp
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            val dm = context.resources.displayMetrics
            val cx = dm.widthPixels / 2f
            val cy = dm.heightPixels / 2f

            SectionCard(title = "PROFIL") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.surfaceVariant)
                        .border(BorderStroke(1.dp, c.border), RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    androidx.compose.foundation.text.BasicTextField(
                        value = draft.name,
                        onValueChange = { viewModel.setName(it) },
                        textStyle = TextStyle(color = c.textPrimary, fontSize = 13.sp, fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold),
                        singleLine = true,
                        cursorBrush = androidx.compose.ui.graphics.SolidColor(c.primary),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("SIMPAN PROFIL", c.primary, Modifier.weight(1f)) { viewModel.persistCurrentProfile() }
                    PillButton("OVERLAY", c.surfaceVariant, Modifier.weight(1f)) { ensurePermissionsAndShowOverlay(draft) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("+ KLIK", c.surfaceVariant, Modifier.weight(1f)) { viewModel.addClick(cx, cy) }
                    PillButton("+ SWIPE", c.surfaceVariant, Modifier.weight(1f)) { viewModel.addSwipe(cx - 150f, cy, cx + 150f, cy) }
                    PillButton("- AKHIR", c.danger, Modifier.weight(1f)) { viewModel.removeLastAction() }
                }
                when (val st = engineState) {
                    is EngineState.Countdown -> MonoText("Hitung mundur: ${st.remainingSeconds}s", c.primary, 12)
                    is EngineState.Running -> MonoText(
                        "Siklus ${st.currentCycle}/${if (st.totalCycles == 0) "Inf" else st.totalCycles} - Step ${st.activeStepOrder}",
                        c.success, 12
                    )
                    is EngineState.Paused -> MonoText("PAUSED", c.textSecondary, 12)
                    is EngineState.Stopped -> MonoText(st.reason, c.textSecondary, 12)
                    EngineState.Idle -> Spacer(Modifier.height(4.dp))
                }
            }

            SectionCard(title = "PENGATURAN GESTUR BAWAAN") {
                NumberField("Jeda antar gestur", defaultDelay, min = 1L, unit = "ms") { viewModel.setDefaultDelay(it); }
                NumberField("Durasi klik/tahan", defaultClickDuration, min = 1L, unit = "ms") { viewModel.setDefaultClickDuration(it) }
                NumberField("Durasi swipe", defaultSwipeDuration, min = 1L, unit = "ms") { viewModel.setDefaultSwipeDuration(it) }
            }

            SectionCard(title = "KONTROL SIKLUS & TIMER") {
                NumberField("Jumlah siklus loop (0 = Tak Terbatas)", draft.globalLoopCount.toLong(), min = 0L, unit = "x") { viewModel.setLoopCount(it.toInt()) }
                NumberField("Waktu mulai tertunda", draft.startDelaySeconds.toLong(), min = 0L, max = 3600L, unit = "detik") { viewModel.setStartDelay(it.toInt()) }
                NumberField("Auto-stop timer (0 = Nonaktif)", draft.autoStopMinutes.toLong(), min = 0L, unit = "menit") { viewModel.setAutoStop(it.toInt()) }
            }

            SectionCard(title = "ANTI-DETEKSI (HUMANIZER)") {
                SwitchRow("Aktifkan", draft.antiDetect.enabled) { v -> viewModel.setAntiDetect { it.copy(enabled = v) } }
                NumberField("Waktu tunda acak", draft.antiDetect.randomDelayMaxMs, min = 0L, max = 10000L, unit = "ms") { v -> viewModel.setAntiDetect { it.copy(randomDelayMaxMs = v) } }
                NumberField("Durasi acak", draft.antiDetect.randomDurationMaxMs, min = 0L, max = 5000L, unit = "ms") { v -> viewModel.setAntiDetect { it.copy(randomDurationMaxMs = v) } }
                NumberField("Radius posisi acak", draft.antiDetect.randomPositionRadiusPx.toLong(), min = 0L, max = 200L, unit = "px") { v -> viewModel.setAntiDetect { it.copy(randomPositionRadiusPx = v.toInt()) } }
            }

            SectionCard(title = "KEAMANAN HARDWARE (FAIL-SAFE)") {
                SwitchRow("Auto-Stop saat layar HP mati", draft.stopOnScreenOff) { viewModel.setStopOnScreenOff(it) }
                SwitchRow("Volume Bawah Kill-Switch", draft.stopOnVolumeDown) { viewModel.setStopOnVolumeDown(it) }
                SwitchRow("Auto-Stop saat telepon masuk", draft.stopOnIncomingCall) { viewModel.setStopOnIncomingCall(it) }
                if (!accessibilityOn || !overlayOn || !notifOn) {
                    Box(modifier = Modifier.padding(top = 4.dp)) {
                        PillButton("Bantuan Izin / Restricted Settings", c.surfaceVariant, Modifier.fillMaxWidth()) { showRestrictedGuide = true }
                    }
                }
            }

            SectionCard(title = "DAFTAR AKSI (${draft.actions.size})") {
                draft.actions.forEachIndexed { index, action ->
                    val typeLabel = if (action.type == GestureType.CLICK) "CLICK" else "SWIPE"
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(c.surfaceVariant)
                            .border(BorderStroke(1.dp, c.border), RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "#${action.stepOrder} $typeLabel",
                                    color = c.primary, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, fontSize = 12.sp,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    "X", color = c.danger, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                                    modifier = Modifier.clickable { viewModel.removeActionAt(index) }.padding(4.dp)
                                )
                            }
                            if (action.type == GestureType.CLICK) {
                                MonoText("X ${action.startX.round2()} - Y ${action.startY.round2()}", c.textSecondary, 11)
                            } else {
                                MonoText("A ${action.startX.round2()},${action.startY.round2()} -> B ${action.endX.round2()},${action.endY.round2()}", c.textSecondary, 11)
                            }
                            NumberField("Durasi", action.durationMs, min = 1L, unit = "ms") { v -> viewModel.updateActionAt(index) { it.copy(durationMs = v) } }
                            NumberField("Jeda setelah", action.delayAfterMs, min = 1L, unit = "ms") { v -> viewModel.updateActionAt(index) { it.copy(delayAfterMs = v) } }
                            NumberField("Pengulangan", action.repeatCount.toLong(), min = 1L, unit = "x") { v -> viewModel.updateActionAt(index) { it.copy(repeatCount = v.toInt()) } }
                        }
                    }
                }
                if (draft.actions.isEmpty()) {
                    MonoText("Belum ada aksi. Tambahkan klik/swipe atau pakai Floating Bar.", c.textSecondary, 11)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    if (showProfiles) {
        SavedProfilesDialog(
            profiles = savedProfiles,
            onDismiss = { showProfiles = false },
            onLoad = { id -> viewModel.loadProfile(id); showProfiles = false },
            onDuplicate = { id -> viewModel.duplicateProfile(id) },
            onRename = { p -> renameTarget = p; renameText = p.name },
            onDelete = { id -> viewModel.deleteProfile(id) }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Ganti nama profil") },
            text = {
                OutlinedTextField(value = renameText, onValueChange = { renameText = it }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = { viewModel.renameProfile(target.id, renameText); renameTarget = null }) { Text("SIMPAN") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("BATAL") } }
        )
    }

    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }

    if (showRestrictedGuide) {
        RestrictedSettingsDialog(
            accessibilityOn = accessibilityOn,
            overlayOn = overlayOn,
            notifOn = notifOn,
            onDismiss = { showRestrictedGuide = false },
            onOpenAppDetails = { runCatching { context.startActivity(SystemHelpers.appDetailsIntent(context)) } },
            onOpenAccessibility = { runCatching { context.startActivity(SystemHelpers.accessibilitySettingsIntent()) } },
            onOpenOverlay = { runCatching { context.startActivity(SystemHelpers.overlaySettingsIntent(context)) } }
        )
    }
}

@Composable
private fun Badge(active: Boolean) {
    val c = LocalAppColors.current
    val color = if (active) c.success else c.textSecondary
    Box(
        modifier = Modifier
            .padding(end = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .border(BorderStroke(1.dp, color.copy(alpha = 0.5f)), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(if (active) "[ AKTIF ]" else "[ MATI ]", color = color, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun IconBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, desc: String, onClick: () -> Unit) {
    val c = LocalAppColors.current
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = c.textSecondary, modifier = Modifier.size(18.dp))
    }
}


@Composable
private fun SavedProfilesDialog(
    profiles: List<ScriptProfile>,
    onDismiss: () -> Unit,
    onLoad: (Long) -> Unit,
    onDuplicate: (Long) -> Unit,
    onRename: (ScriptProfile) -> Unit,
    onDelete: (Long) -> Unit
) {
    val c = LocalAppColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("PROFIL TERSIMPAN (${profiles.size})", fontWeight = FontWeight.Bold) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (profiles.isEmpty()) {
                    Text("Belum ada profil tersimpan.", color = c.textSecondary, fontSize = 12.sp)
                }
                profiles.forEach { p ->
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(c.surfaceVariant)
                            .border(BorderStroke(1.dp, c.border), RoundedCornerShape(8.dp))
                            .padding(8.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(p.name, color = c.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                                MonoText("${p.actions.size} aksi", c.textSecondary, 10)
                            }
                            MonoText(
                                "Loop ${if (p.globalLoopCount == 0) "Inf" else p.globalLoopCount} - Delay ${p.startDelaySeconds}s - Stop ${if (p.autoStopMinutes == 0) "off" else p.autoStopMinutes.toString() + "m"}",
                                c.textSecondary, 10
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SmallTextBtn("MUAT", c.primary, Modifier.weight(1f)) { onLoad(p.id) }
                                SmallTextBtn("SALIN", c.surfaceVariant, Modifier.weight(1f)) { onDuplicate(p.id) }
                                SmallTextBtn("NAMA", c.surfaceVariant, Modifier.weight(1f)) { onRename(p) }
                                SmallTextBtn("HAPUS", c.danger, Modifier.weight(1f)) { onDelete(p.id) }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("TUTUP") } }
    )
}

@Composable
private fun SmallTextBtn(text: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(color)
            .clickable { onClick() }
            .padding(vertical = 6.dp, horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.SansSerif)
    }
}

@Composable
private fun RestrictedSettingsDialog(
    accessibilityOn: Boolean,
    overlayOn: Boolean,
    notifOn: Boolean,
    onDismiss: () -> Unit,
    onOpenAppDetails: () -> Unit,
    onOpenAccessibility: () -> Unit,
    onOpenOverlay: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Panduan Izin & Restricted Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Android 13–15+ dapat memblokir aktivasi aksesibilitas (Restricted Settings). " +
                        "Jika tombol untuk mengaktifkan layanan terkunci, buka Info Aplikasi, menu tambahan, lalu Izinkan pengaturan terbatas, lalu aktifkan layanan.",
                    fontSize = 12.sp
                )
                MonoText("Aksesibilitas: ${if (accessibilityOn) "AKTIF" else "MATI"}", Color.Unspecified, 11)
                MonoText("Overlay: ${if (overlayOn) "AKTIF" else "MATI"}", Color.Unspecified, 11)
                MonoText("Notifikasi: ${if (notifOn) "AKTIF" else "MATI"}", Color.Unspecified, 11)
                if (SystemHelpers.needsRestrictedSettingsGuide()) {
                    Button(onClick = onOpenAppDetails, shape = RoundedCornerShape(8.dp)) { Text("Menuju Info Aplikasi") }
                }
                OutlinedButton(onClick = onOpenAccessibility, shape = RoundedCornerShape(8.dp)) { Text("Menuju Aksesibilitas") }
                OutlinedButton(onClick = onOpenOverlay, shape = RoundedCornerShape(8.dp)) { Text("Menuju Izin Overlay") }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("TUTUP") } }
    )
}

private fun Float.round2(): String = ((this * 100).toInt() / 100f).toString()


@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    val c = LocalAppColors.current
    val context = LocalContext.current

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tentang Clicker Bot Zrexx", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Image(
                        painter = painterResource(R.drawable.ic_launcher),
                        contentDescription = "Clicker Bot Zrexx logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .border(BorderStroke(1.dp, c.border), RoundedCornerShape(8.dp))
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            "Clicker Bot Zrexx",
                            color = c.primary,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            letterSpacing = (-0.3).sp
                        )
                        Text("Developer: Xzrii1", color = c.textSecondary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                }
                Text(
                    "Aplikasi Android open-source untuk membuat dan menjalankan sesi gestur CLICK & SWIPE otomatis. Gratis, offline, tanpa iklan, analytics, atau billing.",
                    color = c.textPrimary,
                    fontSize = 12.sp
                )
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                Text("TENTANG", color = c.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                Text("Developer / Dev", color = c.textSecondary, fontSize = 11.sp)
                Text("Xzrii1", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, fontFamily = FontFamily.Monospace)
                TextButton(onClick = { openUrl("https://github.com/Xzrii1") }, modifier = Modifier.fillMaxWidth()) {
                    Text("GitHub: Xzrii1", color = c.primary, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
                TextButton(onClick = { openUrl("https://github.com/Xzrii1/AutoClicker-Z") }, modifier = Modifier.fillMaxWidth()) {
                    Text("Repo: Xzrii1/AutoClicker-Z", color = c.textPrimary, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
                Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
                Text(
                    "Copyright © 2026 Xzrii1",
                    color = c.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("TUTUP") } }
    )
}
