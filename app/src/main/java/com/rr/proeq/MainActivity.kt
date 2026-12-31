package com.rr.proeq

import android.Manifest
import android.app.DownloadManager
import android.net.Uri
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import android.os.Build
import android.os.Bundle
import android.os.Environment
import org.json.JSONObject
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.rr.proeq.audio.AudioEngineService
import com.rr.proeq.modules.DynamicsHint
import com.rr.proeq.modules.ProModulesDspAdapter
import com.rr.proeq.modules.ProModulesRackPanel
import com.rr.proeq.ui.MainViewModel
import com.rr.proeq.model.RrProEqPreset
import com.rr.proeq.ui.components.prismaticMenuMotion
import com.rr.proeq.ui.components.AiMusicAssistantDialog
import com.rr.proeq.ui.components.AiPresetDialog
import com.rr.proeq.ui.components.AppUpdateDialog
import com.rr.proeq.ui.components.PresetManagerSheet
import com.rr.proeq.ui.components.ProActivationDialog
import com.rr.proeq.ui.components.SavePresetDialog
import com.rr.proeq.ui.components.SkinSelectorDialog
import com.rr.proeq.ui.screens.DynamicsScreen
import com.rr.proeq.ui.screens.EqScreen
import com.rr.proeq.ui.screens.Rotation360Screen
import com.rr.proeq.ui.screens.SamplePadScreen
import com.rr.proeq.ui.theme.LocalRrPalette
import com.rr.proeq.ui.theme.RrProEqTheme
import com.rr.proeq.ui.theme.TabularNumStyle
import com.rr.proeq.ui.widget.RrProEqWidgetProvider
import com.rr.proeq.update.RemoteReleaseInfo
import com.rr.proeq.update.UpdateCheckResult
import com.rr.proeq.update.UpdateManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

private data class RrTubeReleaseInfo(val versionName: String, val apkUrl: String)

private fun fetchLatestRrTubeRelease(): RrTubeReleaseInfo? {
    val connection = URL("https://api.github.com/repos/Stev303/RrTube-Transpose/releases/latest")
        .openConnection() as HttpURLConnection
    return try {
        connection.requestMethod = "GET"
        connection.connectTimeout = 8_000
        connection.readTimeout = 8_000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("User-Agent", "RrProEQ-Android")
        if (connection.responseCode != HttpURLConnection.HTTP_OK) return null

        val release = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        val versionName = release.optString("tag_name").removePrefix("v").removePrefix("V")
        val assets = release.optJSONArray("assets") ?: return null
        val apkUrl = (0 until assets.length())
            .asSequence()
            .map { assets.optJSONObject(it) }
            .filterNotNull()
            .firstOrNull { it.optString("name") == "app-debug.apk" }
            ?.optString("browser_download_url")
            .orEmpty()
        if (versionName.isBlank() || !apkUrl.startsWith("https://github.com/Stev303/RrTube-Transpose/releases/download/")) {
            null
        } else {
            RrTubeReleaseInfo(versionName, apkUrl)
        }
    } catch (_: Exception) {
        null
    } finally {
        connection.disconnect()
    }
}

private fun isAtLeastRrTubeVersion(installedVersion: String?, minimumVersion: String): Boolean {
    fun parseVersion(value: String): List<Int>? {
        val parts = value.substringBefore('-').split('.')
        val numbers = parts.map { it.toIntOrNull() ?: return null }
        return numbers.takeIf { it.isNotEmpty() }
    }

    val installed = installedVersion?.let(::parseVersion) ?: return false
    val minimum = parseVersion(minimumVersion) ?: return false
    for (index in 0 until maxOf(installed.size, minimum.size)) {
        val installedPart = installed.getOrElse(index) { 0 }
        val minimumPart = minimum.getOrElse(index) { 0 }
        if (installedPart != minimumPart) return installedPart > minimumPart
    }
    return true
}

private object ProModulesServiceAdapter : ProModulesDspAdapter {
    override fun getBase31BandEqDb(): Map<Float, Float> {
        return AudioEngineService.getInstance()?.getBase31BandEqDb()
            ?: AudioEngineService.uiState.value.bands.associate { it.frequency to it.gainDb }
    }

    override fun onApplyProModules(offsetsDb: Map<Float, Float>, dynamicsHint: DynamicsHint) {
        AudioEngineService.getInstance()?.onApplyProModules(offsetsDb, dynamicsHint)
    }

    override fun onProModulesStateChanged(stateJson: String) {
        AudioEngineService.getInstance()?.onProModulesStateChanged(stateJson)
    }
}

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val serviceIntent = Intent(this, AudioEngineService::class.java)
        ContextCompat.startForegroundService(this, serviceIntent)

        setContent {
            RrProEqTheme {
                RrProEqApp()
            }
        }
    }
}

@Composable
fun RrProEqApp(viewModel: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val isWideLayout = LocalConfiguration.current.screenWidthDp >= 840
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.engineUiState.collectAsState()
    val customPresets by viewModel.customPresets.collectAsState()
    val proModulesState by viewModel.proModulesViewModel.state.collectAsState()

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showSaveDialog by remember { mutableStateOf(false) }
    var showAiDialog by remember { mutableStateOf(false) }
    var showAiMusicAssistant by remember { mutableStateOf(false) }
    var showPresetSheet by remember { mutableStateOf(false) }
    var showActivationModal by remember { mutableStateOf(false) }
    var showSkinDialog by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var proModulesRestored by remember { mutableStateOf(false) }
    var availableUpdate by remember { mutableStateOf<RemoteReleaseInfo?>(null) }
    var updateStatusBanner by remember { mutableStateOf<String?>(null) }
    val coroutineScope = rememberCoroutineScope()
    val palette = LocalRrPalette.current

    val isLockedByTrialExpiry = !state.trialState.hasFullAccess
    val isDspActive = state.isPoweredOn && !isLockedByTrialExpiry

    val openOrDownloadRrTubeTranspose: () -> Unit = {
        if (!state.trialState.isProUnlocked) {
            showActivationModal = true
        } else {
            coroutineScope.launch {
                val packageCandidates = if (BuildConfig.DEBUG) {
                    listOf("com.example.transpose.protest", "com.example.transpose")
                } else {
                    listOf("com.example.transpose")
                }
                val latestRelease = withContext(Dispatchers.IO) { fetchLatestRrTubeRelease() }
                val launchIntent = packageCandidates.firstNotNullOfOrNull { packageName ->
                    val installedVersion = runCatching {
                        context.packageManager.getPackageInfo(packageName, 0).versionName
                    }.getOrNull()
                    val isLaunchable = if (latestRelease != null) {
                        isAtLeastRrTubeVersion(installedVersion, latestRelease.versionName)
                    } else {
                        installedVersion != null
                    }
                    if (isLaunchable) context.packageManager.getLaunchIntentForPackage(packageName) else null
                }

                if (latestRelease == null) {
                    if (launchIntent != null) {
                        Toast.makeText(
                            context,
                            "Versi terbaru belum dapat diperiksa; membuka versi yang sudah terpasang.",
                            Toast.LENGTH_LONG
                        ).show()
                        runCatching { context.startActivity(launchIntent) }
                    } else {
                        Toast.makeText(
                            context,
                            "Versi RrTube terbaru tidak dapat diperiksa. Periksa koneksi internet lalu coba lagi.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    return@launch
                }

                if (launchIntent != null) {
                    runCatching { context.startActivity(launchIntent) }
                        .onFailure {
                            Toast.makeText(context, "RrTube & Transpose tidak dapat dibuka.", Toast.LENGTH_LONG).show()
                        }
                } else {
                    runCatching {
                        val request = DownloadManager.Request(Uri.parse(latestRelease.apkUrl))
                            .setTitle("RrTube & Transpose v${latestRelease.versionName}")
                            .setDescription("Mengunduh versi terbaru untuk dipasang di perangkat ini")
                            .setMimeType("application/vnd.android.package-archive")
                            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                            .setDestinationInExternalPublicDir(
                                Environment.DIRECTORY_DOWNLOADS,
                                "RrTube-Transpose-v${latestRelease.versionName}.apk"
                            )
                        val downloadId = (context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as DownloadManager)
                            .enqueue(request)
                        context.getSharedPreferences("rrtube_transpose_download", android.content.Context.MODE_PRIVATE)
                            .edit()
                            .putLong("download_id", downloadId)
                            .apply()
                        Toast.makeText(
                            context,
                            "Unduhan RrTube & Transpose v${latestRelease.versionName} dimulai. Lanjutkan pemasangan dari notifikasi.",
                            Toast.LENGTH_LONG
                        ).show()
                    }.onFailure {
                        Toast.makeText(
                            context,
                            "Unduhan tidak dapat dimulai. Coba lagi saat koneksi internet tersedia.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        when (val res = UpdateManager.checkForUpdate()) {
            is UpdateCheckResult.UpdateAvailable -> {
                val prefs = context.getSharedPreferences("rr_pro_eq_update_state", android.content.Context.MODE_PRIVATE)
                val dismissedVersionCode = prefs.getInt("dismissed_version_code", 0)
                if (res.release.versionCode > dismissedVersionCode) {
                    availableUpdate = res.release
                }
            }
            else -> Unit
        }
    }

    LaunchedEffect(Unit) {
        val prefs = context.getSharedPreferences("rr_pro_eq_pro_modules", android.content.Context.MODE_PRIVATE)
        prefs.getString("state_json", null)?.let { viewModel.proModulesViewModel.restoreJson(it) }
        viewModel.proModulesViewModel.syncWithAdapter(ProModulesServiceAdapter)
        proModulesRestored = true
    }

    LaunchedEffect(proModulesState, proModulesRestored) {
        if (proModulesRestored) {
            context.getSharedPreferences("rr_pro_eq_pro_modules", android.content.Context.MODE_PRIVATE)
                .edit()
                .putString("state_json", proModulesState.toJson())
                .apply()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshTrialStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results[Manifest.permission.RECORD_AUDIO] == true) {
            AudioEngineService.getInstance()?.restartVisualizer()
        }
    }

    LaunchedEffect(Unit) {
        val needed = mutableListOf<String>()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.RECORD_AUDIO)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            needed.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        if (needed.isNotEmpty()) {
            permissionLauncher.launch(needed.toTypedArray())
        }
    }

    Scaffold(
        containerColor = palette.chassis,
        modifier = Modifier.fillMaxSize(),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.panel)
                    .statusBarsPadding()
            ) {
                // Header Strip
                Box(modifier = Modifier.fillMaxWidth()) {
                    if (!palette.isLight) {
                        Image(
                            painter = painterResource(id = R.drawable.studio_rack_metal),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            alpha = 0.14f,
                            modifier = Modifier.matchParentSize()
                        )
                    }
                    Row(
                        modifier = Modifier
                            .widthIn(max = 1360.dp)
                            .fillMaxWidth()
                            .align(Alignment.Center)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            // Master Power Button (44dp touch target)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isDspActive) palette.accentPrimary.copy(alpha = 0.18f)
                                        else palette.card
                                    )
                                    .border(
                                        width = 1.5.dp,
                                        color = if (isDspActive) palette.accentPrimary else palette.border,
                                        shape = CircleShape
                                    )
                                    .clickable { viewModel.togglePower(!state.isPoweredOn) }
                            ) {
                                Icon(
                                    imageVector = Icons.Default.PowerSettingsNew,
                                    contentDescription = "Master Power DSP",
                                    tint = if (isDspActive) palette.accentPrimary else palette.textSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Image(
                                painter = painterResource(id = R.drawable.rr_logo_full),
                                contentDescription = "Rr Pro EQ Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .border(1.dp, palette.accentPrimary.copy(alpha = 0.4f), RoundedCornerShape(9.dp))
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Rr Pro EQ",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = palette.textPrimary,
                                    maxLines = 1
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    val badgeColor = when {
                                        state.trialState.isProUnlocked -> palette.accentTertiary
                                        state.trialState.isClockTampered || state.trialState.isTrialExpired -> palette.danger
                                        else -> palette.accentSecondary
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(badgeColor.copy(alpha = 0.16f))
                                            .border(0.8.dp, badgeColor.copy(alpha = 0.55f), RoundedCornerShape(5.dp))
                                            .clickable { showActivationModal = true }
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    ) {
                                        if (state.trialState.isProUnlocked) {
                                            Icon(
                                                imageVector = Icons.Default.Verified,
                                                contentDescription = null,
                                                tint = badgeColor,
                                                modifier = Modifier.size(10.dp)
                                            )
                                            Spacer(modifier = Modifier.width(3.dp))
                                        }
                                        Text(
                                            text = state.trialState.formatRemainingCompact(),
                                            style = TabularNumStyle,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = badgeColor,
                                            maxLines = 1
                                        )
                                    }
                                    if (state.isLegacyCompatMode) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(palette.accentPrimary.copy(alpha = 0.15f))
                                                .padding(horizontal = 4.dp, vertical = 1.dp)
                                        ) {
                                            Text(
                                                text = "7/8",
                                                fontSize = 9.5.sp,
                                                fontWeight = FontWeight.ExtraBold,
                                                color = palette.accentPrimary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Compact Right Actions: AI, Save, More Menu
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { showAiMusicAssistant = true },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "AI Music Assistant",
                                    tint = palette.accentPrimary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }

                            Box(contentAlignment = Alignment.Center) {
                                IconButton(
                                    onClick = { showSaveDialog = true },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Save,
                                        contentDescription = "Simpan Preset",
                                        tint = if (state.isPresetModified) palette.accentSecondary else palette.textPrimary,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                if (state.isPresetModified) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .align(Alignment.TopEnd)
                                            .offset(x = (-7).dp, y = 7.dp)
                                            .clip(CircleShape)
                                            .background(palette.accentSecondary)
                                    )
                                }
                            }

                            Box {
                                IconButton(
                                    onClick = { showOverflowMenu = true },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.MoreVert,
                                        contentDescription = "Menu Lainnya",
                                        tint = palette.textSecondary,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }

                                DropdownMenu(
                                    expanded = showOverflowMenu,
                                    onDismissRequest = { showOverflowMenu = false },
                                    modifier = Modifier
                                        .background(palette.panel)
                                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                                ) {
                                    DropdownMenuItem(
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Palette,
                                                contentDescription = null,
                                                tint = palette.accentSecondary
                                            )
                                        },
                                        text = {
                                            Text(
                                                "Tema & Skin",
                                                color = palette.textPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            showSkinDialog = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.SystemUpdate,
                                                contentDescription = null,
                                                tint = palette.accentPrimary
                                            )
                                        },
                                        text = {
                                            Text(
                                                "Cek Pembaruan",
                                                color = palette.textPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            updateStatusBanner = "Memeriksa pembaruan GitHub..."
                                            coroutineScope.launch {
                                                when (val res = UpdateManager.checkForUpdate()) {
                                                    is UpdateCheckResult.UpdateAvailable -> {
                                                        updateStatusBanner = null
                                                        availableUpdate = res.release
                                                    }
                                                    is UpdateCheckResult.UpToDate -> {
                                                        updateStatusBanner = "Sudah versi terbaru (v${BuildConfig.VERSION_NAME})"
                                                    }
                                                    is UpdateCheckResult.Error -> {
                                                        updateStatusBanner = res.message
                                                    }
                                                }
                                            }
                                        }
                                    )
                                    DropdownMenuItem(
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Verified,
                                                contentDescription = null,
                                                tint = palette.accentTertiary
                                            )
                                        },
                                        text = {
                                            Text(
                                                if (state.trialState.isProUnlocked) "Status Lisensi PRO" else "Aktivasi PRO Lifetime",
                                                color = palette.textPrimary,
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 13.sp
                                            )
                                        },
                                        onClick = {
                                            showOverflowMenu = false
                                            showActivationModal = true
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Preset Selector Bar (44dp full touch target)
                Row(
                    modifier = Modifier
                        .widthIn(max = 1360.dp)
                        .fillMaxWidth()
                        .align(Alignment.CenterHorizontally)
                        .padding(horizontal = 10.dp)
                        .padding(bottom = 8.dp)
                        .height(42.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.card)
                        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                        .clickable { showPresetSheet = true }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.FolderOpen,
                            contentDescription = null,
                            tint = palette.accentPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = state.activePresetName,
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (state.isPresetModified) {
                            Spacer(modifier = Modifier.width(5.dp))
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(palette.accentSecondary)
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "PRESETS",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.accentPrimary,
                            letterSpacing = 0.5.sp
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            tint = palette.accentPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                // Bypass Alert Banner (only shown when DSP is OFF)
                if (!state.isPoweredOn && !isLockedByTrialExpiry) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.accentSecondary.copy(alpha = 0.16f))
                            .clickable { viewModel.togglePower(true) }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "DSP sedang BYPASS — ketuk untuk mengaktifkan",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = palette.accentSecondary
                        )
                        Text(
                            text = "NYALAKAN",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.accentSecondary
                        )
                    }
                }

                // Update Status Banner
                updateStatusBanner?.let { msg ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(palette.accentPrimary.copy(alpha = 0.12f))
                            .clickable { updateStatusBanner = null }
                            .padding(horizontal = 12.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = msg,
                            fontSize = 10.5.sp,
                            color = palette.accentPrimary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "OK",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = palette.textPrimary
                        )
                    }
                }

                HorizontalDivider(color = palette.border, thickness = 1.dp)
            }
        },
        bottomBar = {
            if (!isWideLayout) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(palette.panel)
                        .navigationBarsPadding()
                ) {
                HorizontalDivider(color = palette.border, thickness = 1.dp)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(66.dp)
                    .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StudioNavItem(
                        title = "PRO EQ",
                        icon = Icons.Default.GraphicEq,
                        selected = selectedTab == 0,
                        accent = palette.accentPrimary,
                        onClick = { selectedTab = 0 },
                        modifier = Modifier.width(72.dp)
                    )
                    StudioNavItem(
                        title = "DYNAMICS",
                        icon = Icons.Default.Tune,
                        selected = selectedTab == 1,
                        accent = palette.accentSecondary,
                        onClick = { selectedTab = 1 },
                        modifier = Modifier.width(72.dp)
                    )
                    StudioNavItem(
                        title = "360° AUDIO",
                        icon = Icons.Default.Sync,
                        selected = selectedTab == 2,
                        accent = palette.accentSpatial,
                        showActiveDot = state.rotation360.enabled,
                        onClick = { selectedTab = 2 },
                        modifier = Modifier.width(72.dp)
                    )
                    StudioNavItem(
                        title = "PRO DSP",
                        icon = Icons.Default.AutoAwesome,
                        selected = selectedTab == 3,
                        accent = palette.accentSecondary,
                        showActiveDot = proModulesStateHasEnabledModules(proModulesState),
                        onClick = { selectedTab = 3 },
                        modifier = Modifier.width(72.dp)
                    )
                    StudioNavItem(
                        title = "SAMPLE PAD",
                        icon = Icons.Default.GridView,
                        selected = selectedTab == 4,
                        accent = palette.accentTertiary,
                        onClick = { selectedTab = 4 },
                        modifier = Modifier.width(72.dp)
                    )
                    StudioNavItem(
                        title = "RRTUBE",
                        icon = Icons.Default.MusicNote,
                        selected = false,
                        accent = palette.accentPrimary,
                        onClick = openOrDownloadRrTubeTranspose,
                        modifier = Modifier.width(72.dp)
                    )
                }
            }
        }
        }
    ) { innerPadding ->
        val screenContent: @Composable () -> Unit = {
            AnimatedContent(
                targetState = selectedTab,
                transitionSpec = {
                    fadeIn(animationSpec = tween(170)) togetherWith fadeOut(animationSpec = tween(110))
                },
                label = "studioTabTransition"
            ) { tab ->
                when (tab) {
                    0 -> EqScreen(
                        bands = state.bands,
                        spectrumMagnitudes = state.spectrumMagnitudes,
                        outputLevel = state.outputLevel,
                        isPoweredOn = isDspActive,
                        onUpdateBand = { viewModel.updateBand(it) },
                        onResetFlat = { viewModel.resetFlat() }
                    )
                    1 -> DynamicsScreen(
                        compressor = state.compressor,
                        knobs = state.knobs,
                        gainReductionDb = state.estimatedGainReductionDb,
                        isPoweredOn = isDspActive,
                        onUpdateCompressor = { viewModel.updateCompressor(it) },
                        onUpdateKnobs = { viewModel.updateKnobs(it) }
                    )
                    2 -> Rotation360Screen(
                        rotation360 = state.rotation360,
                        currentAngleDeg = state.currentRotationAngleDeg,
                        currentPanBalance = state.currentPanBalance,
                        isPoweredOn = isDspActive,
                        onUpdateRotation360 = { viewModel.updateRotation360(it) }
                    )
                    3 -> ProModulesRackPanel(
                        viewModel = viewModel.proModulesViewModel,
                        adapter = ProModulesServiceAdapter,
                        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                    else -> SamplePadScreen(modifier = Modifier.fillMaxSize())
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(colors = listOf(palette.chassis, palette.recessed)))
                .padding(innerPadding)
                .prismaticMenuMotion(enabled = isDspActive, intensity = 0.16f)
        ) {
            if (isWideLayout) {
                Row(Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .width(98.dp)
                            .fillMaxHeight()
                            .background(palette.panel)
                            .padding(horizontal = 8.dp, vertical = 12.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        StudioNavItem("PRO EQ", Icons.Default.GraphicEq, selectedTab == 0, palette.accentPrimary,
                            onClick = { selectedTab = 0 }, modifier = Modifier.fillMaxWidth().height(64.dp))
                        StudioNavItem("DYNAMICS", Icons.Default.Tune, selectedTab == 1, palette.accentSecondary,
                            onClick = { selectedTab = 1 }, modifier = Modifier.fillMaxWidth().height(64.dp))
                        StudioNavItem("360° AUDIO", Icons.Default.Sync, selectedTab == 2, palette.accentSpatial,
                            showActiveDot = state.rotation360.enabled, onClick = { selectedTab = 2 },
                            modifier = Modifier.fillMaxWidth().height(64.dp))
                        StudioNavItem("PRO DSP", Icons.Default.AutoAwesome, selectedTab == 3, palette.accentSecondary,
                            showActiveDot = proModulesStateHasEnabledModules(proModulesState),
                            onClick = { selectedTab = 3 }, modifier = Modifier.fillMaxWidth().height(64.dp))
                        StudioNavItem("SAMPLE PAD", Icons.Default.GridView, selectedTab == 4, palette.accentTertiary,
                            onClick = { selectedTab = 4 }, modifier = Modifier.fillMaxWidth().height(64.dp))
                        StudioNavItem("RRTUBE", Icons.Default.MusicNote, false, palette.accentPrimary,
                            onClick = openOrDownloadRrTubeTranspose, modifier = Modifier.fillMaxWidth().height(64.dp))
                    }
                    VerticalDivider(color = palette.border, modifier = Modifier.fillMaxHeight())
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(horizontal = 20.dp, vertical = 12.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(Modifier.widthIn(max = 1440.dp).fillMaxSize()) { screenContent() }
                    }
                }
            } else {
                Box(Modifier.fillMaxSize()) { screenContent() }
                }
            }
        }

    if (showSaveDialog) {
        SavePresetDialog(
            currentPresetId = state.activePresetId,
            currentPresetName = state.activePresetName,
            currentCategory = state.activePresetCategory,
            onDismiss = { showSaveDialog = false },
            onSaveAsNew = { name -> viewModel.saveAsNewPreset(name) },
            onOverwriteExisting = { name -> viewModel.overwriteCurrentPreset(name) }
        )
    }

    if (showAiMusicAssistant) {
        AiMusicAssistantDialog(
            currentPreset = RrProEqPreset(
                id = state.activePresetId,
                name = state.activePresetName,
                category = state.activePresetCategory,
                bands = state.bands,
                compressor = state.compressor,
                knobs = state.knobs,
                rotation360 = state.rotation360,
                proModulesJson = proModulesState.toJson()
            ),
            liveSpectrum = state.spectrumMagnitudes,
            peakDbfs = state.peakDbfs,
            rmsDbfs = state.rmsDbfs,
            spectralCentroidHz = state.spectralCentroidHz,
            onDismiss = { showAiMusicAssistant = false },
            onPreview = { viewModel.previewAssistantPreset(it) },
            onApply = { viewModel.applyAssistantPreset(it) },
            onUndoAll = { viewModel.undoAssistantChanges() },
            onSaveAsPreset = { viewModel.saveAssistantPreset(it) },
            onOpenGeminiBridge = {
                showAiMusicAssistant = false
                showAiDialog = true
            },
            onPropose = { command, current, analysis ->
                viewModel.proposeMusicAssistant(command, current, analysis)
            }
        )
    }

    if (showAiDialog) {
        AiPresetDialog(
            onDismiss = { showAiDialog = false },
            onCopyPromptToClipboard = { prompt ->
                viewModel.copyToClipboard("Gemini Rr Pro EQ Prompt", prompt)
            },
            onReadClipboardText = { viewModel.readFromClipboard() },
            onApplyAndSavePreset = { preset, saveToDb ->
                viewModel.applyAndOptionallySaveAiPreset(preset, saveToDb)
            }
        )
    }

    if (showSkinDialog) {
        SkinSelectorDialog(
            onDismiss = { showSkinDialog = false },
            onSkinChanged = {
                RrProEqWidgetProvider.updateAllWidgets(context)
            }
        )
    }

    availableUpdate?.let { rel ->
        AppUpdateDialog(
            release = rel,
            onDismiss = {
                context.getSharedPreferences("rr_pro_eq_update_state", android.content.Context.MODE_PRIVATE)
                    .edit()
                    .putInt("dismissed_version_code", rel.versionCode)
                    .apply()
                availableUpdate = null
            }
        )
    }

    if (showPresetSheet) {
        PresetManagerSheet(
            factoryPresets = viewModel.factoryPresets,
            customPresets = customPresets,
            activePresetId = state.activePresetId,
            activePresetName = state.activePresetName,
            onDismiss = { showPresetSheet = false },
            onLoadPreset = { viewModel.loadPreset(it) },
            onDuplicatePreset = { viewModel.duplicatePreset(it) },
            onRenamePreset = { id, newName -> viewModel.renamePreset(id, newName) },
            onDeletePreset = { id -> viewModel.deletePreset(id) },
            onDeleteMultiplePresets = { ids -> viewModel.deleteMultiplePresets(ids) },
            onExportPresetJson = { preset -> viewModel.exportPresetJsonToClipboard(preset) },
            onImportPresetJson = { viewModel.importPresetJsonFromClipboard() }
        )
    }

    if (isLockedByTrialExpiry || showActivationModal) {
        ProActivationDialog(
            trialState = state.trialState,
            isMandatoryLock = isLockedByTrialExpiry,
            onDismiss = { showActivationModal = false },
            onCopyText = { label, text -> viewModel.copyToClipboard(label, text) },
            onSubmitActivationKey = { key -> viewModel.activateLicenseKey(key) },
            onReadClipboard = { viewModel.readFromClipboard() }
        )
    }
}

@Composable
private fun StudioNavItem(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showActiveDot: Boolean = false
) {
    val palette = LocalRrPalette.current

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) accent.copy(alpha = 0.16f) else Color.Transparent)
            .prismaticMenuMotion(enabled = selected, intensity = 0.52f)
            .border(
                width = 1.dp,
                color = if (selected) accent.copy(alpha = 0.55f) else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Box {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) accent else palette.textSecondary,
                modifier = Modifier.size(20.dp)
            )
            if (showActiveDot) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .align(Alignment.TopEnd)
                        .offset(x = 3.dp, y = (-2).dp)
                        .clip(CircleShape)
                        .background(palette.accentTertiary)
                )
            }
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = title,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.SemiBold,
            color = if (selected) accent else palette.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}


private fun proModulesStateHasEnabledModules(state: com.rr.proeq.modules.ProModulesState): Boolean =
    !state.bypassAll && (
        state.bassEnhancement.enabled ||
        state.analogWarmth.enabled ||
        state.harmonicGenerator.enabled ||
        state.punchControl.enabled ||
        state.deEsser.enabled ||
        (state.maskingConfig.enabled && state.appliedMaskingOffsetsDb.isNotEmpty())
    )
