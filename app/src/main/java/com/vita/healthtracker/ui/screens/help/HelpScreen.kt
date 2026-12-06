package com.vita.healthtracker.ui.screens.help

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vita.healthtracker.R
import com.vita.healthtracker.domain.HelpCategory
import com.vita.healthtracker.domain.HelpCenterCatalog
import com.vita.healthtracker.domain.HelpFaqItem
import com.vita.healthtracker.domain.HelpGuideCard
import com.vita.healthtracker.domain.HelpQuickAction
import com.vita.healthtracker.domain.QuickStartStep
import com.vita.healthtracker.ui.components.preventCjkWidow
import com.vita.healthtracker.ui.theme.LocalVitaDarkTheme
import com.vita.healthtracker.ui.theme.VitaActive
import com.vita.healthtracker.ui.theme.VitaGradients
import com.vita.healthtracker.ui.theme.VitaLightActive
import com.vita.healthtracker.ui.theme.VitaTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HelpScreen(
    onBack: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onOpenAccountAuth: () -> Unit,
) {
    HelpCenterContent(
        initialCategory = HelpCategory.QUICK_START,
        onBack = onBack,
        onReplayOnboarding = onReplayOnboarding,
        onOpenAccountAuth = onOpenAccountAuth,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun HelpCenterContent(
    initialCategory: HelpCategory = HelpCategory.QUICK_START,
    onBack: () -> Unit,
    onReplayOnboarding: () -> Unit,
    onOpenAccountAuth: () -> Unit,
) {
    var selectedCategory by rememberSaveable { mutableStateOf(initialCategory) }
    var expandedIds by remember(selectedCategory) {
        mutableStateOf(HelpCenterCatalog.defaultExpandedIdsFor(selectedCategory))
    }
    val scheme = MaterialTheme.colorScheme

    Scaffold(
        containerColor = scheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        text = stringResource(R.string.help_title),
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
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // ─── Top Hero Card: Replay Onboarding ───
            HelpHeroCard(onReplayOnboarding = onReplayOnboarding)

            // ─── Category Selector Chips ───
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                HelpCenterCatalog.categories.forEach { category ->
                    val selected = category == selectedCategory
                    val accent = categoryAccent(category)
                    FilterChip(
                        selected = selected,
                        onClick = {
                            selectedCategory = category
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = categoryIcon(category),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(category.titleRes),
                                maxLines = 1,
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accent.copy(alpha = 0.20f),
                            selectedLabelColor = accent,
                            selectedLeadingIconColor = accent,
                            containerColor = scheme.surface,
                            labelColor = scheme.onSurfaceVariant,
                            iconColor = scheme.onSurfaceVariant,
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = scheme.outline.copy(alpha = 0.7f),
                            selectedBorderColor = accent.copy(alpha = 0.45f),
                        ),
                    )
                }
            }

            // ─── Category Summary + Expand/Collapse Control ───
            val allCategoryIds = remember(selectedCategory) {
                HelpCenterCatalog.expandableIdsFor(selectedCategory)
            }
            val allExpanded = allCategoryIds.isNotEmpty() && allCategoryIds.all { it in expandedIds }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(selectedCategory.subtitleRes),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        lineBreak = LineBreak.Paragraph,
                        lineHeight = 21.sp,
                    ),
                    textAlign = TextAlign.Justify,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                if (allCategoryIds.isNotEmpty()) {
                    TextButton(
                        onClick = {
                            expandedIds = if (allExpanded) emptySet() else allCategoryIds
                        },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = stringResource(
                                if (allExpanded) R.string.help_collapse_all else R.string.help_expand_all,
                            ),
                            style = MaterialTheme.typography.labelLarge,
                            color = categoryAccent(selectedCategory),
                        )
                    }
                }
            }

            // ─── Category Content ───
            AnimatedContent(
                targetState = selectedCategory,
                transitionSpec = {
                    fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                },
                label = "helpCategoryContent",
            ) { category ->
                when (category) {
                    HelpCategory.QUICK_START -> QuickStartSection(
                        steps = HelpCenterCatalog.quickStartSteps,
                        onAction = { action ->
                            when (action) {
                                HelpQuickAction.OPEN_ACCOUNT_AUTH -> onOpenAccountAuth()
                            }
                        },
                    )

                    HelpCategory.FAQ -> FaqSection(
                        items = HelpCenterCatalog.faqItems,
                        expandedIds = expandedIds,
                        onToggle = { id ->
                            expandedIds = HelpCenterCatalog.toggleExpanded(expandedIds, id)
                        },
                    )

                    else -> GuideCardSection(
                        cards = HelpCenterCatalog.guidesFor(category),
                        accent = categoryAccent(category),
                        expandedIds = expandedIds,
                        onToggle = { id ->
                            expandedIds = HelpCenterCatalog.toggleExpanded(expandedIds, id)
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
private fun HelpHeroCard(
    onReplayOnboarding: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(VitaGradients.primaryAccent)
            .border(
                width = 1.dp,
                color = scheme.primary.copy(alpha = 0.35f),
                shape = RoundedCornerShape(20.dp),
            )
            .padding(20.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(VitaGradients.iconGlow(scheme.primary)),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoStories,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = stringResource(R.string.help_hero_title).preventCjkWidow(),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.SemiBold,
                            lineBreak = LineBreak.Heading,
                        ),
                        color = scheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.help_hero_subtitle),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            lineBreak = LineBreak.Paragraph,
                            lineHeight = 21.sp,
                        ),
                        textAlign = TextAlign.Justify,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

            Button(
                onClick = onReplayOnboarding,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(46.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = scheme.primary,
                    contentColor = scheme.onPrimary,
                ),
            ) {
                Icon(
                    imageVector = Icons.Outlined.PlayCircleOutline,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.help_replay_onboarding),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }
    }
}

@Composable
private fun QuickStartSection(
    steps: List<QuickStartStep>,
    onAction: (HelpQuickAction) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        steps.forEach { step ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(VitaGradients.cardSurface)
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
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = scheme.primary.copy(alpha = 0.16f),
                            border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.4f)),
                            modifier = Modifier.size(34.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = step.number.toString(),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = scheme.primary,
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.help_qs_step_label, step.number),
                                style = MaterialTheme.typography.labelMedium,
                                color = scheme.primary,
                            )
                            Text(
                                text = stringResource(step.titleRes).preventCjkWidow(),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    lineBreak = LineBreak.Heading,
                                ),
                                color = scheme.onSurface,
                            )
                        }
                    }

                    Text(
                        text = stringResource(step.descriptionRes),
                        style = MaterialTheme.typography.bodyMedium.copy(
                            lineBreak = LineBreak.Paragraph,
                            lineHeight = 21.sp,
                        ),
                        textAlign = TextAlign.Justify,
                        color = scheme.onSurfaceVariant,
                    )

                    if (step.action != null && step.actionLabelRes != null) {
                        OutlinedButton(
                            onClick = { onAction(step.action) },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, scheme.primary.copy(alpha = 0.45f)),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AccountCircle,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(step.actionLabelRes),
                                color = scheme.primary,
                            )
                        }
                    }
                }
            }
        }

        // ─── Navigation Overview Card ───
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(VitaGradients.sleepAccent)
                .border(
                    width = 1.dp,
                    color = scheme.tertiary.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(18.dp),
                )
                .padding(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Explore,
                        contentDescription = null,
                        tint = scheme.tertiary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = stringResource(R.string.help_qs_nav_overview_title).preventCjkWidow(),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.SemiBold,
                            lineBreak = LineBreak.Heading,
                        ),
                        color = scheme.onSurface,
                    )
                }
                Text(
                    text = stringResource(R.string.help_qs_nav_overview_body),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        lineBreak = LineBreak.Paragraph,
                        lineHeight = 21.sp,
                    ),
                    textAlign = TextAlign.Start,
                    color = scheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun GuideCardSection(
    cards: List<HelpGuideCard>,
    accent: Color,
    expandedIds: Set<String>,
    onToggle: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        cards.forEach { card ->
            val expanded = card.id in expandedIds
            val chevronRotation by animateFloatAsState(
                targetValue = if (expanded) 180f else 0f,
                animationSpec = tween(durationMillis = 220),
                label = "guideChevron",
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(VitaGradients.cardSurface)
                    .border(
                        width = 1.dp,
                        color = if (expanded) accent.copy(alpha = 0.42f) else scheme.outline.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(18.dp),
                    ),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggle(card.id) }
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = stringResource(card.titleRes).preventCjkWidow(),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    lineBreak = LineBreak.Heading,
                                ),
                                color = scheme.onSurface,
                            )
                            Text(
                                text = stringResource(card.summaryRes),
                                style = MaterialTheme.typography.bodySmall.copy(
                                    lineBreak = LineBreak.Paragraph,
                                    lineHeight = 19.sp,
                                ),
                                textAlign = TextAlign.Justify,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.ExpandMore,
                            contentDescription = null,
                            tint = if (expanded) accent else scheme.onSurfaceVariant,
                            modifier = Modifier.rotate(chevronRotation),
                        )
                    }

                    AnimatedVisibility(
                        visible = expanded,
                        enter = expandVertically(tween(220)) + fadeIn(tween(200)),
                        exit = shrinkVertically(tween(180)) + fadeOut(tween(150)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            HorizontalDivider(color = scheme.outline.copy(alpha = 0.55f))
                            card.bulletResIds.forEach { bulletRes ->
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
                                            lineHeight = 21.sp,
                                        ),
                                        textAlign = TextAlign.Justify,
                                        color = scheme.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                            card.tipRes?.let { tipRes ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 4.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(accent.copy(alpha = 0.10f))
                                        .border(
                                            width = 1.dp,
                                            color = accent.copy(alpha = 0.25f),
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
                                        text = stringResource(tipRes),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            lineBreak = LineBreak.Paragraph,
                                            lineHeight = 19.sp,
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
            }
        }
    }
}

@Composable
private fun FaqSection(
    items: List<HelpFaqItem>,
    expandedIds: Set<String>,
    onToggle: (String) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val faqAccent = if (LocalVitaDarkTheme.current) VitaActive else VitaLightActive
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.forEach { item ->
            val expanded = item.id in expandedIds
            val chevronRotation by animateFloatAsState(
                targetValue = if (expanded) 180f else 0f,
                animationSpec = tween(durationMillis = 220),
                label = "faqChevron",
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(VitaGradients.cardSurface)
                    .border(
                        width = 1.dp,
                        color = if (expanded) faqAccent.copy(alpha = 0.45f) else scheme.outline.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(18.dp),
                    ),
            ) {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onToggle(item.id) }
                            .padding(horizontal = 18.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                            contentDescription = null,
                            tint = if (expanded) faqAccent else scheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = stringResource(item.questionRes).preventCjkWidow(),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Medium,
                                lineBreak = LineBreak.Heading,
                            ),
                            color = scheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Outlined.ExpandMore,
                            contentDescription = null,
                            tint = if (expanded) faqAccent else scheme.onSurfaceVariant,
                            modifier = Modifier.rotate(chevronRotation),
                        )
                    }

                    AnimatedVisibility(
                        visible = expanded,
                        enter = expandVertically(tween(220)) + fadeIn(tween(200)),
                        exit = shrinkVertically(tween(180)) + fadeOut(tween(150)),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            HorizontalDivider(color = scheme.outline.copy(alpha = 0.55f))
                            Text(
                                text = stringResource(item.answerRes),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    lineBreak = LineBreak.Paragraph,
                                    lineHeight = 21.sp,
                                ),
                                textAlign = TextAlign.Justify,
                                color = scheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun categoryAccent(category: HelpCategory): Color {
    val scheme = MaterialTheme.colorScheme
    val isDark = LocalVitaDarkTheme.current
    return when (category) {
        HelpCategory.QUICK_START -> scheme.primary
        HelpCategory.SYNC_GUIDE -> scheme.tertiary
        HelpCategory.FEATURES -> scheme.secondary
        HelpCategory.BACKUP_RESTORE -> scheme.primary
        HelpCategory.FAQ -> if (isDark) VitaActive else VitaLightActive
    }
}

private fun categoryIcon(category: HelpCategory): ImageVector = when (category) {
    HelpCategory.QUICK_START -> Icons.Outlined.RocketLaunch
    HelpCategory.SYNC_GUIDE -> Icons.Outlined.Sync
    HelpCategory.FEATURES -> Icons.Outlined.Tune
    HelpCategory.BACKUP_RESTORE -> Icons.Outlined.CloudUpload
    HelpCategory.FAQ -> Icons.Outlined.QuestionAnswer
}

@Preview(showBackground = true, backgroundColor = 0xFF06080F, widthDp = 390, heightDp = 844)
@Composable
private fun HelpCenterQuickStartPreview() {
    VitaTheme {
        HelpCenterContent(
            initialCategory = HelpCategory.QUICK_START,
            onBack = {},
            onReplayOnboarding = {},
            onOpenAccountAuth = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF06080F, widthDp = 390, heightDp = 844)
@Composable
private fun HelpCenterFaqPreview() {
    VitaTheme {
        HelpCenterContent(
            initialCategory = HelpCategory.FAQ,
            onBack = {},
            onReplayOnboarding = {},
            onOpenAccountAuth = {},
        )
    }
}
