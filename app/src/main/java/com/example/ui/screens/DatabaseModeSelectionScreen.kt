package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.remote.StartupDestination
import com.example.ui.theme.InfoTeal
import com.example.ui.theme.InfoTealContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PrimaryBlueDark
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.viewmodel.KasirViewModel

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

    val isPhoneValid = com.example.util.PhoneNormalizer.isValidIndonesianPhone(phone)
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
                                        com.example.ui.theme.DangerRed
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
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Hero Header
                Card(
                    shape = RoundedCornerShape(22.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(PrimaryBlueDark, PrimaryBlue)
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Image(
                                painter = painterResource(R.drawable.logo_kasir_ku),
                                contentDescription = "Logo Kasir KU",
                                modifier = Modifier
                                    .size(60.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(PureWhite)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Selamat Datang di Kasir KU",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = PureWhite
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Pilih role Anda terlebih dahulu, lalu pilih jenis penyimpanan database.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PureWhite.copy(alpha = 0.9f)
                                )
                            }
                        }
                    }
                }

                // Ringkasan Profil Toko (jika ada)
                if (savedOwnerProfile.first.isNotBlank() || storePhone.isNotBlank() || coinState.phone08.isNotBlank()) {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, SlateBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("landing_profile_summary_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = PrimaryBlueContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Storefront,
                                        contentDescription = "Ringkasan Toko",
                                        tint = PrimaryBlue,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = storeName,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateTextPrimary
                                )
                                Text(
                                    text = listOfNotNull(
                                        "Owner: $ownerName",
                                        storePhone.takeIf { it.isNotBlank() }?.let { "WA: $it" }
                                    ).joinToString(" • "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextSecondary
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Pilih Role Pengguna",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = SlateTextPrimary,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )

                // Role 1: Owner
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.8.dp, PrimaryBlue),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("role_card_owner")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    color = PrimaryBlueContainer,
                                    shape = CircleShape,
                                    modifier = Modifier.size(46.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.AdminPanelSettings,
                                            contentDescription = "Role Owner",
                                            tint = PrimaryBlue,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Role Owner (Pemilik)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = SlateTextPrimary
                                    )
                                    Text(
                                        text = "Untuk pemilik toko atau admin utama",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PrimaryBlue
                                    )
                                }
                            }
                            Surface(
                                color = SuccessGreenContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "PEMILIK",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = SuccessGreen,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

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

                // Role 2: Karyawan
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.4.dp, InfoTeal),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("role_card_karyawan")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    color = InfoTealContainer,
                                    shape = CircleShape,
                                    modifier = Modifier.size(46.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Badge,
                                            contentDescription = "Role Karyawan",
                                            tint = InfoTeal,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Role Karyawan (Kasir)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = SlateTextPrimary
                                    )
                                    Text(
                                        text = "Sambungkan toko Owner atau gunakan mode perangkat",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = InfoTeal,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Surface(
                                color = InfoTealContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "STAF",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = InfoTeal,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = SlateBorder)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            RoleFeatureRow(
                                text = "Sambungkan ke database Supabase Owner cukup dengan mengisi kode",
                                tint = InfoTeal
                            )
                            RoleFeatureRow(
                                text = "Langsung menuju halaman Login menggunakan akun karyawan dari Owner",
                                tint = InfoTeal
                            )
                            RoleFeatureRow(
                                text = "Akses Dashboard, transaksi POS, produk, pesanan, riwayat & kas",
                                tint = InfoTeal
                            )
                        }

                        OutlinedButton(
                            onClick = { viewModel.selectKaryawanRole(onKaryawanRoleSelected) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("role_select_karyawan_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.4.dp, InfoTeal),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = InfoTeal)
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

                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Kasir KU • Point of Sale Modern untuk UMKM",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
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
                .padding(horizontal = 18.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onBackToRoleSelect,
                        modifier = Modifier.testTag("db_choice_back_to_role_button")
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
                        color = if (isKaryawan) InfoTealContainer else PrimaryBlueContainer,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text(
                            text = if (isKaryawan) "Role: Karyawan" else "Role: Owner",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isKaryawan) InfoTeal else PrimaryBlue,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Pilih Database Penyimpanan",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = SlateTextPrimary
                    )
                    Text(
                        text = if (isKaryawan) {
                            "Pilih Database Supabase untuk memasukkan kode koneksi dari Owner, atau gunakan Penyimpanan Internal perangkat."
                        } else {
                            "Tentukan tempat penyimpanan data toko Anda sebelum melanjutkan."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextSecondary
                    )
                }

                // Pilihan 1: Database Cloud Supabase
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.8.dp, PrimaryBlue),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("db_choice_supabase_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    color = PrimaryBlueContainer,
                                    shape = CircleShape,
                                    modifier = Modifier.size(46.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.CloudQueue,
                                            contentDescription = "Database Supabase",
                                            tint = PrimaryBlue,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Database Cloud (Supabase)",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = SlateTextPrimary
                                    )
                                    Text(
                                        text = if (isKaryawan) "Sambungkan ke toko Owner dengan kode" else "Sinkronisasi online & multi-perangkat",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = PrimaryBlue
                                    )
                                }
                            }
                            Surface(
                                color = SuccessGreenContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "DISARANKAN",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = SuccessGreen,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        HorizontalDivider(color = SlateBorder)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            RoleFeatureRow(
                                text = "Data produk, transaksi & stok tersimpan aman di Cloud Supabase",
                                tint = PrimaryBlue
                            )
                            RoleFeatureRow(
                                text = "Sinkron real-time antara perangkat Owner, Kasir & Versi Web",
                                tint = PrimaryBlue
                            )
                            RoleFeatureRow(
                                text = if (isKaryawan) "Isi kode koneksi dari Owner lalu langsung menuju halaman Login" else "Setup otomatis 1-klik atau koneksi manual dengan mudah",
                                tint = PrimaryBlue
                            )
                        }

                        Button(
                            onClick = {
                                viewModel.chooseSupabaseDatabase(
                                    onKaryawanConnect = onKaryawanSupabaseSelected,
                                    onOwnerSetup = onOwnerSetupSelected,
                                    onNavigateToMain = onNavigateToMain
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("db_choice_supabase_button"),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                        ) {
                            Text("Pilih Database Supabase", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Pilihan 2: Penyimpanan Internal (Tanpa informasi kuota 20 transaksi)
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.3.dp, InfoTeal),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("db_choice_internal_card")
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
                                color = InfoTealContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.PhoneAndroid,
                                        contentDescription = "Penyimpanan Internal",
                                        tint = InfoTeal,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = "Penyimpanan Internal",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateTextPrimary
                                )
                                Text(
                                    text = "Simpan data langsung di perangkat",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InfoTeal,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }

                        HorizontalDivider(color = SlateBorder)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            RoleFeatureRow(
                                text = "Langsung siap digunakan tanpa konfigurasi server",
                                tint = InfoTeal
                            )
                            RoleFeatureRow(
                                text = "Cepat dan tetap berjalan normal tanpa koneksi internet",
                                tint = InfoTeal
                            )
                            RoleFeatureRow(
                                text = "Dapat dihubungkan ke Cloud Supabase kapan saja lewat menu Setup Cloud",
                                tint = InfoTeal
                            )
                        }

                        OutlinedButton(
                            onClick = { viewModel.enterLocalLimitedDatabase(onNavigateToMain) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("db_choice_internal_button"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.4.dp, InfoTeal),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = InfoTeal)
                        ) {
                            Text("Gunakan Penyimpanan Internal", fontWeight = FontWeight.Bold)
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
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onBackToDatabaseSelect,
                        modifier = Modifier.testTag("karyawan_back_to_role_button")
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
                }

                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.2.dp, InfoTeal.copy(alpha = 0.55f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                color = InfoTealContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Link,
                                        contentDescription = "Kode Koneksi Karyawan",
                                        tint = InfoTeal,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Sambungkan Toko (Karyawan)",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateTextPrimary
                                )
                                Text(
                                    text = "Isi atau tempel kode koneksi Supabase dari Owner, lalu tekan Hubungkan untuk menuju halaman Login.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextSecondary
                                )
                            }
                        }

                        OutlinedTextField(
                            value = codeDraft,
                            onValueChange = { codeDraft = it },
                            label = { Text("Kode Koneksi") },
                            placeholder = { Text("Masukkan atau tempel kode dari Owner di sini...") },
                            minLines = 3,
                            maxLines = 6,
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("karyawan_connect_code_input"),
                            shape = RoundedCornerShape(14.dp)
                        )

                        Button(
                            onClick = {
                                val clipboardText = clipboardManager.getText()?.text.orEmpty().trim()
                                val effectiveCode = codeDraft.trim().ifBlank { clipboardText }
                                if (effectiveCode.isNotBlank() && codeDraft.isBlank()) {
                                    codeDraft = effectiveCode
                                }
                                if (effectiveCode.isBlank()) {
                                    viewModel.emitMessage("Isi atau tempel kode koneksi dari Owner terlebih dahulu.")
                                } else {
                                    viewModel.connectKaryawanWithCode(
                                        rawSnippet = effectiveCode,
                                        onSuccessGoLogin = onConnectedToLogin
                                    )
                                }
                            },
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
private fun RoleFeatureRow(text: String, tint: Color) {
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

private tailrec fun Context.findModeActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findModeActivity()
    else -> null
}
