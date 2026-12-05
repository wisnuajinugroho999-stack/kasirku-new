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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.remote.SupabaseSyncClient
import com.example.ui.components.OfflineModeBanner
import com.example.ui.theme.DangerRed
import com.example.ui.theme.DangerRedContainer
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.viewmodel.KasirViewModel
import com.example.ui.viewmodel.SupabaseConnectionStatus
import kotlinx.coroutines.launch

@Composable
fun KasirSetupScreen(
    viewModel: KasirViewModel,
    isOwnerRole: Boolean = false,
    onNavigateToLogin: () -> Unit,
    onSwitchToOwnerSetup: () -> Unit,
    onOpenWelcomeRole: () -> Unit = {}
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findKasirActivity() }
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val savedSupabaseUrl by viewModel.supabaseUrl.collectAsStateWithLifecycle()
    val savedSupabaseKey by viewModel.supabaseAnonKey.collectAsStateWithLifecycle()
    val connectionStatus by viewModel.supabaseConnectionStatus.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
    val session by viewModel.sessionState.collectAsStateWithLifecycle()
    val youtubeUrl by viewModel.setupGuideYoutubeUrl.collectAsStateWithLifecycle()

    LaunchedEffect(
        session.isDatabaseConnected,
        session.databaseId,
        session.isDemoMode,
        savedSupabaseUrl,
        savedSupabaseKey,
        isOnline
    ) {
        viewModel.verifySupabaseConnection(silent = true)
    }

    var supabaseUrlDraft by remember(savedSupabaseUrl) { mutableStateOf(savedSupabaseUrl) }
    var supabaseAnonKeyDraft by remember(savedSupabaseKey) { mutableStateOf(savedSupabaseKey) }
    var quickTokenDraft by remember { mutableStateOf("") }

    var showOneClickTokenDialog by remember { mutableStateOf(false) }
    var showConnectedCredentialsDialog by remember { mutableStateOf(false) }
    var showOneClickGuideDialog by remember { mutableStateOf(false) }
    var showSetupCodeDialog by remember { mutableStateOf(false) }
    var setupCodeInput by remember { mutableStateOf("") }

    val roleKey = if (isOwnerRole) "OWNER" else "KASIR"

    fun openBrowserUrl(url: String) {
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }.onFailure {
            viewModel.emitMessage("Tidak dapat membuka browser: ${it.message}")
        }
    }

    fun openAdminDevWhatsApp() {
        val waUrl = "https://wa.me/6285692777761"
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(waUrl)))
        }.onFailure {
            viewModel.emitMessage("Gagal membuka WhatsApp Admin Dev: ${it.message}")
        }
    }

    fun applySmartPaste(rawText: String) {
        val extractedUrl = SupabaseSyncClient.extractSupabaseUrl(rawText)
        val extractedKey = SupabaseSyncClient.extractAnonKeyOnly(rawText)
        if (extractedUrl.isNotBlank()) {
            supabaseUrlDraft = extractedUrl
        }
        if (extractedKey.isNotBlank() && !SupabaseSyncClient.isManagementToken(extractedKey)) {
            supabaseAnonKeyDraft = extractedKey
        }
    }

    fun triggerOneClickConnect(overrideTokenOrKey: String? = null) {
        val clipText = clipboardManager.getText()?.text.orEmpty()
        val (_, clipParsedKey) = SupabaseSyncClient.parseQuickConfigInput(clipText)
        val inputTokenOrKey = overrideTokenOrKey?.trim()
            ?: quickTokenDraft.trim()
                .ifBlank { clipParsedKey }
                .ifBlank { supabaseAnonKeyDraft.trim() }
        viewModel.connectSupabaseOneClick(
            rawUrl = supabaseUrlDraft,
            rawAnonKey = inputTokenOrKey,
            clipboardSnippet = clipText,
            onboardingRole = roleKey,
            onFieldsResolved = { resolvedUrl, resolvedKey ->
                supabaseUrlDraft = resolvedUrl
                supabaseAnonKeyDraft = resolvedKey
            },
            onNeedsCredentials = {
                showOneClickTokenDialog = true
            },
            onSuccess = {
                showConnectedCredentialsDialog = true
            }
        )
    }

    BackHandler {
        activity?.finish()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SlateBackground)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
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
                    modifier = Modifier.padding(bottom = 12.dp)
                )

                Image(
                    painter = painterResource(id = R.drawable.logo_kasir_ku),
                    contentDescription = "Logo Kasir KU",
                    modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(22.dp))
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = if (isOwnerRole) "Hubungkan Perangkat Owner" else "Hubungkan Perangkat Karyawan",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = SlateTextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isOwnerRole) {
                        "Gunakan Konfig 1 Klik (token sbp_... atau tempel kode) maupun isi manual URL & Anon Key Supabase Anda."
                    } else {
                        "Gunakan Konfig 1 Klik (tempel kode dari Owner / token sbp_...) atau masukkan URL & Anon Key secara manual."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateTextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(16.dp))

                // Live Connection Status & 1-Tap Reconnect Indicator
                when (val status = connectionStatus) {
                    is SupabaseConnectionStatus.ValidConnected -> {
                        Surface(
                            color = SuccessGreenContainer,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.3.dp, SuccessGreen.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("kasir_connection_status_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDone,
                                        contentDescription = "Supabase Terhubung Valid",
                                        tint = SuccessGreen,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Surface(
                                            color = SuccessGreen,
                                            shape = RoundedCornerShape(6.dp)
                                        ) {
                                            Text(
                                                text = "TERHUBUNG & VALID",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = PureWhite,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(Modifier.height(3.dp))
                                        Text(
                                            text = status.url,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = SlateTextPrimary
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.verifySupabaseConnection(silent = false) },
                                        modifier = Modifier.testTag("kasir_verify_connection_button")
                                    ) {
                                        Icon(
                                            Icons.Default.Refresh,
                                            contentDescription = "Cek Koneksi Supabase",
                                            tint = SuccessGreen
                                        )
                                    }
                                }
                                Button(
                                    onClick = onNavigateToLogin,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("kasir_direct_login_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Masuk ke Halaman Login", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }

                    is SupabaseConnectionStatus.Checking -> {
                        Surface(
                            color = PrimaryBlueContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("kasir_connection_status_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = PrimaryBlue,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = "Memeriksa validitas koneksi Supabase (${status.url})...",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextPrimary
                                )
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }

                    is SupabaseConnectionStatus.Disconnected -> {
                        Surface(
                            color = DangerRedContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.2.dp, DangerRed.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("kasir_connection_status_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudOff,
                                        contentDescription = "Database Terputus",
                                        tint = DangerRed,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Database Belum Terhubung / Terputus",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = DangerRed
                                        )
                                        Text(
                                            text = status.reason,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateTextPrimary
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.verifySupabaseConnection(silent = false) },
                                        modifier = Modifier.testTag("kasir_verify_connection_button")
                                    ) {
                                        Icon(Icons.Default.Refresh, contentDescription = "Cek Koneksi", tint = DangerRed)
                                    }
                                }
                                if (status.hasSavedCredentials || supabaseAnonKeyDraft.isNotBlank()) {
                                    Button(
                                        onClick = {
                                            viewModel.reconnectSupabaseDatabase(
                                                draftUrl = supabaseUrlDraft,
                                                draftKey = quickTokenDraft.trim().ifBlank { supabaseAnonKeyDraft.trim() },
                                                clipboardSnippet = clipboardManager.getText()?.text.orEmpty(),
                                                onFieldsResolved = { resolvedUrl, resolvedKey ->
                                                    supabaseUrlDraft = resolvedUrl
                                                    supabaseAnonKeyDraft = resolvedKey
                                                },
                                                onNeedsCredentials = { showOneClickTokenDialog = true },
                                                onSuccess = { showConnectedCredentialsDialog = true }
                                            )
                                        },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("kasir_reconnect_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                                    ) {
                                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Hubungkan Kembali ke Database", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }

                    is SupabaseConnectionStatus.NotConfigured,
                    is SupabaseConnectionStatus.DemoMode -> Unit
                }

                // Card 1: Konfigurasi Supabase 1 Klik (lengkap dengan fungsi & pendukung)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.3.dp, SuccessGreen.copy(alpha = 0.55f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = SuccessGreenContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Bolt, contentDescription = null, tint = SuccessGreen)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "1. Konfigurasi Sekali Klik",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateTextPrimary
                                )
                                Text(
                                    text = if (isOwnerRole) {
                                        "Login akun Supabase (buat token sbp_...) atau tempel kode lengkap agar URL & Anon Key otomatis terkonfigurasi."
                                    } else {
                                        "Tempel kode salinan dari Owner / token sbp_... (atau cukup simpan di clipboard) lalu hubungkan otomatis dalam 1 klik."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextSecondary
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = { openBrowserUrl(SupabaseSyncClient.SUPABASE_TOKENS_URL) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("kasir_open_tokens_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, PrimaryBlue)
                        ) {
                            Icon(Icons.Default.OpenInBrowser, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Login Supabase (Email / Google) & Buat Token", color = PrimaryBlue, fontWeight = FontWeight.SemiBold)
                        }

                        OutlinedTextField(
                            value = quickTokenDraft,
                            onValueChange = { incoming ->
                                quickTokenDraft = incoming
                                applySmartPaste(incoming)
                            },
                            label = { Text("Token sbp_... / Kode dari Owner / Anon Key") },
                            placeholder = { Text("Tempel token/kode atau biarkan kosong (baca clipboard)") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        val pasted = clipboardManager.getText()?.text.orEmpty().trim()
                                        if (pasted.isNotBlank()) {
                                            quickTokenDraft = pasted
                                            applySmartPaste(pasted)
                                            viewModel.emitMessage("Kode dari clipboard ditempelkan.")
                                        } else {
                                            viewModel.emitMessage("Clipboard masih kosong.")
                                        }
                                    },
                                    modifier = Modifier.testTag("kasir_paste_quick_token_button")
                                ) {
                                    Icon(Icons.Default.ContentPaste, contentDescription = "Tempel dari Clipboard", tint = PrimaryBlue)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("kasir_quick_token_input"),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Button(
                            onClick = { triggerOneClickConnect() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("kasir_one_click_config_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Konfig & Hubungkan 1 Klik", fontWeight = FontWeight.Bold)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showOneClickGuideDialog = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("kasir_one_click_guide_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, SlateBorder)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Panduan 1 Klik", color = PrimaryBlue, fontWeight = FontWeight.SemiBold)
                            }

                            if (youtubeUrl.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        val normalized = if (youtubeUrl.trim().startsWith("http")) {
                                            youtubeUrl.trim()
                                        } else {
                                            "https://${youtubeUrl.trim()}"
                                        }
                                        openBrowserUrl(normalized)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("kasir_youtube_guide_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.6f))
                                ) {
                                    Icon(Icons.Default.SmartDisplay, contentDescription = null, tint = DangerRed, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Video Panduan", color = DangerRed, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        Surface(
                            color = PrimaryBlueContainer.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    Icons.Default.Info,
                                    contentDescription = null,
                                    tint = PrimaryBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (isOwnerRole) {
                                        "Setelah login Supabase di browser & menyalin token sbp_..., tekan Konfig & Hubungkan 1 Klik. URL & Anon Key otomatis terisi, terhubung, dan siap disalin untuk Karyawan."
                                    } else {
                                        "Cukup salin kode dari Owner (atau token sbp_...) ke clipboard lalu tekan Konfig & Hubungkan 1 Klik — tidak perlu menyalin URL dan Anon Key satu per satu."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextPrimary
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Card 2: Input Manual URL & Anon Key
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, SlateBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "2. Pengaturan Manual URL & Anon Key",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = SlateTextPrimary
                        )

                        OutlinedButton(
                            onClick = {
                                val clip = clipboardManager.getText()?.text.orEmpty().trim()
                                if (clip.isBlank()) {
                                    viewModel.emitMessage("Clipboard masih kosong.")
                                } else {
                                    val beforeUrl = supabaseUrlDraft
                                    val beforeKey = supabaseAnonKeyDraft
                                    applySmartPaste(clip)
                                    if (supabaseUrlDraft == beforeUrl && supabaseAnonKeyDraft == beforeKey && !clip.contains("\n")) {
                                        if (clip.startsWith("http", ignoreCase = true)) {
                                            supabaseUrlDraft = clip
                                        } else {
                                            supabaseAnonKeyDraft = clip
                                        }
                                    }
                                    viewModel.emitMessage("Kode dari clipboard ditempelkan.")
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("kasir_setup_paste_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, PrimaryBlue)
                        ) {
                            Icon(Icons.Default.ContentPaste, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Tempel Kode dari Clipboard", color = PrimaryBlue, fontWeight = FontWeight.SemiBold)
                        }

                        OutlinedTextField(
                            value = supabaseUrlDraft,
                            onValueChange = { incoming ->
                                val parsedUrl = SupabaseSyncClient.extractSupabaseUrl(incoming)
                                val parsedKey = SupabaseSyncClient.extractAnonKeyOnly(incoming)
                                if (parsedUrl.isNotBlank() && parsedKey.isNotBlank()) {
                                    supabaseUrlDraft = parsedUrl
                                    supabaseAnonKeyDraft = parsedKey
                                } else {
                                    supabaseUrlDraft = incoming
                                }
                            },
                            label = { Text("URL Supabase") },
                            placeholder = { Text("https://xxxxx.supabase.co") },
                            leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("kasir_setup_url_input"),
                            shape = RoundedCornerShape(12.dp)
                        )

                        OutlinedTextField(
                            value = supabaseAnonKeyDraft,
                            onValueChange = { incoming ->
                                val parsedUrl = SupabaseSyncClient.extractSupabaseUrl(incoming)
                                val parsedKey = SupabaseSyncClient.extractAnonKeyOnly(incoming)
                                if (parsedUrl.isNotBlank() && parsedKey.isNotBlank()) {
                                    supabaseUrlDraft = parsedUrl
                                    supabaseAnonKeyDraft = parsedKey
                                } else {
                                    supabaseAnonKeyDraft = incoming
                                }
                            },
                            label = { Text("Kode Anon Key Supabase") },
                            placeholder = { Text("Tempel eyJ... atau sb_publishable_...") },
                            leadingIcon = { Icon(Icons.Default.Key, contentDescription = null) },
                            maxLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("kasir_setup_key_input"),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Button(
                            onClick = {
                                viewModel.connectSupabaseForKasir(
                                    rawUrl = supabaseUrlDraft,
                                    rawAnonKey = supabaseAnonKeyDraft,
                                    isOwner = isOwnerRole,
                                    onSuccess = onNavigateToLogin
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("kasir_setup_save_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Simpan & Hubungkan", fontWeight = FontWeight.Bold)
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = { openBrowserUrl(SupabaseSyncClient.SUPABASE_API_SETTINGS_URL) },
                                modifier = Modifier.testTag("kasir_open_api_settings_button")
                            ) {
                                Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Buka Project Settings -> API")
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                TextButton(
                    onClick = {
                        setupCodeInput = ""
                        showSetupCodeDialog = true
                    },
                    modifier = Modifier.testTag("kasir_setup_switch_owner_button")
                ) {
                    Text(
                        if (isOwnerRole) "Belum instal tabel? Buka Halaman Setup Database"
                        else "Anda Admin/Setup? Buka Halaman Setup Database",
                        color = PrimaryBlue
                    )
                }

                Spacer(Modifier.height(4.dp))

                Text(
                    text = "Untuk mendapatkan kode setup silahkan hubungi admin dev. di bawah ini.",
                    style = MaterialTheme.typography.labelSmall,
                    color = SlateTextSecondary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = { openAdminDevWhatsApp() },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("kasir_setup_wa_admin_dev_button"),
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
                    Text("WA Admin Dev", color = SuccessGreen, fontWeight = FontWeight.SemiBold)
                }

                Spacer(Modifier.height(8.dp))

                OutlinedButton(
                    onClick = onOpenWelcomeRole,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("kasir_setup_welcome_role_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.2.dp, PrimaryBlue)
                ) {
                    Icon(Icons.Default.Group, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Pilih Role (Setup / Owner / Karyawan / Demo)", color = PrimaryBlue, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    // Dialog input Access Token / Kode cepat saat Konfig 1 Klik ditekan tanpa token/key
    if (showOneClickTokenDialog) {
        var modalTokenInput by remember(quickTokenDraft) { mutableStateOf(quickTokenDraft) }
        AlertDialog(
            onDismissRequest = { showOneClickTokenDialog = false },
            icon = { Icon(Icons.Default.Bolt, contentDescription = null, tint = SuccessGreen) },
            title = { Text("Konfigurasi Sekali Klik") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Tempel Access Token Supabase (sbp_...) untuk mengambil URL & Anon Key otomatis, atau tempel kode salinan lengkap dari Owner.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextSecondary
                    )
                    OutlinedTextField(
                        value = modalTokenInput,
                        onValueChange = { modalTokenInput = it },
                        label = { Text("Token sbp_... atau Kode Lengkap / Anon Key") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(
                                onClick = {
                                    val pasted = clipboardManager.getText()?.text.orEmpty().trim()
                                    if (pasted.isNotBlank()) {
                                        modalTokenInput = pasted
                                        applySmartPaste(pasted)
                                    }
                                },
                                modifier = Modifier.testTag("kasir_one_click_modal_paste_button")
                            ) {
                                Icon(Icons.Default.ContentPaste, contentDescription = "Tempel dari Clipboard", tint = PrimaryBlue)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("kasir_one_click_modal_token_input"),
                        shape = RoundedCornerShape(12.dp)
                    )
                    TextButton(
                        onClick = { openBrowserUrl(SupabaseSyncClient.SUPABASE_TOKENS_URL) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Buka Halaman Access Token Supabase")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = modalTokenInput.trim()
                        if (trimmed.isBlank()) {
                            viewModel.emitMessage("Masukkan token sbp_... atau kode/Anon Key terlebih dahulu.")
                        } else {
                            quickTokenDraft = trimmed
                            applySmartPaste(trimmed)
                            showOneClickTokenDialog = false
                            triggerOneClickConnect(overrideTokenOrKey = trimmed)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                    modifier = Modifier.testTag("kasir_one_click_modal_confirm_button")
                ) {
                    Text("Hubungkan Sekarang")
                }
            },
            dismissButton = {
                TextButton(onClick = { showOneClickTokenDialog = false }) {
                    Text("Batal")
                }
            }
        )
    }

    // Dialog Panduan Konfigurasi 1 Klik (Bergambar)
    if (showOneClickGuideDialog) {
        AlertDialog(
            onDismissRequest = { showOneClickGuideDialog = false },
            icon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, tint = PrimaryBlue) },
            title = { Text("Panduan Konfigurasi 1 Klik") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Cara 1 — Pakai Token Supabase (sbp_...)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue
                    )
                    Text(
                        text = "1. Tekan \"Login Supabase (Email / Google) & Buat Token\" lalu login ke akun Supabase Anda.\n2. Klik Generate New Token dan salin kode berawalan sbp_...\n3. Kembali ke Kasir KU lalu tekan \"Konfig & Hubungkan 1 Klik\".",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextPrimary
                    )
                    Image(
                        painter = painterResource(id = R.drawable.img_guide_supabase_keys),
                        contentDescription = "Panduan Token dan Key Supabase",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    HorizontalDivider(color = SlateBorder)
                    Text(
                        text = "Cara 2 — Pakai Kode Salinan dari Owner",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryBlue
                    )
                    Text(
                        text = "Salin pesan kode (SUPABASE_URL & SUPABASE_ANON_KEY) yang dibagikan Owner, lalu tekan \"Konfig & Hubungkan 1 Klik\". Semua kolom otomatis terisi dan tersinkronkan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextPrimary
                    )
                    Image(
                        painter = painterResource(id = R.drawable.img_guide_supabase_config),
                        contentDescription = "Panduan Konfigurasi 1 Klik",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showOneClickGuideDialog = false }) {
                    Text("Mengerti")
                }
            }
        )
    }

    // Modal Supabase Berhasil Terhubung + Share Box & Tombol Masuk Login
    if (showConnectedCredentialsDialog) {
        val activeUrl = session.supabaseUrl.ifBlank { savedSupabaseUrl }.ifBlank { supabaseUrlDraft }
        val activeKey = savedSupabaseKey.ifBlank { supabaseAnonKeyDraft }
        AlertDialog(
            onDismissRequest = { showConnectedCredentialsDialog = false },
            icon = { Icon(Icons.Default.CloudDone, contentDescription = null, tint = SuccessGreen) },
            title = { Text("Supabase Berhasil Terhubung!") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isOwnerRole) {
                            "Perangkat Owner sudah terhubung & tersinkronisasi. Anda bisa langsung masuk ke Login atau menyalin kode di bawah untuk perangkat Karyawan:"
                        } else {
                            "Perangkat Karyawan sudah terhubung & tersinkronisasi dengan database toko. Tekan Masuk Sekarang untuk login:"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextSecondary
                    )
                    if (activeUrl.isNotBlank() && activeKey.isNotBlank()) {
                        SupabaseKasirShareBox(
                            supabaseUrl = activeUrl,
                            anonKey = activeKey,
                            onCopyText = { label, value ->
                                clipboardManager.setText(AnnotatedString(value))
                                viewModel.emitMessage("$label berhasil disalin ke clipboard!")
                            }
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConnectedCredentialsDialog = false
                        onNavigateToLogin()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("kasir_connected_dialog_login_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Masuk Sekarang", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConnectedCredentialsDialog = false }) {
                    Text("Tutup")
                }
            }
        )
    }

    if (showSetupCodeDialog) {
        AlertDialog(
            onDismissRequest = { showSetupCodeDialog = false },
            icon = { Icon(Icons.Default.Key, contentDescription = null, tint = PrimaryBlue) },
            title = { Text("Kode Aktivasi Setup") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Masukkan 6 angka kode aktivasi dari Mode Developer untuk membuka halaman Setup Database.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextSecondary
                    )
                    OutlinedTextField(
                        value = setupCodeInput,
                        onValueChange = { setupCodeInput = it.filter { ch -> ch.isDigit() }.take(6) },
                        label = { Text("Kode 6 Angka") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("kasir_setup_code_input"),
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
                            .testTag("kasir_dialog_wa_admin_dev_button"),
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
                                    onSwitchToOwnerSetup()
                                }
                            } else {
                                viewModel.emitMessage("Kode aktivasi 6 angka tidak sesuai.")
                            }
                        }
                    },
                    enabled = setupCodeInput.length == 6,
                    modifier = Modifier.testTag("kasir_setup_code_confirm")
                ) {
                    Text("Buka Setup")
                }
            },
            dismissButton = {
                TextButton(onClick = { showSetupCodeDialog = false }) { Text("Batal") }
            }
        )
    }
}

private tailrec fun Context.findKasirActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findKasirActivity()
    else -> null
}
