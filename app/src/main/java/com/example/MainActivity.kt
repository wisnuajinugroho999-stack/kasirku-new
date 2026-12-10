package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.sync.SyncCoordinator
import com.example.ui.components.BusyOverlayDialog
import com.example.ui.screens.DatabaseChoiceScreen
import com.example.ui.screens.DatabaseModeSelectionScreen
import com.example.ui.screens.KaryawanCodeConnectScreen
import com.example.ui.screens.KasirMainScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.OwnerMainScreen
import com.example.ui.screens.OwnerProfileOnboardingScreen
import com.example.ui.screens.SetupDatabaseScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.KasirKuTheme
import com.example.ui.viewmodel.KasirViewModel
import com.example.util.configureAppCheck

object KasirRoutes {
    const val ROUTE_SPLASH = "splash"
    const val ROUTE_MODE_SELECT = "mode_select"
    const val ROUTE_OWNER_PROFILE = "owner_profile"
    const val ROUTE_DATABASE_SELECT = "database_select"
    const val ROUTE_KARYAWAN_CONNECT = "karyawan_connect"
    const val ROUTE_SETUP = "setup_database"
    const val ROUTE_LOGIN = "login"
    const val ROUTE_OWNER_MAIN = "owner_main"
    const val ROUTE_KASIR_MAIN = "kasir_main"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge()
        setContent {
            KasirKuTheme {
                KasirKuApp()
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
    }

    override fun onResume() {
        super.onResume()
        SyncCoordinator.onAppForeground(applicationContext)
    }

    override fun onStop() {
        super.onStop()
        SyncCoordinator.onAppBackground(applicationContext)
    }
}

@Composable
fun KasirKuApp(viewModel: KasirViewModel = viewModel()) {
    val context = LocalContext.current
    val navController = rememberNavController()

    val sessionState by viewModel.sessionState.collectAsStateWithLifecycle()
    val currentBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = currentBackStackEntry?.destination?.route
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val busyMessage by viewModel.busyMessage.collectAsStateWithLifecycle()

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onAppForeground()
                Lifecycle.Event.ON_STOP -> viewModel.onAppBackground()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Ensure default internal phone storage only auto-initializes when not in role/karyawan/setup onboarding
    LaunchedEffect(sessionState.isDatabaseConnected, sessionState.databaseId, currentRoute) {
        val dbDisconnected = !sessionState.isDatabaseConnected || sessionState.databaseId.isBlank()
        if (dbDisconnected &&
            currentRoute != null &&
            currentRoute != KasirRoutes.ROUTE_SPLASH &&
            currentRoute != KasirRoutes.ROUTE_MODE_SELECT &&
            currentRoute != KasirRoutes.ROUTE_OWNER_PROFILE &&
            currentRoute != KasirRoutes.ROUTE_DATABASE_SELECT &&
            currentRoute != KasirRoutes.ROUTE_KARYAWAN_CONNECT &&
            currentRoute != KasirRoutes.ROUTE_SETUP
        ) {
            viewModel.enterLocalLimitedDatabase { destination ->
                val target = when (destination) {
                    com.example.data.remote.StartupDestination.OWNER_MAIN -> KasirRoutes.ROUTE_OWNER_MAIN
                    com.example.data.remote.StartupDestination.KASIR_MAIN -> KasirRoutes.ROUTE_KASIR_MAIN
                    else -> KasirRoutes.ROUTE_LOGIN
                }
                navController.navigate(target) {
                    popUpTo(0) { inclusive = true }
                }
            }
        }
    }

    val smoothEasing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }
    val navigateToRoleSelection: () -> Unit = {
        viewModel.resetRoleSelection {
            navController.navigate(KasirRoutes.ROUTE_MODE_SELECT) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(
            navController = navController,
            startDestination = KasirRoutes.ROUTE_SPLASH,
            enterTransition = {
                fadeIn(tween(260, easing = smoothEasing)) +
                    slideInHorizontally(tween(260, easing = smoothEasing)) { it / 16 } +
                    scaleIn(tween(260, easing = smoothEasing), initialScale = 0.985f)
            },
            exitTransition = {
                fadeOut(tween(200, easing = smoothEasing)) +
                    slideOutHorizontally(tween(220, easing = smoothEasing)) { -it / 24 }
            },
            popEnterTransition = {
                fadeIn(tween(260, easing = smoothEasing)) +
                    slideInHorizontally(tween(260, easing = smoothEasing)) { -it / 16 } +
                    scaleIn(tween(260, easing = smoothEasing), initialScale = 0.985f)
            },
            popExitTransition = {
                fadeOut(tween(200, easing = smoothEasing)) +
                    slideOutHorizontally(tween(220, easing = smoothEasing)) { it / 20 }
            }
        ) {
            composable(KasirRoutes.ROUTE_SPLASH) {
                SplashScreen(
                    onResolveDestination = { viewModel.resolveStartupDestination() },
                    onNavigateToModeSelect = {
                        navController.navigate(KasirRoutes.ROUTE_MODE_SELECT) {
                            popUpTo(KasirRoutes.ROUTE_SPLASH) { inclusive = true }
                        }
                    },
                    onNavigateToOwnerProfile = {
                        navController.navigate(KasirRoutes.ROUTE_OWNER_PROFILE) {
                            popUpTo(KasirRoutes.ROUTE_SPLASH) { inclusive = true }
                        }
                    },
                    onNavigateToDatabaseSelect = {
                        navController.navigate(KasirRoutes.ROUTE_DATABASE_SELECT) {
                            popUpTo(KasirRoutes.ROUTE_SPLASH) { inclusive = true }
                        }
                    },
                    onNavigateToKaryawanConnect = {
                        navController.navigate(KasirRoutes.ROUTE_KARYAWAN_CONNECT) {
                            popUpTo(KasirRoutes.ROUTE_SPLASH) { inclusive = true }
                        }
                    },
                    onNavigateToSetup = {
                        navController.navigate(KasirRoutes.ROUTE_SETUP) {
                            popUpTo(KasirRoutes.ROUTE_SPLASH) { inclusive = true }
                        }
                    },
                    onNavigateToLogin = {
                        navController.navigate(KasirRoutes.ROUTE_LOGIN) {
                            popUpTo(KasirRoutes.ROUTE_SPLASH) { inclusive = true }
                        }
                    },
                    onNavigateToOwnerMain = {
                        navController.navigate(KasirRoutes.ROUTE_OWNER_MAIN) {
                            popUpTo(KasirRoutes.ROUTE_SPLASH) { inclusive = true }
                        }
                    },
                    onNavigateToKasirMain = {
                        navController.navigate(KasirRoutes.ROUTE_KASIR_MAIN) {
                            popUpTo(KasirRoutes.ROUTE_SPLASH) { inclusive = true }
                        }
                    }
                )
            }

            composable(KasirRoutes.ROUTE_MODE_SELECT) {
                DatabaseModeSelectionScreen(
                    viewModel = viewModel,
                    onOwnerRoleSelected = { needsProfile ->
                        if (needsProfile) {
                            navController.navigate(KasirRoutes.ROUTE_OWNER_PROFILE)
                        } else {
                            navController.navigate(KasirRoutes.ROUTE_DATABASE_SELECT)
                        }
                    },
                    onKaryawanRoleSelected = {
                        navController.navigate(KasirRoutes.ROUTE_DATABASE_SELECT)
                    }
                )
            }

            composable(KasirRoutes.ROUTE_OWNER_PROFILE) {
                OwnerProfileOnboardingScreen(
                    viewModel = viewModel,
                    onBackToRoleSelect = navigateToRoleSelection,
                    onProfileSavedGoSetup = {
                        navController.navigate(KasirRoutes.ROUTE_DATABASE_SELECT) {
                            popUpTo(KasirRoutes.ROUTE_OWNER_PROFILE) { inclusive = true }
                        }
                    }
                )
            }

            composable(KasirRoutes.ROUTE_DATABASE_SELECT) {
                DatabaseChoiceScreen(
                    viewModel = viewModel,
                    onBackToRoleSelect = navigateToRoleSelection,
                    onKaryawanSupabaseSelected = {
                        navController.navigate(KasirRoutes.ROUTE_KARYAWAN_CONNECT)
                    },
                    onOwnerSetupSelected = {
                        navController.navigate(KasirRoutes.ROUTE_SETUP)
                    },
                    onNavigateToMain = { destination ->
                        val target = when (destination) {
                            com.example.data.remote.StartupDestination.OWNER_MAIN -> KasirRoutes.ROUTE_OWNER_MAIN
                            com.example.data.remote.StartupDestination.KASIR_MAIN -> KasirRoutes.ROUTE_KASIR_MAIN
                            com.example.data.remote.StartupDestination.KARYAWAN_CONNECT -> KasirRoutes.ROUTE_KARYAWAN_CONNECT
                            com.example.data.remote.StartupDestination.SETUP -> KasirRoutes.ROUTE_SETUP
                            else -> KasirRoutes.ROUTE_LOGIN
                        }
                        navController.navigate(target) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }

            composable(KasirRoutes.ROUTE_KARYAWAN_CONNECT) {
                KaryawanCodeConnectScreen(
                    viewModel = viewModel,
                    onBackToDatabaseSelect = {
                        if (!navController.popBackStack()) {
                            navController.navigate(KasirRoutes.ROUTE_DATABASE_SELECT) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    },
                    onConnectedToLogin = {
                        navController.navigate(KasirRoutes.ROUTE_LOGIN) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }

            composable(KasirRoutes.ROUTE_SETUP) {
                SetupDatabaseScreen(
                    viewModel = viewModel,
                    onNavigateToLogin = {
                        navController.navigate(KasirRoutes.ROUTE_LOGIN) {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                    onNavigateToMain = { destination ->
                        val target = when (destination) {
                            com.example.data.remote.StartupDestination.OWNER_MAIN -> KasirRoutes.ROUTE_OWNER_MAIN
                            com.example.data.remote.StartupDestination.KASIR_MAIN -> KasirRoutes.ROUTE_KASIR_MAIN
                            else -> KasirRoutes.ROUTE_LOGIN
                        }
                        navController.navigate(target) {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                    onBackToModeSelect = {
                        if (!navController.popBackStack()) {
                            navigateToRoleSelection()
                        }
                    },
                    onChooseRole = navigateToRoleSelection
                )
            }

            composable(KasirRoutes.ROUTE_LOGIN) {
                LoginScreen(
                    viewModel = viewModel,
                    onLoginSuccess = { user ->
                        val target = if (user.isOwner) {
                            KasirRoutes.ROUTE_OWNER_MAIN
                        } else {
                            KasirRoutes.ROUTE_KASIR_MAIN
                        }
                        navController.navigate(target) {
                            popUpTo(KasirRoutes.ROUTE_LOGIN) { inclusive = true }
                        }
                    },
                    onOpenSetup = {
                        navController.navigate(KasirRoutes.ROUTE_SETUP) {
                            popUpTo(KasirRoutes.ROUTE_LOGIN) { inclusive = true }
                        }
                    }
                )
            }

            composable(KasirRoutes.ROUTE_OWNER_MAIN) {
                OwnerMainScreen(
                    viewModel = viewModel,
                    onOpenRoleSelect = navigateToRoleSelection,
                    onLogout = {
                        navController.navigate(KasirRoutes.ROUTE_LOGIN) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }

            composable(KasirRoutes.ROUTE_KASIR_MAIN) {
                KasirMainScreen(
                    viewModel = viewModel,
                    onOpenRoleSelect = navigateToRoleSelection,
                    onLogout = {
                        navController.navigate(KasirRoutes.ROUTE_LOGIN) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }
        }

        BusyOverlayDialog(isBusy = isBusy, message = busyMessage)
    }
}
