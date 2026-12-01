package com.vita.healthtracker.ui.screens.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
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
import com.vita.healthtracker.ui.theme.VitaGradients
import com.vita.healthtracker.ui.vitaViewModel
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private enum class GoalEditTarget {
    STEPS,
    ACTIVE_CALORIES,
    EXERCISE_MINUTES,
    STRIDE_LENGTH,
}

@OptIn(
    ExperimentalMaterial3Api::class,
    ExperimentalLayoutApi::class,
    ExperimentalFoundationApi::class,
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
    val scrollState = rememberScrollState()
    val aiSectionRequester = remember { BringIntoViewRequester() }
    val goalsSectionRequester = remember { BringIntoViewRequester() }

    var showTimePickerDialog by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<GoalEditTarget?>(null) }
    var showExportDialog by remember { mutableStateOf(false) }
    var pendingExportPassphrase by remember { mutableStateOf<String?>(null) }
    var showClearAllDialog by remember { mutableStateOf(false) }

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

    LaunchedEffect(initialSection) {
        when (initialSection) {
            "ai" -> aiSectionRequester.bringIntoView()
            "goals" -> goalsSectionRequester.bringIntoView()
        }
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

    val scheme = MaterialTheme.colorScheme

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // ─── Onboarding & Help Center Entry ─────────────────
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.clickable {
                    navController.navigate(ROUTE_HELP) { launchSingleTop = true }
                },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VitaGradients.primaryAccent, MaterialTheme.shapes.medium)
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.AutoMirrored.Outlined.HelpOutline,
                        contentDescription = null,
                        tint = scheme.primary,
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 12.dp),
                    ) {
                        Text(
                            stringResource(R.string.settings_help_entry_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = scheme.onSurface,
                        )
                        Text(
                            stringResource(R.string.settings_help_entry_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                    )
                }
            }

            // ─── Health Connect Card ────────────────────────────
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
                                onClick = {
                                    val perms = vm.healthConnect.allPermissions(
                                        includeMenstruation = state.cycleTrackingEnabled,
                                    )
                                    runCatching { permLauncher.launch(perms) }
                                        .onFailure { vm.showResMessage(R.string.settings_hc_open_failed) }
                                },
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

            // ─── Account Sync Entry ─────────────────────────────
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.clickable {
                    navController.navigate("account_auth") { launchSingleTop = true }
                },
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                        .padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.AccountCircle, contentDescription = null, tint = scheme.primary)
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 12.dp),
                    ) {
                        Text(
                            stringResource(R.string.settings_account_auth_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = scheme.onSurface,
                        )
                        Text(
                            stringResource(R.string.settings_account_auth_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = scheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                    Icon(
                        Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                        contentDescription = null,
                        tint = scheme.onSurfaceVariant,
                    )
                }
            }

            // ─── Phone Step Sensor Card (Contextual Permission) ─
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
                            onClick = {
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
                            onClick = {
                                runCatching {
                                    context.startActivity(vm.systemPermissionSettingsIntent(context.packageName))
                                }.onFailure { vm.showResMessage(R.string.settings_sys_perm_open_failed) }
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(stringResource(R.string.settings_system_permissions))
                        }
                    }
                }
            }

            // ─── AI Direct API (BYOK) Card ──────────────────────
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.bringIntoViewRequester(aiSectionRequester),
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

            // ─── Appearance & General Preferences Card ──────────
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
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.ACCESS_COARSE_LOCATION,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) vm.setWeatherAutoEnabled(true)
                                    else locationPermLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                                }
                            },
                        )
                    }
                }
            }

            // ─── Daily Goals & Step Stride Card ─────────────────
            Card(
                modifier = Modifier.bringIntoViewRequester(goalsSectionRequester),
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
                        onClick = { editingGoal = GoalEditTarget.STEPS },
                    )
                    HorizontalDivider(color = scheme.outline.copy(alpha = 0.35f))
                    GoalValueRow(
                        label = stringResource(R.string.settings_goal_calories),
                        valueText = stringResource(R.string.settings_goal_calories_value, state.dailyActiveCalorieGoal),
                        onClick = { editingGoal = GoalEditTarget.ACTIVE_CALORIES },
                    )
                    HorizontalDivider(color = scheme.outline.copy(alpha = 0.35f))
                    GoalValueRow(
                        label = stringResource(R.string.settings_goal_exercise_minutes),
                        valueText = stringResource(R.string.settings_goal_minutes_value, state.dailyExerciseMinutesGoal),
                        onClick = { editingGoal = GoalEditTarget.EXERCISE_MINUTES },
                    )
                    HorizontalDivider(color = scheme.outline.copy(alpha = 0.35f))
                    GoalValueRow(
                        label = stringResource(R.string.settings_goal_stride),
                        valueText = stringResource(
                            R.string.settings_goal_stride_value,
                            String.format(Locale.US, "%.2f", state.strideLengthMeters),
                        ),
                        onClick = { editingGoal = GoalEditTarget.STRIDE_LENGTH },
                    )
                }
            }

            // ─── Feature Preferences & Privacy Card ─────────────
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

            // ─── Mood Check-in Reminders Card (Custom TimePicker) ──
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
                            onCheckedChange = { checked ->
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
                                onClick = { vm.removeReminderTime(time) },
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
                            onClick = { showTimePickerDialog = true },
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

            // ─── Home Dashboard Metrics Card ────────────────────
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
                                checked = metric.key in state.homeMetrics,
                                onCheckedChange = { vm.setHomeMetricEnabled(metric.key, it) },
                            )
                        }
                    }
                }
            }

            // ─── Local Backup Card (Encrypted & Plaintext JSON) ─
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
                            onClick = { showExportDialog = true },
                            enabled = !state.busy,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(Icons.Outlined.CloudUpload, contentDescription = null)
                            Text(
                                stringResource(R.string.settings_backup_export),
                                modifier = Modifier.padding(start = 6.dp),
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                importLauncher.launch(
                                    arrayOf(
                                        "application/json",
                                        "text/plain",
                                        "application/octet-stream",
                                    )
                                )
                            },
                            enabled = !state.busy,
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

            AppUpdateCard(vm)

            // ─── About & Privacy/Legal Card ─────────────────────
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
                            .clickable {
                                navController.navigate(ROUTE_PRIVACY_LEGAL) { launchSingleTop = true }
                            }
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

            // ─── Danger Zone: One-Click Clear All Data ──────────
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
                        onClick = { showClearAllDialog = true },
                        enabled = !state.busy && !state.clearingAllData,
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

            Spacer(modifier = Modifier.height(24.dp))
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(16.dp),
        ) { data -> Snackbar(snackbarData = data) }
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
