package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ExitToApp
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.LockClock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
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
import com.example.ui.components.CashFlowBottomSheet
import com.example.ui.components.OfflineModeBanner
import com.example.ui.components.ProfileCompletionPopupDialog
import com.example.ui.components.SyncStatusPill
import com.example.ui.components.UserAvatar
import com.example.ui.theme.DangerRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.ui.viewmodel.KasirViewModel
import com.example.util.Formatters
import kotlinx.coroutines.launch

private enum class KasirPage(val label: String, val shortLabel: String = label) {
    POS("Transaksi"),
    PRODUK("Produk"),
    DISKON("Pengaturan Diskon", "Diskon"),
    PESANAN("Daftar Pesanan", "Pesanan"),
    RIWAYAT("Riwayat"),
    KAS("Arus Kas", "Kas"),
    AI_PRODUK("AI Produk"),
    GUDANG("Gudang"),
    PELANGGAN("Pelanggan"),
    RETUR("Retur Penjualan", "Retur"),
    GENERATE_BARCODE("Generate Barcode / QR"),
    PUSAT_COIN("Pusat Coin", "Coin")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KasirMainScreen(
    viewModel: KasirViewModel,
    onLogout: () -> Unit,
    onExitDemoToSetup: () -> Unit = {}
) {
    val session by viewModel.sessionState.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val storeSettings by viewModel.storeSettings.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val profileSetupCompleted by viewModel.profileSetupCompleted.collectAsStateWithLifecycle()
    val savedOwnerProfile by viewModel.savedOwnerProfile.collectAsStateWithLifecycle()
    val localDailyUsed by viewModel.localDailyTransactionCount.collectAsStateWithLifecycle()

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    var selectedPage by remember { mutableStateOf(KasirPage.POS) }
    var isCheckoutOpen by remember { mutableStateOf(false) }
    var showResetDemoDialog by remember { mutableStateOf(false) }
    var showTutupKasirDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = drawerState.isOpen || isCheckoutOpen || selectedPage != KasirPage.POS) {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            isCheckoutOpen -> isCheckoutOpen = false
            selectedPage != KasirPage.POS -> selectedPage = KasirPage.POS
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !isCheckoutOpen,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = PureWhite,
                modifier = Modifier
                    .width(290.dp)
                    .verticalScroll(rememberScrollState())
            ) {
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
                        name = currentUser?.nama ?: "Karyawan",
                        sizeDp = 56
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = currentUser?.nama ?: "Karyawan",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = SlateTextPrimary
                    )
                    Text(
                        text = storeSettings.namaWarung,
                        style = MaterialTheme.typography.labelMedium,
                        color = PrimaryBlue
                    )
                }

                HorizontalDivider(color = SlateBorder)
                Spacer(Modifier.height(8.dp))

                val drawerItems = listOf(
                    Triple(KasirPage.POS, Icons.Default.PointOfSale, "kasir_drawer_pos"),
                    Triple(KasirPage.PRODUK, Icons.Default.Inventory2, "kasir_drawer_produk"),
                    Triple(KasirPage.DISKON, Icons.Default.LocalOffer, "kasir_drawer_diskon"),
                    Triple(KasirPage.PESANAN, Icons.Default.ReceiptLong, "kasir_drawer_pesanan"),
                    Triple(KasirPage.RIWAYAT, Icons.Default.History, "kasir_drawer_riwayat"),
                    Triple(KasirPage.KAS, Icons.Default.AccountBalanceWallet, "kasir_drawer_kas"),
                    Triple(KasirPage.AI_PRODUK, Icons.Default.AutoAwesome, "kasir_drawer_ai_produk"),
                    Triple(KasirPage.GUDANG, Icons.Default.LocalShipping, "kasir_drawer_gudang"),
                    Triple(KasirPage.PELANGGAN, Icons.Default.People, "kasir_drawer_pelanggan"),
                    Triple(KasirPage.RETUR, Icons.Default.AssignmentReturn, "kasir_drawer_retur"),
                    Triple(KasirPage.GENERATE_BARCODE, Icons.Default.QrCode2, "kasir_drawer_generate_barcode"),
                    Triple(KasirPage.PUSAT_COIN, Icons.Default.MonetizationOn, "kasir_drawer_pusat_coin")
                )

                drawerItems.forEach { (page, icon, tag) ->
                    NavigationDrawerItem(
                        label = { Text(page.label) },
                        selected = !isCheckoutOpen && selectedPage == page,
                        onClick = {
                            isCheckoutOpen = false
                            selectedPage = page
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
                HorizontalDivider(color = SlateBorder)
                NavigationDrawerItem(
                    label = { Text("Tutup Kasir (Shift)", color = PrimaryBlue, fontWeight = FontWeight.SemiBold) },
                    selected = false,
                    onClick = {
                        scope.launch { drawerState.close() }
                        showTutupKasirDialog = true
                    },
                    icon = { Icon(Icons.Default.LockClock, contentDescription = null, tint = PrimaryBlue) },
                    modifier = Modifier
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .testTag("kasir_drawer_tutup_kasir")
                )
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
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                    NavigationDrawerItem(
                        label = { Text("Keluar Demo (Setup)", color = SlateTextSecondary) },
                        selected = false,
                        onClick = {
                            scope.launch { drawerState.close() }
                            viewModel.exitDemoToSetup(onExitDemoToSetup)
                        },
                        icon = { Icon(Icons.Default.ExitToApp, contentDescription = null, tint = SlateTextSecondary) },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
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
                        if (isCheckoutOpen) {
                            IconButton(onClick = { isCheckoutOpen = false }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali ke Transaksi")
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    scope.launch {
                                        if (drawerState.isOpen) drawerState.close() else drawerState.open()
                                    }
                                },
                                modifier = Modifier.testTag("kasir_hamburger_button")
                            ) {
                                Icon(Icons.Default.Menu, contentDescription = "Menu Karyawan")
                            }
                        }
                    },
                    title = {
                        Column {
                            Text(
                                text = if (isCheckoutOpen) "Pembayaran" else selectedPage.label,
                                style = MaterialTheme.typography.titleLarge
                            )
                            Text(
                                text = "Karyawan: ${currentUser?.nama ?: "Karyawan"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateTextSecondary
                            )
                        }
                    },
                    actions = {
                        if (session.isCloudDatabase) {
                            SyncStatusPill(
                                syncStatus = syncStatus,
                                pendingCount = pendingSyncCount,
                                onClick = { viewModel.syncDatabase() }
                            )
                        }
                        if (session.isDemoMode) {
                            IconButton(
                                onClick = { showResetDemoDialog = true },
                                modifier = Modifier.testTag("kasir_reset_demo_button")
                            ) {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = "Reset Demo",
                                    tint = WarningAmber
                                )
                            }
                            IconButton(
                                onClick = { viewModel.exitDemoToSetup(onExitDemoToSetup) },
                                modifier = Modifier.testTag("kasir_exit_demo_button")
                            ) {
                                Icon(
                                    Icons.Default.ExitToApp,
                                    contentDescription = "Keluar Mode Demo",
                                    tint = SlateTextSecondary
                                )
                            }
                        }
                        IconButton(
                            onClick = { viewModel.logout(onLogout) },
                            modifier = Modifier.testTag("kasir_logout_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Logout",
                                tint = DangerRed
                            )
                        }
                    }
                )
            },
            bottomBar = {
                if (!isCheckoutOpen) {
                    Column {
                        HorizontalDivider(color = SlateBorder.copy(alpha = 0.7f))
                        NavigationBar(containerColor = PureWhite, tonalElevation = 0.dp) {
                            val items = listOf(
                                Triple(KasirPage.POS, Icons.Default.PointOfSale, "kasir_tab_pos"),
                                Triple(KasirPage.PRODUK, Icons.Default.Inventory2, "kasir_tab_produk"),
                                Triple(KasirPage.PESANAN, Icons.Default.ReceiptLong, "kasir_tab_pesanan"),
                                Triple(KasirPage.RIWAYAT, Icons.Default.History, "kasir_tab_riwayat"),
                                Triple(KasirPage.KAS, Icons.Default.AccountBalanceWallet, "kasir_tab_kas")
                            )
                            items.forEach { (tab, icon, tag) ->
                                NavigationBarItem(
                                    selected = selectedPage == tab,
                                    onClick = { selectedPage = tab },
                                    icon = { Icon(icon, contentDescription = tab.label) },
                                    label = { Text(tab.shortLabel, maxLines = 1, softWrap = false) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = PrimaryBlue,
                                        selectedTextColor = PrimaryBlue,
                                        indicatorColor = PrimaryBlueContainer
                                    ),
                                    modifier = Modifier.testTag(tag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (session.isDemoMode) {
                    Surface(
                        color = WarningAmberContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Science, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Mode Demo (Data Tidak Disimpan) • Terhapus saat keluar",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = SlateTextPrimary
                                )
                            }
                            TextButton(
                                onClick = { showResetDemoDialog = true },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("Reset Demo", color = DangerRed, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                OfflineModeBanner(
                    isOnline = isOnline,
                    pendingCount = pendingSyncCount,
                    isDemoMode = session.isDemoMode,
                    isLocalLimitedMode = session.isLocalLimitedMode,
                    localDailyUsed = localDailyUsed
                )
                HorizontalDivider(color = SlateBorder.copy(alpha = 0.65f))
                AnimatedContent(
                    targetState = isCheckoutOpen to selectedPage,
                    transitionSpec = {
                        val easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                        (fadeIn(tween(220, easing = easing)) +
                            scaleIn(tween(220, easing = easing), initialScale = 0.988f))
                            .togetherWith(fadeOut(tween(160, easing = easing)))
                    },
                    label = "kasir_page_transition",
                    modifier = Modifier.weight(1f).fillMaxWidth()
                ) { (checkoutOpen, page) ->
                    if (checkoutOpen) {
                        CheckoutScreen(
                            viewModel = viewModel,
                            onBack = { isCheckoutOpen = false },
                            onOrderCompleted = { isCheckoutOpen = false }
                        )
                    } else {
                        when (page) {
                            KasirPage.POS -> PosScreen(
                                viewModel = viewModel,
                                onNavigateToCheckout = { isCheckoutOpen = true }
                            )
                            KasirPage.PRODUK -> ProductManagementScreen(
                                viewModel = viewModel,
                                readOnly = false
                            )
                            KasirPage.DISKON -> DiscountManagementScreen(viewModel = viewModel)
                            KasirPage.PESANAN -> PendingOrdersScreen(viewModel = viewModel)
                            KasirPage.RIWAYAT -> TransactionHistoryScreen(viewModel = viewModel)
                            KasirPage.KAS -> KasirCashFlowScreen(viewModel = viewModel)
                            KasirPage.AI_PRODUK -> AiProductScreen(
                                viewModel = viewModel,
                                onProductAdded = { selectedPage = KasirPage.PRODUK }
                            )
                            KasirPage.GUDANG -> WarehouseScreen(viewModel = viewModel)
                            KasirPage.PELANGGAN -> CustomerManagementScreen(viewModel = viewModel)
                            KasirPage.RETUR -> SalesReturnScreen(viewModel = viewModel)
                            KasirPage.GENERATE_BARCODE -> BarcodeGeneratorScreen(viewModel = viewModel)
                            KasirPage.PUSAT_COIN -> PusatCoinScreen(viewModel = viewModel)
                        }
                    }
                }
            }
        }
    }

    if (showTutupKasirDialog) {
        TutupKasirDialog(
            viewModel = viewModel,
            onDismiss = { showTutupKasirDialog = false }
        )
    }

    if (!profileSetupCompleted && !session.isDemoMode && currentUser != null) {
        ProfileCompletionPopupDialog(
            initialOwnerName = savedOwnerProfile.first.ifBlank { currentUser?.nama.orEmpty() },
            initialStoreSettings = storeSettings,
            onSave = { ownerName, storeName, address, phone, receiptNote ->
                viewModel.completeOwnerAndStoreProfilePopup(
                    ownerName = ownerName,
                    storeName = storeName,
                    address = address,
                    phone = phone,
                    receiptNote = receiptNote
                )
            },
            onDismissLater = { viewModel.dismissOwnerAndStoreProfilePopup() }
        )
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
                        isCheckoutOpen = false
                        viewModel.resetDemo()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) { Text("Reset Sekarang") }
            },
            dismissButton = {
                TextButton(onClick = { showResetDemoDialog = false }) { Text("Batal") }
            }
        )
    }
}

@Composable
private fun KasirCashFlowScreen(viewModel: KasirViewModel) {
    val cashFlows by viewModel.cashFlows.collectAsStateWithLifecycle()
    var showSheet by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
    ) {
        Surface(color = PureWhite, shadowElevation = 2.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Kas Masuk & Keluar", style = MaterialTheme.typography.titleMedium)
                    Text("Operasional harian karyawan", style = MaterialTheme.typography.bodySmall, color = SlateTextSecondary)
                }
                Button(
                    onClick = { showSheet = true },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                    modifier = Modifier.height(48.dp).testTag("kasir_add_cashflow_button")
                ) {
                    Icon(Icons.Default.AddCard, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Catat Kas")
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (cashFlows.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Belum ada riwayat kas masuk atau kas keluar.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateTextMuted,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(cashFlows, key = { it.idKas }) { kas ->
                    val isMasuk = kas.jenisTransaksi.equals("Masuk", true)
                    Card(
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, SlateBorder)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(kas.keterangan, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${kas.tanggal} ${kas.waktu} • ${kas.metode} • ${kas.inputOleh}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextSecondary
                                )
                            }
                            Text(
                                text = "${if (isMasuk) "+" else "-"}${Formatters.rupiah(kas.nominal)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isMasuk) SuccessGreen else DangerRed
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSheet) {
        CashFlowBottomSheet(
            onDismiss = { showSheet = false },
            onSave = { metode, nominal, jenis, tanggal, waktu, keterangan ->
                viewModel.addCashFlow(metode, nominal, jenis, tanggal, waktu, keterangan) {
                    showSheet = false
                }
            }
        )
    }
}
