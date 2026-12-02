package com.vita.healthtracker.ui.screens.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Policy
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.vita.healthtracker.BuildConfig
import com.vita.healthtracker.R
import com.vita.healthtracker.data.ai.AiApiPreset
import com.vita.healthtracker.data.ai.AiApiPresets
import com.vita.healthtracker.data.ai.DirectApiInsightProvider
import com.vita.healthtracker.data.healthconnect.HealthConnectManager
import com.vita.healthtracker.data.prefs.SettingsPreferences
import com.vita.healthtracker.data.prefs.ThemeMode
import com.vita.healthtracker.data.prefs.UnitSystem
import com.vita.healthtracker.domain.HomeMetric
import com.vita.healthtracker.ui.navigation.ROUTE_HELP
import com.vita.healthtracker.ui.navigation.ROUTE_PRIVACY_LEGAL
import com.vita.healthtracker.ui.theme.VitaColors
import com.vita.healthtracker.ui.theme.VitaGradients
import com.vita.healthtracker.ui.vitaViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class SettingsCategory(@StringRes val titleRes: Int) {
    DATA_SOURCES(R.string.settings_menu_data_sources_title),
    AI(R.string.settings_ai_title),
    GENERAL(R.string.settings_general_title),
    GOALS_AND_HOME(R.string.settings_menu_goals_home_title),
    REMINDERS(R.string.settings_reminder_title),
    FEATURES_PRIVACY(R.string.settings_features_privacy_title),
    BACKUP_AND_DATA(R.string.settings_menu_backup_reset_title),
    ABOUT_UPDATE(R.string.settings_menu_about_update_title),
}

private enum class GoalEditTarget {
    STEPS,
    ACTIVE_CALORIES,
    EXERCISE_MINUTES,
    STRIDE_LENGTH,
}

private fun initialCategoryFor(section: String?): SettingsCategory? = when (section) {
    "ai" -> SettingsCategory.AI
    "goals" -> SettingsCategory.GOALS_AND_HOME
    else -> null
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalLayoutApi::class,
)
@Composable
fun SettingsScreen(
    navController: NavController,
    initialSection: String? = null,
) {
    val vm = vitaViewModel<SettingsViewModel>()
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbar = remember { SnackbarHostState() }

    var activeCategory by rememberSaveable(initialSection) {
        mutableStateOf(initialCategoryFor(initialSection))
    }
    var showTimePickerDialog by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<GoalEditTarget?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var pendingExportPassphrase by remember { mutableStateOf<String?>(null) }
    var showClearAllDialog by remember { mutableStateOf(false) }

    val deepLinked = initialSection != null
    BackHandler(enabled = activeCategory != null && !deepLinked) {
        activeCategory = null
    }

    // Refresh Health Connect & Phone Step Sensor status whenever returning from system settings.
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                vm.refreshStatus()
                vm.refreshPhoneDataSource()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = vm.healthConnect.permissionContract()
    ) { granted ->
        val required = vm.healthConnect.requiredReadPermissions(includeMenstruation = state.cycleTrackingEnabled)
        vm.reportPermissionResult(
            grantedAll = granted.containsAll(required),
            grantedAny = granted.any { it in required },
        )
    }

    val activityRecPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            vm.startPhoneStepSensor()
        } else {
            vm.showResMessage(R.string.settings_phone_sensor_perm_denied)
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val passphrase = pendingExportPassphrase
        pendingExportPassphrase = null
        uri?.let { vm.exportTo(it, passphrase) }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(vm::onImportUriSelected) }

    val locationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) vm.setWeatherAutoEnabled(true)
        else vm.showResMessage(R.string.settings_weather_perm_denied)
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) vm.setReminderEnabled(true)
        else vm.showResMessage(R.string.settings_reminder_perm_denied)
    }

    LaunchedEffect(state.message) {
        val msg = state.message ?: return@LaunchedEffect
        val resolved = when (msg) {
            is SettingsMessage.Res -> {
                if (msg.args.isEmpty()) context.getString(msg.resId)
                else context.getString(msg.resId, *msg.args.toTypedArray())
            }
            is SettingsMessage.Raw -> msg.text
        }
        vm.clearMessage()
        snackbar.showSnackbar(resolved)
    }

    val currentCategory = activeCategory
    val topBarTitle = stringResource(currentCategory?.titleRes ?: R.string.nav_settings)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = topBarTitle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (currentCategory != null && !deepLinked) {
                                activeCategory = null
                            } else {
                                navController.popBackStack()
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.settings_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        snackbarHost = {
            SnackbarHost(hostState = snackbar) { data -> Snackbar(snackbarData = data) }
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        val categoryScroll = rememberScrollState()
        LaunchedEffect(currentCategory) {
            categoryScroll.scrollTo(0)
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(categoryScroll)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (currentCategory) {
                null -> SettingsHubContent(
                    state = state,
                    onSelectCategory = { activeCategory = it },
                    onOpenAccounts = { navController.navigate("account_auth") { launchSingleTop = true } },
                    onOpenHelp = { navController.navigate(ROUTE_HELP) { launchSingleTop = true } },
                    onOpenPrivacyLegal = { navController.navigate(ROUTE_PRIVACY_LEGAL) { launchSingleTop = true } },
                )

                SettingsCategory.DATA_SOURCES -> DataSourcesSection(
                    state = state,
                    vm = vm,
                    onLaunchHcPermissions = {
                        val perms = vm.healthConnect.allPermissions(includeMenstruation = state.cycleTrackingEnabled)
                        runCatching { permLauncher.launch(perms) }
                            .onFailure { vm.showResMessage(R.string.settings_hc_open_failed) }
                    },
                    onTogglePhoneSensor = {
                        if (state.phoneStepSensorRunning) {
                            vm.stopPhoneStepSensor()
                        } else {
                            val needsPerm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.ACTIVITY_RECOGNITION,
                                ) != PackageManager.PERMISSION_GRANTED
                            if (needsPerm) {
                                activityRecPermLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                            } else {
                                vm.startPhoneStepSensor()
                            }
                        }
                    },
                    onOpenSystemPermissions = {
                        runCatching {
                            context.startActivity(vm.systemPermissionSettingsIntent(context.packageName))
                        }.onFailure { vm.showResMessage(R.string.settings_sys_perm_open_failed) }
                    },
                )

                SettingsCategory.AI -> AiDirectApiCard(state = state, vm = vm)

                SettingsCategory.GENERAL -> GeneralPreferencesCard(
                    state = state,
                    vm = vm,
                    onRequestWeatherPermission = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.ACCESS_COARSE_LOCATION,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) vm.setWeatherAutoEnabled(true)
                        else locationPermLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                    },
                )

                SettingsCategory.GOALS_AND_HOME -> {
                    DailyGoalsCard(
                        state = state,
                        onEditGoal = { editingGoal = it },
                    )
                    HomeMetricsCard(
                        enabledKeys = state.homeMetrics,
                        onToggleMetric = vm::setHomeMetricEnabled,
                    )
                }

                SettingsCategory.REMINDERS -> RemindersCard(
                    state = state,
                    onToggleReminder = { checked ->
                        if (!checked) {
                            vm.setReminderEnabled(false)
                        } else {
                            val needNotifPerm = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS,
                                ) != PackageManager.PERMISSION_GRANTED
                            if (needNotifPerm) notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            else vm.setReminderEnabled(true)
                        }
                    },
                    onRemoveTime = vm::removeReminderTime,
                    onAddTime = { showTimePickerDialog = true },
                )

                SettingsCategory.FEATURES_PRIVACY -> FeaturesAndPrivacyCard(state = state, vm = vm)

                SettingsCategory.BACKUP_AND_DATA -> {
                    LocalBackupCard(
                        busy = state.busy,
                        onExport = { showExportDialog = true },
                        onImport = {
                            importLauncher.launch(
                                arrayOf(
                                    "application/json",
                                    "text/plain",
                                    "application/octet-stream",
                                )
                            )
                        },
                    )
                    DangerZoneCard(
                        enabled = !state.busy && !state.clearingAllData,
                        onRequestClear = { showClearAllDialog = true },
                    )
                }

                SettingsCategory.ABOUT_UPDATE -> {
                    AppUpdateCard(vm)
                    AboutVitaCard(
                        onOpenPrivacyLegal = {
                            navController.navigate(ROUTE_PRIVACY_LEGAL) { launchSingleTop = true }
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    // ─── Dialogs ────────────────────────────────────────────────

    if (showTimePickerDialog) {
        ReminderTimePickerDialog(
            onDismiss = { showTimePickerDialog = false },
            onConfirm = { hour, minute ->
                showTimePickerDialog = false
                vm.addReminderTime(LocalTime.of(hour, minute))
            },
        )
    }

    editingGoal?.let { target ->
        GoalEditDialog(
            target = target,
            state = state,
            onDismiss = { editingGoal = null },
            onConfirmSteps = {
                editingGoal = null
                vm.setDailyStepGoal(it)
            },
            onConfirmCalories = {
                editingGoal = null
                vm.setDailyActiveCalorieGoal(it)
            },
            onConfirmExerciseMinutes = {
                editingGoal = null
                vm.setDailyExerciseMinutesGoal(it)
            },
            onConfirmStride = {
                editingGoal = null
                vm.setStrideLengthMeters(it)
            },
        )
    }

    if (showExportDialog) {
        BackupExportModeDialog(
            onDismiss = { showExportDialog = false },
            onConfirm = { passphrase ->
                showExportDialog = false
                pendingExportPassphrase = passphrase
                val name = "vita-backup-${LocalDate.now().format(DateTimeFormatter.ISO_DATE)}.json"
                exportLauncher.launch(name)
            },
        )
    }

    if (state.pendingEncryptedImportUri != null) {
        EncryptedBackupImportDialog(
            busy = state.busy,
            errorRes = state.importPassphraseErrorRes,
            onDismiss = vm::cancelEncryptedImport,
            onConfirm = vm::submitEncryptedImportPassphrase,
        )
    }

    if (showClearAllDialog) {
        val clearedToastText = stringResource(R.string.settings_clear_all_data_done)
        ClearAllDataConfirmDialog(
            clearing = state.clearingAllData,
            onDismiss = { showClearAllDialog = false },
            onConfirmErase = {
                vm.clearAllUserData {
                    showClearAllDialog = false
                    Toast.makeText(context, clearedToastText, Toast.LENGTH_LONG).show()
                }
            },
        )
    }
}

@Composable
private fun SettingsHubContent(
    state: SettingsUiState,
    onSelectCategory: (SettingsCategory) -> Unit,
    onOpenAccounts: () -> Unit,
    onOpenHelp: () -> Unit,
    onOpenPrivacyLegal: () -> Unit,
) {
    val sensorLabel = stringResource(
        if (state.phoneStepSensorRunning) R.string.settings_sensor_state_on else R.string.settings_sensor_state_off
    )
    val dataSourceSummary = if (state.availability == HealthConnectManager.Availability.Installed) {
        stringResource(
            R.string.settings_menu_data_sources_summary_hc_on,
            state.grantedCount,
            state.totalPermissions,
            sensorLabel,
        )
    } else {
        stringResource(R.string.settings_menu_data_sources_summary_other, sensorLabel)
    }

    val preset = AiApiPresets.byId(state.aiApiPreset)
    val aiSummary = if (state.aiApiKey.isNotBlank()) {
        stringResource(R.string.settings_menu_ai_summary_configured, presetDisplayLabel(preset))
    } else {
        stringResource(R.string.settings_menu_ai_summary_unconfigured)
    }

    val themeText = stringResource(
        when (state.themeMode) {
            ThemeMode.DARK -> R.string.settings_theme_dark
            ThemeMode.LIGHT -> R.string.settings_theme_light
            ThemeMode.SYSTEM -> R.string.settings_theme_system
        }
    )
    val unitText = stringResource(
        when (state.unitSystem) {
            UnitSystem.METRIC -> R.string.settings_unit_metric
            UnitSystem.IMPERIAL -> R.string.settings_unit_imperial
        }
    )
    val generalSummary = stringResource(R.string.settings_menu_general_summary, themeText, unitText)
    val goalsHomeSummary = stringResource(
        R.string.settings_menu_goals_home_summary,
        state.dailyStepGoal,
        state.homeMetrics.size,
    )
    val reminderSummary = if (state.reminderEnabled) {
        val timesText = state.reminderTimes.joinToString(" / ") { SettingsPreferences.formatTime(it) }
        stringResource(R.string.settings_menu_reminder_on, timesText)
    } else {
        stringResource(R.string.settings_menu_reminder_off)
    }
    val cycleStateText = stringResource(
        if (state.cycleTrackingEnabled) R.string.settings_state_on else R.string.settings_state_off
    )
    val privacyScreenText = stringResource(
        if (state.privacyScreenEnabled) R.string.settings_state_on else R.string.settings_state_off
    )
    val featuresSummary = stringResource(
        R.string.settings_menu_features_summary,
        cycleStateText,
        privacyScreenText,
    )

    SettingsSectionHeader(stringResource(R.string.settings_group_data_sync))
    SettingsMenuGroupCard {
        SettingsMenuRow(
            icon = Icons.Outlined.HealthAndSafety,
            title = stringResource(R.string.settings_menu_data_sources_title),
            subtitle = dataSourceSummary,
            onClick = { onSelectCategory(SettingsCategory.DATA_SOURCES) },
        )
        MenuRowDivider()
        SettingsMenuRow(
            icon = Icons.Outlined.AccountCircle,
            title = stringResource(R.string.settings_account_auth_title),
            subtitle = stringResource(R.string.settings_account_auth_subtitle),
            onClick = onOpenAccounts,
        )
        MenuRowDivider()
        SettingsMenuRow(
            icon = Icons.Outlined.AutoAwesome,
            title = stringResource(R.string.settings_ai_title),
            subtitle = aiSummary,
            onClick = { onSelectCategory(SettingsCategory.AI) },
        )
    }

    SettingsSectionHeader(stringResource(R.string.settings_group_personalize))
    SettingsMenuGroupCard {
        SettingsMenuRow(
            icon = Icons.Outlined.Tune,
            title = stringResource(R.string.settings_general_title),
            subtitle = generalSummary,
            onClick = { onSelectCategory(SettingsCategory.GENERAL) },
        )
        MenuRowDivider()
        SettingsMenuRow(
            icon = Icons.Outlined.Flag,
            title = stringResource(R.string.settings_menu_goals_home_title),
            subtitle = goalsHomeSummary,
            onClick = { onSelectCategory(SettingsCategory.GOALS_AND_HOME) },
        )
        MenuRowDivider()
        SettingsMenuRow(
            icon = Icons.Outlined.Notifications,
            title = stringResource(R.string.settings_reminder_title),
            subtitle = reminderSummary,
            onClick = { onSelectCategory(SettingsCategory.REMINDERS) },
        )
        MenuRowDivider()
        SettingsMenuRow(
            icon = Icons.Outlined.Shield,
            title = stringResource(R.string.settings_features_privacy_title),
            subtitle = featuresSummary,
            onClick = { onSelectCategory(SettingsCategory.FEATURES_PRIVACY) },
        )
    }

    SettingsSectionHeader(stringResource(R.string.settings_group_data_about))
    SettingsMenuGroupCard {
        SettingsMenuRow(
            icon = Icons.Outlined.Lock,
            title = stringResource(R.string.settings_menu_backup_reset_title),
            subtitle = stringResource(R.string.settings_menu_backup_reset_summary),
            iconTint = VitaColors.tertiary,
            onClick = { onSelectCategory(SettingsCategory.BACKUP_AND_DATA) },
        )
        MenuRowDivider()
        SettingsMenuRow(
            icon = Icons.AutoMirrored.Outlined.HelpOutline,
            title = stringResource(R.string.settings_help_entry_title),
            subtitle = stringResource(R.string.settings_help_entry_subtitle),
            onClick = onOpenHelp,
        )
        MenuRowDivider()
        SettingsMenuRow(
            icon = Icons.Outlined.Policy,
            title = stringResource(R.string.settings_privacy_legal_title),
            subtitle = stringResource(R.string.settings_privacy_legal_subtitle),
            onClick = onOpenPrivacyLegal,
        )
        MenuRowDivider()
        SettingsMenuRow(
            icon = Icons.Outlined.Info,
            title = stringResource(R.string.settings_menu_about_update_title),
            subtitle = stringResource(R.string.settings_menu_about_update_summary, BuildConfig.VERSION_NAME),
            onClick = { onSelectCategory(SettingsCategory.ABOUT_UPDATE) },
        )
    }
}

@Composable
private fun SettingsSectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    )
}

@Composable
private fun SettingsMenuGroupCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium),
            content = content,
        )
    }
}

@Composable
private fun MenuRowDivider() {
    HorizontalDivider(
        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.30f),
        modifier = Modifier.padding(horizontal = 16.dp),
    )
}

@Composable
private fun SettingsMenuRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    iconTint: Color = MaterialTheme.colorScheme.primary,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconTint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun DataSourcesSection(
    state: SettingsUiState,
    vm: SettingsViewModel,
    onLaunchHcPermissions: () -> Unit,
    onTogglePhoneSensor: () -> Unit,
    onOpenSystemPermissions: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val context = LocalContext.current

    // Health Connect Card
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(connected = state.availability == HealthConnectManager.Availability.Installed)
                Icon(
                    Icons.Outlined.HealthAndSafety,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.padding(start = 8.dp),
                )
                Text(
                    stringResource(R.string.settings_health_connect),
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onSurface,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            val statusText = when (state.availability) {
                HealthConnectManager.Availability.Installed -> stringResource(
                    R.string.settings_hc_status_available,
                    state.grantedCount,
                    state.totalPermissions,
                )
                HealthConnectManager.Availability.NotInstalled ->
                    stringResource(R.string.settings_hc_status_not_installed)
                HealthConnectManager.Availability.ProviderUpdateRequired ->
                    stringResource(R.string.settings_hc_status_update_required)
                HealthConnectManager.Availability.NotSupported ->
                    stringResource(R.string.settings_hc_status_not_supported)
            }
            Text(
                statusText,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            when (state.availability) {
                HealthConnectManager.Availability.Installed -> {
                    val fullyGranted = state.grantedCount >= state.totalPermissions && state.totalPermissions > 0
                    Button(
                        onClick = onLaunchHcPermissions,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                    ) {
                        Text(
                            stringResource(
                                if (fullyGranted) R.string.settings_hc_manage_permissions
                                else R.string.settings_grant_permissions
                            )
                        )
                    }
                }
                HealthConnectManager.Availability.NotInstalled,
                HealthConnectManager.Availability.ProviderUpdateRequired -> {
                    Button(
                        onClick = {
                            runCatching { context.startActivity(vm.installHealthConnect()) }
                                .onFailure { vm.showResMessage(R.string.settings_store_open_failed) }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                    ) { Text(stringResource(R.string.settings_install_hc)) }
                }
                HealthConnectManager.Availability.NotSupported -> Unit
            }
        }
    }

    // Phone Step Sensor Card
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusDot(connected = state.phoneStepSensorRunning)
                Icon(
                    Icons.AutoMirrored.Outlined.DirectionsWalk,
                    contentDescription = null,
                    tint = scheme.primary,
                    modifier = Modifier.padding(start = 8.dp),
                )
                Text(
                    stringResource(R.string.settings_phone_sensor_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onSurface,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            val phoneStatus = when {
                !state.phoneStepSensorAvailable -> stringResource(R.string.settings_phone_sensor_unavailable)
                state.phoneStepSensorRunning -> stringResource(R.string.settings_phone_sensor_running)
                else -> stringResource(R.string.settings_phone_sensor_ready)
            }
            Text(
                phoneStatus,
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            Text(
                stringResource(R.string.settings_phone_sensor_note),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            Column(
                modifier = Modifier
                    .padding(top = 16.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onTogglePhoneSensor,
                    enabled = state.phoneStepSensorAvailable,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        stringResource(
                            if (state.phoneStepSensorRunning) R.string.settings_phone_sensor_disable
                            else R.string.settings_phone_sensor_enable
                        )
                    )
                }
                OutlinedButton(
                    onClick = onOpenSystemPermissions,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.settings_system_permissions))
                }
            }
        }
    }
}

@Composable
private fun AiDirectApiCard(
    state: SettingsUiState,
    vm: SettingsViewModel,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = scheme.primary)
                Text(
                    stringResource(R.string.settings_ai_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onSurface,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Text(
                stringResource(R.string.settings_ai_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 6.dp, bottom = 10.dp),
            )

            val preset = AiApiPresets.byId(state.aiApiPreset)
            var apiKey by remember(state.aiApiPreset, state.aiApiKey) { mutableStateOf(state.aiApiKey) }
            var apiModel by remember(state.aiApiPreset, state.aiApiModel) { mutableStateOf(state.aiApiModel) }
            var apiBase by remember(state.aiApiPreset, state.aiApiBaseUrl) { mutableStateOf(state.aiApiBaseUrl) }
            var keyVisible by remember(state.aiApiPreset) { mutableStateOf(false) }

            val trimmedBase = apiBase.trim()
            val baseUrlInvalid = trimmedBase.isNotEmpty() &&
                !DirectApiInsightProvider.isValidHttpsBaseUrl(trimmedBase)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AiApiPresets.ALL.forEach { item ->
                    FilterChip(
                        selected = state.aiApiPreset == item.id,
                        onClick = { vm.setAiApiPreset(item.id) },
                        label = { Text(presetDisplayLabel(item)) },
                    )
                }
            }

            Column(
                modifier = Modifier.padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = if (keyVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        autoCorrectEnabled = false,
                    ),
                    label = { Text(stringResource(R.string.settings_ai_key_label)) },
                    placeholder = {
                        Text(
                            stringResource(R.string.settings_ai_key_placeholder, presetDisplayLabel(preset)),
                            color = scheme.onSurfaceVariant,
                        )
                    },
                    trailingIcon = {
                        IconButton(onClick = { keyVisible = !keyVisible }) {
                            Icon(
                                imageVector = if (keyVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = stringResource(
                                    if (keyVisible) R.string.settings_hide_secret else R.string.settings_show_secret
                                ),
                            )
                        }
                    },
                )

                OutlinedTextField(
                    value = apiModel,
                    onValueChange = { apiModel = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text(stringResource(R.string.settings_ai_model_label)) },
                    placeholder = {
                        Text(
                            if (preset.defaultModel.isNotEmpty()) {
                                stringResource(R.string.settings_ai_model_default, preset.defaultModel)
                            } else {
                                stringResource(R.string.settings_ai_model_custom_hint)
                            },
                            color = scheme.onSurfaceVariant,
                        )
                    },
                )

                OutlinedTextField(
                    value = apiBase,
                    onValueChange = { apiBase = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = baseUrlInvalid,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        autoCorrectEnabled = false,
                    ),
                    label = { Text(stringResource(R.string.settings_ai_base_url_label)) },
                    placeholder = {
                        Text(
                            if (preset.baseUrl.isNotEmpty()) {
                                stringResource(R.string.settings_ai_base_url_default, preset.baseUrl)
                            } else {
                                "https://api.example.com/v1"
                            },
                            color = scheme.onSurfaceVariant,
                        )
                    },
                    supportingText = {
                        Text(
                            stringResource(
                                if (baseUrlInvalid) R.string.settings_ai_https_error
                                else R.string.settings_ai_https_hint
                            ),
                            color = if (baseUrlInvalid) scheme.error else scheme.onSurfaceVariant,
                        )
                    },
                )

                val dirty = apiBase.trim() != state.aiApiBaseUrl ||
                    apiKey.trim() != state.aiApiKey ||
                    apiModel.trim() != state.aiApiModel

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { vm.saveAiApiConfig(state.aiApiPreset, apiBase, apiKey, apiModel) },
                        enabled = dirty && !baseUrlInvalid,
                        modifier = Modifier.weight(1f),
                    ) { Text(stringResource(R.string.settings_ai_save)) }
                    OutlinedButton(
                        onClick = { vm.saveAndTestAiApi(state.aiApiPreset, apiBase, apiKey, apiModel) },
                        enabled = !state.aiApiTesting && !baseUrlInvalid,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(
                            stringResource(
                                if (state.aiApiTesting) R.string.settings_ai_testing
                                else R.string.settings_ai_test
                            )
                        )
                    }
                }

                state.aiApiTestResult?.let { result ->
                    Text(
                        text = result,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (state.aiApiTestSuccess) scheme.primary else scheme.error,
                    )
                }
            }
        }
    }
}

@Composable
private fun GeneralPreferencesCard(
    state: SettingsUiState,
    vm: SettingsViewModel,
    onRequestWeatherPermission: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Tune, contentDescription = null, tint = scheme.primary)
                Text(
                    stringResource(R.string.settings_general_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onSurface,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }

            // Theme Mode
            Text(
                stringResource(R.string.settings_theme_title),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
            )
            val themeOptions = listOf(
                ThemeMode.DARK to R.string.settings_theme_dark,
                ThemeMode.LIGHT to R.string.settings_theme_light,
                ThemeMode.SYSTEM to R.string.settings_theme_system,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                themeOptions.forEachIndexed { index, (mode, labelRes) ->
                    SegmentedButton(
                        selected = state.themeMode == mode,
                        onClick = { vm.setThemeMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = themeOptions.size),
                    ) { Text(stringResource(labelRes), maxLines = 1) }
                }
            }

            // Unit System
            Text(
                stringResource(R.string.settings_unit_title),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
            )
            val unitOptions = listOf(
                UnitSystem.METRIC to R.string.settings_unit_metric,
                UnitSystem.IMPERIAL to R.string.settings_unit_imperial,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                unitOptions.forEachIndexed { index, (unit, labelRes) ->
                    SegmentedButton(
                        selected = state.unitSystem == unit,
                        onClick = { vm.setUnitSystem(unit) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = unitOptions.size),
                    ) { Text(stringResource(labelRes), maxLines = 1) }
                }
            }

            // Week Start Day
            Text(
                stringResource(R.string.settings_week_start_title),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
                modifier = Modifier.padding(top = 16.dp),
            )
            Text(
                stringResource(R.string.settings_week_start_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 10.dp),
            )
            val weekOptions = listOf(
                DayOfWeek.MONDAY to R.string.settings_week_monday,
                DayOfWeek.SUNDAY to R.string.settings_week_sunday,
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                weekOptions.forEachIndexed { index, (day, labelRes) ->
                    SegmentedButton(
                        selected = state.weekStartDay == day,
                        onClick = { vm.setWeekStartDay(day) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = weekOptions.size),
                    ) { Text(stringResource(labelRes)) }
                }
            }

            // Auto Weather
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Cloud, contentDescription = null, tint = scheme.primary)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                ) {
                    Text(
                        stringResource(R.string.settings_weather_title),
                        style = MaterialTheme.typography.bodyLarge,
                        color = scheme.onSurface,
                    )
                    Text(
                        stringResource(R.string.settings_weather_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = state.weatherAutoEnabled,
                    onCheckedChange = { checked ->
                        if (!checked) {
                            vm.setWeatherAutoEnabled(false)
                        } else {
                            onRequestWeatherPermission()
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun DailyGoalsCard(
    state: SettingsUiState,
    onEditGoal: (GoalEditTarget) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Flag, contentDescription = null, tint = scheme.primary)
                Text(
                    stringResource(R.string.settings_goals_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onSurface,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Text(
                stringResource(R.string.settings_goals_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 6.dp),
            )
            GoalValueRow(
                label = stringResource(R.string.settings_goal_steps),
                valueText = stringResource(R.string.settings_goal_steps_value, state.dailyStepGoal),
                onClick = { onEditGoal(GoalEditTarget.STEPS) },
            )
            HorizontalDivider(color = scheme.outline.copy(alpha = 0.35f))
            GoalValueRow(
                label = stringResource(R.string.settings_goal_calories),
                valueText = stringResource(R.string.settings_goal_calories_value, state.dailyActiveCalorieGoal),
                onClick = { onEditGoal(GoalEditTarget.ACTIVE_CALORIES) },
            )
            HorizontalDivider(color = scheme.outline.copy(alpha = 0.35f))
            GoalValueRow(
                label = stringResource(R.string.settings_goal_exercise_minutes),
                valueText = stringResource(R.string.settings_goal_minutes_value, state.dailyExerciseMinutesGoal),
                onClick = { onEditGoal(GoalEditTarget.EXERCISE_MINUTES) },
            )
            HorizontalDivider(color = scheme.outline.copy(alpha = 0.35f))
            GoalValueRow(
                label = stringResource(R.string.settings_goal_stride),
                valueText = stringResource(
                    R.string.settings_goal_stride_value,
                    String.format(Locale.US, "%.2f", state.strideLengthMeters),
                ),
                onClick = { onEditGoal(GoalEditTarget.STRIDE_LENGTH) },
            )
        }
    }
}

@Composable
private fun HomeMetricsCard(
    enabledKeys: Set<String>,
    onToggleMetric: (String, Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.ViewAgenda, contentDescription = null, tint = scheme.primary)
                Text(
                    stringResource(R.string.settings_home_metrics_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onSurface,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Text(
                stringResource(R.string.settings_home_metrics_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
            )
            HomeMetric.ORDERED.forEach { metric ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        stringResource(homeMetricLabelRes(metric)),
                        style = MaterialTheme.typography.bodyLarge,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = metric.key in enabledKeys,
                        onCheckedChange = { onToggleMetric(metric.key, it) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RemindersCard(
    state: SettingsUiState,
    onToggleReminder: (Boolean) -> Unit,
    onRemoveTime: (LocalTime) -> Unit,
    onAddTime: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Notifications, contentDescription = null, tint = scheme.primary)
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 10.dp),
                ) {
                    Text(
                        stringResource(R.string.settings_reminder_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = scheme.onSurface,
                    )
                    Text(
                        stringResource(R.string.settings_reminder_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = state.reminderEnabled,
                    onCheckedChange = onToggleReminder,
                )
            }
            Text(
                stringResource(R.string.settings_reminder_times_label),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp),
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                state.reminderTimes.forEach { time ->
                    InputChip(
                        selected = state.reminderEnabled,
                        enabled = state.reminderEnabled,
                        onClick = { onRemoveTime(time) },
                        label = {
                            Text(SettingsPreferences.formatTime(time), maxLines = 1)
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = stringResource(R.string.settings_reminder_remove),
                                modifier = Modifier.size(16.dp),
                            )
                        },
                    )
                }
                AssistChip(
                    onClick = onAddTime,
                    enabled = state.reminderEnabled,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    label = { Text(stringResource(R.string.settings_reminder_add_time)) },
                )
            }
        }
    }
}

@Composable
private fun FeaturesAndPrivacyCard(
    state: SettingsUiState,
    vm: SettingsViewModel,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Shield, contentDescription = null, tint = scheme.primary)
                Text(
                    stringResource(R.string.settings_features_privacy_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onSurface,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            PreferenceSwitchRow(
                title = stringResource(R.string.settings_cycle_tracking_title),
                subtitle = stringResource(R.string.settings_cycle_tracking_subtitle),
                checked = state.cycleTrackingEnabled,
                onCheckedChange = vm::setCycleTrackingEnabled,
            )
            HorizontalDivider(color = scheme.outline.copy(alpha = 0.35f))
            PreferenceSwitchRow(
                title = stringResource(R.string.settings_hide_night_walks_title),
                subtitle = stringResource(R.string.settings_hide_night_walks_subtitle),
                checked = state.hideShortNightWalks,
                onCheckedChange = vm::setHideShortNightWalks,
            )
            HorizontalDivider(color = scheme.outline.copy(alpha = 0.35f))
            PreferenceSwitchRow(
                title = stringResource(R.string.settings_privacy_screen_title),
                subtitle = stringResource(R.string.settings_privacy_screen_subtitle),
                checked = state.privacyScreenEnabled,
                onCheckedChange = vm::setPrivacyScreenEnabled,
            )
        }
    }
}

@Composable
private fun LocalBackupCard(
    busy: Boolean,
    onExport: () -> Unit,
    onImport: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                .padding(20.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = scheme.tertiary)
                Text(
                    stringResource(R.string.settings_backup_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.onSurface,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Text(
                stringResource(R.string.settings_backup_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            Column(
                modifier = Modifier
                    .padding(top = 16.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onExport,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.CloudUpload, contentDescription = null)
                    Text(
                        stringResource(R.string.settings_backup_export),
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
                OutlinedButton(
                    onClick = onImport,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.CloudDownload, contentDescription = null)
                    Text(
                        stringResource(R.string.settings_backup_import),
                        modifier = Modifier.padding(start = 6.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun DangerZoneCard(
    enabled: Boolean,
    onRequestClear: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                .border(
                    width = 1.dp,
                    color = scheme.error.copy(alpha = 0.45f),
                    shape = MaterialTheme.shapes.medium,
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.DeleteForever,
                    contentDescription = null,
                    tint = scheme.error,
                )
                Text(
                    stringResource(R.string.settings_danger_zone_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = scheme.error,
                    modifier = Modifier.padding(start = 8.dp),
                )
            }
            Text(
                stringResource(R.string.settings_clear_all_data_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
            OutlinedButton(
                onClick = onRequestClear,
                enabled = enabled,
                border = BorderStroke(1.dp, scheme.error),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = scheme.error),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Outlined.DeleteForever, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.settings_clear_all_data))
            }
        }
    }
}

@Composable
private fun AboutVitaCard(onOpenPrivacyLegal: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                .padding(20.dp),
        ) {
            Text(
                stringResource(R.string.settings_about),
                style = MaterialTheme.typography.titleLarge,
                color = scheme.onSurface,
            )
            Text(
                stringResource(R.string.settings_about_body, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.bodyMedium,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 8.dp),
            )
            HorizontalDivider(
                color = scheme.outline.copy(alpha = 0.45f),
                modifier = Modifier.padding(vertical = 14.dp),
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onOpenPrivacyLegal)
                    .padding(vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Policy,
                    contentDescription = null,
                    tint = scheme.primary,
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                ) {
                    Text(
                        stringResource(R.string.settings_privacy_legal_title),
                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                        color = scheme.onSurface,
                    )
                    Text(
                        stringResource(R.string.settings_privacy_legal_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun GoalValueRow(
    label: String,
    valueText: String,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = scheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = scheme.primary,
        )
        Spacer(modifier = Modifier.width(6.dp))
        Icon(
            imageVector = Icons.Outlined.Edit,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun PreferenceSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTimePickerDialog(
    onDismiss: () -> Unit,
    onConfirm: (hour: Int, minute: Int) -> Unit,
) {
    val pickerState = rememberTimePickerState(
        initialHour = 20,
        initialMinute = 0,
        is24Hour = true,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_reminder_pick_time_title)) },
        text = {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                TimePicker(state = pickerState)
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(pickerState.hour, pickerState.minute) }) {
                Text(stringResource(R.string.action_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun GoalEditDialog(
    target: GoalEditTarget,
    state: SettingsUiState,
    onDismiss: () -> Unit,
    onConfirmSteps: (Int) -> Unit,
    onConfirmCalories: (Int) -> Unit,
    onConfirmExerciseMinutes: (Int) -> Unit,
    onConfirmStride: (Float) -> Unit,
) {
    val initialText = when (target) {
        GoalEditTarget.STEPS -> state.dailyStepGoal.toString()
        GoalEditTarget.ACTIVE_CALORIES -> state.dailyActiveCalorieGoal.toString()
        GoalEditTarget.EXERCISE_MINUTES -> state.dailyExerciseMinutesGoal.toString()
        GoalEditTarget.STRIDE_LENGTH -> String.format(Locale.US, "%.2f", state.strideLengthMeters)
    }
    var raw by remember(target) { mutableStateOf(initialText) }
    var hasError by remember(target) { mutableStateOf(false) }

    val titleRes = when (target) {
        GoalEditTarget.STEPS -> R.string.settings_goal_steps
        GoalEditTarget.ACTIVE_CALORIES -> R.string.settings_goal_calories
        GoalEditTarget.EXERCISE_MINUTES -> R.string.settings_goal_exercise_minutes
        GoalEditTarget.STRIDE_LENGTH -> R.string.settings_goal_stride
    }
    val hintRes = when (target) {
        GoalEditTarget.STEPS -> R.string.settings_goal_steps_range
        GoalEditTarget.ACTIVE_CALORIES -> R.string.settings_goal_calories_range
        GoalEditTarget.EXERCISE_MINUTES -> R.string.settings_goal_minutes_range
        GoalEditTarget.STRIDE_LENGTH -> R.string.settings_goal_stride_range
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(titleRes)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = raw,
                    onValueChange = {
                        raw = it
                        hasError = false
                    },
                    singleLine = true,
                    isError = hasError,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = if (target == GoalEditTarget.STRIDE_LENGTH) {
                            KeyboardType.Decimal
                        } else {
                            KeyboardType.Number
                        },
                    ),
                    supportingText = { Text(stringResource(hintRes)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val trimmed = raw.trim()
                    when (target) {
                        GoalEditTarget.STEPS -> {
                            val v = trimmed.toIntOrNull()
                            if (v != null && v in 1_000..100_000) onConfirmSteps(v)
                            else hasError = true
                        }
                        GoalEditTarget.ACTIVE_CALORIES -> {
                            val v = trimmed.toIntOrNull()
                            if (v != null && v in 50..10_000) onConfirmCalories(v)
                            else hasError = true
                        }
                        GoalEditTarget.EXERCISE_MINUTES -> {
                            val v = trimmed.toIntOrNull()
                            if (v != null && v in 5..600) onConfirmExerciseMinutes(v)
                            else hasError = true
                        }
                        GoalEditTarget.STRIDE_LENGTH -> {
                            val v = trimmed.replace(',', '.').toFloatOrNull()
                            if (v != null && v in 0.30f..1.50f) onConfirmStride(v)
                            else hasError = true
                        }
                    }
                },
            ) { Text(stringResource(R.string.action_save)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun BackupExportModeDialog(
    onDismiss: () -> Unit,
    onConfirm: (passphrase: String?) -> Unit,
) {
    var encrypted by remember { mutableStateOf(true) }
    var passphrase by remember { mutableStateOf("") }
    var confirmPassphrase by remember { mutableStateOf("") }
    var errorRes by remember { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_backup_export_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            encrypted = true
                            errorRes = null
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = encrypted, onClick = { encrypted = true; errorRes = null })
                    Column(modifier = Modifier.padding(start = 6.dp)) {
                        Text(
                            stringResource(R.string.settings_backup_mode_encrypted),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            stringResource(R.string.settings_backup_mode_encrypted_desc),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (encrypted) {
                    OutlinedTextField(
                        value = passphrase,
                        onValueChange = { passphrase = it; errorRes = null },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            autoCorrectEnabled = false,
                        ),
                        label = { Text(stringResource(R.string.settings_backup_passphrase_label)) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = confirmPassphrase,
                        onValueChange = { confirmPassphrase = it; errorRes = null },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            autoCorrectEnabled = false,
                        ),
                        label = { Text(stringResource(R.string.settings_backup_passphrase_confirm)) },
                        isError = errorRes != null,
                        supportingText = errorRes?.let { res ->
                            { Text(stringResource(res), color = MaterialTheme.colorScheme.error) }
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            encrypted = false
                            errorRes = null
                        }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = !encrypted, onClick = { encrypted = false; errorRes = null })
                    Column(modifier = Modifier.padding(start = 6.dp)) {
                        Text(
                            stringResource(R.string.settings_backup_mode_plain),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            stringResource(R.string.settings_backup_mode_plain_warning),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (!encrypted) {
                        onConfirm(null)
                    } else when {
                        passphrase.length < 4 -> errorRes = R.string.settings_backup_passphrase_too_short
                        passphrase != confirmPassphrase -> errorRes = R.string.settings_backup_passphrase_mismatch
                        else -> onConfirm(passphrase)
                    }
                },
            ) { Text(stringResource(R.string.settings_backup_choose_location)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun EncryptedBackupImportDialog(
    busy: Boolean,
    @StringRes errorRes: Int?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var passphrase by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(stringResource(R.string.settings_backup_decrypt_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(R.string.settings_backup_decrypt_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    enabled = !busy,
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        autoCorrectEnabled = false,
                    ),
                    label = { Text(stringResource(R.string.settings_backup_passphrase_label)) },
                    isError = errorRes != null,
                    supportingText = errorRes?.let { res ->
                        { Text(stringResource(res), color = MaterialTheme.colorScheme.error) }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(passphrase) },
                enabled = !busy,
            ) { Text(stringResource(R.string.settings_backup_decrypt_confirm)) }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !busy,
            ) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun ClearAllDataConfirmDialog(
    clearing: Boolean,
    onDismiss: () -> Unit,
    onConfirmErase: () -> Unit,
) {
    var step by remember { mutableIntStateOf(1) }
    var acknowledged by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = { if (!clearing) onDismiss() },
        title = {
            Text(
                stringResource(
                    if (step == 1) R.string.settings_clear_all_step1_title
                    else R.string.settings_clear_all_step2_title
                ),
                color = MaterialTheme.colorScheme.error,
            )
        },
        text = {
            if (step == 1) {
                Text(
                    stringResource(R.string.settings_clear_all_step1_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        stringResource(R.string.settings_clear_all_step2_body),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = !clearing) { acknowledged = !acknowledged }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = acknowledged,
                            onCheckedChange = { acknowledged = it },
                            enabled = !clearing,
                        )
                        Text(
                            stringResource(R.string.settings_clear_all_checkbox),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(start = 6.dp),
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (step == 1) {
                TextButton(
                    onClick = { step = 2 },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                ) { Text(stringResource(R.string.settings_clear_all_continue)) }
            } else {
                Button(
                    onClick = onConfirmErase,
                    enabled = acknowledged && !clearing,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) { Text(stringResource(R.string.settings_clear_all_confirm_final)) }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !clearing,
            ) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}

@Composable
private fun presetDisplayLabel(preset: AiApiPreset): String = when (preset.id) {
    "qwen" -> stringResource(R.string.settings_ai_preset_qwen)
    "zhipu" -> stringResource(R.string.settings_ai_preset_zhipu)
    "custom" -> stringResource(R.string.settings_ai_preset_custom)
    else -> preset.label
}

@StringRes
private fun homeMetricLabelRes(metric: HomeMetric): Int = when (metric) {
    HomeMetric.STEPS -> R.string.metric_steps
    HomeMetric.DISTANCE -> R.string.metric_distance
    HomeMetric.ACTIVE_CALORIES -> R.string.metric_active_calories
    HomeMetric.TOTAL_CALORIES -> R.string.metric_total_calories
    HomeMetric.ACTIVE_MINUTES -> R.string.metric_active_minutes
    HomeMetric.FLOORS -> R.string.metric_floors
    HomeMetric.AVG_HEART_RATE -> R.string.metric_avg_heart_rate
    HomeMetric.RESTING_HEART_RATE -> R.string.metric_resting_heart_rate
    HomeMetric.HRV -> R.string.metric_hrv
    HomeMetric.STRESS -> R.string.metric_stress
    HomeMetric.BODY_BATTERY -> R.string.metric_body_battery
    HomeMetric.SPO2 -> R.string.metric_spo2
    HomeMetric.RESPIRATION -> R.string.metric_respiration
    HomeMetric.WEIGHT -> R.string.metric_weight
    HomeMetric.SLEEP -> R.string.metric_sleep
    HomeMetric.SLEEP_SCORE -> R.string.metric_sleep_score
    HomeMetric.EXERCISE -> R.string.metric_exercise
}

/** Connection status pulsing dot: connected = tertiary pulse, disconnected = error static. */
@Composable
private fun StatusDot(connected: Boolean) {
    val scheme = MaterialTheme.colorScheme
    if (connected) {
        val infiniteTransition = rememberInfiniteTransition(label = "statusPulse")
        val alpha by infiniteTransition.animateFloat(
            initialValue = 1f,
            targetValue = 0.3f,
            animationSpec = infiniteRepeatable(
                animation = tween(1200),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "dotAlpha",
        )
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .alpha(alpha)
                .background(scheme.tertiary),
        )
    } else {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(scheme.error.copy(alpha = 0.7f)),
        )
    }
}
