package com.vita.healthtracker

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.vita.healthtracker.data.prefs.ThemeMode
import com.vita.healthtracker.domain.OnboardingGateState
import com.vita.healthtracker.ui.navigation.ROUTE_ONBOARDING
import com.vita.healthtracker.ui.navigation.ROUTE_PRIVACY_LEGAL
import com.vita.healthtracker.ui.navigation.TopDestination
import com.vita.healthtracker.ui.navigation.VitaNavHost
import com.vita.healthtracker.ui.screens.onboarding.OnboardingScreen
import com.vita.healthtracker.ui.screens.onboarding.OnboardingViewModel
import com.vita.healthtracker.ui.screens.settings.PrivacyAndLegalScreen
import com.vita.healthtracker.ui.theme.VitaTheme
import com.vita.healthtracker.ui.vitaViewModel

@androidx.compose.material3.ExperimentalMaterial3Api
class MainActivity : ComponentActivity() {

    private var showPermissionRationale by mutableStateOf(false)
    private var launchedForRationale by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        val rationale = isPermissionRationaleIntent(intent)
        showPermissionRationale = rationale
        launchedForRationale = rationale

        // Never pop an ACTIVITY_RECOGNITION dialog on cold launch; only resume silently if already granted.
        resumeStepSensorIfPermitted()

        val settingsPreferences = (application as VitaApplication).container.settingsPreferences

        setContent {
            val themeMode by settingsPreferences.themeMode.collectAsStateWithLifecycle(
                initialValue = ThemeMode.DARK,
            )
            val privacyScreenEnabled by settingsPreferences.privacyScreenEnabled.collectAsStateWithLifecycle(
                initialValue = false,
            )

            LaunchedEffect(privacyScreenEnabled) {
                if (privacyScreenEnabled) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                }
            }

            VitaTheme(themeMode = themeMode) {
                if (showPermissionRationale) {
                    PrivacyAndLegalScreen(
                        onBack = {
                            if (launchedForRationale) {
                                finish()
                            } else {
                                showPermissionRationale = false
                            }
                        },
                        applySystemBarsPadding = true,
                    )
                } else {
                    VitaApp()
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (isPermissionRationaleIntent(intent)) {
            showPermissionRationale = true
        }
    }

    private fun resumeStepSensorIfPermitted() {
        val sensor = (application as VitaApplication).container.stepSensorManager
        if (sensor.isAvailable && sensor.hasActivityRecognitionPermission()) {
            sensor.startListening()
        }
    }

    private fun isPermissionRationaleIntent(intent: Intent?): Boolean = when (intent?.action) {
        ACTION_SHOW_PERMISSIONS_RATIONALE,
        ACTION_VIEW_PERMISSION_USAGE -> true
        else -> false
    }

    companion object {
        private const val ACTION_SHOW_PERMISSIONS_RATIONALE = "androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE"
        private const val ACTION_VIEW_PERMISSION_USAGE = "android.intent.action.VIEW_PERMISSION_USAGE"
    }
}

@androidx.compose.material3.ExperimentalMaterial3Api
@Composable
private fun VitaApp() {
    val onboardingVm = vitaViewModel<OnboardingViewModel>()
    val gateState by onboardingVm.gateState.collectAsStateWithLifecycle()
    var pendingPostOnboardingRoute by rememberSaveable { mutableStateOf<String?>(null) }

    when (gateState) {
        OnboardingGateState.Loading -> {
            // Keep theme background while DataStore emits to avoid flashing Onboarding for returning users.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            )
        }

        OnboardingGateState.Required -> {
            OnboardingScreen(
                isReplay = false,
                onFinish = {
                    pendingPostOnboardingRoute = null
                    onboardingVm.completeOnboarding()
                },
                onOpenAccountAuth = {
                    pendingPostOnboardingRoute = "account_auth"
                    onboardingVm.completeOnboarding()
                },
            )
        }

        OnboardingGateState.Completed -> {
            VitaMainShell(
                pendingRoute = pendingPostOnboardingRoute,
                onPendingRouteConsumed = { pendingPostOnboardingRoute = null },
            )
        }
    }
}

@androidx.compose.material3.ExperimentalMaterial3Api
@Composable
private fun VitaMainShell(
    pendingRoute: String?,
    onPendingRouteConsumed: () -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val showBottomBar = currentDestination?.route != ROUTE_ONBOARDING &&
        currentDestination?.route != ROUTE_PRIVACY_LEGAL

    LaunchedEffect(pendingRoute, currentDestination) {
        val target = pendingRoute ?: return@LaunchedEffect
        if (currentDestination == null) return@LaunchedEffect
        navController.navigate(target) {
            launchSingleTop = true
        }
        onPendingRouteConsumed()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                    contentColor = MaterialTheme.colorScheme.primary,
                ) {
                    TopDestination.entries.forEach { dest ->
                        val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                navController.navigate(dest.route) {
                                    popUpTo(navController.graph.startDestinationId) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) dest.selectedIcon else dest.icon,
                                    contentDescription = null,
                                )
                            },
                            label = { Text(stringResource(dest.labelRes)) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.primary,
                                selectedTextColor = MaterialTheme.colorScheme.primary,
                                indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                        )
                    }
                }
            }
        }
    ) { innerPadding: PaddingValues ->
        Box(modifier = if (showBottomBar) Modifier.padding(innerPadding) else Modifier) {
            VitaNavHost(navController = navController)
        }
    }
}
