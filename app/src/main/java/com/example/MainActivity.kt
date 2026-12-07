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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.KasirDatabase
import com.example.data.local.SessionPreferences
import com.example.sync.SyncCoordinator
import com.example.ui.components.BusyOverlayDialog
import com.example.ui.screens.DatabaseModeSelectionScreen
import com.example.ui.screens.KasirMainScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.OwnerMainScreen
import com.example.ui.screens.SetupDatabaseScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.KasirKuTheme
import com.example.ui.viewmodel.KasirViewModel
import com.example.util.configureAppCheck
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

object KasirRoutes {
    const val ROUTE_SPLASH = "splash"
    const val ROUTE_MODE_SELECT = "mode_select"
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

    override fun onDestroy() {
        if (isFinishing && KasirApplication.isActiveProcessDemoSession) {
            val appContext = applicationContext
            KasirApplication.isActiveProcessDemoSession = false
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    val prefs = SessionPreferences(appContext)
                    val sess = prefs.sessionFlow.first()
                    if (sess.isDemoMode) {
                        val dao = KasirDatabase.getInstance(appContext).kasirDao()
                        dao.clearSalesReturns()
                        dao.clearPromoVouchers()
                        dao.clearTransactions()
                        dao.clearCashFlows()
                        dao.clearTutupKasir()
                        dao.clearStockMovements()
                        dao.clearStockOpnames()
                        dao.clearSuppliers()
                        dao.clearProducts()
                        dao.clearCustomers()
                        dao.clearUsers()
                        dao.clearProductDiscounts()
                        dao.clearActivityLogs()
                        prefs.disconnectDatabase()
                    }
                }
            }
        }
        super.onDestroy()
    }
}

@Composable
fun KasirKuApp(viewModel: KasirViewModel = viewModel()) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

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

    LaunchedEffect(Unit) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    // Auto-open Mode Selection landing page automatically whenever database is disconnected
    LaunchedEffect(sessionState.isDatabaseConnected, sessionState.databaseId, currentRoute) {
        val dbDisconnected = !sessionState.isDatabaseConnected || sessionState.databaseId.isBlank()
        if (dbDisconnected &&
            currentRoute != null &&
            currentRoute != KasirRoutes.ROUTE_SPLASH &&
            currentRoute != KasirRoutes.ROUTE_MODE_SELECT &&
            currentRoute != KasirRoutes.ROUTE_SETUP
        ) {
            navController.navigate(KasirRoutes.ROUTE_MODE_SELECT) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    val smoothEasing = remember { CubicBezierEasing(0.22f, 1f, 0.36f, 1f) }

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
                    onSelectCloudSetup = {
                        navController.navigate(KasirRoutes.ROUTE_SETUP)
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
                            navController.navigate(KasirRoutes.ROUTE_MODE_SELECT) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    }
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
                    },
                    onExitDemoToSetup = {
                        navController.navigate(KasirRoutes.ROUTE_MODE_SELECT) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }

            composable(KasirRoutes.ROUTE_OWNER_MAIN) {
                OwnerMainScreen(
                    viewModel = viewModel,
                    onLogout = {
                        val target = if (sessionState.isDemoMode) {
                            KasirRoutes.ROUTE_MODE_SELECT
                        } else {
                            KasirRoutes.ROUTE_LOGIN
                        }
                        navController.navigate(target) {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                    onExitDemoToSetup = {
                        navController.navigate(KasirRoutes.ROUTE_MODE_SELECT) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }

            composable(KasirRoutes.ROUTE_KASIR_MAIN) {
                KasirMainScreen(
                    viewModel = viewModel,
                    onLogout = {
                        val target = if (sessionState.isDemoMode) {
                            KasirRoutes.ROUTE_MODE_SELECT
                        } else {
                            KasirRoutes.ROUTE_LOGIN
                        }
                        navController.navigate(target) {
                            popUpTo(0) { inclusive = true }
                        }
                    },
                    onExitDemoToSetup = {
                        navController.navigate(KasirRoutes.ROUTE_MODE_SELECT) {
                            popUpTo(0) { inclusive = true }
                        }
                    }
                )
            }
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 12.dp)
        )

        BusyOverlayDialog(isBusy = isBusy, message = busyMessage)
    }
}
