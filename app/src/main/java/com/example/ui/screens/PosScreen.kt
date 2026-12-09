package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.Product
import com.example.domain.model.ProductDiscount
import com.example.domain.model.ScannerMode
import com.example.domain.model.TransactionRecord
import com.example.ui.components.CameraBarcodeScannerDialog
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.ReceiptPreviewDialog
import com.example.ui.components.SplitBillOrderDialog
import com.example.ui.components.hardwareBarcodeScanner
import com.example.ui.components.playBarcodeFeedback
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SuccessGreen
import com.example.ui.viewmodel.KasirViewModel
import com.example.util.Formatters

@Composable
fun PosScreen(
    viewModel: KasirViewModel,
    onNavigateToCheckout: () -> Unit
) {
    val context = LocalContext.current
    val products by viewModel.products.collectAsStateWithLifecycle()
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val discounts by viewModel.productDiscounts.collectAsStateWithLifecycle()
    val storeSettings by viewModel.storeSettings.collectAsStateWithLifecycle()
    val scannerSettings by viewModel.scannerSettings.collectAsStateWithLifecycle()
    val customItemsHistory by viewModel.customItemsHistory.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Semua") }
    var isGridMode by remember { mutableStateOf(true) }
    var isCustomMode by remember { mutableStateOf(false) }
    var showScannerDialog by remember { mutableStateOf(false) }
    var showSplitItemDialog by remember { mutableStateOf(false) }
    var showCustomProductDialog by remember { mutableStateOf(false) }
    var completedSplitReceipt by remember { mutableStateOf<TransactionRecord?>(null) }

    val activeDiscountMap = remember(discounts) {
        discounts.filter { it.active }.associateBy { it.productId }
    }

    val categories = remember(products) {
        listOf("Semua") + products.map { it.kategori }.filter { it.isNotBlank() }.distinct().sorted()
    }

    val filteredProducts = remember(products, searchQuery, selectedCategory) {
        products.filter { p ->
            val matchCategory = selectedCategory == "Semua" || p.kategori.equals(selectedCategory, true)
            val matchQuery = searchQuery.isBlank() ||
                p.namaProduk.contains(searchQuery, ignoreCase = true) ||
                p.kodeBarcode.contains(searchQuery, ignoreCase = true)
            matchCategory && matchQuery
        }
    }

    val cartQtyMap = remember(cart) { cart.associate { it.productId to it.qty } }
    val totalItems = remember(cart) { cart.sumOf { it.qty } }
    val totalPrice = remember(cart) { cart.sumOf { it.subtotal } }
    val totalDiscountSaved = remember(cart) { cart.sumOf { it.diskonSubtotal } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
            .hardwareBarcodeScanner(
                enabled = scannerSettings.mode != ScannerMode.CAMERA_ONLY &&
                    !showScannerDialog && !showSplitItemDialog && !showCustomProductDialog,
                autoSubmitEnterTab = scannerSettings.autoSubmitHid
            ) { code ->
                val match = viewModel.scanBarcodeAddToCart(code)
                if (match != null) {
                    playBarcodeFeedback(context, scannerSettings)
                }
            }
    ) {
        // Header: Search + Scan QR/Barcode Toggle
        Surface(color = PureWhite, shadowElevation = 2.dp) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Cari nama produk / barcode...") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("pos_search_input"),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = SlateBackground,
                            unfocusedContainerColor = SlateBackground
                        )
                    )

                    Surface(
                        color = PrimaryBlueContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showScannerDialog = true }
                            .testTag("pos_scan_toggle_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                Icons.Default.QrCodeScanner,
                                contentDescription = "Scan QR/Barcode",
                                tint = PrimaryBlue
                            )
                        }
                    }

                    Surface(
                        color = SlateBackground,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { isGridMode = !isGridMode }
                            .testTag("pos_layout_toggle_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isGridMode) Icons.AutoMirrored.Filled.ViewList else Icons.Default.GridView,
                                contentDescription = if (isGridMode) "Tampilan List" else "Tampilan Grid",
                                tint = SlateTextPrimary
                            )
                        }
                    }
                }

                // POS Mode Switcher: Mode POS (Katalog) vs Mode Custom (Input Manual + Autocomplete)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = !isCustomMode,
                        onClick = { isCustomMode = false },
                        label = { Text("Mode POS", fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryBlue,
                            selectedLabelColor = PureWhite
                        ),
                        modifier = Modifier.testTag("pos_mode_catalog_chip")
                    )
                    FilterChip(
                        selected = isCustomMode,
                        onClick = { isCustomMode = true },
                        label = { Text("Mode Custom", fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryBlue,
                            selectedLabelColor = PureWhite
                        ),
                        modifier = Modifier.testTag("pos_mode_custom_chip")
                    )
                }

                // Category filter chips + Produk Custom quick button (when in catalog mode)
                if (!isCustomMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(categories) { category ->
                                FilterChip(
                                    selected = selectedCategory == category,
                                    onClick = { selectedCategory = category },
                                    label = { Text(category) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PrimaryBlue,
                                        selectedLabelColor = PureWhite
                                    )
                                )
                            }
                        }
                        OutlinedButton(
                            onClick = { isCustomMode = true },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.2.dp, PrimaryBlue),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(36.dp)
                                .testTag("pos_custom_product_button")
                        ) {
                            Icon(
                                Icons.Default.AddCircleOutline,
                                contentDescription = "Tambah Produk Custom",
                                tint = PrimaryBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Custom",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryBlue,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Body: Product Grid/List or Mode Custom Manual Entry
        Box(modifier = Modifier.weight(1f)) {
            if (isCustomMode) {
                CustomPosModePanel(
                    history = customItemsHistory,
                    onAddCustom = { name, price, qty, unit ->
                        viewModel.addCustomProductToCart(name, price, qty, unit)
                    }
                )
            } else if (filteredProducts.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (products.isEmpty()) {
                            "Belum ada produk. Tambahkan produk melalui Manajemen Produk."
                        } else {
                            "Produk tidak ditemukan."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateTextSecondary
                    )
                }
            } else {
                AnimatedContent(
                    targetState = isGridMode,
                    transitionSpec = {
                        val easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f)
                        (fadeIn(tween(210, easing = easing)) +
                            scaleIn(tween(210, easing = easing), initialScale = 0.985f))
                            .togetherWith(fadeOut(tween(150, easing = easing)))
                    },
                    label = "pos_grid_list_transition",
                    modifier = Modifier.fillMaxSize()
                ) { gridMode ->
                    if (gridMode) {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 156.dp),
                            contentPadding = PaddingValues(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filteredProducts, key = { it.id }) { product ->
                                PosGridProductCard(
                                    product = product,
                                    discount = activeDiscountMap[product.id],
                                    qtyInCart = cartQtyMap[product.id] ?: 0,
                                    onAdd = { viewModel.addToCart(product) },
                                    onDecrement = { viewModel.decrementCartItem(product.id) }
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(filteredProducts, key = { it.id }) { product ->
                                PosListProductRow(
                                    product = product,
                                    discount = activeDiscountMap[product.id],
                                    qtyInCart = cartQtyMap[product.id] ?: 0,
                                    onAdd = { viewModel.addToCart(product) },
                                    onDecrement = { viewModel.decrementCartItem(product.id) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Frozen Bottom Bar
        Surface(
            color = PureWhite,
            shadowElevation = 10.dp,
            border = BorderStroke(1.dp, SlateBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Surface(
                            color = PrimaryBlueContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.ShoppingCart, contentDescription = null, tint = PrimaryBlue)
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = if (totalDiscountSaved > 0L) {
                                    "$totalItems Item • Hemat ${Formatters.rupiah(totalDiscountSaved)}"
                                } else {
                                    "$totalItems Item dipilih"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (totalDiscountSaved > 0L) SuccessGreen else SlateTextSecondary,
                                fontWeight = if (totalDiscountSaved > 0L) FontWeight.SemiBold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = Formatters.rupiah(totalPrice),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryBlue,
                                modifier = Modifier.testTag("pos_total_price")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.weight(1.15f),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { showSplitItemDialog = true },
                            modifier = Modifier
                                .weight(0.85f)
                                .height(46.dp)
                                .testTag("pos_split_pay_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, PrimaryBlue),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(
                                Icons.Default.Group,
                                contentDescription = "Bayar Terpisah",
                                tint = PrimaryBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Terpisah",
                                color = PrimaryBlue,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = onNavigateToCheckout,
                            enabled = totalItems > 0,
                            modifier = Modifier
                                .weight(1.45f)
                                .height(54.dp)
                                .testTag("pos_beli_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                            contentPadding = PaddingValues(horizontal = 14.dp)
                        ) {
                            Text(
                                text = "Beli",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }

    if (showScannerDialog) {
        CameraBarcodeScannerDialog(
            onDismiss = { showScannerDialog = false },
            scannerSettings = scannerSettings,
            allowContinuous = true,
            onCodeDetected = { code ->
                viewModel.scanBarcodeAddToCart(code)
            }
        )
    }

    if (showSplitItemDialog) {
        SplitBillOrderDialog(
            initialCartItems = cart,
            products = products,
            activeDiscountMap = activeDiscountMap,
            storeSettings = storeSettings,
            isBusy = isBusy,
            onDismiss = { showSplitItemDialog = false },
            onConfirm = { input, custName, custPhone, custNote ->
                viewModel.checkoutRevampedSplitBill(
                    input = input,
                    customerName = custName,
                    customerPhone = custPhone,
                    customerNote = custNote
                ) { savedTrx ->
                    showSplitItemDialog = false
                    completedSplitReceipt = savedTrx
                }
            }
        )
    }

    if (showCustomProductDialog) {
        CustomPosProductDialog(
            onDismiss = { showCustomProductDialog = false },
            onAdd = { name, price, qty, unit ->
                viewModel.addCustomProductToCart(name, price, qty, unit)
                showCustomProductDialog = false
            }
        )
    }

    if (completedSplitReceipt != null) {
        ReceiptPreviewDialog(
            transaction = completedSplitReceipt!!,
            settings = storeSettings,
            onDismiss = { completedSplitReceipt = null },
            onPrintClick = { viewModel.printTransactionReceipt(completedSplitReceipt!!) }
        )
    }
}

@Composable
private fun CustomPosModePanel(
    history: List<com.example.domain.model.CustomItemHistory>,
    onAddCustom: (name: String, price: Long, qty: Int, unit: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("1") }
    var unit by remember { mutableStateOf("pcs") }

    val parsedPrice = priceText.toLongOrNull() ?: 0L
    val parsedQty = (qtyText.toIntOrNull() ?: 0).coerceAtLeast(0)
    val isValid = name.trim().isNotEmpty() && parsedQty > 0 && priceText.isNotBlank() && parsedPrice >= 0L

    val suggestions = remember(history, name) {
        val q = name.trim()
        val list = if (q.isBlank()) history else history.filter {
            it.namaProduk.contains(q, ignoreCase = true)
        }
        list.take(8)
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, SlateBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Mode Kasir Custom (Input Manual)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue
                    )
                    Text(
                        text = "Tambahkan produk/jasa manual langsung ke keranjang. Riwayat item tersimpan otomatis sebagai saran cepat.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextSecondary
                    )

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nama Produk / Jasa *") },
                        placeholder = { Text("Misal: Jasa Kirim / Tambah Keju / Custom Order") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pos_custom_mode_name_input"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    if (suggestions.isNotEmpty()) {
                        Text(
                            text = "Saran Riwayat Custom (Ketuk untuk isi otomatis):",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = SlateTextSecondary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(suggestions, key = { it.id }) { item ->
                                FilterChip(
                                    selected = name.equals(item.namaProduk, ignoreCase = true),
                                    onClick = {
                                        name = item.namaProduk
                                        unit = item.satuan.ifBlank { "pcs" }
                                        priceText = item.hargaTerakhir.toString()
                                    },
                                    label = {
                                        Text("${item.namaProduk} (${Formatters.rupiah(item.hargaTerakhir)}/${item.satuan})")
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = PrimaryBlueContainer,
                                        selectedLabelColor = PrimaryBlue
                                    )
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = qtyText,
                            onValueChange = { qtyText = it.filter { ch -> ch.isDigit() } },
                            label = { Text("Jumlah *") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pos_custom_mode_qty_input"),
                            shape = RoundedCornerShape(12.dp)
                        )
                        OutlinedTextField(
                            value = unit,
                            onValueChange = { unit = it },
                            label = { Text("Satuan") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pos_custom_mode_unit_input"),
                            shape = RoundedCornerShape(12.dp)
                        )
                    }

                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Harga Satuan (Rp) *") },
                        prefix = { Text("Rp ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pos_custom_mode_price_input"),
                        shape = RoundedCornerShape(12.dp)
                    )

                    if (parsedQty > 0 && priceText.isNotBlank()) {
                        Text(
                            text = "Subtotal: ${Formatters.rupiah(parsedPrice * parsedQty)}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryBlue
                        )
                    }

                    Button(
                        onClick = {
                            onAddCustom(name, parsedPrice, parsedQty, unit)
                            name = ""
                            priceText = ""
                            qtyText = "1"
                        },
                        enabled = isValid,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("pos_custom_mode_add_button")
                    ) {
                        Icon(Icons.Default.AddCircleOutline, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Tambah ke Keranjang", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomPosProductDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, price: Long, qty: Int, unit: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var qty by remember { mutableIntStateOf(1) }
    var unit by remember { mutableStateOf("pcs") }

    val parsedPrice = priceText.toLongOrNull() ?: 0L
    val isValid = name.trim().isNotEmpty() && priceText.isNotBlank() && parsedPrice >= 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = PrimaryBlue) },
        title = { Text("Tambah Produk Custom") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Masukkan item atau jasa khusus langsung ke keranjang tanpa perlu menambah ke katalog stok.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Produk / Jasa Custom *") },
                    placeholder = { Text("Misal: Tambah Keju / Ongkir / Jasa Bungkus") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pos_custom_name_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Harga Satuan (Rp) *") },
                    prefix = { Text("Rp ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pos_custom_price_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = unit,
                        onValueChange = { unit = it },
                        label = { Text("Satuan") },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        IconButton(
                            onClick = { if (qty > 1) qty -= 1 },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Default.Remove, contentDescription = "Kurangi Qty")
                        }
                        Text(
                            text = "$qty",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryBlue
                        )
                        IconButton(
                            onClick = { qty += 1 },
                            modifier = Modifier.size(40.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Tambah Qty", tint = PrimaryBlue)
                        }
                    }
                }
                if (priceText.isNotBlank()) {
                    Text(
                        text = "Subtotal: ${Formatters.rupiah(parsedPrice * qty)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name, parsedPrice, qty, unit) },
                enabled = isValid,
                modifier = Modifier.testTag("pos_custom_confirm_button")
            ) {
                Text("Tambah ke Keranjang")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}


@Composable
private fun PosGridProductCard(
    product: Product,
    discount: ProductDiscount?,
    qtyInCart: Int,
    onAdd: () -> Unit,
    onDecrement: () -> Unit
) {
    val diskonUnit = discount?.computeDiscountPerUnit(product.hargaJual) ?: 0L
    val finalPrice = (product.hargaJual - diskonUnit).coerceAtLeast(0L)

    val isSelected = qtyInCart > 0
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) PrimaryBlue else SlateBorder,
        animationSpec = tween(200),
        label = "pos_grid_border_color"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected) 2.dp else 1.dp,
        animationSpec = tween(200),
        label = "pos_grid_border_width"
    )
    val cardElevation by animateDpAsState(
        targetValue = if (isSelected) 3.dp else 1.dp,
        animationSpec = tween(200),
        label = "pos_grid_elevation"
    )

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(width = borderWidth, color = borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = cardElevation),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onAdd)
            .testTag("pos_product_card_${product.id}")
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
            ) {
                ProductThumbnail(
                    fotoUrl = product.fotoUrl,
                    name = product.namaProduk,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(118.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.42f)
                                )
                            )
                        )
                )
                if (product.kategori.isNotBlank()) {
                    Surface(
                        color = PureWhite.copy(alpha = 0.88f),
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                    ) {
                        Text(
                            text = product.kategori,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = SlateTextPrimary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (diskonUnit > 0L && discount != null) {
                    Badge(
                        containerColor = DangerRed,
                        contentColor = PureWhite,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    ) {
                        val label = if (discount.discountType == ProductDiscount.TYPE_PERCENT) {
                            "-${discount.discountValue}%"
                        } else {
                            "-${Formatters.rupiah(diskonUnit)}"
                        }
                        Text(label, modifier = Modifier.padding(horizontal = 4.dp))
                    }
                }
                if (qtyInCart > 0) {
                    Badge(
                        containerColor = PrimaryBlue,
                        contentColor = PureWhite,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                    ) {
                        Text("${qtyInCart}x", modifier = Modifier.padding(horizontal = 4.dp))
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = product.namaProduk,
                style = MaterialTheme.typography.titleSmall,
                color = SlateTextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            if (diskonUnit > 0L) {
                Text(
                    text = Formatters.rupiah(product.hargaJual),
                    style = MaterialTheme.typography.labelSmall,
                    textDecoration = TextDecoration.LineThrough,
                    color = SlateTextMuted
                )
            }
            Text(
                text = Formatters.rupiah(finalPrice),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (diskonUnit > 0L) SuccessGreen else PrimaryBlue
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Stok: ${product.displayStock()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (!product.isUnlimitedStock && product.stok <= 0) DangerRed else SlateTextMuted
                )
                if (qtyInCart > 0) {
                    IconButton(
                        onClick = onDecrement,
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            Icons.Default.Remove,
                            contentDescription = "Kurangi",
                            tint = DangerRed,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PosListProductRow(
    product: Product,
    discount: ProductDiscount?,
    qtyInCart: Int,
    onAdd: () -> Unit,
    onDecrement: () -> Unit
) {
    val diskonUnit = discount?.computeDiscountPerUnit(product.hargaJual) ?: 0L
    val finalPrice = (product.hargaJual - diskonUnit).coerceAtLeast(0L)

    val isSelected = qtyInCart > 0
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) PrimaryBlue else SlateBorder,
        animationSpec = tween(200),
        label = "pos_list_border_color"
    )
    val borderWidth by animateDpAsState(
        targetValue = if (isSelected) 2.dp else 1.dp,
        animationSpec = tween(200),
        label = "pos_list_border_width"
    )
    val cardElevation by animateDpAsState(
        targetValue = if (isSelected) 3.dp else 1.dp,
        animationSpec = tween(200),
        label = "pos_list_elevation"
    )

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(width = borderWidth, color = borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = cardElevation),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onAdd)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProductThumbnail(
                fotoUrl = product.fotoUrl,
                name = product.namaProduk,
                modifier = Modifier.size(66.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product.namaProduk,
                    style = MaterialTheme.typography.titleMedium,
                    color = SlateTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${product.kategori} • Stok: ${product.displayStock()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (!product.isUnlimitedStock && product.stok <= 0) DangerRed else SlateTextMuted
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = Formatters.rupiah(finalPrice),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = SuccessGreen
                    )
                    if (diskonUnit > 0L && discount != null) {
                        Text(
                            text = Formatters.rupiah(product.hargaJual),
                            style = MaterialTheme.typography.bodySmall,
                            textDecoration = TextDecoration.LineThrough,
                            color = SlateTextMuted
                        )
                        Surface(color = DangerRedContainer, shape = RoundedCornerShape(6.dp)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.LocalOffer, contentDescription = null, tint = DangerRed, modifier = Modifier.size(11.dp))
                                Spacer(Modifier.width(2.dp))
                                Text(
                                    text = if (discount.discountType == ProductDiscount.TYPE_PERCENT) {
                                        "-${discount.discountValue}%"
                                    } else {
                                        "Diskon"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = DangerRed
                                )
                            }
                        }
                    }
                }
            }
            if (qtyInCart > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onDecrement) {
                        Icon(Icons.Default.Remove, contentDescription = "Kurangi", tint = DangerRed)
                    }
                    Text(
                        text = "$qtyInCart",
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue
                    )
                    IconButton(onClick = onAdd) {
                        Icon(Icons.Default.Add, contentDescription = "Tambah", tint = PrimaryBlue)
                    }
                }
            }
        }
    }
}
