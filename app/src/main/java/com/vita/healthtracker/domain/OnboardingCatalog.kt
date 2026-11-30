package com.vita.healthtracker.domain

import androidx.annotation.StringRes
import com.vita.healthtracker.R

enum class OnboardingGateState {
    Loading,
    Required,
    Completed,
}

enum class OnboardingSlideId {
    WELCOME,
    DATA_SOURCES,
    TODAY_AND_STATS,
    LIFE_AND_AI,
    PRIVACY_AND_BACKUP,
}

enum class OnboardingAccent {
    PRIMARY,
    TERTIARY,
    HEART,
    SECONDARY,
    ACTIVE,
}

data class OnboardingSlide(
    val id: OnboardingSlideId,
    val stepNumber: Int,
    @StringRes val tagRes: Int,
    @StringRes val titleRes: Int,
    @StringRes val subtitleRes: Int,
    val highlightResIds: List<Int>,
    @StringRes val footnoteRes: Int? = null,
    val accent: OnboardingAccent,
)

object OnboardingCatalog {

    val slides: List<OnboardingSlide> = listOf(
        OnboardingSlide(
            id = OnboardingSlideId.WELCOME,
            stepNumber = 1,
            tagRes = R.string.onboarding_slide_1_tag,
            titleRes = R.string.onboarding_slide_1_title,
            subtitleRes = R.string.onboarding_slide_1_subtitle,
            highlightResIds = listOf(
                R.string.onboarding_slide_1_point_1,
                R.string.onboarding_slide_1_point_2,
                R.string.onboarding_slide_1_point_3,
            ),
            accent = OnboardingAccent.PRIMARY,
        ),
        OnboardingSlide(
            id = OnboardingSlideId.DATA_SOURCES,
            stepNumber = 2,
            tagRes = R.string.onboarding_slide_2_tag,
            titleRes = R.string.onboarding_slide_2_title,
            subtitleRes = R.string.onboarding_slide_2_subtitle,
            highlightResIds = listOf(
                R.string.onboarding_slide_2_point_1,
                R.string.onboarding_slide_2_point_2,
                R.string.onboarding_slide_2_point_3,
            ),
            accent = OnboardingAccent.TERTIARY,
        ),
        OnboardingSlide(
            id = OnboardingSlideId.TODAY_AND_STATS,
            stepNumber = 3,
            tagRes = R.string.onboarding_slide_3_tag,
            titleRes = R.string.onboarding_slide_3_title,
            subtitleRes = R.string.onboarding_slide_3_subtitle,
            highlightResIds = listOf(
                R.string.onboarding_slide_3_point_1,
                R.string.onboarding_slide_3_point_2,
                R.string.onboarding_slide_3_point_3,
            ),
            accent = OnboardingAccent.PRIMARY,
        ),
        OnboardingSlide(
            id = OnboardingSlideId.LIFE_AND_AI,
            stepNumber = 4,
            tagRes = R.string.onboarding_slide_4_tag,
            titleRes = R.string.onboarding_slide_4_title,
            subtitleRes = R.string.onboarding_slide_4_subtitle,
            highlightResIds = listOf(
                R.string.onboarding_slide_4_point_1,
                R.string.onboarding_slide_4_point_2,
                R.string.onboarding_slide_4_point_3,
            ),
            footnoteRes = R.string.onboarding_slide_4_note,
            accent = OnboardingAccent.SECONDARY,
        ),
        OnboardingSlide(
            id = OnboardingSlideId.PRIVACY_AND_BACKUP,
            stepNumber = 5,
            tagRes = R.string.onboarding_slide_5_tag,
            titleRes = R.string.onboarding_slide_5_title,
            subtitleRes = R.string.onboarding_slide_5_subtitle,
            highlightResIds = listOf(
                R.string.onboarding_slide_5_point_1,
                R.string.onboarding_slide_5_point_2,
                R.string.onboarding_slide_5_point_3,
            ),
            footnoteRes = R.string.onboarding_slide_5_note,
            accent = OnboardingAccent.ACTIVE,
        ),
    )

    val pageCount: Int get() = slides.size

    fun resolveGateState(completed: Boolean?): OnboardingGateState = when (completed) {
        null -> OnboardingGateState.Loading
        false -> OnboardingGateState.Required
        true -> OnboardingGateState.Completed
    }

    fun isFirstPage(index: Int): Boolean = index <= 0

    fun isLastPage(index: Int): Boolean = index >= slides.lastIndex

    fun nextPage(index: Int): Int = (index + 1).coerceAtMost(slides.lastIndex)

    fun previousPage(index: Int): Int = (index - 1).coerceAtLeast(0)

    fun progressFraction(index: Int): Float {
        if (slides.isEmpty()) return 0f
        return ((index.coerceIn(0, slides.lastIndex) + 1).toFloat() / slides.size.toFloat())
    }
}
