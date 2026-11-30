package com.vita.healthtracker.ui.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.vita.healthtracker.ui.screens.account.AccountAuthScreen
import com.vita.healthtracker.ui.screens.exercise.ExerciseDetailScreen
import com.vita.healthtracker.ui.screens.garmin.GarminDataDetailScreen
import com.vita.healthtracker.ui.screens.help.HelpScreen
import com.vita.healthtracker.ui.screens.life.HabitDetailScreen
import com.vita.healthtracker.ui.screens.life.LifeScreen
import com.vita.healthtracker.ui.screens.life.MoodJournalScreen
import com.vita.healthtracker.ui.screens.life.SleepDayDetailScreen
import com.vita.healthtracker.ui.screens.life.SleepDetailScreen
import com.vita.healthtracker.ui.screens.onboarding.OnboardingScreen
import com.vita.healthtracker.ui.screens.settings.PrivacyAndLegalScreen
import com.vita.healthtracker.ui.screens.settings.SettingsScreen
import com.vita.healthtracker.ui.screens.stats.StatsScreen
import com.vita.healthtracker.ui.screens.today.BodyBatteryDetailScreen
import com.vita.healthtracker.ui.screens.today.TodayScreen
import com.vita.healthtracker.ui.screens.trends.TrendsScreen

const val ROUTE_HELP = "help"
const val ROUTE_ONBOARDING = "onboarding"
const val ROUTE_PRIVACY_LEGAL = "privacy_legal"

@androidx.compose.material3.ExperimentalMaterial3Api
@Composable
fun VitaNavHost(
    navController: NavHostController,
) {
    NavHost(navController = navController, startDestination = TopDestination.Today.route) {
        composable(TopDestination.Today.route) { TodayScreen(navController) }
        composable(TopDestination.Record.route) { LifeScreen(navController) }
        composable(TopDestination.Data.route) { StatsScreen(navController) }
        composable(TopDestination.Trends.route) { TrendsScreen(navController) }

        // Settings entry from Today top-right gear or deep-link (e.g. "settings?section=ai").
        composable(
            route = "settings?section={section}",
            arguments = listOf(
                navArgument("section") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) { backStackEntry ->
            SettingsScreen(
                navController = navController,
                initialSection = backStackEntry.arguments?.getString("section"),
            )
        }

        composable("account_auth") {
            AccountAuthScreen(onBack = { navController.popBackStack() })
        }

        composable(
            route = "exercise/{id}",
            arguments = listOf(navArgument("id") { type = NavType.StringType })
        ) { backStackEntry ->
            val rawId = backStackEntry.arguments?.getString("id") ?: return@composable
            val id = Uri.decode(rawId)
            ExerciseDetailScreen(exerciseId = id, onBack = { navController.popBackStack() })
        }

        composable("sleep_detail") {
            SleepDetailScreen(
                onBack = { navController.popBackStack() },
                onOpenDay = { date -> navController.navigate("sleep_day/$date") },
            )
        }

        composable(
            route = "sleep_day/{date}",
            arguments = listOf(navArgument("date") { type = NavType.StringType })
        ) { backStackEntry ->
            val date = backStackEntry.arguments?.getString("date") ?: return@composable
            SleepDayDetailScreen(dateText = date, onBack = { navController.popBackStack() })
        }

        composable(
            route = "body_battery?date={date}",
            arguments = listOf(
                navArgument("date") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                },
            ),
        ) {
            BodyBatteryDetailScreen(onBack = { navController.popBackStack() })
        }

        composable("habit_detail") {
            HabitDetailScreen(onBack = { navController.popBackStack() })
        }

        composable("mood_journal") {
            MoodJournalScreen(onBack = { navController.popBackStack() })
        }

        composable(
            route = "garmin_day/{date}",
            arguments = listOf(navArgument("date") { type = NavType.StringType })
        ) { backStackEntry ->
            val date = backStackEntry.arguments?.getString("date") ?: return@composable
            GarminDataDetailScreen(dateText = date, onBack = { navController.popBackStack() })
        }

        composable(ROUTE_HELP) {
            HelpScreen(
                onBack = { navController.popBackStack(ROUTE_HELP, inclusive = true) },
                onReplayOnboarding = {
                    navController.navigate(ROUTE_ONBOARDING) { launchSingleTop = true }
                },
                onOpenAccountAuth = {
                    navController.navigate("account_auth") { launchSingleTop = true }
                },
            )
        }

        composable(ROUTE_ONBOARDING) {
            OnboardingScreen(
                isReplay = true,
                onFinish = { navController.popBackStack(ROUTE_ONBOARDING, inclusive = true) },
                onOpenAccountAuth = {
                    navController.navigate("account_auth") {
                        popUpTo(ROUTE_ONBOARDING) { inclusive = true }
                        launchSingleTop = true
                    }
                },
            )
        }

        composable(ROUTE_PRIVACY_LEGAL) {
            PrivacyAndLegalScreen(
                onBack = { navController.popBackStack(ROUTE_PRIVACY_LEGAL, inclusive = true) },
                applySystemBarsPadding = true,
            )
        }
    }
}
