package com.vita.healthtracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingCatalogTest {

    @Test
    fun `catalog contains five ordered slides with highlights`() {
        val slides = OnboardingCatalog.slides

        assertEquals(5, slides.size)
        assertEquals(5, OnboardingCatalog.pageCount)
        assertEquals(
            listOf(
                OnboardingSlideId.WELCOME,
                OnboardingSlideId.DATA_SOURCES,
                OnboardingSlideId.TODAY_AND_STATS,
                OnboardingSlideId.LIFE_AND_AI,
                OnboardingSlideId.PRIVACY_AND_BACKUP,
            ),
            slides.map { it.id },
        )
        assertEquals(listOf(1, 2, 3, 4, 5), slides.map { it.stepNumber })
        slides.forEach { slide ->
            assertTrue("Slide ${slide.id} should have highlights", slide.highlightResIds.size >= 3)
        }
        assertNotNull(slides.first { it.id == OnboardingSlideId.LIFE_AND_AI }.footnoteRes)
        assertNotNull(slides.first { it.id == OnboardingSlideId.PRIVACY_AND_BACKUP }.footnoteRes)
    }

    @Test
    fun `gate state stays loading until preference is emitted`() {
        assertEquals(OnboardingGateState.Loading, OnboardingCatalog.resolveGateState(null))
        assertEquals(OnboardingGateState.Required, OnboardingCatalog.resolveGateState(false))
        assertEquals(OnboardingGateState.Completed, OnboardingCatalog.resolveGateState(true))
    }

    @Test
    fun `page navigation helpers clamp safely within slide bounds`() {
        assertTrue(OnboardingCatalog.isFirstPage(0))
        assertFalse(OnboardingCatalog.isFirstPage(1))
        assertFalse(OnboardingCatalog.isLastPage(3))
        assertTrue(OnboardingCatalog.isLastPage(4))

        assertEquals(0, OnboardingCatalog.previousPage(0))
        assertEquals(2, OnboardingCatalog.previousPage(3))
        assertEquals(1, OnboardingCatalog.nextPage(0))
        assertEquals(4, OnboardingCatalog.nextPage(4))
        assertEquals(4, OnboardingCatalog.nextPage(99))

        assertEquals(0.2f, OnboardingCatalog.progressFraction(0), 0.001f)
        assertEquals(1.0f, OnboardingCatalog.progressFraction(4), 0.001f)
    }
}
