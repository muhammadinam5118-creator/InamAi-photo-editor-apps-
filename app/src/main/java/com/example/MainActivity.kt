package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.local.AppDatabase
import com.example.data.local.UserPreferences
import com.example.data.repository.AiRepository
import com.example.data.repository.PhotoRepository
import com.example.ui.screens.ai_editor.AiEditorScreen
import com.example.ui.screens.auth.AuthScreen
import com.example.ui.screens.basic_editor.BasicEditorScreen
import com.example.ui.screens.home.HomeScreen
import com.example.ui.screens.my_photos.MyPhotosScreen
import com.example.ui.screens.settings.SettingsScreen
import com.example.ui.screens.splash.SplashScreen
import com.example.ui.theme.InamAiTheme
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

object NavRoutes {
    const val SPLASH = "splash"
    const val AUTH = "auth"
    const val HOME = "home"
    const val BASIC_EDITOR = "basic_editor"
    const val AI_EDITOR = "ai_editor"
    const val MY_PHOTOS = "my_photos"
    const val SETTINGS = "settings"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val database = AppDatabase.getInstance(applicationContext)
        val userPreferences = UserPreferences(applicationContext)
        val photoRepository = PhotoRepository(applicationContext, database.photoProjectDao())
        val aiRepository = AiRepository(applicationContext, database.aiUsageDao(), userPreferences)

        setContent {
            val isDarkMode by userPreferences.isDarkMode.collectAsStateWithLifecycle()
            val currentUser by userPreferences.currentUser.collectAsStateWithLifecycle()
            val isLoggedIn by userPreferences.isLoggedIn.collectAsStateWithLifecycle()

            InamAiTheme(darkTheme = isDarkMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()

                    NavHost(
                        navController = navController,
                        startDestination = NavRoutes.SPLASH
                    ) {
                        // 1. Splash Screen
                        composable(NavRoutes.SPLASH) {
                            SplashScreen(
                                onSplashFinished = {
                                    if (isLoggedIn) {
                                        navController.navigate(NavRoutes.HOME) {
                                            popUpTo(NavRoutes.SPLASH) { inclusive = true }
                                        }
                                    } else {
                                        navController.navigate(NavRoutes.AUTH) {
                                            popUpTo(NavRoutes.SPLASH) { inclusive = true }
                                        }
                                    }
                                }
                            )
                        }

                        // 2. Auth Screen (Login / Sign Up)
                        composable(NavRoutes.AUTH) {
                            AuthScreen(
                                userPreferences = userPreferences,
                                onAuthSuccess = {
                                    navController.navigate(NavRoutes.HOME) {
                                        popUpTo(NavRoutes.AUTH) { inclusive = true }
                                    }
                                }
                            )
                        }

                        // 3. Home Screen
                        composable(NavRoutes.HOME) {
                            HomeScreen(
                                userPreferences = userPreferences,
                                photoRepository = photoRepository,
                                onNavigateToBasicEditor = { presetId, uri ->
                                    val encodedUri = uri?.let { URLEncoder.encode(it.toString(), StandardCharsets.UTF_8.toString()) }
                                    val route = "${NavRoutes.BASIC_EDITOR}?presetId=${presetId ?: ""}&imageUri=${encodedUri ?: ""}"
                                    navController.navigate(route)
                                },
                                onNavigateToAiEditor = { presetId, uri, feature ->
                                    val encodedUri = uri?.let { URLEncoder.encode(it.toString(), StandardCharsets.UTF_8.toString()) }
                                    val route = "${NavRoutes.AI_EDITOR}?presetId=${presetId ?: ""}&imageUri=${encodedUri ?: ""}&initialFeature=${feature ?: "bg_remove"}"
                                    navController.navigate(route)
                                },
                                onNavigateToMyPhotos = {
                                    navController.navigate(NavRoutes.MY_PHOTOS)
                                },
                                onNavigateToSettings = {
                                    navController.navigate(NavRoutes.SETTINGS)
                                }
                            )
                        }

                        // 4. Basic Photo Editor Screen
                        composable(
                            route = "${NavRoutes.BASIC_EDITOR}?presetId={presetId}&imageUri={imageUri}",
                            arguments = listOf(
                                navArgument("presetId") {
                                    type = NavType.StringType
                                    defaultValue = ""
                                },
                                navArgument("imageUri") {
                                    type = NavType.StringType
                                    defaultValue = ""
                                }
                            )
                        ) { backStackEntry ->
                            val presetIdArg = backStackEntry.arguments?.getString("presetId")?.ifEmpty { null }
                            val imageUriRaw = backStackEntry.arguments?.getString("imageUri")?.ifEmpty { null }
                            val imageUri = imageUriRaw?.let { Uri.parse(URLDecoder.decode(it, StandardCharsets.UTF_8.toString())) }

                            BasicEditorScreen(
                                presetId = presetIdArg,
                                imageUri = imageUri,
                                photoRepository = photoRepository,
                                onNavigateBack = { navController.popBackStack() },
                                onProjectSaved = {
                                    navController.navigate(NavRoutes.MY_PHOTOS) {
                                        popUpTo(NavRoutes.HOME)
                                    }
                                }
                            )
                        }

                        // 5. AI Photo Editor Screen
                        composable(
                            route = "${NavRoutes.AI_EDITOR}?presetId={presetId}&imageUri={imageUri}&initialFeature={initialFeature}",
                            arguments = listOf(
                                navArgument("presetId") {
                                    type = NavType.StringType
                                    defaultValue = ""
                                },
                                navArgument("imageUri") {
                                    type = NavType.StringType
                                    defaultValue = ""
                                },
                                navArgument("initialFeature") {
                                    type = NavType.StringType
                                    defaultValue = "bg_remove"
                                }
                            )
                        ) { backStackEntry ->
                            val presetIdArg = backStackEntry.arguments?.getString("presetId")?.ifEmpty { null }
                            val imageUriRaw = backStackEntry.arguments?.getString("imageUri")?.ifEmpty { null }
                            val initialFeature = backStackEntry.arguments?.getString("initialFeature")?.ifEmpty { "bg_remove" }
                            val imageUri = imageUriRaw?.let { Uri.parse(URLDecoder.decode(it, StandardCharsets.UTF_8.toString())) }

                            AiEditorScreen(
                                presetId = presetIdArg,
                                imageUri = imageUri,
                                initialFeature = initialFeature,
                                userPreferences = userPreferences,
                                aiRepository = aiRepository,
                                photoRepository = photoRepository,
                                onNavigateBack = { navController.popBackStack() },
                                onProjectSaved = {
                                    navController.navigate(NavRoutes.MY_PHOTOS) {
                                        popUpTo(NavRoutes.HOME)
                                    }
                                }
                            )
                        }

                        // 6. My Photos Screen
                        composable(NavRoutes.MY_PHOTOS) {
                            MyPhotosScreen(
                                photoRepository = photoRepository,
                                onNavigateBack = { navController.popBackStack() }
                            )
                        }

                        // 7. Settings Screen
                        composable(NavRoutes.SETTINGS) {
                            SettingsScreen(
                                userPreferences = userPreferences,
                                aiRepository = aiRepository,
                                onNavigateBack = { navController.popBackStack() },
                                onLogout = {
                                    navController.navigate(NavRoutes.AUTH) {
                                        popUpTo(0) { inclusive = true }
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

