package com.vita.healthtracker.domain

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class BayesianCycleModelTest {

    @Test
    fun `safe day status uses neutral low conception probability label`() {
        assertEquals("低受孕概率期", DayStatus.SAFE.labelCn)
        assertFalse(DayStatus.SAFE.labelCn.contains("安全期"))
    }

    @Test
    fun `source removes FDA and Natural Cycles marketing claims`() {
        val relative = "src/main/java/com/vita/healthtracker/domain/BayesianCycleModel.kt"
        val file = File(relative).takeIf { it.exists() } ?: File("app/$relative")
        val content = file.readText()
        assertFalse(content.contains("FDA"))
        assertFalse(content.contains("Natural Cycles"))
    }
}
