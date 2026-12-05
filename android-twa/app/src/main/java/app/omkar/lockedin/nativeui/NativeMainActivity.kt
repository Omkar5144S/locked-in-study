package app.omkar.lockedin.nativeui

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Display
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import app.omkar.lockedin.AppPickerActivity
import app.omkar.lockedin.MainActivity
import app.omkar.lockedin.OnboardingActivity
import app.omkar.lockedin.StreamingApkUpdater
import app.omkar.lockedin.nativeui.ui.calendar.CalendarScreen
import app.omkar.lockedin.nativeui.ui.calendar.CalendarViewModel
import app.omkar.lockedin.nativeui.ui.home.ArlunaCanvasPet
import app.omkar.lockedin.nativeui.ui.home.FocusHomeScreen
import app.omkar.lockedin.nativeui.ui.home.FocusViewModel
import app.omkar.lockedin.nativeui.ui.navigation.LockedInDestination
import app.omkar.lockedin.nativeui.ui.navigation.LockedInNavBar
import app.omkar.lockedin.nativeui.ui.navigation.LockedInTopBar
import app.omkar.lockedin.nativeui.ui.placeholders.NativeSettingsSheet
import app.omkar.lockedin.nativeui.ui.placeholders.RoomsPlaceholderScreen
import app.omkar.lockedin.nativeui.ui.usage.UsageScreen
import app.omkar.lockedin.nativeui.ui.usage.UsageViewModel
import app.omkar.lockedin.nativeui.ui.theme.LockedInTheme
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
import app.omkar.lockedin.nativeui.ui.theme.SlateSurface
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary

class NativeMainActivity : ComponentActivity() {

    private val focusViewModel: FocusViewModel by viewModels()
    private val usageViewModel: UsageViewModel by viewModels()
    private val calendarViewModel: CalendarViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestHighestRefreshRate()

        val prefs = getSharedPreferences(FocusViewModel.PREFS_NAME, Context.MODE_PRIVATE)

        setContent {
            LockedInTheme {
                val uiState by focusViewModel.uiState.collectAsStateWithLifecycle()
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                var showSettings by remember { mutableStateOf(false) }
                var showProfileDialog by remember { mutableStateOf(false) }
                var initialsDraft by remember { mutableStateOf(uiState.studentInitials) }

                var useLegacyWebView by remember {
                    mutableStateOf(prefs.getBoolean(FocusViewModel.KEY_USE_LEGACY_WEBVIEW, false))
                }
                var updateStatus by remember { mutableStateOf("") }
                var updateProgress by remember { mutableStateOf<Int?>(null) }
                var availableApkUrl by remember { mutableStateOf<String?>(null) }
                var availableVersionLabel by remember { mutableStateOf<String?>(null) }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(ObsidianBg)
                ) {
                    Scaffold(
                        containerColor = Color.Transparent,
                        topBar = {
                            LockedInTopBar(
                                initials = uiState.studentInitials,
                                streakDays = uiState.streakDays,
                                onAvatarClick = {
                                    initialsDraft = uiState.studentInitials
                                    showProfileDialog = true
                                },
                                onSettingsClick = { showSettings = true }
                            )
                        },
                        bottomBar = {
                            LockedInNavBar(
                                currentRoute = currentRoute,
                                onNavigate = { dest ->
                                    navController.navigate(dest.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                        }
                    ) { innerPadding ->
                        NavHost(
                            navController = navController,
                            startDestination = LockedInDestination.Focus.route,
                            modifier = Modifier.padding(innerPadding)
                        ) {
                            composable(LockedInDestination.Focus.route) {
                                FocusHomeScreen(
                                    uiState = uiState,
                                    onSelectMode = focusViewModel::selectMode,
                                    onAdjustCustomMinutes = focusViewModel::adjustCustomMinutes,
                                    onSubjectChange = focusViewModel::updateSubjectTag,
                                    onStartOrResume = focusViewModel::startOrResume,
                                    onPause = focusViewModel::pause,
                                    onReset = focusViewModel::reset,
                                    onToggleStrictMode = { enabled ->
                                        val ok = focusViewModel.setStrictMode(enabled)
                                        if (!ok && enabled) {
                                            Toast.makeText(
                                                this@NativeMainActivity,
                                                "Enable LOCKED-IN Accessibility Guard for Strict Focus Mode.",
                                                Toast.LENGTH_LONG
                                            ).show()
                                            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                                        }
                                    }
                                )
                            }
                            composable(LockedInDestination.Usage.route) {
                                val usageState by usageViewModel.uiState.collectAsStateWithLifecycle()
                                UsageScreen(
                                    uiState = usageState,
                                    onRefresh = usageViewModel::refresh,
                                    onSearchQueryChange = usageViewModel::updateSearchQuery,
                                    onToggleAppBlocked = usageViewModel::toggleAppBlocked,
                                    onSetAppDailyLimit = usageViewModel::setAppDailyLimit,
                                    onToggleStrictMode = { enabled ->
                                        val ok = usageViewModel.setStrictFocusMode(enabled)
                                        focusViewModel.refreshFromPrefs()
                                        if (!ok && enabled) {
                                            Toast.makeText(
                                                this@NativeMainActivity,
                                                "Enable LOCKED-IN Accessibility Guard for Strict Focus Mode.",
                                                Toast.LENGTH_LONG
                                            ).show()
                                            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                                        }
                                    },
                                    onOpenAppPicker = {
                                        startActivity(Intent(this@NativeMainActivity, AppPickerActivity::class.java))
                                    }
                                )
                            }
                            composable(LockedInDestination.Rooms.route) {
                                RoomsPlaceholderScreen(
                                    onOpenLegacyWebRooms = { openLegacyWebView() }
                                )
                            }
                            composable(LockedInDestination.Calendar.route) {
                                val calendarState by calendarViewModel.uiState.collectAsStateWithLifecycle()
                                CalendarScreen(
                                    uiState = calendarState,
                                    onRefresh = calendarViewModel::refresh,
                                    onSelectDate = calendarViewModel::selectDate,
                                    onSetViewMode = calendarViewModel::setViewMode,
                                    onShiftMonth = calendarViewModel::shiftMonth,
                                    onLogManualSession = { dateKey, mins, subject ->
                                        calendarViewModel.logManualSession(dateKey, mins, subject)
                                        focusViewModel.refreshFromPrefs()
                                    }
                                )
                            }
                        }
                    }

                    // 120Hz Physics-Enabled Swept-Flame Arluna Mascot
                    ArlunaCanvasPet(isFocusing = uiState.isRunning)

                    if (showSettings) {
                        NativeSettingsSheet(
                            appVersion = StreamingApkUpdater.getInstalledVersionName(this@NativeMainActivity),
                            useLegacyWebView = useLegacyWebView,
                            updateStatus = updateStatus,
                            updateProgress = updateProgress,
                            availableApkUrl = availableApkUrl,
                            availableVersionLabel = availableVersionLabel,
                            onToggleLegacyWebView = { enabled ->
                                useLegacyWebView = enabled
                                prefs.edit().putBoolean(FocusViewModel.KEY_USE_LEGACY_WEBVIEW, enabled).apply()
                            },
                            onOpenLegacyWebViewNow = {
                                showSettings = false
                                openLegacyWebView()
                            },
                            onOpenSetupGuide = {
                                showSettings = false
                                startActivity(Intent(this@NativeMainActivity, OnboardingActivity::class.java))
                            },
                            onCheckUpdates = {
                                updateStatus = "Checking GitHub releases…"
                                updateProgress = null
                                StreamingApkUpdater.checkLatestRelease(
                                    this@NativeMainActivity,
                                    object : StreamingApkUpdater.ReleaseCheckCallback {
                                        override fun onResult(info: StreamingApkUpdater.ReleaseInfo) {
                                            runOnUiThread {
                                                if (StreamingApkUpdater.isNewerVersion(info.version, info.installedVersion)
                                                    && info.apkUrl.isNotBlank()
                                                ) {
                                                    availableApkUrl = info.apkUrl
                                                    availableVersionLabel = "v${info.version}"
                                                    updateStatus = "Update available: v${info.version}"
                                                } else {
                                                    availableApkUrl = null
                                                    availableVersionLabel = null
                                                    updateStatus = "You're on the latest version (v${info.installedVersion})."
                                                }
                                            }
                                        }

                                        override fun onError(message: String) {
                                            runOnUiThread {
                                                updateStatus = message
                                            }
                                        }
                                    }
                                )
                            },
                            onInstallAvailableUpdate = {
                                val url = availableApkUrl ?: return@NativeSettingsSheet
                                updateStatus = "Downloading update… 0%"
                                updateProgress = 0
                                StreamingApkUpdater.downloadAndInstall(
                                    this@NativeMainActivity,
                                    url,
                                    object : StreamingApkUpdater.DownloadCallback {
                                        override fun onProgress(percent: Int, status: String) {
                                            runOnUiThread {
                                                if (percent >= 0) {
                                                    updateProgress = percent
                                                    updateStatus = if (status == "completed") {
                                                        "Download complete. Launching installer…"
                                                    } else {
                                                        "Downloading update… $percent%"
                                                    }
                                                }
                                            }
                                        }

                                        override fun onError(message: String) {
                                            runOnUiThread {
                                                updateProgress = null
                                                updateStatus = message
                                            }
                                        }
                                    }
                                )
                            },
                            onDismiss = { showSettings = false }
                        )
                    }

                    if (showProfileDialog) {
                        StudentProfilePlaceholderDialog(
                            initials = initialsDraft,
                            onInitialsChange = { initialsDraft = it.take(2).uppercase() },
                            onSave = {
                                val cleaned = initialsDraft.ifBlank { "OM" }.take(2).uppercase()
                                prefs.edit().putString(FocusViewModel.KEY_STUDENT_INITIALS, cleaned).apply()
                                showProfileDialog = false
                                recreate()
                            },
                            onDismiss = { showProfileDialog = false }
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        focusViewModel.refreshFromPrefs()
        usageViewModel.refresh()
        calendarViewModel.refresh()
    }

    private fun openLegacyWebView() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(intent)
    }

    private fun requestHighestRefreshRate() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val display: Display? = display
                val modes = display?.supportedModes
                if (!modes.isNullOrEmpty()) {
                    val best = modes.maxByOrNull { it.refreshRate }
                    if (best != null) {
                        val lp: WindowManager.LayoutParams = window.attributes
                        lp.preferredDisplayModeId = best.modeId
                        window.attributes = lp
                    }
                }
            } catch (_: Exception) {
            }
        }
    }
}

@Composable
private fun StudentProfilePlaceholderDialog(
    initials: String,
    onInitialsChange: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateSurface,
        titleContentColor = TextPrimary,
        textContentColor = TextPrimary,
        title = { Text("Student Profile") },
        text = {
            Column {
                Text("Customize your avatar initials (full Student Profile card arrives in Milestone 3).")
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = initials,
                    onValueChange = onInitialsChange,
                    label = { Text("Initials (2 letters)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onSave) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
