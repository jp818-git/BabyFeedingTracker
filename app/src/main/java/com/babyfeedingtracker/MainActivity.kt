package com.babyfeedingtracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.babyfeedingtracker.data.AppSettings
import com.babyfeedingtracker.ui.FeedingTheme
import com.babyfeedingtracker.ui.HomeScreen
import com.babyfeedingtracker.ui.OnboardingScreen
import com.babyfeedingtracker.ui.SettingsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as FeedingApp).container
        setContent {
            val settings: AppSettings? by container.settingsStore.settings
                .collectAsStateWithLifecycle(initialValue = null)
            FeedingTheme(glass = settings?.glassTheme ?: true) {
                AppNav(settings)
            }
        }
    }
}

@Composable
private fun AppNav(settings: AppSettings?) {
    val loaded = settings ?: return
    val startDestination = remember { if (loaded.onboarded) "home" else "onboarding" }
    val nav = rememberNavController()

    // No slide/fade between screens: transparent glass screens would overlap while animating.
    NavHost(
        navController = nav,
        startDestination = startDestination,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None }
    ) {
        composable("onboarding") {
            OnboardingScreen(onFinished = {
                nav.navigate("home") { popUpTo("onboarding") { inclusive = true } }
            })
        }
        composable("home") { HomeScreen(onOpenSettings = { nav.navigate("settings") }) }
        composable("settings") { SettingsScreen(onBack = { nav.popBackStack() }) }
    }
}
