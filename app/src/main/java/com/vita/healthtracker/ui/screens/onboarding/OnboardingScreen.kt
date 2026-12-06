package com.vita.healthtracker.ui.screens.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.HealthAndSafety
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vita.healthtracker.R
import com.vita.healthtracker.domain.OnboardingAccent
import com.vita.healthtracker.domain.OnboardingCatalog
import com.vita.healthtracker.domain.OnboardingSlide
import com.vita.healthtracker.domain.OnboardingSlideId
import com.vita.healthtracker.ui.components.preventCjkWidow
import com.vita.healthtracker.ui.theme.VitaColors
import com.vita.healthtracker.ui.theme.VitaGradients
import com.vita.healthtracker.ui.theme.VitaTheme
import kotlinx.coroutines.launch

@Composable
fun OnboardingScreen(
    isReplay: Boolean = false,
    onFinish: () -> Unit,
    onOpenAccountAuth: () -> Unit,
) {
    OnboardingContent(
        slides = OnboardingCatalog.slides,
        initialPage = 0,
        isReplay = isReplay,
        onFinish = onFinish,
        onOpenAccountAuth = onOpenAccountAuth,
    )
}

@Composable
internal fun OnboardingContent(
    slides: List<OnboardingSlide>,
    initialPage: Int = 0,
    isReplay: Boolean = false,
    onFinish: () -> Unit,
    onOpenAccountAuth: () -> Unit,
) {
    val safeInitial = initialPage.coerceIn(0, (slides.size - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(initialPage = safeInitial) { slides.size }
    val coroutineScope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val currentSlide = slides[pagerState.currentPage]
    val accentColor by animateColorAsState(
        targetValue = slideAccentColor(currentSlide.accent),
        animationSpec = tween(durationMillis = 350),
        label = "onboardingAccent",
    )

    BackHandler(enabled = !OnboardingCatalog.isFirstPage(pagerState.currentPage)) {
        coroutineScope.launch {
            pagerState.animateScrollToPage(
                OnboardingCatalog.previousPage(pagerState.currentPage),
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        // Subtle ambient top glow
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.14f),
                            accentColor.copy(alpha = 0.03f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 12.dp),
        ) {
            // ─── Top Bar: Progress Pill + Skip ───
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = scheme.surface.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, scheme.outline.copy(alpha = 0.7f)),
                ) {
                    Text(
                        text = stringResource(
                            R.string.onboarding_step_progress,
                            pagerState.currentPage + 1,
                            slides.size,
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }

                if (!OnboardingCatalog.isLastPage(pagerState.currentPage)) {
                    TextButton(onClick = onFinish) {
                        Text(
                            text = stringResource(R.string.onboarding_skip),
                            style = MaterialTheme.typography.labelLarge,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // ─── Swipeable Slide Pager ───
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) { page ->
                OnboardingSlidePage(
                    slide = slides[page],
                    accent = slideAccentColor(slides[page].accent),
                    icon = slideIcon(slides[page].id),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ─── Page Indicator ───
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                repeat(slides.size) { index ->
                    val selected = index == pagerState.currentPage
                    val pillWidth by animateDpAsState(
                        targetValue = if (selected) 28.dp else 8.dp,
                        animationSpec = tween(durationMillis = 250),
                        label = "indicatorWidth",
                    )
                    val dotColor by animateColorAsState(
                        targetValue = if (selected) accentColor else scheme.outline,
                        animationSpec = tween(durationMillis = 250),
                        label = "indicatorColor",
                    )
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 4.dp)
                            .height(8.dp)
                            .width(pillWidth)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // ─── Bottom Action Bar ───
            val isFirst = OnboardingCatalog.isFirstPage(pagerState.currentPage)
            val isLast = OnboardingCatalog.isLastPage(pagerState.currentPage)

            if (isLast) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onFinish,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = scheme.primary,
                            contentColor = scheme.onPrimary,
                        ),
                    ) {
                        Text(
                            text = stringResource(
                                if (isReplay) R.string.onboarding_replay_done else R.string.onboarding_get_started,
                            ),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(
                                        OnboardingCatalog.previousPage(pagerState.currentPage),
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(0.9f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            border = BorderStroke(1.dp, scheme.outline),
                        ) {
                            Text(
                                text = stringResource(R.string.onboarding_prev),
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenAccountAuth,
                            modifier = Modifier
                                .weight(1.4f)
                                .heightIn(min = 48.dp),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            border = BorderStroke(1.dp, accentColor.copy(alpha = 0.55f)),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AccountCircle,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(R.string.onboarding_go_account_auth),
                                color = accentColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (!isFirst) {
                        OutlinedButton(
                            onClick = {
                                coroutineScope.launch {
                                    pagerState.animateScrollToPage(
                                        OnboardingCatalog.previousPage(pagerState.currentPage),
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 52.dp),
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            border = BorderStroke(1.dp, scheme.outline),
                        ) {
                            Text(
                                text = stringResource(R.string.onboarding_prev),
                                style = MaterialTheme.typography.titleMedium,
                                color = scheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    Button(
                        onClick = {
                            coroutineScope.launch {
                                pagerState.animateScrollToPage(
                                    OnboardingCatalog.nextPage(pagerState.currentPage),
                                )
                            }
                        },
                        modifier = Modifier
                            .weight(if (isFirst) 1f else 1.35f)
                            .heightIn(min = 52.dp),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentColor,
                            contentColor = scheme.onPrimary,
                        ),
                    ) {
                        Text(
                            text = stringResource(R.string.onboarding_next),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingSlidePage(
    slide: OnboardingSlide,
    accent: Color,
    icon: ImageVector,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(modifier = Modifier.height(2.dp))

        // ─── Visual Emblem ───
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(84.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(VitaGradients.iconGlow(accent)),
            )
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                accent.copy(alpha = 0.22f),
                                scheme.surfaceVariant.copy(alpha = 0.9f),
                            ),
                        ),
                    )
                    .border(
                        width = 1.dp,
                        color = accent.copy(alpha = 0.45f),
                        shape = CircleShape,
                    ),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(28.dp),
                )
            }
        }

        // ─── Tag Pill ───
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = accent.copy(alpha = 0.12f),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.30f)),
        ) {
            Text(
                text = stringResource(slide.tagRes),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                color = accent,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            )
        }

        // ─── Title & Subtitle ───
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(horizontal = 8.dp),
        ) {
            Text(
                text = stringResource(slide.titleRes).preventCjkWidow(),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold,
                    lineBreak = LineBreak.Heading,
                ),
                color = scheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Text(
                text = stringResource(slide.subtitleRes).preventCjkWidow(),
                style = MaterialTheme.typography.bodyMedium.copy(
                    lineBreak = LineBreak.Heading,
                    lineHeight = 20.sp,
                ),
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }

        // ─── Highlights Card ───
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(VitaGradients.cardSurface)
                .border(
                    width = 1.dp,
                    color = scheme.outline.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(20.dp),
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                slide.highlightResIds.forEachIndexed { index, bulletRes ->
                    if (index > 0) {
                        HorizontalDivider(color = scheme.outline.copy(alpha = 0.25f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CheckCircle,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp),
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
            }
        }

        // ─── Optional Footnote Banner ───
        slide.footnoteRes?.let { noteRes ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.08f))
                    .border(
                        width = 1.dp,
                        color = accent.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(14.dp),
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier
                        .padding(top = 2.dp)
                        .size(16.dp),
                )
                Text(
                    text = stringResource(noteRes),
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

@Composable
private fun slideAccentColor(accent: OnboardingAccent): Color {
    val scheme = MaterialTheme.colorScheme
    return when (accent) {
        OnboardingAccent.PRIMARY -> scheme.primary
        OnboardingAccent.TERTIARY -> scheme.tertiary
        OnboardingAccent.HEART -> VitaColors.heart
        OnboardingAccent.SECONDARY -> scheme.secondary
        OnboardingAccent.ACTIVE -> VitaColors.active
    }
}

private fun slideIcon(id: OnboardingSlideId): ImageVector = when (id) {
    OnboardingSlideId.WELCOME -> Icons.Outlined.HealthAndSafety
    OnboardingSlideId.DATA_SOURCES -> Icons.Outlined.Sync
    OnboardingSlideId.TODAY_AND_STATS -> Icons.Outlined.Insights
    OnboardingSlideId.LIFE_AND_AI -> Icons.Outlined.AutoAwesome
    OnboardingSlideId.PRIVACY_AND_BACKUP -> Icons.Outlined.VerifiedUser
}

@Preview(showBackground = true, backgroundColor = 0xFF06080F, widthDp = 390, heightDp = 844)
@Composable
private fun OnboardingWelcomePreview() {
    VitaTheme {
        OnboardingContent(
            slides = OnboardingCatalog.slides,
            initialPage = 0,
            isReplay = false,
            onFinish = {},
            onOpenAccountAuth = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFF06080F, widthDp = 390, heightDp = 844)
@Composable
private fun OnboardingFinalSlidePreview() {
    VitaTheme {
        OnboardingContent(
            slides = OnboardingCatalog.slides,
            initialPage = OnboardingCatalog.slides.lastIndex,
            isReplay = false,
            onFinish = {},
            onOpenAccountAuth = {},
        )
    }
}
