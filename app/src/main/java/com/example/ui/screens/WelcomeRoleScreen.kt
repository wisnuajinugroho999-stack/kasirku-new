package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.remote.KasirRepository
import com.example.data.remote.StartupDestination
import com.example.ui.components.OfflineModeBanner
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.ui.viewmodel.KasirViewModel
import kotlinx.coroutines.launch

@Composable
fun WelcomeRoleScreen(
    viewModel: KasirViewModel,
    onSelectSetup: () -> Unit,
    onSelectOwner: () -> Unit,
    onSelectKasir: () -> Unit,
    onDirectLogin: () -> Unit = {},
    onDemoDestination: (StartupDestination) -> Unit = {}
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findOwnerActivity() }
    val scope = rememberCoroutineScope()

    val youtubeUrl by viewModel.setupGuideYoutubeUrl.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val session by viewModel.sessionState.collectAsStateWithLifecycle()

    var showDemoDialog by remember { mutableStateOf(false) }
    var showSetupCodeDialog by remember { mutableStateOf(false) }
    var setupCodeInput by remember { mutableStateOf("") }

    fun openAdminDevWhatsApp() {
        val waUrl = "https://wa.me/6285692777761"
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)))
        }.onFailure {
            viewModel.emitMessage("Gagal membuka WhatsApp Admin Dev: ${it.message}")
        }
    }

    BackHandler {
        activity?.finish()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(PureWhite, SlateBackground, PrimaryBlueContainer.copy(alpha = 0.2f))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Column(
                modifier = Modifier.widthIn(max = 500.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                OfflineModeBanner(
                    isOnline = isOnline,
                    pendingCount = pendingSyncCount,
                    isDemoMode = session.isDemoMode,
                    modifier = Modifier.padding(bottom = 14.dp)
                )

                Image(
                    painter = painterResource(id = R.drawable.logo_kasir_ku),
                    contentDescription = "Logo Kasir KU",
                    modifier = Modifier
                        .size(104.dp)
                        .clip(RoundedCornerShape(24.dp))
                )

                Spacer(Modifier.height(18.dp))

                Text(
                    text = "Selamat Datang di Kasir KU",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = SlateTextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Pilih peran Anda untuk masuk atau menyiapkan koneksi database.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateTextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(26.dp))

                RoleSelectionCard(
                    title = "Setup Database",
                    subtitle = "Buat tabel Supabase baru, lihat panduan & SQL script, atau konfig 1 klik (memerlukan kode aktivasi 6 angka).",
                    icon = Icons.Default.Storage,
                    accentColor = SlateTextPrimary,
                    accentContainer = SlateSurfaceVariant,
                    testTag = "welcome_setup_button",
                    onClick = {
                        setupCodeInput = ""
                        showSetupCodeDialog = true
                    }
                )

                Spacer(Modifier.height(8.dp))

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Untuk mendapatkan kode setup silahkan hubungi admin dev. di bawah ini.",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateTextSecondary,
                        textAlign = TextAlign.Center
                    )
                    OutlinedButton(
                        onClick = { openAdminDevWhatsApp() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("welcome_wa_admin_dev_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.2.dp, SuccessGreen),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = SuccessGreenContainer.copy(alpha = 0.55f),
                            contentColor = SuccessGreen
                        )
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = "WA Admin Dev",
                            tint = SuccessGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "WA Admin Dev",
                            fontWeight = FontWeight.SemiBold,
                            color = SuccessGreen
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                RoleSelectionCard(
                    title = "Owner / Pemilik Toko",
                    subtitle = "Jika kode sudah tersimpan & terhubung langsung ke halaman Login, atau hubungkan 1 Klik / URL & Anon Key Supabase.",
                    icon = Icons.Default.AdminPanelSettings,
                    accentColor = PrimaryBlue,
                    accentContainer = PrimaryBlueContainer,
                    testTag = "welcome_owner_button",
                    onClick = {
                        viewModel.checkRoleDirectToLogin(isOwnerRole = true) { canSkip ->
                            if (canSkip) {
                                onDirectLogin()
                            } else {
                                viewModel.completeRoleOnboarding("OWNER") {
                                    onSelectOwner()
                                }
                            }
                        }
                    }
                )

                Spacer(Modifier.height(14.dp))

                RoleSelectionCard(
                    title = "Karyawan",
                    subtitle = "Jika kode sudah tersimpan & terhubung langsung ke halaman Login, atau konfig 1 Klik / masukkan URL & Anon Key.",
                    icon = Icons.Default.Badge,
                    accentColor = SuccessGreen,
                    accentContainer = SuccessGreenContainer,
                    testTag = "welcome_kasir_button",
                    onClick = {
                        viewModel.checkRoleDirectToLogin(isOwnerRole = false) { canSkip ->
                            if (canSkip) {
                                onDirectLogin()
                            } else {
                                viewModel.completeRoleOnboarding("KASIR") {
                                    onSelectKasir()
                                }
                            }
                        }
                    }
                )

                Spacer(Modifier.height(14.dp))

                RoleSelectionCard(
                    title = "Buka Mode Demo",
                    subtitle = "Coba seluruh fitur secara lokal tanpa koneksi database (maksimal ${KasirRepository.MAX_DEMO_TRANSACTIONS} transaksi, terhapus saat keluar).",
                    icon = Icons.Default.Science,
                    accentColor = WarningAmber,
                    accentContainer = WarningAmberContainer,
                    testTag = "welcome_demo_button",
                    onClick = { showDemoDialog = true }
                )

                Spacer(Modifier.height(14.dp))

                RoleSelectionCard(
                    title = "Panduan Step-by-Step (YouTube)",
                    subtitle = if (youtubeUrl.isNotBlank()) {
                        "Tonton video tutorial cara setup & penggunaan Kasir KU di YouTube."
                    } else {
                        "Link video panduan YouTube dapat ditambahkan oleh Developer."
                    },
                    icon = Icons.Default.SmartDisplay,
                    accentColor = Color(0xFFDC2626),
                    accentContainer = Color(0xFFFEE2E2),
                    testTag = "welcome_youtube_guide_button",
                    onClick = {
                        val trimmed = youtubeUrl.trim()
                        if (trimmed.isBlank()) {
                            viewModel.emitMessage("Link YouTube panduan belum diatur di Mode Developer.")
                        } else {
                            runCatching {
                                val normalized = if (trimmed.startsWith("http")) trimmed else "https://$trimmed"
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(normalized)))
                            }.onFailure {
                                viewModel.emitMessage("Gagal membuka link YouTube: ${it.message}")
                            }
                        }
                    }
                )

                Spacer(Modifier.height(22.dp))

                Text(
                    text = "Data tersimpan aman secara lokal & otomatis sinkron saat terhubung internet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    if (showSetupCodeDialog) {
        AlertDialog(
            onDismissRequest = { showSetupCodeDialog = false },
            icon = { Icon(Icons.Default.Key, contentDescription = null, tint = PrimaryBlue) },
            title = { Text("Masukkan Kode Aktivasi Setup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Halaman Setup Database dilindungi oleh kode aktivasi 6 angka dari Mode Developer.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextSecondary
                    )
                    OutlinedTextField(
                        value = setupCodeInput,
                        onValueChange = { setupCodeInput = it.filter { ch -> ch.isDigit() }.take(6) },
                        label = { Text("Kode Aktivasi (6 Angka)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("welcome_setup_code_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                    Text(
                        text = "Untuk mendapatkan kode setup silahkan hubungi admin dev. di bawah ini.",
                        style = MaterialTheme.typography.labelSmall,
                        color = SlateTextSecondary
                    )
                    OutlinedButton(
                        onClick = { openAdminDevWhatsApp() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("welcome_dialog_wa_admin_dev_button"),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.2.dp, SuccessGreen)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = "WA Admin Dev",
                            tint = SuccessGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("WA Admin Dev", color = SuccessGreen, fontWeight = FontWeight.SemiBold)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            if (viewModel.verifySetupActivationCode(setupCodeInput)) {
                                showSetupCodeDialog = false
                                viewModel.completeRoleOnboarding("SETUP") {
                                    onSelectSetup()
                                }
                            } else {
                                viewModel.emitMessage("Kode aktivasi 6 angka tidak sesuai atau sudah kedaluwarsa.")
                            }
                        }
                    },
                    enabled = setupCodeInput.length == 6,
                    modifier = Modifier.testTag("welcome_setup_code_confirm")
                ) {
                    Text("Buka Setup")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSetupCodeDialog = false }) { Text("Batal") }
            }
        )
    }

    if (showDemoDialog) {
        AlertDialog(
            onDismissRequest = { showDemoDialog = false },
            icon = { Icon(Icons.Default.Science, contentDescription = null, tint = WarningAmber) },
            title = { Text("Mode Demo (Maks ${KasirRepository.MAX_DEMO_TRANSACTIONS} Transaksi)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(color = WarningAmberContainer, shape = RoundedCornerShape(10.dp)) {
                        Text(
                            text = "Semua fitur terbuka untuk uji coba (POS, Produk, AI Produk, Diskon, Gudang, Laporan) dengan batas ${KasirRepository.MAX_DEMO_TRANSACTIONS} transaksi. Data tersimpan lokal sementara dan otomatis terhapus saat keluar aplikasi.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextPrimary,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                    Button(
                        onClick = {
                            showDemoDialog = false
                            viewModel.enterDemoMode("Owner", onDemoDestination)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("welcome_demo_owner_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                    ) {
                        Text("Masuk sebagai Owner (Demo)", fontWeight = FontWeight.SemiBold)
                    }
                    OutlinedButton(
                        onClick = {
                            showDemoDialog = false
                            viewModel.enterDemoMode("Karyawan", onDemoDestination)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("welcome_demo_karyawan_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("Masuk sebagai Karyawan (Demo)", fontWeight = FontWeight.SemiBold)
                    }
                    TextButton(
                        onClick = {
                            showDemoDialog = false
                            viewModel.enterDemoMode(null, onDemoDestination)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("welcome_demo_login_button")
                    ) {
                        Text("Login Manual Demo (owner / karyawan)")
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showDemoDialog = false }) {
                    Text("Tutup")
                }
            }
        )
    }
}

@Composable
private fun RoleSelectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    accentContainer: Color,
    testTag: String,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.5.dp, accentColor.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Surface(
                color = accentContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.size(54.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = SlateTextPrimary
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextSecondary
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = accentColor
            )
        }
    }
}

private tailrec fun Context.findOwnerActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findOwnerActivity()
    else -> null
}
