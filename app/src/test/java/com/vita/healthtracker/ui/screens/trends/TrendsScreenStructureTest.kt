package com.vita.healthtracker.ui.screens.trends

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrendsScreenStructureTest {

    @Test
    fun `trend page guides unconfigured users to ai setup and uses ai sections without local trend cards`() {
        val screen = projectFile("src/main/java/com/vita/healthtracker/ui/screens/trends/TrendsScreen.kt").readText()
        val viewModel = projectFile("src/main/java/com/vita/healthtracker/ui/screens/trends/TrendsViewModel.kt").readText()
        val zhStrings = projectFile("src/main/res/values/strings_screens.xml").readText()
        val enStrings = projectFile("src/main/res/values-en/strings_screens.xml").readText()

        assertTrue(screen.contains("AiSetupGuideCard"))
        assertTrue(screen.contains("settings?section=ai"))
        assertTrue(screen.contains("AiConsentDialog"))
        assertTrue(screen.contains("longTermFindings"))
        assertTrue(screen.contains("recentPatterns"))
        assertTrue(viewModel.contains("isConfiguredFlow"))
        assertTrue(viewModel.contains("aiConsentAccepted"))

        assertTrue(zhStrings.contains("多年变化"))
        assertTrue(zhStrings.contains("这段时间的规律"))
        assertTrue(zhStrings.contains("前往配置 AI"))
        assertTrue(enStrings.contains("Multi-Year Trends"))
        assertTrue(enStrings.contains("Configure AI in Settings"))

        assertFalse(screen.contains("LongTermTrendCard("))
        assertFalse(viewModel.contains("LongTermTrendAnalyzer"))
        assertFalse(screen.contains("charlotte", ignoreCase = true))
        assertFalse(viewModel.contains("charlotte", ignoreCase = true))
        assertFalse(screen.contains("Mac 桥接"))
    }

    private fun projectFile(path: String): File {
        val moduleFile = File(path)
        if (moduleFile.exists()) return moduleFile
        return File("app/$path")
    }
}
