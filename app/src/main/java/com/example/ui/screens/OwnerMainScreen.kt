package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Assignment
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RoomService
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.DashboardQuickMenu
import com.example.ui.components.OfflineModeBanner
import com.example.ui.components.SyncStatusPill
import com.example.ui.components.UserAvatar
import com.example.ui.theme.DangerRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.ui.viewmodel.KasirViewModel
import kotlinx.coroutines.launch

enum class OwnerPage(val title: String, val isDrawerRoot: Boolean) {
    DASHBOARD("Dashboard", true),
    POS("Transaksi (POS)", true),
    PRODUK("Manajemen Produk", true),
    DISKON("Pengaturan Diskon", true),
    PESANAN("Daftar Pesanan", true),
    RIWAYAT("Riwayat Transaksi", true),
    AI_PRODUK("AI Produk", true),
    GUDANG("Gudang", true),
    PELANGGAN("Pelanggan", true),
    MANAJEMEN_KASIR("Manajemen Karyawan", true),
    LOG_AKTIVITAS("Log Aktivitas Karyawan", true),
    LAPORAN_KEUANGAN("Laporan Keuangan", true),
    GENERATE_BARCODE("Generate Barcode / QR", true),
    LAYANAN("Layanan", true),
    ATUR_AKSES_CEPAT("Atur Akses Cepat", true),
    PENGATURAN("Pengaturan", true),
    CHECKOUT("Pembayaran", false)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OwnerMainScreen(
    viewModel: KasirViewModel,
    onLogout: () -> Unit,
    onExitDemoToSetup: () -> Unit = {},
    onOpenDeveloperMode: () -> Unit = {}
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val session by viewModel.sessionState.collectAsStateWithLifecycle()
    val storeSettings by viewModel.storeSettings.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var currentPage by remember { mutableStateOf(OwnerPage.DASHBOARD) }
    var showResetDemoDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = currentPage != OwnerPage.DASHBOARD || drawerState.isOpen) {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            currentPage == OwnerPage.CHECKOUT -> currentPage = OwnerPage.POS
            currentPage != OwnerPage.DASHBOARD -> currentPage = OwnerPage.DASHBOARD
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = PureWhite,
                modifier = Modifier
                    .width(300.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                // 1. Profil Header Owner
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    PrimaryBlueContainer.copy(alpha = 0.62f),
                                    PrimaryBlueContainer.copy(alpha = 0.22f)
                                )
                            )
                        )
                        .statusBarsPadding()
                        .padding(20.dp)
                ) {
                    UserAvatar(
                        fotoUrl = currentUser?.fotoUrl.orEmpty(),
                        name = currentUser?.nama ?: "Owner",
                        sizeDp = 62
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = currentUser?.nama ?: "Owner",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = SlateTextPrimary
                    )
                    Text(
                        text = session.connectionLabel.ifBlank { currentUser?.email.orEmpty() },
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextSecondary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = storeSettings.namaWarung,
                        style = MaterialTheme.typography.labelMedium,
                        color = PrimaryBlue
                    )
                    if (session.isDemoMode) {
                        Spacer(Modifier.height(8.dp))
                        Surface(
                            color = WarningAmberContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "MODE DEMO (FULL AKSES)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = WarningAmber,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = SlateBorder)
                Spacer(Modifier.height(8.dp))

                val drawerItems = listOf(
                    Triple(OwnerPage.DASHBOARD, Icons.Default.Dashboard, "drawer_dashboard"),
                    Triple(OwnerPage.POS, Icons.Default.PointOfSale, "drawer_pos"),
                    Triple(OwnerPage.PRODUK, Icons.Default.Inventory2, "drawer_produk"),
                    Triple(OwnerPage.DISKON, Icons.Default.LocalOffer, "drawer_diskon"),
                    Triple(OwnerPage.PESANAN, Icons.Default.ReceiptLong, "drawer_pesanan"),
                    Triple(OwnerPage.RIWAYAT, Icons.Default.History, "drawer_riwayat"),
                    Triple(OwnerPage.AI_PRODUK, Icons.Default.AutoAwesome, "drawer_ai_produk"),
                    Triple(OwnerPage.GUDANG, Icons.Default.LocalShipping, "drawer_gudang"),
                    Triple(OwnerPage.PELANGGAN, Icons.Default.People, "drawer_pelanggan"),
                    Triple(OwnerPage.MANAJEMEN_KASIR, Icons.Default.Group, "drawer_manajemen_kasir"),
                    Triple(OwnerPage.LOG_AKTIVITAS, Icons.Default.Assignment, "drawer_log_aktivitas"),
                    Triple(OwnerPage.LAPORAN_KEUANGAN, Icons.Default.Assessment, "drawer_laporan_keuangan"),
                    Triple(OwnerPage.GENERATE_BARCODE, Icons.Default.QrCode2, "drawer_generate_barcode"),
                    Triple(OwnerPage.LAYANAN, Icons.Default.RoomService, "drawer_layanan"),
                    Triple(OwnerPage.ATUR_AKSES_CEPAT, Icons.Default.DashboardCustomize, "drawer_atur_akses_cepat"),
                    Triple(OwnerPage.PENGATURAN, Icons.Default.Settings, "drawer_pengaturan")
                )

                drawerItems.forEach { (page, icon, tag) ->
                    NavigationDrawerItem(
                        label = { Text(page.title) },
                        selected = currentPage == page,
                        onClick = {
                            currentPage = page
                            scope.launch { drawerState.close() }
                        },
                        icon = { Icon(icon, contentDescription = null) },
                        colors = NavigationDrawerItemDefaults.colors(
                            selectedContainerColor = PrimaryBlueContainer,
                            selectedIconColor = PrimaryBlue,
                            selectedTextColor = PrimaryBlue
                        ),
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 2.dp)
                            .testTag(tag)
                    )
                }

                Spacer(Modifier.height(12.dp))
                if (session.isDemoMode) {
                    HorizontalDivider(color = SlateBorder)
                    NavigationDrawerItem(
                        label = { Text("Reset Demo", color = WarningAmber, fontWeight = FontWeight.SemiBold) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            showResetDemoDialog = true
                        },
                        icon = { Icon(Icons.Default.Refresh, contentDescription = null, tint = WarningAmber) },
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                            .testTag("drawer_reset_demo")
                    )
                    NavigationDrawerItem(
                        label = { Text("Keluar Demo (Setup)", color = SlateTextSecondary) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            viewModel.exitDemoToSetup(onExitDemoToSetup)
                        },
                        icon = { Icon(Icons.Default.ExitToApp, contentDescription = null, tint = SlateTextSecondary) },
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 2.dp)
                            .testTag("drawer_exit_demo")
                    )
                }
                HorizontalDivider(color = SlateBorder)
                NavigationDrawerItem(
                    label = { Text("Logout", color = DangerRed) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        viewModel.logout(onLogout)
                    },
                    icon = { Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = DangerRed) },
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    ) {
        Scaffold(
            containerColor = SlateBackground,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = PureWhite,
                        titleContentColor = SlateTextPrimary
                    ),
                    navigationIcon = {
                        if (currentPage.isDrawerRoot) {
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        if (drawerState.isOpen) drawerState.close() else drawerState.open()
                                    }
                                },
                                modifier = Modifier.testTag("owner_hamburger_button")
                            ) {
                                Icon(Icons.Default.Menu, contentDescription = "Menu Sidebar")
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    currentPage = if (currentPage == OwnerPage.CHECKOUT) OwnerPage.POS else OwnerPage.DASHBOARD
                                },
                                modifier = Modifier.testTag("owner_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                            }
                        }
                    },
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(currentPage.title, style = MaterialTheme.typography.titleLarge)
                        }
                    },
                    actions = {
                        if (!session.isDemoMode) {
                            SyncStatusPill(
                                syncStatus = syncStatus,
                                pendingCount = pendingSyncCount,
                                onClick = { viewModel.syncDatabase() }
                            )
                        }
                    }
                )
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = innerPadding.calculateTopPadding())
            ) {
                HorizontalDivider(color = SlateBorder.copy(alpha = 0.65f))
                OfflineModeBanner(
                    isOnline = isOnline,
                    pendingCount = pendingSyncCount,
                    isDemoMode = session.isDemoMode
                )
                AnimatedContent(
                    targetState = currentPage,
                    transitionSpec = {
                        val easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                        (fadeIn(tween(220, easing = easing)) +
                            scaleIn(tween(220, easing = easing), initialScale = 0.988f))
                            .togetherWith(fadeOut(tween(160, easing = easing)))
                    },
                    label = "owner_page_transition",
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) { page ->
                    when (page) {
                        OwnerPage.DASHBOARD -> DashboardScreen(
                            viewModel = viewModel,
                            onOpenQuickMenu = { menu ->
                                currentPage = when (menu) {
                                    DashboardQuickMenu.POS -> OwnerPage.POS
                                    DashboardQuickMenu.PRODUK -> OwnerPage.PRODUK
                                    DashboardQuickMenu.PESANAN -> OwnerPage.PESANAN
                                    DashboardQuickMenu.RIWAYAT -> OwnerPage.RIWAYAT
                                    DashboardQuickMenu.DISKON -> OwnerPage.DISKON
                                    DashboardQuickMenu.GUDANG -> OwnerPage.GUDANG
                                    DashboardQuickMenu.PELANGGAN -> OwnerPage.PELANGGAN
                                    DashboardQuickMenu.MANAJEMEN_KASIR -> OwnerPage.MANAJEMEN_KASIR
                                    DashboardQuickMenu.LOG_AKTIVITAS -> OwnerPage.LOG_AKTIVITAS
                                    DashboardQuickMenu.LAPORAN_KEUANGAN -> OwnerPage.LAPORAN_KEUANGAN
                                    DashboardQuickMenu.GENERATE_BARCODE -> OwnerPage.GENERATE_BARCODE
                                    DashboardQuickMenu.LAYANAN -> OwnerPage.LAYANAN
                                    DashboardQuickMenu.AI_PRODUK -> OwnerPage.AI_PRODUK
                                }
                            }
                        )
                        OwnerPage.AI_PRODUK -> AiProductScreen(
                            viewModel = viewModel,
                            onProductAdded = { currentPage = OwnerPage.PRODUK }
                        )
                        OwnerPage.GUDANG -> WarehouseScreen(viewModel = viewModel)
                        OwnerPage.POS -> PosScreen(
                            viewModel = viewModel,
                            onNavigateToCheckout = { currentPage = OwnerPage.CHECKOUT }
                        )
                        OwnerPage.CHECKOUT -> CheckoutScreen(
                            viewModel = viewModel,
                            onBack = { currentPage = OwnerPage.POS },
                            onOrderCompleted = { currentPage = OwnerPage.POS }
                        )
                        OwnerPage.PRODUK -> ProductManagementScreen(viewModel = viewModel, readOnly = false)
                        OwnerPage.DISKON -> DiscountManagementScreen(viewModel = viewModel)
                        OwnerPage.PESANAN -> PendingOrdersScreen(viewModel = viewModel)
                        OwnerPage.RIWAYAT -> TransactionHistoryScreen(viewModel = viewModel)
                        OwnerPage.PELANGGAN -> CustomerManagementScreen(viewModel = viewModel)
                        OwnerPage.MANAJEMEN_KASIR -> CashierManagementScreen(viewModel = viewModel)
                        OwnerPage.LOG_AKTIVITAS -> EmployeeActivityLogScreen(viewModel = viewModel)
                        OwnerPage.LAPORAN_KEUANGAN -> FinancialReportScreen(viewModel = viewModel)
                        OwnerPage.GENERATE_BARCODE -> BarcodeGeneratorScreen(viewModel = viewModel)
                        OwnerPage.LAYANAN -> LayananScreen(viewModel = viewModel)
                        OwnerPage.ATUR_AKSES_CEPAT -> AturAksesCepatScreen(viewModel = viewModel)
                        OwnerPage.PENGATURAN -> SettingsScreen(
                            viewModel = viewModel,
                            onLogout = { viewModel.logout(onLogout) },
                            onExitDemoToSetup = onExitDemoToSetup,
                            onOpenDeveloperMode = onOpenDeveloperMode
                        )
                    }
                }
            }
        }
    }

    if (showResetDemoDialog) {
        AlertDialog(
            onDismissRequest = { showResetDemoDialog = false },
            icon = { Icon(Icons.Default.Science, contentDescription = null, tint = WarningAmber) },
            title = { Text("Reset Mode Demo?") },
            text = { Text("Semua produk, stok gudang, supplier, transaksi, dan kas lokal di Mode Demo akan dikembalikan ke 0.") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDemoDialog = false
                        viewModel.resetDemo { currentPage = OwnerPage.DASHBOARD }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) { Text("Reset Demo") }
            },
            dismissButton = {
                TextButton(onClick = { showResetDemoDialog = false }) { Text("Batal") }
            }
        )
    }
}
