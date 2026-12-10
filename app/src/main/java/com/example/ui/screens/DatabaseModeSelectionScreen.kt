package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.DangerRed
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.viewmodel.KasirViewModel
import com.example.domain.model.PhoneNormalizer
import com.example.data.remote.StartupDestination

/**
 * Halaman 2A (Owner): Lengkapi Profil Owner & Toko wajib diisi sebelum masuk ke Halaman Setup / Pilihan Database.
 */
@Composable
fun OwnerProfileOnboardingScreen(
    viewModel: KasirViewModel,
    onBackToRoleSelect: () -> Unit,
    onProfileSavedGoSetup: () -> Unit
) {
    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val savedOwnerProfile by viewModel.savedOwnerProfile.collectAsStateWithLifecycle()
    val savedStoreProfile by viewModel.savedStoreProfileBackup.collectAsStateWithLifecycle()
    val storeSettings by viewModel.storeSettings.collectAsStateWithLifecycle()

    val initialOwner = remember(currentUser, savedOwnerProfile) {
        currentUser?.nama.orEmpty().ifBlank { savedOwnerProfile.first }
    }
    val initialStoreName = remember(storeSettings.namaWarung, savedStoreProfile.namaWarung) {
        val raw = storeSettings.namaWarung.ifBlank { savedStoreProfile.namaWarung }
        if (raw == "Warung Kasir KU") "" else raw
    }
    val initialAddress = remember(storeSettings.alamat, savedStoreProfile.alamat) {
        storeSettings.alamat.ifBlank { savedStoreProfile.alamat }
    }
    val initialPhone = remember(storeSettings.noTelepon, savedStoreProfile.noTelepon) {
        storeSettings.noTelepon.ifBlank { savedStoreProfile.noTelepon }
    }
    val initialNote = remember(storeSettings.catatanStruk, savedStoreProfile.catatanStruk) {
        storeSettings.catatanStruk.ifBlank { savedStoreProfile.catatanStruk }
    }

    var ownerName by remember(initialOwner) { mutableStateOf(initialOwner) }
    var storeName by remember(initialStoreName) { mutableStateOf(initialStoreName) }
    var address by remember(initialAddress) { mutableStateOf(initialAddress) }
    var phone by remember(initialPhone) { mutableStateOf(initialPhone) }
    var receiptNote by remember(initialNote) { mutableStateOf(initialNote) }

    val isPhoneValid = PhoneNormalizer.isValidIndonesianPhone(phone)
    val canSave = ownerName.trim().isNotEmpty() && storeName.trim().isNotEmpty() && isPhoneValid

    BackHandler {
        onBackToRoleSelect()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onBackToRoleSelect,
                        modifier = Modifier.testTag("owner_profile_back_to_role_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Pilih Role",
                            tint = PrimaryBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Pilih Role", color = PrimaryBlue, fontWeight = FontWeight.SemiBold)
                    }
                    Surface(
                        color = PrimaryBlueContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Langkah 2 dari 3 • Profil Toko",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = PrimaryBlue,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.2.dp, PrimaryBlue.copy(alpha = 0.35f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("owner_profile_onboarding_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = PrimaryBlueContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Storefront,
                                        contentDescription = "Profil Owner & Toko",
                                        tint = PrimaryBlue,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Lengkapi Profil Owner & Toko",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateTextPrimary
                                )
                                Text(
                                    text = "Wajib dilengkapi sebelum menuju halaman setup database. No. WA otomatis mengaktifkan saldo Koin Anda.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextSecondary
                                )
                            }
                        }

                        HorizontalDivider(color = SlateBorder)

                        OutlinedTextField(
                            value = ownerName,
                            onValueChange = { ownerName = it },
                            label = { Text("Nama Lengkap Owner *") },
                            placeholder = { Text("Misal: Budi Santoso") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_owner_name_input"),
                            shape = RoundedCornerShape(12.dp)
                        )

                        OutlinedTextField(
                            value = storeName,
                            onValueChange = { storeName = it },
                            label = { Text("Nama Warung / Toko *") },
                            placeholder = { Text("Misal: Warung Maju Jaya") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_store_name_input"),
                            shape = RoundedCornerShape(12.dp)
                        )

                        OutlinedTextField(
                            value = address,
                            onValueChange = { address = it },
                            label = { Text("Alamat Warung / Toko") },
                            placeholder = { Text("Jl. Merdeka No. 12") },
                            maxLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_store_address_input"),
                            shape = RoundedCornerShape(12.dp)
                        )

                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it.filter { ch -> ch.isDigit() || ch == '+' } },
                            label = { Text("No. Telepon / WhatsApp Toko * (Wajib)") },
                            placeholder = { Text("081234567890 atau 628...") },
                            supportingText = {
                                Text(
                                    text = if (phone.isNotBlank() && !isPhoneValid) {
                                        "Format nomor tidak valid. Gunakan 08... atau 628... (10-14 digit)."
                                    } else {
                                        "Otomatis konfirmasi Koin Client & tersinkronisasi (1 nomor = 1 akun)."
                                    },
                                    color = if (phone.isNotBlank() && !isPhoneValid) {
                                        DangerRed
                                    } else {
                                        SlateTextMuted
                                    }
                                )
                            },
                            isError = phone.isNotBlank() && !isPhoneValid,
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.Phone
                            ),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_store_phone_input"),
                            shape = RoundedCornerShape(12.dp)
                        )

                        OutlinedTextField(
                            value = receiptNote,
                            onValueChange = { receiptNote = it },
                            label = { Text("Catatan Kaki Struk (Opsional)") },
                            maxLines = 2,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("onboarding_store_note_input"),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Button(
                            onClick = {
                                viewModel.completeOwnerAndStoreProfilePopup(
                                    ownerName = ownerName,
                                    storeName = storeName.ifBlank { "Warung Kasir KU" },
                                    address = address,
                                    phone = phone,
                                    receiptNote = receiptNote,
                                    onDone = onProfileSavedGoSetup
                                )
                            },
                            enabled = canSave,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("onboarding_profile_save_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                        ) {
                            Text("Simpan Profil & Lanjut Setup", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Halaman 1: Pemilihan Role Pertama Kali (Owner atau Karyawan), lalu diarahkan ke Pemilihan Database.
 */
@Composable
fun DatabaseModeSelectionScreen(
    viewModel: KasirViewModel,
    onOwnerRoleSelected: (needsProfile: Boolean) -> Unit,
    onKaryawanRoleSelected: () -> Unit
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findModeActivity() }
    val savedOwnerProfile by viewModel.savedOwnerProfile.collectAsStateWithLifecycle()
    val savedStoreProfile by viewModel.savedStoreProfileBackup.collectAsStateWithLifecycle()
    val storeSettings by viewModel.storeSettings.collectAsStateWithLifecycle()
    val coinState by viewModel.coinUiState.collectAsStateWithLifecycle()

    val ownerName = savedOwnerProfile.first.ifBlank { "Belum diatur" }
    val storeName = savedStoreProfile.namaWarung.ifBlank { storeSettings.namaWarung }.ifBlank { "Profil Toko Baru" }
    val storePhone = savedStoreProfile.noTelepon.ifBlank { storeSettings.noTelepon }

    BackHandler {
        activity?.finish()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 680.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        color = PrimaryBlueContainer,
                        shape = CircleShape,
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = null,
                                tint = PrimaryBlue,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "Pilih Role Akses Toko",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = SlateTextPrimary
                    )
                    Text(
                        text = "Tentukan peran Anda untuk memulai. Owner melengkapi profil toko, Karyawan langsung hubungkan perangkat.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateTextSecondary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }

                // Cards for Roles
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Owner Card
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.2.dp, PrimaryBlue.copy(alpha = 0.4f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("role_owner_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = PrimaryBlueContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Storefront,
                                            contentDescription = null,
                                            tint = PrimaryBlue,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Surface(
                                    color = PrimaryBlueContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "OWNER",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = PrimaryBlue,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Text(
                                text = "Role Owner Toko",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = SlateTextPrimary
                            )

                            HorizontalDivider(color = SlateBorder)

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                RoleFeatureRow(
                                    text = "Mengisi & melengkapi profil toko serta nomor WA bisnis",
                                    tint = PrimaryBlue
                                )
                                RoleFeatureRow(
                                    text = "Akses penuh Dashboard, Laporan Keuangan, Karyawan & Setup Cloud 1-Klik",
                                    tint = PrimaryBlue
                                )
                                RoleFeatureRow(
                                    text = "Bagikan kode koneksi toko ke perangkat karyawan",
                                    tint = PrimaryBlue
                                )
                            }

                            Button(
                                onClick = { viewModel.selectOwnerRole(onOwnerRoleSelected) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("role_select_owner_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                            ) {
                                Text("Masuk sebagai Owner", fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(8.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Karyawan Card
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.2.dp, DangerRed.copy(alpha = 0.4f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("role_karyawan_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = com.example.ui.theme.DangerRedContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.PhoneAndroid,
                                            contentDescription = null,
                                            tint = DangerRed,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Surface(
                                    color = com.example.ui.theme.DangerRedContainer,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = "KARYAWAN",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = DangerRed,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

    Text(
        text = "Role Karyawan / Kasir",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = SlateTextPrimary
    )

    HorizontalDivider(color = SlateBorder)

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        RoleFeatureRow(
            text = "Tempelkan kode koneksi sekali klik dari Owner",
            tint = DangerRed
        )
        RoleFeatureRow(
            text = "Akses penuh Dashboard, Kasir POS & riwayat transaksi",
            tint = DangerRed
        )
        RoleFeatureRow(
            text = "Bisa menggunakan database Lokal Offline jika tidak terhubung Cloud",
            tint = DangerRed
        )
    }

    Button(
        onClick = { viewModel.selectKaryawanRole(onKaryawanRoleSelected) },
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag("role_select_karyawan_button"),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
    ) {
        Text("Masuk sebagai Karyawan", fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
    }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Halaman 2: Pemilihan Database (Database Cloud Supabase vs Penyimpanan Internal) setelah memilih Role.
 */
@Composable
fun DatabaseChoiceScreen(
    viewModel: KasirViewModel,
    onBackToRoleSelect: () -> Unit,
    onKaryawanSupabaseSelected: () -> Unit,
    onOwnerSetupSelected: () -> Unit,
    onNavigateToMain: (StartupDestination) -> Unit
) {
    val selectedRole by viewModel.selectedUserRole.collectAsStateWithLifecycle()
    val isKaryawan = selectedRole.equals("KARYAWAN", ignoreCase = true)

    BackHandler {
        onBackToRoleSelect()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 620.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onBackToRoleSelect,
                        modifier = Modifier.testTag("db_choice_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Pilih Role",
                            tint = PrimaryBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Pilih Role", color = PrimaryBlue, fontWeight = FontWeight.SemiBold)
                    }
                    Surface(
                        color = if (isKaryawan) com.example.ui.theme.DangerRedContainer else PrimaryBlueContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (isKaryawan) "Role: Karyawan" else "Role: Owner",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isKaryawan) DangerRed else PrimaryBlue,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.2.dp, PrimaryBlue.copy(alpha = 0.35f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Column {
                            Text(
                                text = "Pilih Metode Penyimpanan Database",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.ExtraBold,
                                color = SlateTextPrimary
                            )
                            Text(
                                text = if (isKaryawan) {
                                    "Hubungkan perangkat kasir ini ke Cloud Supabase Owner menggunakan sekali klik, atau gunakan penyimpanan internal lokal."
                                } else {
                                    "Profil toko selesai. Pilih penyimpanan Cloud Supabase atau Penyimpanan Internal perangkat."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SlateTextSecondary,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }

                        HorizontalDivider(color = SlateBorder)

                        // Option 1: Supabase Cloud
                        Card(
                            onClick = {
                                if (isKaryawan) onKaryawanSupabaseSelected() else onOwnerSetupSelected()
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = PrimaryBlueContainer.copy(alpha = 0.45f)),
                            border = BorderStroke(1.dp, PrimaryBlue),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("db_choice_cloud_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Surface(
                                    color = PrimaryBlue,
                                    shape = CircleShape,
                                    modifier = Modifier.size(46.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.CloudQueue,
                                            contentDescription = null,
                                            tint = PureWhite,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isKaryawan) "Sambungkan ke Cloud Owner" else "Cloud Supabase (Setup 1-Klik)",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = SlateTextPrimary
                                    )
                                    Text(
                                        text = if (isKaryawan) "Tempel kode koneksi sekali klik untuk langsung terhubung" else "Sinkronisasi otomatis lintas perangkat & aman",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateTextSecondary
                                    )
                                }
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = PrimaryBlue)
                            }
                        }

                        // Option 2: Internal Storage (Local SQLite / Room)
                        Card(
                            onClick = {
                                viewModel.enterLocalLimitedDatabase { dest ->
                                    onNavigateToMain(dest)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = SlateBackground),
                            border = BorderStroke(1.dp, SlateBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("db_choice_internal_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Surface(
                                    color = SlateBorder,
                                    shape = CircleShape,
                                    modifier = Modifier.size(46.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.PhoneAndroid,
                                            contentDescription = null,
                                            tint = SlateTextPrimary,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Penyimpanan Internal Perangkat",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = SlateTextPrimary
                                    )
                                    Text(
                                        text = "Mode offline lokal mandiri di perangkat ini tanpa akun cloud",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateTextSecondary
                                    )
                                }
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = SlateTextSecondary)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Halaman Khusus Karyawan (saat Role Karyawan memilih Database Supabase):
 * Hanya menampilkan kolom mengisi kode + tombol Hubungkan, lalu langsung menuju Login.
 */
@Composable
fun KaryawanCodeConnectScreen(
    viewModel: KasirViewModel,
    onBackToDatabaseSelect: () -> Unit,
    onConnectedToLogin: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    var codeDraft by remember { mutableStateOf("") }

    BackHandler {
        onBackToDatabaseSelect()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onBackToDatabaseSelect,
                        modifier = Modifier.testTag("karyawan_code_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Pilih Database",
                            tint = PrimaryBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Pilih Database", color = PrimaryBlue, fontWeight = FontWeight.SemiBold)
                    }
                    Surface(
                        color = com.example.ui.theme.DangerRedContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = "Karyawan • Koneksi Sekali Klik",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = DangerRed,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.2.dp, DangerRed.copy(alpha = 0.35f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("karyawan_code_connect_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = com.example.ui.theme.DangerRedContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Link,
                                        contentDescription = null,
                                        tint = DangerRed,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Masukkan Kode Koneksi Cloud",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateTextPrimary
                                )
                                Text(
                                    text = "Tempel link atau snippet Supabase yang diberikan Owner",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextSecondary
                                )
                            }
                        }

                        HorizontalDivider(color = SlateBorder)

                        OutlinedTextField(
                            value = codeDraft,
                            onValueChange = { codeDraft = it },
                            label = { Text("Kode / Snippet Supabase (URL & Anon Key)") },
                            placeholder = { Text("SUPABASE_URL=... \nSUPABASE_ANON_KEY=...") },
                            maxLines = 5,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("karyawan_code_input"),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Button(
                            onClick = {
                                viewModel.connectKaryawanWithCode(codeDraft.trim()) {
                                    onConnectedToLogin()
                                }
                            },
                            enabled = codeDraft.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("karyawan_one_click_connect_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                        ) {
                            Text("Hubungkan", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RoleFeatureRow(text: String, tint: Color) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = tint,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(16.dp)
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = SlateTextPrimary
        )
    }
}

tailrec fun Context.findModeActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findModeActivity()
    else -> null
}
