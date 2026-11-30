package com.vita.healthtracker.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HelpCenterCatalogTest {

    @Test
    fun `catalog exposes all five help categories and three quick start steps`() {
        assertEquals(
            listOf(
                HelpCategory.QUICK_START,
                HelpCategory.SYNC_GUIDE,
                HelpCategory.FEATURES,
                HelpCategory.BACKUP_RESTORE,
                HelpCategory.FAQ,
            ),
            HelpCenterCatalog.categories,
        )
        assertEquals(listOf(1, 2, 3), HelpCenterCatalog.quickStartSteps.map { it.number })
        assertEquals(HelpQuickAction.OPEN_ACCOUNT_AUTH, HelpCenterCatalog.quickStartSteps.first().action)
    }

    @Test
    fun `every guide category and faq list has unique ids and content`() {
        val guideCategories = listOf(
            HelpCategory.SYNC_GUIDE,
            HelpCategory.FEATURES,
            HelpCategory.BACKUP_RESTORE,
        )
        guideCategories.forEach { category ->
            val cards = HelpCenterCatalog.guidesFor(category)
            assertTrue("Category $category should contain guides", cards.size >= 3)
            cards.forEach { card ->
                assertTrue("Guide ${card.id} should have bullets", card.bulletResIds.size >= 2)
            }
        }
        assertEquals(
            HelpCenterCatalog.guideCards.size,
            HelpCenterCatalog.guideCards.map { it.id }.toSet().size,
        )

        assertTrue(HelpCenterCatalog.faqItems.size >= 6)
        assertEquals(
            HelpCenterCatalog.faqItems.size,
            HelpCenterCatalog.faqItems.map { it.id }.toSet().size,
        )
    }

    @Test
    fun `expand and collapse helpers operate immutably per category`() {
        assertTrue(HelpCenterCatalog.defaultExpandedIdsFor(HelpCategory.QUICK_START).isEmpty())
        assertTrue(HelpCenterCatalog.expandableIdsFor(HelpCategory.QUICK_START).isEmpty())

        val defaultFaq = HelpCenterCatalog.defaultExpandedIdsFor(HelpCategory.FAQ)
        assertEquals(setOf(HelpCenterCatalog.faqItems.first().id), defaultFaq)

        val secondId = HelpCenterCatalog.faqItems[1].id
        val afterExpand = HelpCenterCatalog.toggleExpanded(defaultFaq, secondId)
        assertTrue(secondId in afterExpand)
        assertEquals(2, afterExpand.size)

        val afterCollapse = HelpCenterCatalog.toggleExpanded(afterExpand, secondId)
        assertFalse(secondId in afterCollapse)
        assertEquals(defaultFaq, afterCollapse)
    }
}
