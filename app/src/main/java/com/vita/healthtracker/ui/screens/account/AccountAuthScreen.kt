package com.vita.healthtracker.ui.screens.account

import android.webkit.CookieManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DevicesOther
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vita.healthtracker.R
import com.vita.healthtracker.data.sync.SyncScope
import com.vita.healthtracker.ui.theme.VitaError
import com.vita.healthtracker.ui.theme.VitaGradients
import com.vita.healthtracker.ui.theme.VitaPrimary
import com.vita.healthtracker.ui.theme.VitaTertiary
import com.vita.healthtracker.ui.vitaViewModel

private const val DOMAIN_GARMIN_GLOBAL = "garmin.com"
private const val DOMAIN_GARMIN_CHINA = "garmin.cn"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AccountAuthScreen(onBack: () -> Unit) {
    val vm = vitaViewModel<AccountAuthViewModel>()
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }

    val appleImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { vm.importAppleHealth(it) } }

    // 默认优先展示已连接区服（若仅国区已连接则选中国区），支持一键切换两个独立区服。
    var selectedRegion by rememberSaveable {
        mutableStateOf(
            if (DOMAIN_GARMIN_CHINA in state.garminLoggedDomains &&
                DOMAIN_GARMIN_GLOBAL !in state.garminLoggedDomains
            ) {
                DOMAIN_GARMIN_CHINA
            } else {
                DOMAIN_GARMIN_GLOBAL
            }
        )
    }

    var globalEmail by remember { mutableStateOf("") }
    var globalPass by remember { mutableStateOf("") }
    var globalMfaCode by remember { mutableStateOf("") }
    var chinaEmail by remember { mutableStateOf("") }
    var chinaPass by remember { mutableStateOf("") }
    var chinaMfaCode by remember { mutableStateOf("") }

    // 如果某个区服正在等待 MFA 验证码，自动切到该区服标签方便用户输入。
    LaunchedEffect(state.garminNeedsMfa, state.garminMfaDomain) {
        if (state.garminNeedsMfa && state.garminMfaDomain != null) {
            selectedRegion = state.garminMfaDomain!!
        }
    }

    // S-M5: 登录成功后立即清空内存中的明文密码与验证码状态。
    LaunchedEffect(state.garminLoggedDomains) {
        if (DOMAIN_GARMIN_GLOBAL in state.garminLoggedDomains) {
            globalPass = ""
            globalMfaCode = ""
        }
        if (DOMAIN_GARMIN_CHINA in state.garminLoggedDomains) {
            chinaPass = ""
            chinaMfaCode = ""
        }
    }

    LaunchedEffect(state.message) {
        state.message?.let {
            snackbar.showSnackbar(it)
            vm.clearMessage()
        }
    }

    val isChinaSelected = selectedRegion == DOMAIN_GARMIN_CHINA
    val activeDomain = if (isChinaSelected) DOMAIN_GARMIN_CHINA else DOMAIN_GARMIN_GLOBAL

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.account_auth_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.account_auth_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        snackbarHost = { SnackbarHost(snackbar) { data -> Snackbar(snackbarData = data) } },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringResource(R.string.account_auth_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            GarminUnifiedCard(
                selectedRegion = activeDomain,
                onSelectRegion = { selectedRegion = it },
                globalConnected = DOMAIN_GARMIN_GLOBAL in state.garminLoggedDomains,
                chinaConnected = DOMAIN_GARMIN_CHINA in state.garminLoggedDomains,
                busy = state.busy || (state.syncRunning && state.syncDomain != activeDomain),
                syncing = state.syncRunning && state.syncDomain == activeDomain,
                syncFraction = state.syncFraction,
                syncPhase = state.syncPhase,
                syncProcessed = state.syncProcessed,
                syncTotal = state.syncTotal,
                email = if (isChinaSelected) chinaEmail else globalEmail,
                password = if (isChinaSelected) chinaPass else globalPass,
                mfaCode = if (isChinaSelected) chinaMfaCode else globalMfaCode,
                needsMfa = state.garminNeedsMfa && state.garminMfaDomain == activeDomain,
                mfaMethod = state.garminMfaMethod,
                syncDetails = state.garminSyncDetails.filter {
                    if (isChinaSelected) it.startsWith("国区") else it.startsWith("国际区")
                },
                onEmailChange = { value ->
                    if (isChinaSelected) chinaEmail = value else globalEmail = value
                },
                onPasswordChange = { value ->
                    if (isChinaSelected) chinaPass = value else globalPass = value
                },
                onMfaCodeChange = { value ->
                    if (isChinaSelected) chinaMfaCode = value else globalMfaCode = value
                },
                onLogin = {
                    if (isChinaSelected) {
                        val submittedPass = chinaPass
                        chinaPass = ""
                        vm.loginGarmin(chinaEmail, submittedPass, useChinaServer = true)
                    } else {
                        val submittedPass = globalPass
                        globalPass = ""
                        vm.loginGarmin(globalEmail, submittedPass, useChinaServer = false)
                    }
                },
                onSubmitMfa = {
                    if (isChinaSelected) {
                        val code = chinaMfaCode
                        chinaMfaCode = ""
                        vm.submitGarminMfa(code)
                    } else {
                        val code = globalMfaCode
                        globalMfaCode = ""
                        vm.submitGarminMfa(code)
                    }
                },
                onLogout = {
                    vm.logoutGarmin(useChinaServer = isChinaSelected)
                    // B-M10: 包裹 CookieManager 调用，防止禁用 WebView 的设备闪退。
                    runCatching { CookieManager.getInstance().removeAllCookies(null) }
                },
                onSync = { days -> vm.syncGarminDomain(useChinaServer = isChinaSelected, days = days) },
                onStopSync = vm::stopSync,
            )

            AppleHealthCard(
                importing = state.appleImporting,
                importRecords = state.appleImportRecords,
                onPickFile = { appleImportLauncher.launch(arrayOf("*/*")) },
            )

            Text(
                text = stringResource(R.string.account_other_brands_section),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            HealthConnectOtherBrandsCard()
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun GarminUnifiedCard(
    selectedRegion: String,
    onSelectRegion: (String) -> Unit,
    globalConnected: Boolean,
    chinaConnected: Boolean,
    busy: Boolean,
    syncing: Boolean,
    syncFraction: Float,
    syncPhase: String,
    syncProcessed: Int,
    syncTotal: Int,
    email: String,
    password: String,
    mfaCode: String,
    needsMfa: Boolean,
    mfaMethod: String?,
    syncDetails: List<String>,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onMfaCodeChange: (String) -> Unit,
    onLogin: () -> Unit,
    onSubmitMfa: () -> Unit,
    onLogout: () -> Unit,
    onSync: (Long?) -> Unit,
    onStopSync: () -> Unit,
) {
    val connected = if (selectedRegion == DOMAIN_GARMIN_CHINA) chinaConnected else globalConnected
    val regions = listOf(
        DOMAIN_GARMIN_GLOBAL to stringResource(R.string.account_garmin_region_global),
        DOMAIN_GARMIN_CHINA to stringResource(R.string.account_garmin_region_china),
    )

    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.account_garmin_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (globalConnected) {
                        ConnectionBadge(
                            label = stringResource(R.string.account_garmin_badge_global_connected),
                            connected = true,
                        )
                    }
                    if (chinaConnected) {
                        ConnectionBadge(
                            label = stringResource(R.string.account_garmin_badge_china_connected),
                            connected = true,
                        )
                    }
                    if (!globalConnected && !chinaConnected) {
                        ConnectionBadge(
                            label = stringResource(R.string.account_garmin_badge_not_connected),
                            connected = false,
                        )
                    }
                }
            }

            Text(
                text = stringResource(R.string.account_garmin_desc),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                regions.forEachIndexed { index, (domain, label) ->
                    val regionConnected = if (domain == DOMAIN_GARMIN_CHINA) chinaConnected else globalConnected
                    SegmentedButton(
                        selected = selectedRegion == domain,
                        onClick = { onSelectRegion(domain) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = regions.size),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (regionConnected) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(VitaTertiary),
                                )
                            }
                            Text(
                                text = label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                StatusDot(connected = connected)
                Text(
                    text = selectedRegion,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (connected) {
                        stringResource(R.string.account_garmin_connected)
                    } else {
                        stringResource(R.string.account_garmin_disconnected)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = if (connected) VitaTertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Medium,
                )
            }

            if (connected) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = onLogout,
                        enabled = !busy && !syncing,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(R.string.account_garmin_logout))
                    }
                    if (syncing) {
                        Button(
                            onClick = onStopSync,
                            modifier = Modifier.weight(1f),
                        ) {
                            Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                stringResource(R.string.account_garmin_stop),
                                modifier = Modifier.padding(start = 6.dp),
                            )
                        }
                    } else {
                        SyncScopeMenuButton(
                            enabled = !busy,
                            onSync = onSync,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                if (syncing) {
                    GarminCoordinatorProgress(
                        fraction = syncFraction,
                        phase = syncPhase,
                        processed = syncProcessed,
                        total = syncTotal,
                    )
                }
            } else {
                OutlinedTextField(
                    value = email,
                    onValueChange = onEmailChange,
                    label = { Text(stringResource(R.string.account_garmin_email_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        autoCorrectEnabled = false,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = onPasswordChange,
                    label = { Text(stringResource(R.string.account_garmin_password_label)) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        autoCorrectEnabled = false,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                if (needsMfa) {
                    Text(
                        text = stringResource(R.string.account_garmin_mfa_method, mfaMethod ?: "Garmin"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = mfaCode,
                        onValueChange = onMfaCodeChange,
                        label = { Text(stringResource(R.string.account_garmin_mfa_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            autoCorrectEnabled = false,
                        ),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Button(
                    onClick = if (needsMfa) onSubmitMfa else onLogin,
                    enabled = !busy,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        if (needsMfa) {
                            stringResource(R.string.account_garmin_submit_mfa)
                        } else {
                            stringResource(R.string.account_garmin_login)
                        }
                    )
                }
            }

            if (syncDetails.isNotEmpty() && !syncing) {
                Text(
                    text = stringResource(R.string.account_garmin_sync_done_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ConnectionBadge(label: String, connected: Boolean) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(
                if (connected) VitaTertiary.copy(alpha = 0.16f)
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        StatusDot(connected = connected)
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (connected) VitaTertiary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun SyncScopeMenuButton(
    enabled: Boolean,
    onSync: (Long?) -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        Button(
            onClick = { expanded = true },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(stringResource(R.string.account_garmin_sync))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.account_garmin_sync_incremental)) },
                onClick = { expanded = false; onSync(null) },
            )
            SyncScope.entries.forEach { scope ->
                DropdownMenuItem(
                    text = { Text(scope.label) },
                    onClick = { expanded = false; onSync(scope.days) },
                )
            }
        }
    }
}

@Composable
private fun GarminCoordinatorProgress(
    fraction: Float,
    @Suppress("UNUSED_PARAMETER")
    phase: String,
    processed: Int,
    total: Int,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        LinearProgressIndicator(
            progress = { fraction },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(
            text = if (total > 0) {
                "同步中 ${(fraction * 100).toInt().coerceIn(0, 100)}% · $processed/$total 天"
            } else {
                "同步中"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AppleHealthCard(
    importing: Boolean,
    importRecords: Long,
    onPickFile: () -> Unit,
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "Apple 健康",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                "Android 无法直连 Apple 健康。请在 iPhone「健康」App → 右上角头像 → 导出所有健康数据, " +
                    "得到 export.zip 后在这里导入步数 / 距离 / 心率 / 睡眠 / 体重 / 运动记录 / 经期等数据。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (importing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    text = if (importRecords > 0) "导入中… 已解析 $importRecords 条记录" else "导入中…",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Button(
                    onClick = onPickFile,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("选择 export.zip 导入")
                }
            }
        }
    }
}

/** P-3.6: 用实用的 Health Connect 多品牌同步指南卡片取代原置灰占位卡片。 */
@Composable
private fun HealthConnectOtherBrandsCard() {
    Card(
        colors = CardDefaults.cardColors(containerColor = Color.Transparent),
        shape = MaterialTheme.shapes.medium,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(VitaGradients.cardSurface, MaterialTheme.shapes.medium)
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(VitaPrimary.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DevicesOther,
                        contentDescription = null,
                        tint = VitaPrimary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.account_hc_guide_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.account_hc_guide_brands),
                        style = MaterialTheme.typography.bodySmall,
                        color = VitaPrimary,
                    )
                }
            }
            Text(
                text = stringResource(R.string.account_hc_guide_body),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f),
                        shape = RoundedCornerShape(12.dp),
                    )
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = stringResource(R.string.account_hc_guide_step_1),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.account_hc_guide_step_2),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun StatusDot(connected: Boolean) {
    Box(
        modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(if (connected) VitaTertiary else VitaError.copy(alpha = 0.7f)),
    )
}
