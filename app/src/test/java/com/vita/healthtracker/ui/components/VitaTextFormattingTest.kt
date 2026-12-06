package com.vita.healthtracker.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VitaTextFormattingTest {

    @Test
    fun `glues final CJK characters and space before English token with word joiner and nbsp`() {
        val formatted = "记录习惯与心情，按需用 AI".preventCjkWidow()
        assertEquals("记录习惯与心情，按需\u2060用\u2060\u00A0\u2060A\u2060I", formatted)
        assertTrue(formatted.contains('\u2060'))
        assertTrue(formatted.contains('\u00A0'))
    }

    @Test
    fun `glues final 4 CJK characters on pure Chinese heading`() {
        val formatted = "数据日历、周期统计与运动编辑".preventCjkWidow()
        assertEquals("数据日历、周期统计与运\u2060动\u2060编\u2060辑", formatted)
    }

    @Test
    fun `glues trailing punctuation together with preceding characters`() {
        val formatted = "在「记录」页随手记下生活节奏，也可按需生成每日与趋势 AI 解读。".preventCjkWidow()
        assertTrue(formatted.endsWith("I\u2060\u00A0\u2060解\u2060读\u2060。"))
    }

    @Test
    fun `leaves short CJK strings under 8 chars untouched`() {
        val shortTitle = "今天状态不错"
        assertEquals(shortTitle, shortTitle.preventCjkWidow())
        assertFalse(shortTitle.preventCjkWidow().contains('\u2060'))
    }

    @Test
    fun `leaves pure English strings untouched`() {
        val englishTitle = "Habits, Mood & On-Demand AI"
        assertEquals(englishTitle, englishTitle.preventCjkWidow())
        assertFalse(englishTitle.preventCjkWidow().contains('\u2060'))
    }

    @Test
    fun `leaves multiline strings containing newline untouched`() {
        val multiline = "第一行标题\n第二行比较长的副标题"
        assertEquals(multiline, multiline.preventCjkWidow())
    }
}
