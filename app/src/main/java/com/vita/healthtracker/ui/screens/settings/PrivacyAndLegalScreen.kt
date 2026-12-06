package com.vita.healthtracker.ui.screens.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vita.healthtracker.BuildConfig
import com.vita.healthtracker.R
import com.vita.healthtracker.ui.components.preventCjkWidow
import com.vita.healthtracker.ui.theme.VitaGradients

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyAndLegalScreen(
    onBack: () -> Unit,
    applySystemBarsPadding: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    Scaffold(
        containerColor = scheme.background,
        contentWindowInsets = if (applySystemBarsPadding) WindowInsets.statusBars else WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = if (applySystemBarsPadding) WindowInsets.statusBars else WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        text = stringResource(R.string.privacy_legal_title),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.help_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = scheme.onBackground,
                    navigationIconContentColor = scheme.onBackground,
                ),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .then(if (applySystemBarsPadding) Modifier.navigationBarsPadding() else Modifier)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // ─── 1. Privacy & Local Storage Overview ───
            PrivacySectionCard(
                icon = Icons.Outlined.Shield,
                accent = scheme.primary,
                background = VitaGradients.primaryAccent,
                titleRes = R.string.privacy_section_storage_title,
                summaryText = stringResource(R.string.privacy_section_storage_summary),
                bulletResIds = listOf(
                    R.string.privacy_section_storage_b1,
                    R.string.privacy_section_storage_b2,
                    R.string.privacy_section_storage_b3,
                ),
            )

            // ─── 2. Health Connect Permission Rationale ───
            PrivacySectionCard(
                icon = Icons.Outlined.HealthAndSafety,
                accent = scheme.tertiary,
                background = VitaGradients.cardSurface,
                titleRes = R.string.privacy_section_hc_title,
                summaryText = stringResource(R.string.permission_rationale_body),
                bulletResIds = listOf(
                    R.string.privacy_section_hc_b1,
                    R.string.privacy_section_hc_b2,
                    R.string.privacy_section_hc_b3,
                ),
                noteRes = R.string.privacy_section_hc_note,
            )

            // ─── 3. Complete Network Data Boundaries ───
            PrivacySectionCard(
                icon = Icons.Outlined.CloudQueue,
                accent = scheme.primary,
                background = VitaGradients.cardSurface,
                titleRes = R.string.privacy_section_network_title,
                summaryText = stringResource(R.string.privacy_section_network_summary),
                bulletResIds = listOf(
                    R.string.privacy_section_network_b1,
                    R.string.privacy_section_network_b2,
                    R.string.privacy_section_network_b3,
                    R.string.privacy_section_network_b4,
                ),
            )

            // ─── 4. Medical & Non-Contraceptive Disclaimer ───
            PrivacySectionCard(
                icon = Icons.Outlined.WarningAmber,
                accent = scheme.error,
                background = VitaGradients.cardSurface,
                titleRes = R.string.privacy_section_medical_title,
                summaryText = stringResource(R.string.privacy_section_medical_summary),
                bulletResIds = listOf(
                    R.string.privacy_section_medical_b1,
                    R.string.privacy_section_medical_b2,
                    R.string.privacy_section_medical_b3,
                ),
            )

            // ─── 5. Third-Party Trademarks & MIT Open-Source License ───
            PrivacySectionCard(
                icon = Icons.Outlined.Gavel,
                accent = scheme.secondary,
                background = VitaGradients.cardSurface,
                titleRes = R.string.privacy_section_legal_title,
                summaryText = stringResource(R.string.privacy_section_legal_summary, BuildConfig.VERSION_NAME),
                bulletResIds = listOf(
                    R.string.privacy_section_legal_b1,
                    R.string.privacy_section_legal_b2,
                ),
            )

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun PrivacySectionCard(
    icon: ImageVector,
    accent: Color,
    background: Brush,
    @StringRes titleRes: Int,
    summaryText: String,
    bulletResIds: List<Int>,
    @StringRes noteRes: Int? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(background)
            .border(
                width = 1.dp,
                color = scheme.outline.copy(alpha = 0.65f),
                shape = RoundedCornerShape(18.dp),
            )
            .padding(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(titleRes).preventCjkWidow(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        lineBreak = LineBreak.Heading,
                    ),
                    color = scheme.onSurface,
                )
            }

            Text(
                text = summaryText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    lineBreak = LineBreak.Paragraph,
                    lineHeight = 20.sp,
                ),
                textAlign = TextAlign.Justify,
                color = scheme.onSurfaceVariant,
            )

            HorizontalDivider(color = scheme.outline.copy(alpha = 0.45f))

            bulletResIds.forEach { bulletRes ->
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 7.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accent),
                    )
                    Text(
                        text = stringResource(bulletRes),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            lineBreak = LineBreak.Paragraph,
                            lineHeight = 20.sp,
                        ),
                        textAlign = TextAlign.Justify,
                        color = scheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            noteRes?.let { res ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.10f))
                        .border(
                            width = 1.dp,
                            color = accent.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(12.dp),
                        )
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier
                            .padding(top = 1.dp)
                            .size(16.dp),
                    )
                    Text(
                        text = stringResource(res),
                        style = MaterialTheme.typography.bodySmall.copy(
                            lineBreak = LineBreak.Paragraph,
                            lineHeight = 18.sp,
                        ),
                        textAlign = TextAlign.Justify,
                        color = scheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}
