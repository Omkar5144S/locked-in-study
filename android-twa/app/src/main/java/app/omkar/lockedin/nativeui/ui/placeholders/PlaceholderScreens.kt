package app.omkar.lockedin.nativeui.ui.placeholders
import app.omkar.lockedin.nativeui.ui.theme.Dimens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.omkar.lockedin.FocusAccessibilityService
import app.omkar.lockedin.FocusMonitorService
import app.omkar.lockedin.nativeui.ai.AiProvider
import app.omkar.lockedin.nativeui.data.AccountMigrationManager
import app.omkar.lockedin.nativeui.ui.profile.OnboardingAuthSheet
import app.omkar.lockedin.nativeui.ai.AiRestClient
import app.omkar.lockedin.nativeui.ai.ByokVault
import app.omkar.lockedin.nativeui.data.AcademicStreams
import app.omkar.lockedin.nativeui.data.EconomyAndPetStore
import app.omkar.lockedin.nativeui.data.EconomyState
import app.omkar.lockedin.nativeui.ui.home.FocusViewModel
import app.omkar.lockedin.nativeui.ui.home.StudyPetPreview
import app.omkar.lockedin.nativeui.ui.theme.AmberStreak
import app.omkar.lockedin.nativeui.ui.theme.CrimsonAlert
import app.omkar.lockedin.nativeui.ui.theme.EmeraldFocus
import app.omkar.lockedin.nativeui.ui.theme.IndigoBright
import app.omkar.lockedin.nativeui.ui.theme.IndigoDim
import app.omkar.lockedin.nativeui.ui.theme.IndigoPrimary
import app.omkar.lockedin.nativeui.ui.theme.LocalLockedInPalette
import app.omkar.lockedin.nativeui.ui.theme.ObsidianBg
import app.omkar.lockedin.nativeui.ui.theme.SlateBorder
import app.omkar.lockedin.nativeui.ui.theme.SlateElevated
import app.omkar.lockedin.nativeui.ui.theme.SlateSurface
import app.omkar.lockedin.nativeui.ui.theme.TextMuted
import app.omkar.lockedin.nativeui.ui.theme.TextPrimary
import app.omkar.lockedin.nativeui.ui.theme.TextSecondary
import app.omkar.lockedin.nativeui.ui.theme.tactileSheetEntrance
import kotlinx.coroutines.launch

private val POMODORO_PRESETS = listOf(15, 25, 45, 50, 60)
private val BREAK_PRESETS = listOf(5, 10, 15)
private val EXPERIMENTAL_GEMINI_MODELS = emptySet<String>()

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun NativeSettingsSheet(
    appVersion: String,
    updateStatus: String,
    updateProgress: Int?,
    availableApkUrl: String?,
    availableVersionLabel: String?,
    economyState: EconomyState = EconomyState(),
    strictModeEnabled: Boolean = false,
    onToggleStrictMode: (Boolean) -> Unit = {},
    floatingHudEnabled: Boolean = true,
    hasOverlayPermission: Boolean = false,
    onToggleFloatingHud: (Boolean) -> Unit = {},
    onOpenStore: () -> Unit = {},
    onOpenProfileSheet: () -> Unit = {},
    onProfileSaved: () -> Unit = {},
    onOpenSetupGuide: () -> Unit,
    onCheckUpdates: () -> Unit,
    onInstallAvailableUpdate: () -> Unit,
    onByokSaved: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val palette = LocalLockedInPalette.current
    val prefs = remember { context.getSharedPreferences(FocusViewModel.PREFS_NAME, Context.MODE_PRIVATE) }

    // 1. Stream & Daily Goal state (Identity & Drive Backup live in ProfileSheet)
    var dailyGoalHours by remember { mutableIntStateOf(prefs.getInt("daily_goal_hours", 4).coerceIn(1, 16)) }
    var selectedStreamId by remember { mutableStateOf(AcademicStreams.getSelectedStream(prefs).id) }

    // 3. Focus & Blocker state
    var defaultPomodoroMins by remember { mutableIntStateOf(prefs.getInt("default_pomodoro_mins", 25)) }
    var defaultBreakMins by remember { mutableIntStateOf(prefs.getInt("default_break_mins", 5)) }
    val hasUsagePerm = remember { FocusMonitorService.hasUsageStatsPermission(context) }
    val hasA11yPerm = remember { FocusAccessibilityService.isServiceEnabled(context) }

    // 4. BYOK Vault state
    val initialConfig = remember { ByokVault.getConfig(context) }
    var selectedProvider by remember { mutableStateOf(initialConfig.provider) }
    var apiKeyInput by remember { mutableStateOf(initialConfig.apiKey) }
    var modelInput by remember { mutableStateOf(initialConfig.model) }
    var baseUrlInput by remember { mutableStateOf(initialConfig.baseUrl) }
    var showApiKey by remember { mutableStateOf(false) }
    var showAdvancedModels by remember { mutableStateOf(initialConfig.model.trim() in EXPERIMENTAL_GEMINI_MODELS) }
    var isTestingKey by remember { mutableStateOf(false) }
    var keyTestStatus by remember { mutableStateOf<String?>(null) }
    var keyTestOk by remember { mutableStateOf<Boolean?>(null) }

    // 5. Backup dialog state
    var showImportDialog by remember { mutableStateOf(false) }
    var importJsonInput by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = palette.surface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .tactileSheetEntrance()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Dimens.space5, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )

            // 1. Academic Stream & Daily Goal (Identity & Drive Backup live in Profile Sheet)
            SettingsSectionCard(
                title = "Academic Stream & Daily Goal",
                subtitle = "Subjects & daily focus target (edit identity & backup in Profile)",
                icon = Icons.Rounded.Person
            ) {
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AcademicStreams.getAllStreams(prefs).forEach { stream ->
                        FilterPill(
                            label = stream.shortLabel,
                            selected = stream.id == selectedStreamId,
                            onClick = {
                                selectedStreamId = stream.id
                                prefs.edit().putString(AcademicStreams.KEY_ACADEMIC_STREAM, stream.id).apply()
                                onProfileSaved()
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Daily Focus Goal: ${dailyGoalHours}h",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(Dimens.space2)) {
                        OutlinedButton(
                            onClick = {
                                if (dailyGoalHours > 1) {
                                    dailyGoalHours--
                                    prefs.edit().putInt("daily_goal_hours", dailyGoalHours).apply()
                                    onProfileSaved()
                                }
                            },
                            shape = RoundedCornerShape(Dimens.radiusXs)
                        ) { Text("-") }
                        OutlinedButton(
                            onClick = {
                                if (dailyGoalHours < 16) {
                                    dailyGoalHours++
                                    prefs.edit().putInt("daily_goal_hours", dailyGoalHours).apply()
                                    onProfileSaved()
                                }
                            },
                            shape = RoundedCornerShape(Dimens.radiusXs)
                        ) { Text("+") }
                    }
                }

                OutlinedButton(
                    onClick = onOpenProfileSheet,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    Text("Edit Profile, Exam Target & Drive Backup")
                }
            }

            // 2. Appearance & Companion
            SettingsSectionCard(
                title = "Appearance & Companion",
                subtitle = "${economyState.activeTheme.displayName} • ${economyState.effectivePetName}",
                icon = Icons.Rounded.Palette
            ) {
                var petNameInput by remember(economyState.petCustomName, economyState.activePet) {
                    mutableStateOf(economyState.effectivePetName)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StudyPetPreview(
                        petId = economyState.activePet,
                        petMood = economyState.petMood,
                        petLevel = economyState.petLevel,
                        modifier = Modifier.size(52.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(economyState.effectivePetName, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Lv.${economyState.petLevel} • ${economyState.petEvolutionTier.title} (${economyState.petEvolutionTier.badgeLabel}) • ${economyState.petMood.label}",
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(Dimens.space2),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = petNameInput,
                        onValueChange = { if (it.length <= 24) petNameInput = it },
                        label = { Text("Companion Name") },
                        placeholder = { Text(economyState.activePet.displayName) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val (_, msg) = EconomyAndPetStore.renamePet(context, petNameInput)
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        },
                        shape = RoundedCornerShape(Dimens.radiusSm)
                    ) {
                        Text("Save", maxLines = 1)
                    }
                }
                Text("Unlocked Themes", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    economyState.unlockedThemes.forEach { themeId ->
                        FilterPill(
                            label = themeId.displayName,
                            selected = themeId == economyState.activeTheme,
                            onClick = { EconomyAndPetStore.purchaseOrSelectTheme(context, themeId) }
                        )
                    }
                }

                Text("Unlocked Companions", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    economyState.unlockedPets.forEach { petId ->
                        FilterPill(
                            label = petId.displayName,
                            selected = petId == economyState.activePet,
                            onClick = { EconomyAndPetStore.purchaseOrSelectPet(context, petId) }
                        )
                    }
                }

                OutlinedButton(
                    onClick = onOpenStore,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    Icon(Icons.Rounded.Storefront, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Study Store (${economyState.coins} 🪙)")
                }
            }

            // 3. Focus & Blocker Preferences
            SettingsSectionCard(
                title = "Focus & Blocker Preferences",
                subtitle = "Timer defaults, strict mode & system permissions",
                icon = Icons.Rounded.Shield
            ) {
                Text("Default Focus Duration", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    POMODORO_PRESETS.forEach { mins ->
                        FilterPill(
                            label = "${mins}m",
                            selected = defaultPomodoroMins == mins,
                            onClick = {
                                defaultPomodoroMins = mins
                                prefs.edit().putInt("default_pomodoro_mins", mins).apply()
                            }
                        )
                    }
                }

                Text("Break Duration", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BREAK_PRESETS.forEach { mins ->
                        FilterPill(
                            label = "${mins}m",
                            selected = defaultBreakMins == mins,
                            onClick = {
                                defaultBreakMins = mins
                                prefs.edit().putInt("default_break_mins", mins).apply()
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Strict Mode Hard-Lock", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text("Blocks Shorts/Reels & non-study apps", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                    }
                    Switch(
                        checked = strictModeEnabled,
                        onCheckedChange = onToggleStrictMode,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBg,
                            checkedTrackColor = EmeraldFocus
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Floating HUD Bubble", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(
                            if (hasOverlayPermission) "Radial timer orb while watching lectures" else "Tap to grant Display Over Other Apps",
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = floatingHudEnabled && hasOverlayPermission,
                        onCheckedChange = { enabled ->
                            if (!hasOverlayPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                            Uri.parse("package:${context.packageName}")
                                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            } else {
                                onToggleFloatingHud(enabled)
                            }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = ObsidianBg,
                            checkedTrackColor = EmeraldFocus
                        )
                    )
                }

                PermissionStatusRow(
                    label = "Usage Access",
                    granted = hasUsagePerm,
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                )
                PermissionStatusRow(
                    label = "Accessibility Guard",
                    granted = hasA11yPerm,
                    onClick = {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                )
                OutlinedButton(
                    onClick = onOpenSetupGuide,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                ) {
                    Icon(Icons.Rounded.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Focus Guard Permissions Guide")
                }
            }

            // 4. AI Key / BYOK Encrypted Vault Card (2x2 Grid + Custom Endpoint + Strict Per-Provider Presets)
            SettingsSectionCard(
                title = "AI Key / BYOK",
                subtitle = if (initialConfig.isEncrypted) "AES-256 Encrypted Vault (On-Device)" else "Local Private Vault",
                icon = Icons.Rounded.Key
            ) {
                val mainProviders = listOf(
                    AiProvider.GEMINI,
                    AiProvider.OPENROUTER,
                    AiProvider.DEEPSEEK,
                    AiProvider.OPENAI
                )
                mainProviders.chunked(2).forEach { rowProviders ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.space2)
                    ) {
                        rowProviders.forEach { provider ->
                            ProviderChip(
                                provider = provider,
                                selected = provider == selectedProvider,
                                onClick = {
                                    selectedProvider = provider
                                    val cfg = ByokVault.getConfigForProvider(context, provider)
                                    apiKeyInput = cfg.apiKey
                                    modelInput = cfg.model
                                    baseUrlInput = cfg.baseUrl
                                    keyTestStatus = null
                                    keyTestOk = null
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                ProviderChip(
                    provider = AiProvider.CUSTOM,
                    selected = selectedProvider == AiProvider.CUSTOM,
                    onClick = {
                        selectedProvider = AiProvider.CUSTOM
                        val cfg = ByokVault.getConfigForProvider(context, AiProvider.CUSTOM)
                        apiKeyInput = cfg.apiKey
                        modelInput = cfg.model
                        baseUrlInput = cfg.baseUrl
                        keyTestStatus = null
                        keyTestOk = null
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                if (selectedProvider == AiProvider.CUSTOM) {
                    OutlinedTextField(
                        value = baseUrlInput,
                        onValueChange = {
                            baseUrlInput = it
                            keyTestStatus = null
                            keyTestOk = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Base URL (e.g. https://api.groq.com/openai/v1)") },
                        colors = settingsFieldColors(palette.primaryBright, palette.border),
                        shape = RoundedCornerShape(Dimens.radiusSm)
                    )
                }

                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = {
                        apiKeyInput = it
                        keyTestStatus = null
                        keyTestOk = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("${selectedProvider.shortName} API Key") },
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showApiKey = !showApiKey }) {
                            Icon(
                                imageVector = if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showApiKey) "Hide API Key" else "Show API Key",
                                tint = TextSecondary
                            )
                        }
                    },
                    colors = settingsFieldColors(palette.primaryBright, palette.border),
                    shape = RoundedCornerShape(Dimens.radiusSm)
                )

                // Strict Per-Provider Model Presets ONLY (experimental models tucked behind toggle)
                val defaultModels = if (selectedProvider == AiProvider.GEMINI) {
                    selectedProvider.suggestedModels.filterNot { it in EXPERIMENTAL_GEMINI_MODELS }
                } else {
                    selectedProvider.suggestedModels
                }
                val experimentalModels = if (selectedProvider == AiProvider.GEMINI) {
                    selectedProvider.suggestedModels.filter { it in EXPERIMENTAL_GEMINI_MODELS }
                } else {
                    emptyList()
                }
                if (defaultModels.isNotEmpty()) {
                    @OptIn(ExperimentalLayoutApi::class)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        defaultModels.forEach { preset ->
                            FilterPill(
                                label = preset,
                                selected = modelInput.trim() == preset,
                                onClick = { modelInput = preset }
                            )
                        }
                    }
                }

                TextButton(
                    onClick = { showAdvancedModels = !showAdvancedModels },
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = if (showAdvancedModels) "▾ Hide Advanced / Custom Model IDs" else "▸ Advanced / Custom Model IDs",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.primaryBright
                    )
                }

                if (showAdvancedModels) {
                    if (experimentalModels.isNotEmpty()) {
                        @OptIn(ExperimentalLayoutApi::class)
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            experimentalModels.forEach { preset ->
                                FilterPill(
                                    label = preset,
                                    selected = modelInput.trim() == preset,
                                    onClick = { modelInput = preset }
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = modelInput,
                        onValueChange = { modelInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        label = { Text("Custom Model ID") },
                        colors = settingsFieldColors(palette.primaryBright, palette.border),
                        shape = RoundedCornerShape(Dimens.radiusSm)
                    )
                }

                if (!keyTestStatus.isNullOrBlank()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(if (keyTestOk == true) EmeraldFocus else CrimsonAlert)
                        )
                        Text(
                            text = keyTestStatus!!,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (keyTestOk == true) EmeraldFocus else CrimsonAlert
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            ByokVault.saveConfig(context, selectedProvider, apiKeyInput, modelInput, baseUrlInput)
                            keyTestOk = true
                            keyTestStatus = "Saved to encrypted vault"
                            onByokSaved()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(Dimens.radiusSm),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                    ) {
                        Text("Save Key", maxLines = 1, softWrap = false)
                    }

                    OutlinedButton(
                        onClick = {
                            if (isTestingKey) return@OutlinedButton
                            isTestingKey = true
                            keyTestStatus = "Testing connection…"
                            keyTestOk = null
                            ByokVault.saveConfig(context, selectedProvider, apiKeyInput, modelInput, baseUrlInput)
                            onByokSaved()
                            scope.launch {
                                val res = AiRestClient.testKey(selectedProvider, apiKeyInput, modelInput, baseUrlInput)
                                isTestingKey = false
                                if (res.ok) {
                                    keyTestOk = true
                                    keyTestStatus = "● Connected"
                                } else {
                                    keyTestOk = false
                                    keyTestStatus = res.errorMessage
                                }
                            }
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(Dimens.radiusSm)
                    ) {
                        if (isTestingKey) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = palette.primaryBright
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                        }
                        Text("Test Key", maxLines = 1, softWrap = false)
                    }
                }
            }

            // 5. Backup & Data
            SettingsSectionCard(
                title = "Backup & Data",
                subtitle = "Export or restore coins, pets, themes & profile as JSON",
                icon = Icons.Rounded.Backup
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            val json = EconomyAndPetStore.exportBackupJson(context)
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("LOCKED-IN Backup JSON", json))
                            Toast.makeText(context, "Backup JSON copied to clipboard", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(Dimens.radiusSm),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                    ) {
                        Icon(Icons.Rounded.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Export JSON", maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = { showImportDialog = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(Dimens.radiusSm)
                    ) {
                        Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Import JSON", maxLines = 1, softWrap = false)
                    }
                }
            }

            HorizontalDivider(color = palette.border)

            // 6. App Updates
            SettingsSectionCard(
                title = "App Updates (v$appVersion)",
                subtitle = "Direct in-app GitHub release updater",
                icon = Icons.Rounded.SystemUpdate
            ) {
                if (updateStatus.isNotBlank()) {
                    Text(
                        text = updateStatus,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary
                    )
                }

                if (updateProgress != null) {
                    LinearProgressIndicator(
                        progress = { (updateProgress.coerceIn(0, 100)) / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(50)),
                        color = EmeraldFocus,
                        trackColor = palette.surface
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onCheckUpdates,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(Dimens.radiusSm),
                        colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                    ) {
                        Text("Check Updates")
                    }
                    if (!availableApkUrl.isNullOrBlank()) {
                        Button(
                            onClick = onInstallAvailableUpdate,
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(Dimens.radiusSm),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldFocus)
                        ) {
                            Text("Install ${availableVersionLabel ?: "APK"}", color = ObsidianBg)
                        }
                    }
                }

                // R2 Step 1c: long-press version toggles the ink-latency debug overlay.
                val latencyPrefs = remember {
                    context.getSharedPreferences("lockedin_latency_debug", Context.MODE_PRIVATE)
                }
                Text(
                    text = "v$appVersion • long-press: ink latency debug",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted,
                    modifier = Modifier.combinedClickable(
                        onClick = {},
                        onLongClick = {
                            val next = !latencyPrefs.getBoolean("enabled", false)
                            latencyPrefs.edit().putBoolean("enabled", next).apply()
                            Toast.makeText(
                                context,
                                if (next) "Ink latency overlay ON" else "Ink latency overlay OFF",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = palette.surface,
            titleContentColor = TextPrimary,
            textContentColor = TextSecondary,
            title = { Text("Import Backup JSON", fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = importJsonInput,
                    onValueChange = { importJsonInput = it },
                    label = { Text("Paste exported JSON here") },
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val (ok, msg) = EconomyAndPetStore.importBackupJson(context, importJsonInput)
                        Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                        if (ok) {
                            onProfileSaved()
                            showImportDialog = false
                            importJsonInput = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary)
                ) {
                    Text("Restore")
                }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    val palette = LocalLockedInPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(palette.elevated)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusMd))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextMuted
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.primaryBright,
                modifier = Modifier.size(20.dp)
            )
        }
        content()
    }
}

@Composable
private fun ProviderChip(
    provider: AiProvider,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalLockedInPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(if (selected) palette.primaryDim.copy(alpha = 0.7f) else palette.surface)
            .border(
                1.dp,
                if (selected) palette.primaryBright else palette.border,
                RoundedCornerShape(Dimens.radiusSm)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = provider.displayName,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) TextPrimary else TextSecondary,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun FilterPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(Dimens.radiusXs))
            .background(if (selected) palette.primary.copy(alpha = 0.25f) else palette.surface)
            .border(
                1.dp,
                if (selected) palette.primaryBright else palette.border,
                RoundedCornerShape(Dimens.radiusXs)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) palette.primaryBright else TextSecondary,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun PermissionStatusRow(
    label: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalLockedInPalette.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusSm))
            .background(palette.surface)
            .border(1.dp, palette.border, RoundedCornerShape(Dimens.radiusSm))
            .clickable(onClick = onClick)
            .padding(horizontal = Dimens.space3, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
        Text(
            text = if (granted) "● Granted" else "● Needs Setup",
            style = MaterialTheme.typography.labelSmall,
            color = if (granted) EmeraldFocus else AmberStreak,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun settingsFieldColors(
    focusedBorder: androidx.compose.ui.graphics.Color,
    unfocusedBorder: androidx.compose.ui.graphics.Color
) = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = focusedBorder,
    unfocusedBorderColor = unfocusedBorder,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary
)
