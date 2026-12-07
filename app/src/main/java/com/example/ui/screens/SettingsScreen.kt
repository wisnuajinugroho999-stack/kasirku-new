package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Warning
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import com.example.BuildConfig
import com.example.data.remote.KasirRepository
import com.example.util.WhatsAppManager
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.CartItem
import com.example.domain.model.TransactionRecord
import com.example.ui.components.ImageCropDialog
import com.example.ui.components.ProductThumbnail
import com.example.ui.components.ReceiptPreviewDialog
import com.example.ui.components.ResetSaldoDialog
import com.example.ui.components.UserAvatar
import com.example.ui.theme.DangerRed
import com.example.ui.theme.InfoTeal
import com.example.ui.theme.InfoTealContainer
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
import com.example.util.EscPosPrinterManager
import com.example.util.Formatters
import com.example.util.PrinterDeviceInfo

@Composable
fun SettingsScreen(
    viewModel: KasirViewModel,
    onLogout: () -> Unit,
    onExitDemoToSetup: () -> Unit = {}
) {
    val context = LocalContext.current
    val session by viewModel.sessionState.collectAsStateWithLifecycle()
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val savedSupabaseUrl by viewModel.supabaseUrl.collectAsStateWithLifecycle()
    val savedSupabaseKey by viewModel.supabaseAnonKey.collectAsStateWithLifecycle()
    val savedWebAppUrl by viewModel.webAppUrl.collectAsStateWithLifecycle()
    val savedOwnerProfile by viewModel.savedOwnerProfile.collectAsStateWithLifecycle()
    var showResetDemoDialog by remember { mutableStateOf(false) }
    var showResetSaldoDialog by remember { mutableStateOf(false) }
    var pendingCropUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCropTarget by remember { mutableStateOf("") } // "owner" or "logo"
    val storeSettings by viewModel.storeSettings.collectAsStateWithLifecycle()
    val keepAliveStatus by viewModel.keepAliveStatus.collectAsStateWithLifecycle()
    val localDailyUsed by viewModel.localDailyTransactionCount.collectAsStateWithLifecycle()
    val clipboardManager = LocalClipboardManager.current
    var webUrlDraft by remember(savedWebAppUrl) { mutableStateOf(savedWebAppUrl) }

    // Owner Profile State (never forces "Owner" default)
    var ownerName by remember(currentUser, savedOwnerProfile) {
        mutableStateOf(
            currentUser?.nama.orEmpty().ifBlank { savedOwnerProfile.first }
        )
    }
    var ownerPhotoUrl by remember(currentUser, savedOwnerProfile) {
        mutableStateOf(currentUser?.fotoUrl.orEmpty().ifBlank { savedOwnerProfile.second })
    }

    // Owner Password State
    var oldPass by remember { mutableStateOf("") }
    var newPass by remember { mutableStateOf("") }

    // Store & Printer State
    var namaWarung by remember(storeSettings) { mutableStateOf(storeSettings.namaWarung) }
    var alamat by remember(storeSettings) { mutableStateOf(storeSettings.alamat) }
    var noTelp by remember(storeSettings) { mutableStateOf(storeSettings.noTelepon) }
    var catatanStruk by remember(storeSettings) { mutableStateOf(storeSettings.catatanStruk) }
    var logoUrl by remember(storeSettings) { mutableStateOf(storeSettings.logoUrl) }
    var printerModul by remember(storeSettings) { mutableStateOf(storeSettings.printerModul) }
    var printerTipe by remember(storeSettings) { mutableStateOf(storeSettings.printerTipe) }
    var kertasUkuran by remember(storeSettings) { mutableStateOf(storeSettings.kertasUkuran) }
    var tampilAlamat by remember(storeSettings) { mutableStateOf(storeSettings.tampilAlamat) }
    var tampilTelp by remember(storeSettings) { mutableStateOf(storeSettings.tampilTelp) }
    var tampilLogo by remember(storeSettings) { mutableStateOf(storeSettings.tampilLogo) }
    var selectedPrinterAddr by remember(storeSettings) { mutableStateOf(storeSettings.printerAddress) }
    var selectedPrinterName by remember(storeSettings) { mutableStateOf(storeSettings.printerName) }
    var waStoreNumber by remember(storeSettings) { mutableStateOf(storeSettings.waStoreNumber) }
    var waPreferBusiness by remember(storeSettings) { mutableStateOf(storeSettings.waPreferBusiness) }

    val waInstallStatus = remember { WhatsAppManager.detectInstalledWhatsApp(context) }

    var showReceiptPreview by remember { mutableStateOf(false) }
    var devices by remember { mutableStateOf<List<PrinterDeviceInfo>>(emptyList()) }

    fun refreshPrinters() {
        devices = if (printerTipe == "Thermal USB") {
            EscPosPrinterManager.getConnectedUsbPrinters(context)
        } else {
            EscPosPrinterManager.getPairedBluetoothPrinters(context)
        }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.all { it }) {
            refreshPrinters()
        } else {
            viewModel.emitMessage("Izin Bluetooth diperlukan untuk membaca daftar printer.")
        }
    }

    LaunchedEffect(printerTipe) {
        if (printerTipe == "Bluetooth" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val hasConnect = ContextCompat.checkSelfPermission(
                context, Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
            if (hasConnect) refreshPrinters()
        } else {
            refreshPrinters()
        }
    }

    val ownerPhotoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingCropTarget = "owner"
            pendingCropUri = uri
        }
    }

    val logoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingCropTarget = "logo"
            pendingCropUri = uri
        }
    }

    val currentDraftSettings = storeSettings.copy(
        namaWarung = namaWarung,
        alamat = alamat,
        noTelepon = noTelp,
        catatanStruk = catatanStruk,
        logoUrl = logoUrl,
        printerModul = printerModul,
        printerTipe = printerTipe,
        kertasUkuran = kertasUkuran,
        tampilAlamat = tampilAlamat,
        tampilTelp = tampilTelp,
        tampilLogo = tampilLogo,
        printerAddress = selectedPrinterAddr,
        printerName = selectedPrinterName,
        waStoreNumber = waStoreNumber,
        waPreferBusiness = waPreferBusiness
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
            .navigationBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Profil Owner
        item {
            SettingsCard(title = "Profil Owner", icon = Icons.Default.Person) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    UserAvatar(fotoUrl = ownerPhotoUrl, name = ownerName, sizeDp = 56)
                    OutlinedButton(
                        onClick = {
                            ownerPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ubah Foto Profil")
                    }
                }
                OutlinedTextField(
                    value = ownerName,
                    onValueChange = { ownerName = it },
                    label = { Text("Nama Owner") },
                    placeholder = { Text("Masukkan nama Owner Anda") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("settings_owner_name"),
                    shape = RoundedCornerShape(12.dp)
                )
                Button(
                    onClick = { viewModel.updateOwnerProfile(ownerName, ownerPhotoUrl) {} },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_save_owner"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Simpan Profil Owner")
                }
            }
        }

        // 2. Kata Sandi Owner
        item {
            SettingsCard(title = "Ubah Kata Sandi Owner", icon = Icons.Default.Lock) {
                OutlinedTextField(
                    value = oldPass,
                    onValueChange = { oldPass = it },
                    label = { Text("Kata Sandi Lama") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = newPass,
                    onValueChange = { newPass = it },
                    label = { Text("Kata Sandi Baru") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Button(
                    onClick = {
                        viewModel.changeOwnerPassword(oldPass, newPass) {
                            oldPass = ""
                            newPass = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_change_password"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Perbarui Kata Sandi")
                }
            }
        }

        // 3. Profil Warung / Toko
        item {
            SettingsCard(title = "Profil Warung / Toko", icon = Icons.Default.Store) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ProductThumbnail(fotoUrl = logoUrl, name = namaWarung, modifier = Modifier.size(56.dp))
                    OutlinedButton(
                        onClick = {
                            logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Upload Logo Toko")
                    }
                }
                OutlinedTextField(
                    value = namaWarung,
                    onValueChange = { namaWarung = it },
                    label = { Text("Nama Warung / Toko") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("settings_store_name"),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = alamat,
                    onValueChange = { alamat = it },
                    label = { Text("Alamat Toko") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = noTelp,
                    onValueChange = { noTelp = it },
                    label = { Text("Nomor Telepon") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                OutlinedTextField(
                    value = catatanStruk,
                    onValueChange = { catatanStruk = it },
                    label = { Text("Catatan Kaki Struk") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { showReceiptPreview = true },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_preview_receipt"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Receipt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Preview Struk")
                    }
                    Button(
                        onClick = { viewModel.saveStoreSettings(currentDraftSettings) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_save_store"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Simpan Toko")
                    }
                }
            }
        }

        // 4. Pengaturan Struk & Printer Thermal
        item {
            SettingsCard(title = "Pengaturan Struk & Printer", icon = Icons.Default.Print) {
                Text("Modul Printer ESC/POS", style = MaterialTheme.typography.titleSmall, color = SlateTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("v1" to "Modul v1 (Teks)", "v2" to "Modul v2 (Grafis)").forEach { (id, label) ->
                        FilterChip(
                            selected = printerModul == id,
                            onClick = { printerModul = id },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlueContainer,
                                selectedLabelColor = PrimaryBlue
                            )
                        )
                    }
                }

                Text("Tipe Koneksi Printer", style = MaterialTheme.typography.titleSmall, color = SlateTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = printerTipe == "Bluetooth",
                        onClick = { printerTipe = "Bluetooth" },
                        leadingIcon = { Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Bluetooth") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryBlueContainer,
                            selectedLabelColor = PrimaryBlue
                        )
                    )
                    FilterChip(
                        selected = printerTipe == "Thermal USB",
                        onClick = { printerTipe = "Thermal USB" },
                        leadingIcon = { Icon(Icons.Default.Usb, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Thermal USB") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryBlueContainer,
                            selectedLabelColor = PrimaryBlue
                        )
                    )
                }

                Text("Ukuran Kertas Struk", style = MaterialTheme.typography.titleSmall, color = SlateTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf("58mm", "80mm").forEach { size ->
                        FilterChip(
                            selected = kertasUkuran == size,
                            onClick = { kertasUkuran = size },
                            label = { Text(size) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrimaryBlueContainer,
                                selectedLabelColor = PrimaryBlue
                            )
                        )
                    }
                }

                HorizontalDivider(color = SlateBorder)

                SwitchRow("Tampilkan Logo Toko di Struk", tampilLogo) { tampilLogo = it }
                SwitchRow("Tampilkan Alamat di Struk", tampilAlamat) { tampilAlamat = it }
                SwitchRow("Tampilkan Nomor Telepon di Struk", tampilTelp) { tampilTelp = it }

                HorizontalDivider(color = SlateBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (printerTipe == "Bluetooth") "Perangkat Bluetooth Terpasang" else "Perangkat Thermal USB",
                        style = MaterialTheme.typography.titleSmall
                    )
                    OutlinedButton(
                        onClick = {
                            if (printerTipe == "Bluetooth" && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                btPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.BLUETOOTH_CONNECT,
                                        Manifest.permission.BLUETOOTH_SCAN
                                    )
                                )
                            } else {
                                refreshPrinters()
                            }
                        }
                    ) { Text("Scan Ulang") }
                }

                if (devices.isEmpty()) {
                    Text(
                        text = if (printerTipe == "Bluetooth")
                            "Tidak ada perangkat Bluetooth ter-pair (atau izin Bluetooth belum diberikan)."
                        else "Tidak ada printer Thermal USB yang terhubung.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextMuted
                    )
                } else {
                    devices.forEach { dev ->
                        val isSelected = selectedPrinterAddr == dev.address
                        Surface(
                            color = if (isSelected) PrimaryBlueContainer else SlateBackground,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, if (isSelected) PrimaryBlue else SlateBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedPrinterAddr = dev.address
                                    selectedPrinterName = dev.name
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(dev.name, style = MaterialTheme.typography.titleSmall)
                                    Text(dev.address, style = MaterialTheme.typography.bodySmall, color = SlateTextMuted)
                                }
                                if (isSelected) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Terpilih", tint = PrimaryBlue)
                                }
                            }
                        }
                    }
                }

                if (selectedPrinterAddr.isNotBlank()) {
                    Text(
                        text = "Printer aktif: ${selectedPrinterName.ifBlank { selectedPrinterAddr }} ($selectedPrinterAddr)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = SuccessGreen
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val requiredPerms = EscPosPrinterManager.requiredBluetoothPermissions()
                            if (printerTipe == "Bluetooth" &&
                                requiredPerms.isNotEmpty() &&
                                !EscPosPrinterManager.hasBluetoothConnectPermission(context)
                            ) {
                                btPermissionLauncher.launch(requiredPerms)
                            } else {
                                viewModel.testPrint(currentDraftSettings)
                            }
                        },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_test_print"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tes Print")
                    }
                    Button(
                        onClick = { viewModel.saveStoreSettings(currentDraftSettings) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_save_printer"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                    ) {
                        Text("Simpan Printer")
                    }
                }
            }
        }

        // 4B. Koneksi WhatsApp (Struk Digital)
        item {
            SettingsCard(title = "Koneksi WhatsApp (Struk Digital)", icon = Icons.Default.Chat) {
                Surface(
                    color = if (waInstallStatus.isConnected) {
                        com.example.ui.theme.SuccessGreenContainer
                    } else {
                        com.example.ui.theme.WarningAmberContainer
                    },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Status: ${waInstallStatus.summaryLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (waInstallStatus.isConnected) SuccessGreen else com.example.ui.theme.WarningAmber,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                OutlinedTextField(
                    value = waStoreNumber,
                    onValueChange = { waStoreNumber = it.filter { ch -> ch.isDigit() || ch == '+' } },
                    label = { Text("Nomor WhatsApp Toko / Admin") },
                    placeholder = { Text("081234567890") },
                    leadingIcon = { Icon(Icons.Default.Phone, contentDescription = null) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("settings_wa_number_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                Text("Aplikasi WhatsApp Utama", style = MaterialTheme.typography.titleSmall, color = SlateTextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilterChip(
                        selected = !waPreferBusiness,
                        onClick = { waPreferBusiness = false },
                        label = { Text("WhatsApp") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryBlueContainer,
                            selectedLabelColor = PrimaryBlue
                        )
                    )
                    FilterChip(
                        selected = waPreferBusiness,
                        onClick = { waPreferBusiness = true },
                        label = { Text("WA Business") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryBlueContainer,
                            selectedLabelColor = PrimaryBlue
                        )
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { viewModel.testWhatsAppConnection(waStoreNumber, waPreferBusiness) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_test_wa_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tes Kirim WA")
                    }
                    Button(
                        onClick = { viewModel.saveWhatsAppConfig(waStoreNumber, waPreferBusiness) },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("settings_save_wa_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                    ) {
                        Text("Hubungkan WA")
                    }
                }
            }
        }

        if (session.isCloudDatabase) {
            item {
                SettingsCard(title = "Penjaga Supabase Aktif (Anti-Pause)", icon = Icons.Default.CloudUpload) {
                    val lastPingLabel = remember(keepAliveStatus.lastPingMs) {
                        if (keepAliveStatus.lastPingMs <= 0L) {
                            "Belum ada ping tercatat"
                        } else {
                            java.text.SimpleDateFormat("dd MMM yyyy HH:mm", java.util.Locale("id", "ID"))
                                .format(java.util.Date(keepAliveStatus.lastPingMs))
                        }
                    }
                    Surface(
                        color = when (keepAliveStatus.lastSuccess) {
                            true -> com.example.ui.theme.SuccessGreenContainer
                            false -> com.example.ui.theme.DangerRedContainer
                            null -> PrimaryBlueContainer.copy(alpha = 0.55f)
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Jadwal Otomatis: Setiap 24 Jam (WorkManager)",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryBlue
                            )
                            Text(
                                text = "Ping terakhir: $lastPingLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateTextPrimary
                            )
                            if (keepAliveStatus.lastMessage.isNotBlank()) {
                                Text(
                                    text = "Hasil: ${keepAliveStatus.lastMessage}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when (keepAliveStatus.lastSuccess) {
                                        true -> SuccessGreen
                                        false -> DangerRed
                                        null -> SlateTextSecondary
                                    }
                                )
                            }
                        }
                    }
                    Text(
                        text = "Menjaga proyek Supabase Anda tetap aktif setiap hari agar tidak di-pause otomatis oleh server.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextSecondary
                    )
                    Button(
                        onClick = { viewModel.pingSupabaseNow() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_test_keep_alive_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Tes Ping Sekarang", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (session.isCloudDatabase && savedSupabaseKey.isNotBlank()) {
            item {
                val activeUrl = session.supabaseUrl.ifBlank { savedSupabaseUrl }
                SettingsCard(title = "Kode Koneksi Karyawan (Supabase)", icon = Icons.Default.CloudUpload) {
                    Text(
                        text = "Bagikan URL Supabase dan Anon Key berikut ke perangkat Karyawan baru agar langsung terhubung ke database toko ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextSecondary
                    )
                    SupabaseKasirShareBox(
                        supabaseUrl = activeUrl,
                        anonKey = savedSupabaseKey,
                        onCopyText = { label, value ->
                            clipboardManager.setText(AnnotatedString(value))
                            viewModel.emitMessage("$label berhasil disalin ke clipboard!")
                        }
                    )
                }
            }
        }

        if (session.isLocalLimitedMode) {
            item {
                SettingsCard(title = "Database Lokal (Terbatas 20 Trx/Hari)", icon = Icons.Default.PhoneAndroid) {
                    Surface(
                        color = InfoTealContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Kuota Transaksi Hari Ini: $localDailyUsed / ${KasirRepository.MAX_LOCAL_DAILY_TRANSACTIONS}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = InfoTeal
                            )
                            Text(
                                text = "Data tersimpan aman secara lokal di perangkat tanpa internet. Beralih ke Cloud Supabase kapan saja untuk transaksi tanpa batas dan sinkronisasi multi-perangkat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateTextPrimary
                            )
                        }
                    }
                    Button(
                        onClick = { viewModel.disconnectDatabase() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_switch_to_cloud_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                    ) {
                        Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Beralih ke Cloud Supabase", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // 4B-2. Reset Saldo Toko (Pindahan dari Dashboard, khusus Owner)
        item {
            SettingsCard(title = "Reset Saldo Toko", icon = Icons.Default.Warning) {
                Text(
                    text = "Menghapus seluruh riwayat transaksi dan arus kas agar saldo toko kembali ke Rp 0. Membutuhkan verifikasi username & sandi Owner.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
                OutlinedButton(
                    onClick = { showResetSaldoDialog = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_reset_saldo_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.5.dp, DangerRed),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed)
                ) {
                    Icon(Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Reset Saldo", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // 4C. Keamanan & Verifikasi Google Play Protect
        item {
            SettingsCard(title = "Keamanan & Verifikasi APK", icon = Icons.Default.VerifiedUser) {
                Text(
                    text = "Package ID: ${BuildConfig.APPLICATION_ID}\nVersi: ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
                HorizontalDivider(color = SlateBorder)
                Text(
                    text = "• HTTPS-Only Network Security (Cleartext diblokir)\n• Tanpa izin Storage/Install berbahaya (Photo Picker & SAF)\n• Backup cloud tidak terenkripsi dinonaktifkan (allowBackup=false)\n• Visibilitas paket WhatsApp scoped sesuai kebijakan Google Play",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextPrimary
                )
            }
        }

        if (session.isDemoMode) {
            item {
                SettingsCard(title = "Mode Demo (Data Tidak Disimpan)", icon = Icons.Default.Science) {
                    Text(
                        text = "Anda sedang menggunakan Mode Demo sementara. Seluruh data produk, transaksi, dan pengaturan tidak disimpan permanen dan otomatis terhapus saat keluar aplikasi atau logout.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextSecondary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showResetDemoDialog = true },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("settings_reset_demo_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.5.dp, DangerRed),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Reset Demo")
                        }
                        OutlinedButton(
                            onClick = { viewModel.exitDemoToSetup(onExitDemoToSetup) },
                            modifier = Modifier.weight(1f).height(48.dp).testTag("settings_exit_demo_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Keluar Mode Demo")
                        }
                    }
                }
            }
        }

        // 4D. Versi Web Kasir KU
        item {
            SettingsCard(title = "Versi Web Kasir KU (Browser)", icon = Icons.Default.Language) {
                Text(
                    text = "Aplikasi ini dilengkapi versi web standalone (/web/index.html) yang terhubung ke database Supabase Anda. Host file tersebut secara gratis (Vercel / Netlify / GitHub Pages / Cloudflare Pages) lalu simpan URL-nya di bawah untuk akses instan dari browser HP/PC.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
                OutlinedTextField(
                    value = webUrlDraft,
                    onValueChange = { webUrlDraft = it },
                    label = { Text("Alamat Link Versi Web") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_web_url_input"),
                    shape = RoundedCornerShape(12.dp)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            val targetUrl = webUrlDraft.trim().ifBlank { savedWebAppUrl }
                            val normalized = if (targetUrl.startsWith("http")) targetUrl else "https://$targetUrl"
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(normalized)))
                            }.onFailure {
                                viewModel.emitMessage("Gagal membuka browser: ${it.message}")
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("settings_open_web_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                    ) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Buka Versi Web", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = {
                            viewModel.saveWebAppUrl(webUrlDraft)
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("settings_save_web_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Simpan Link")
                    }
                    OutlinedButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(webUrlDraft.trim()))
                            viewModel.emitMessage("Link Versi Web disalin ke clipboard!")
                        },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("settings_copy_web_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Salin Link", modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // 5. Logout dari Akun
        item {
            Button(
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("settings_logout_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Logout dari Akun", fontWeight = FontWeight.Bold)
            }
        }
    }

    pendingCropUri?.let { cropSrc ->
        ImageCropDialog(
            imageUri = cropSrc,
            title = if (pendingCropTarget == "logo") "Sesuaikan Area Logo Toko" else "Sesuaikan Foto Owner",
            onDismiss = {
                pendingCropUri = null
                pendingCropTarget = ""
            },
            onCropped = { croppedUri ->
                val target = pendingCropTarget
                pendingCropUri = null
                pendingCropTarget = ""
                if (target == "logo") {
                    viewModel.uploadImage(croppedUri, "logo") { url -> logoUrl = url }
                } else {
                    viewModel.uploadImage(croppedUri, "owner") { url -> ownerPhotoUrl = url }
                }
            }
        )
    }

    if (showResetDemoDialog) {
        AlertDialog(
            onDismissRequest = { showResetDemoDialog = false },
            icon = { Icon(Icons.Default.Refresh, contentDescription = null, tint = DangerRed) },
            title = { Text("Reset Mode Demo?") },
            text = { Text("Semua produk, kategori, transaksi, pelanggan, dan kas demo akan dikembalikan ke 0.") },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDemoDialog = false
                        viewModel.resetDemo()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) { Text("Reset Demo") }
            },
            dismissButton = {
                TextButton(onClick = { showResetDemoDialog = false }) { Text("Batal") }
            }
        )
    }

    if (showResetSaldoDialog) {
        ResetSaldoDialog(
            onDismiss = { showResetSaldoDialog = false },
            onConfirm = { username, password ->
                viewModel.resetSaldoWithOwnerVerification(username, password) {
                    showResetSaldoDialog = false
                }
            }
        )
    }

    if (showReceiptPreview) {
        val sampleTrx = TransactionRecord(
            idTransaksi = "TRX-PREVIEW-001",
            tanggal = Formatters.todayDate(),
            waktu = Formatters.currentTime(),
            kasir = ownerName,
            metodePesanan = "Bayar Langsung",
            metodeBayar = "Tunai",
            totalHarga = 45000L,
            bayar = 50000L,
            kembalian = 5000L,
            status = "Selesai",
            detailItemJson = TransactionRecord.encodeDetailJson(
                items = listOf(
                    CartItem("1", "8991001", "Es Kopi Susu Aren", 18000L, 2, "cup"),
                    CartItem("2", "8991002", "Roti Bakar Cokelat", 9000L, 1, "pcs")
                )
            )
        )
        ReceiptPreviewDialog(
            transaction = sampleTrx,
            settings = currentDraftSettings,
            onDismiss = { showReceiptPreview = false },
            onPrintClick = { viewModel.testPrint(currentDraftSettings) }
        )
    }
}

@Composable
private fun SettingsCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    content: @Composable () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = PrimaryBlue)
                Spacer(Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, color = SlateTextPrimary)
            }
            content()
        }
    }
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = SlateTextPrimary, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
