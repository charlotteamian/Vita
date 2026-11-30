package com.vita.healthtracker.ui.screens.help

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingAndHelpContentPolicyTest {

    @Test
    fun `onboarding and help files never mention badge system`() {
        val checkedFiles = listOf(
            "src/main/java/com/vita/healthtracker/domain/OnboardingCatalog.kt",
            "src/main/java/com/vita/healthtracker/domain/HelpCenterCatalog.kt",
            "src/main/java/com/vita/healthtracker/ui/screens/onboarding/OnboardingScreen.kt",
            "src/main/java/com/vita/healthtracker/ui/screens/onboarding/OnboardingViewModel.kt",
            "src/main/java/com/vita/healthtracker/ui/screens/help/HelpScreen.kt",
        )
        val forbiddenTerms = listOf("徽章", "勋章", "badge", "Badge")

        checkedFiles.forEach { path ->
            val content = projectFile(path).readText()
            forbiddenTerms.forEach { term ->
                assertFalse("$path must not contain $term", content.contains(term))
            }
        }

        val stringsXml = projectFile("src/main/res/values/strings.xml").readText()
        val sectionMarker = "新手教程与使用帮助 (Onboarding & Help Center)"
        assertTrue(stringsXml.contains(sectionMarker))
        val newStringsSection = stringsXml.substringAfter(sectionMarker)
        forbiddenTerms.forEach { term ->
            assertFalse("Onboarding/Help strings must not contain $term", newStringsSection.contains(term))
        }
    }

    @Test
    fun `onboarding help settings and privacy composables contain no hardcoded chinese string literals`() {
        val uiFiles = listOf(
            "src/main/java/com/vita/healthtracker/ui/screens/onboarding/OnboardingScreen.kt",
            "src/main/java/com/vita/healthtracker/ui/screens/help/HelpScreen.kt",
            "src/main/java/com/vita/healthtracker/ui/screens/settings/SettingsScreen.kt",
            "src/main/java/com/vita/healthtracker/ui/screens/settings/PrivacyAndLegalScreen.kt",
            "src/main/java/com/vita/healthtracker/ui/screens/settings/AppUpdateCard.kt",
        )
        val stringLiteralWithCjk = Regex("\"[^\"]*[\\u4E00-\\u9FFF][^\"]*\"")

        uiFiles.forEach { path ->
            val codeWithoutComments = stripComments(projectFile(path).readText())
            val match = stringLiteralWithCjk.find(codeWithoutComments)
            assertTrue(
                "$path should use strings.xml instead of hardcoded UI string: ${match?.value}",
                match == null,
            )
        }
    }

    @Test
    fun `privacy copy accurately explains optional ai cloud boundary and removes lan bridge`() {
        val stringsXml = projectFile("src/main/res/values/strings.xml").readText()
        val enStringsXml = projectFile("src/main/res/values-en/strings.xml").readText()
        val newStringsSection = stringsXml.substringAfter("新手教程与使用帮助 (Onboarding & Help Center)")

        assertTrue(newStringsSection.contains("发送至你指定的模型服务"))
        assertTrue(newStringsSection.contains("不包含内容"))
        assertFalse(newStringsSection.contains("AI 完全不上云"))
        assertFalse(newStringsSection.contains("AI 100% 离线"))

        val forbiddenLegacyCopy = listOf(
            "Mac 桥接",
            "Mac 局域网",
            "桥接口令",
            "本地存储,不上云",
            "不上传任何信息到云端",
        )
        forbiddenLegacyCopy.forEach { term ->
            assertFalse("strings.xml must not contain outdated claim: $term", stringsXml.contains(term))
        }
        assertFalse("English strings must not mention LAN bridge", enStringsXml.contains("LAN bridge", ignoreCase = true))
    }

    @Test
    fun `english strings xml translates every key from default strings xml`() {
        val keyRegex = Regex("""<string\s+name="([^"]+)"""")
        val zhKeys = keyRegex.findAll(projectFile("src/main/res/values/strings.xml").readText())
            .map { it.groupValues[1] }
            .toSet()
        val enKeys = keyRegex.findAll(projectFile("src/main/res/values-en/strings.xml").readText())
            .map { it.groupValues[1] }
            .toSet()

        assertTrue("Expected default strings.xml keys", zhKeys.isNotEmpty())
        assertEquals("values-en/strings.xml keys must match values/strings.xml", zhKeys, enKeys)
    }

    @Test
    fun `main activity gates onboarding cleanly handles rationale flag secure and settings links`() {
        val mainActivity = projectFile("src/main/java/com/vita/healthtracker/MainActivity.kt").readText()
        val settingsScreen = projectFile("src/main/java/com/vita/healthtracker/ui/screens/settings/SettingsScreen.kt").readText()
        val navHost = projectFile("src/main/java/com/vita/healthtracker/ui/navigation/VitaNavHost.kt").readText()
        val onboardingScreen = projectFile("src/main/java/com/vita/healthtracker/ui/screens/onboarding/OnboardingScreen.kt").readText()

        assertTrue(mainActivity.contains("OnboardingGateState.Loading"))
        assertTrue(mainActivity.contains("OnboardingGateState.Required"))
        assertTrue(mainActivity.contains("OnboardingGateState.Completed"))
        assertTrue(mainActivity.contains("if (currentDestination == null) return@LaunchedEffect"))
        assertTrue(mainActivity.contains("ACTION_SHOW_PERMISSIONS_RATIONALE"))
        assertTrue(mainActivity.contains("android.intent.action.VIEW_PERMISSION_USAGE"))
        assertTrue(mainActivity.contains("FLAG_SECURE"))
        assertFalse(
            "MainActivity must not launch ACTIVITY_RECOGNITION permission popup on cold start",
            stripComments(mainActivity).contains("ACTIVITY_RECOGNITION"),
        )
        assertTrue(settingsScreen.contains("ROUTE_HELP"))
        assertTrue(settingsScreen.contains("ROUTE_PRIVACY_LEGAL"))
        assertTrue(navHost.contains("popBackStack(ROUTE_HELP, inclusive = true)"))
        assertTrue(navHost.contains("popBackStack(ROUTE_ONBOARDING, inclusive = true)"))
        assertTrue(navHost.contains("popBackStack(ROUTE_PRIVACY_LEGAL, inclusive = true)"))
        assertTrue(navHost.contains("Uri.decode("))
        assertTrue(onboardingScreen.contains("BackHandler("))
    }

    private fun stripComments(source: String): String =
        source
            .replace(Regex("/\\*[\\s\\S]*?\\*/"), "")
            .replace(Regex("//.*"), "")

    private fun projectFile(path: String): File {
        val moduleFile = File(path)
        if (moduleFile.exists()) return moduleFile
        return File("app/$path")
    }
}
