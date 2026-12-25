package com.example

import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryBooks
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.common.configureAppCheck
import com.example.core.glass.FloatingGlassNavCapsule
import com.example.core.glass.FloatingGlassNavRail
import com.example.core.glass.NavDestination
import com.example.core.glass.StudioBackdropCanvas
import com.example.data.model.AppearanceSettings
import com.example.data.repository.AppContainer
import com.example.feature.aistudio.AiStudioScreen
import com.example.feature.aistudio.AiStudioViewModel
import com.example.feature.cloud.CloudSyncScreen
import com.example.feature.controller.ControllerScreen
import com.example.feature.controller.ControllerViewModel
import com.example.feature.emulator.EmulatorCenterScreen
import com.example.feature.emulator.GraphicsGuideScreen
import com.example.feature.home.HomeScreen
import com.example.feature.home.HomeViewModel
import com.example.feature.library.LibraryScreen
import com.example.feature.library.LibraryViewModel
import com.example.feature.saves.SavesScreen
import com.example.feature.saves.SavesViewModel
import com.example.feature.settings.SettingsScreen
import com.example.ui.theme.DDLauncherTheme
import com.example.ui.theme.LocalDDTokens

object Routes {
    const val HOME = "home"
    const val LIBRARY = "library"
    const val SAVES = "saves"
    const val SETTINGS = "settings"
    const val EMULATOR_CENTER = "emulator_center"
    const val GRAPHICS_GUIDE = "graphics_guide"
    const val CONTROLLER_CENTER = "controller_center"
    const val AI_STUDIO = "ai_studio"
    const val CLOUD_SYNC = "cloud_sync"
}

class MainActivity : ComponentActivity() {
    private lateinit var container: AppContainer
    private lateinit var controllerViewModel: ControllerViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before Compose UI, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        container = AppContainer(this)
        controllerViewModel = ControllerViewModel(applicationContext)

        setContent {
            val settings by container.preferences.settingsFlow.collectAsStateWithLifecycle(
                initialValue = AppearanceSettings()
            )
            DDLauncherTheme(settings = settings) {
                DDLauncherApp(
                    container = container,
                    settings = settings,
                    controllerViewModel = controllerViewModel
                )
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (::controllerViewModel.isInitialized) {
            controllerViewModel.onKeyEvent(event)
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        if (::controllerViewModel.isInitialized) {
            controllerViewModel.onMotionEvent(event)
        }
        return super.dispatchGenericMotionEvent(event)
    }
}

@Composable
private fun DDLauncherApp(
    container: AppContainer,
    settings: AppearanceSettings,
    controllerViewModel: ControllerViewModel
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val tokens = LocalDDTokens.current

    val primaryDestinations = remember {
        listOf(
            NavDestination(Routes.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
            NavDestination(Routes.LIBRARY, "Library", Icons.Rounded.LibraryBooks, Icons.Outlined.LibraryBooks),
            NavDestination(Routes.SAVES, "Saves", Icons.Rounded.Save, Icons.Outlined.Save),
            NavDestination(Routes.SETTINGS, "Settings", Icons.Rounded.Settings, Icons.Outlined.Settings)
        )
    }
    val showTopLevelNav = currentRoute in primaryDestinations.map { it.route }

    val navigatePrimary: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val context = androidx.compose.ui.platform.LocalContext.current
    val homeVm: HomeViewModel = viewModel(factory = HomeViewModel.factory(context, container))
    val libraryVm: LibraryViewModel = viewModel(factory = LibraryViewModel.factory(context, container))
    val savesVm: SavesViewModel = viewModel(factory = SavesViewModel.factory(container))
    val latestLaunch by container.emulatorRepository.latestLaunch.collectAsStateWithLifecycle(initialValue = null)

    StudioBackdropCanvas {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp && maxWidth > maxHeight

        val navHostContent: @Composable (PaddingValues) -> Unit = { bottomPad ->
            NavHost(
                navController = navController,
                startDestination = Routes.HOME,
                enterTransition = { fadeIn(tween(tokens.durationMs(200))) },
                exitTransition = { fadeOut(tween(tokens.durationMs(180))) }
            ) {
                composable(Routes.HOME) {
                    HomeScreen(
                        viewModel = homeVm,
                        onOpenLibrary = { navigatePrimary(Routes.LIBRARY) },
                        onOpenSaves = { navigatePrimary(Routes.SAVES) },
                        onOpenSettings = { navigatePrimary(Routes.SETTINGS) },
                        onOpenEmulatorCenter = { navController.navigate(Routes.EMULATOR_CENTER) },
                        onOpenControllerCenter = { navController.navigate(Routes.CONTROLLER_CENTER) },
                        onOpenAiStudio = { navController.navigate(Routes.AI_STUDIO) },
                        contentBottomPadding = bottomPad
                    )
                }
                composable(Routes.LIBRARY) {
                    LibraryScreen(
                        viewModel = libraryVm,
                        contentBottomPadding = bottomPad
                    )
                }
                composable(Routes.SAVES) {
                    SavesScreen(
                        viewModel = savesVm,
                        contentBottomPadding = bottomPad
                    )
                }
                composable(Routes.SETTINGS) {
                    SettingsScreen(
                        container = container,
                        settings = settings,
                        onOpenEmulatorCenter = { navController.navigate(Routes.EMULATOR_CENTER) },
                        onOpenGraphicsGuide = { navController.navigate(Routes.GRAPHICS_GUIDE) },
                        onOpenControllerCenter = { navController.navigate(Routes.CONTROLLER_CENTER) },
                        onOpenAiStudio = { navController.navigate(Routes.AI_STUDIO) },
                        onOpenCloudSync = { navController.navigate(Routes.CLOUD_SYNC) },
                        contentBottomPadding = bottomPad
                    )
                }
                composable(Routes.EMULATOR_CENTER) {
                    EmulatorCenterScreen(
                        container = container,
                        settings = settings,
                        latestLaunch = latestLaunch,
                        onBack = { navController.popBackStack() },
                        onOpenGraphicsGuide = { navController.navigate(Routes.GRAPHICS_GUIDE) }
                    )
                }
                composable(Routes.GRAPHICS_GUIDE) {
                    GraphicsGuideScreen(
                        container = container,
                        settings = settings,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Routes.CONTROLLER_CENTER) {
                    ControllerScreen(
                        viewModel = controllerViewModel,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Routes.AI_STUDIO) {
                    val aiStudioVm: AiStudioViewModel = viewModel(
                        factory = AiStudioViewModel.factory(context, container)
                    )
                    AiStudioScreen(
                        viewModel = aiStudioVm,
                        onBack = { navController.popBackStack() }
                    )
                }
                composable(Routes.CLOUD_SYNC) {
                    CloudSyncScreen(
                        container = container,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
        }

        if (useRail && showTopLevelNav) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .safeDrawingPadding()
                        .padding(start = 12.dp, top = 12.dp, bottom = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    FloatingGlassNavRail(
                        destinations = primaryDestinations,
                        currentRoute = currentRoute,
                        onNavigate = navigatePrimary
                    )
                }
                Box(modifier = Modifier.weight(1f)) {
                    navHostContent(PaddingValues(bottom = 24.dp))
                }
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                navHostContent(PaddingValues(bottom = 104.dp))
                if (showTopLevelNav) {
                    FloatingGlassNavCapsule(
                        destinations = primaryDestinations,
                        currentRoute = currentRoute,
                        onNavigate = navigatePrimary,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
    }
    }
}
