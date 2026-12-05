package com.example.ui.screens

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Warning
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.ui.viewmodel.KasirViewModel
import com.example.ui.viewmodel.SupabaseConnectionStatus

@Composable
fun SetupDatabaseScreen(
    viewModel: KasirViewModel,
    onNavigateToLogin: () -> Unit,
    onOpenWelcomeRole: () -> Unit = {}
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val clipboardManager = LocalClipboardManager.current

    val session by viewModel.sessionState.collectAsStateWithLifecycle()
    val savedSupabaseUrl by viewModel.supabaseUrl.collectAsStateWithLifecycle()
    val savedSupabaseKey by viewModel.supabaseAnonKey.collectAsStateWithLifecycle()
    val connectionStatus by viewModel.supabaseConnectionStatus.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val pendingSyncCount by viewModel.pendingSyncCount.collectAsStateWithLifecycle()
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

    var supabaseUrlDraft by remember(savedSupabaseUrl) {
        mutableStateOf(savedSupabaseUrl.ifBlank { SupabaseSyncClient.DEFAULT_SUPABASE_URL })
    }
    var supabaseKeyDraft by remember(savedSupabaseKey) { mutableStateOf(savedSupabaseKey) }
    var quickTokenDraft by remember { mutableStateOf("") }
    var showManualFields by remember { mutableStateOf(false) }

    var showGuideDialog by remember { mutableStateOf(false) }
    var showConnectedCredentialsDialog by remember { mutableStateOf(false) }
    var showOneClickTokenDialog by remember { mutableStateOf(false) }

    BackHandler(enabled = !session.isDatabaseConnected || session.databaseId.isBlank()) {
        activity?.finish()
    }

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
                .padding(20.dp),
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
                    painter = painterResource(R.drawable.logo_kasir_ku),
                    contentDescription = "Logo Kasir KU",
                    modifier = Modifier
                        .size(88.dp)
                        .clip(RoundedCornerShape(22.dp))
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text = "Setup Database Supabase",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = SlateTextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Hubungkan Kasir KU ke PostgreSQL Supabase Anda dengan penyimpanan lokal offline-first dan sinkronisasi otomatis real-time.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateTextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(20.dp))

                // Always-visible Live Valid Connection Indicator + 1-Tap Reconnect Action
                val activeSupabaseUrl = session.supabaseUrl
                    .ifBlank { savedSupabaseUrl }
                    .ifBlank { supabaseUrlDraft }
                    .ifBlank { SupabaseSyncClient.DEFAULT_SUPABASE_URL }
                val activeAnonKey = savedSupabaseKey.ifBlank { supabaseKeyDraft }

                val onQuickReconnect: () -> Unit = {
                    viewModel.reconnectSupabaseDatabase(
                        draftUrl = supabaseUrlDraft,
                        draftKey = quickTokenDraft.trim().ifBlank { supabaseKeyDraft.trim() },
                        clipboardSnippet = clipboardManager.getText()?.text.orEmpty(),
                        onFieldsResolved = { resolvedUrl, resolvedKey ->
                            supabaseUrlDraft = resolvedUrl
                            supabaseKeyDraft = resolvedKey
                        },
                        onNeedsCredentials = {
                            showOneClickTokenDialog = true
                        },
                        onSuccess = {
                            showConnectedCredentialsDialog = true
                        }
                    )
                }

                when (val status = connectionStatus) {
                    is SupabaseConnectionStatus.ValidConnected -> {
                        Surface(
                            color = SuccessGreenContainer,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.3.dp, SuccessGreen.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_connection_status_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDone,
                                        contentDescription = "Supabase Terhubung Valid",
                                        tint = SuccessGreen,
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Surface(
                                            color = SuccessGreen,
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.testTag("supabase_status_badge")
                                        ) {
                                            Text(
                                                text = "TERHUBUNG & VALID",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = PureWhite,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = status.url,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = SlateTextPrimary
                                        )
                                        Text(
                                            text = "Seluruh 9 tabel Supabase aktif • Terverifikasi ${status.checkedAt}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SlateTextSecondary
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.verifySupabaseConnection(silent = false) },
                                        modifier = Modifier.testTag("verify_supabase_connection_button")
                                    ) {
                                        Icon(
                                            Icons.Default.Refresh,
                                            contentDescription = "Uji Validitas Koneksi",
                                            tint = SuccessGreen
                                        )
                                    }
                                }

                                Button(
                                    onClick = onNavigateToLogin,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(58.dp)
                                        .testTag("setup_enter_login_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 3.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Login,
                                        contentDescription = null,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(
                                        text = "MASUK KE KASIR KU",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (activeAnonKey.isNotBlank()) {
                                    Surface(
                                        color = PrimaryBlueContainer.copy(alpha = 0.65f),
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
                                                text = "Info Kode untuk Karyawan: Salin URL Supabase & Anon Key di bawah ini, lalu tempelkan pada perangkat Karyawan agar terhubung ke database toko yang sama.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = SlateTextPrimary
                                            )
                                        }
                                    }

                                    SupabaseKasirShareBox(
                                        supabaseUrl = status.url.ifBlank { activeSupabaseUrl },
                                        anonKey = activeAnonKey,
                                        onCopyText = { label, value ->
                                            clipboardManager.setText(AnnotatedString(value))
                                            viewModel.emitMessage("$label berhasil disalin ke clipboard!")
                                        }
                                    )
                                }
                            }
                        }
                    }

                    is SupabaseConnectionStatus.Checking -> {
                        Surface(
                            color = PrimaryBlueContainer.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.2.dp, PrimaryBlue.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_connection_status_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = PrimaryBlue,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Surface(
                                        color = PrimaryBlue,
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.testTag("supabase_status_badge")
                                    ) {
                                        Text(
                                            text = "MEMERIKSA VALIDITAS KONEKSI",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PureWhite,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Menguji server & tabel Supabase (${status.url})...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateTextPrimary
                                    )
                                }
                            }
                        }
                    }

                    is SupabaseConnectionStatus.DemoMode -> {
                        Surface(
                            color = WarningAmberContainer,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.2.dp, WarningAmber.copy(alpha = 0.45f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_connection_status_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Default.Science, contentDescription = null, tint = WarningAmber)
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Surface(
                                            color = WarningAmber,
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.testTag("supabase_status_badge")
                                        ) {
                                            Text(
                                                text = "MODE DEMO LOKAL (NON-SUPABASE)",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = PureWhite,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "Semua fitur terbuka • Data lokal terhapus otomatis saat keluar aplikasi",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateTextPrimary
                                        )
                                    }
                                    TextButton(onClick = { viewModel.resetDemo() }) {
                                        Text("Reset")
                                    }
                                }
                                if (activeAnonKey.isNotBlank()) {
                                    Button(
                                        onClick = onQuickReconnect,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .testTag("reconnect_database_button"),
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
                    }

                    is SupabaseConnectionStatus.Disconnected -> {
                        Surface(
                            color = DangerRedContainer.copy(alpha = 0.72f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.3.dp, DangerRed.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_connection_status_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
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
                                        modifier = Modifier.size(28.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Surface(
                                            color = DangerRed,
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.testTag("supabase_status_badge")
                                        ) {
                                            Text(
                                                text = "TIDAK TERHUBUNG / TERPUTUS",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = PureWhite,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        if (status.url.isNotBlank()) {
                                            Text(
                                                text = status.url,
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = SlateTextPrimary
                                            )
                                        }
                                        Text(
                                            text = status.reason,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateTextPrimary
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.verifySupabaseConnection(silent = false) },
                                        modifier = Modifier.testTag("verify_supabase_connection_button")
                                    ) {
                                        Icon(
                                            Icons.Default.Refresh,
                                            contentDescription = "Cek Koneksi Supabase",
                                            tint = DangerRed
                                        )
                                    }
                                }

                                Button(
                                    onClick = onQuickReconnect,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("reconnect_database_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
                                ) {
                                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Hubungkan Kembali ke Database",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (status.hasSavedCredentials || activeAnonKey.isNotBlank()) {
                                    Text(
                                        text = "Data URL & Anon Key tetap tersimpan — cukup 1 klik tombol di atas untuk menyambungkan kembali.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SlateTextSecondary
                                    )
                                }

                                if (activeAnonKey.isNotBlank()) {
                                    SupabaseKasirShareBox(
                                        supabaseUrl = status.url.ifBlank { activeSupabaseUrl },
                                        anonKey = activeAnonKey,
                                        onCopyText = { label, value ->
                                            clipboardManager.setText(AnnotatedString(value))
                                            viewModel.emitMessage("$label berhasil disalin ke clipboard!")
                                        }
                                    )
                                }
                            }
                        }
                    }

                    is SupabaseConnectionStatus.NotConfigured -> {
                        Surface(
                            color = DangerRedContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.2.dp, DangerRed.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_connection_status_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = "Belum Terhubung",
                                        tint = DangerRed,
                                        modifier = Modifier.size(26.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Surface(
                                            color = DangerRed,
                                            shape = RoundedCornerShape(6.dp),
                                            modifier = Modifier.testTag("supabase_status_badge")
                                        ) {
                                            Text(
                                                text = "BELUM TERHUBUNG KE SUPABASE",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = PureWhite,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "Belum ada koneksi database aktif. Hubungkan baru di bawah, atau tekan Hubungkan Kembali untuk menempel kode tersalin.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateTextPrimary
                                        )
                                    }
                                    IconButton(
                                        onClick = { viewModel.verifySupabaseConnection(silent = false) },
                                        modifier = Modifier.testTag("verify_supabase_connection_button")
                                    ) {
                                        Icon(
                                            Icons.Default.Refresh,
                                            contentDescription = "Cek Koneksi Supabase",
                                            tint = DangerRed
                                        )
                                    }
                                }

                                Button(
                                    onClick = onQuickReconnect,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("reconnect_database_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                                ) {
                                    Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Hubungkan Kembali ke Database",
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))

                // Card 1: Install Database Supabase + Panduan
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, SlateBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = PrimaryBlueContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.Storage, contentDescription = null, tint = PrimaryBlue)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("1. Instalasi Database Supabase", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Buka SQL Editor Supabase dan ikuti panduan bergambar instalasi database",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextSecondary
                                )
                            }
                        }

                        // Install Database -> Browser to Supabase SQL New
                        Button(
                            onClick = { openBrowserUrl(SupabaseSyncClient.SUPABASE_SQL_EDITOR_URL) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("install_database_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                        ) {
                            Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Install Database", fontWeight = FontWeight.SemiBold)
                        }

                        // Panduan Step-by-Step + Gambar (Directly Below Install Database)
                        OutlinedButton(
                            onClick = { showGuideDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("supabase_guide_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, PrimaryBlue)
                        ) {
                            Icon(Icons.Default.MenuBook, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Panduan Step-by-Step & Key (Bergambar)", color = PrimaryBlue, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Card 2: Konfigurasi Otomatis Supabase 1 Klik
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, SlateBorder),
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
                                    Icon(Icons.Default.Key, contentDescription = null, tint = SuccessGreen)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("2. Konfigurasi Supabase 1 Klik", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Login akun Supabase via browser untuk membuat token sbp_..., lalu URL & Anon Key otomatis terkonfigurasi dalam 1 klik",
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
                                .testTag("supabase_open_tokens_button"),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.2.dp, PrimaryBlue)
                        ) {
                            Icon(Icons.Default.OpenInBrowser, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Login Supabase (Email / Google) & Buat Token", color = PrimaryBlue, fontWeight = FontWeight.SemiBold)
                        }

                        OutlinedTextField(
                            value = quickTokenDraft,
                            onValueChange = { quickTokenDraft = it },
                            label = { Text("Access Token Supabase (sbp_...) / Anon Key") },
                            placeholder = { Text("Tempel sbp_... atau biarkan kosong (baca clipboard)") },
                            singleLine = true,
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        val pasted = clipboardManager.getText()?.text.orEmpty().trim()
                                        if (pasted.isNotBlank()) {
                                            quickTokenDraft = pasted
                                            viewModel.emitMessage("Teks dari clipboard ditempelkan.")
                                        } else {
                                            viewModel.emitMessage("Clipboard kosong.")
                                        }
                                    },
                                    modifier = Modifier.testTag("supabase_paste_token_button")
                                ) {
                                    Icon(Icons.Default.ContentPaste, contentDescription = "Tempel dari Clipboard", tint = PrimaryBlue)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("supabase_quick_token_input"),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Button(
                            onClick = {
                                val clipText = clipboardManager.getText()?.text.orEmpty()
                                val (_, clipParsedKey) = SupabaseSyncClient.parseQuickConfigInput(clipText)
                                val tokenOrKeyInput = quickTokenDraft.trim()
                                    .ifBlank { clipParsedKey }
                                    .ifBlank { supabaseKeyDraft.trim() }
                                viewModel.connectSupabaseOneClick(
                                    rawUrl = supabaseUrlDraft,
                                    rawAnonKey = tokenOrKeyInput,
                                    clipboardSnippet = clipText,
                                    onFieldsResolved = { resolvedUrl, resolvedKey ->
                                        supabaseUrlDraft = resolvedUrl
                                        supabaseKeyDraft = resolvedKey
                                    },
                                    onNeedsCredentials = {
                                        showOneClickTokenDialog = true
                                    },
                                    onSuccess = {
                                        showConnectedCredentialsDialog = true
                                    }
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("supabase_one_click_config_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                        ) {
                            Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Konfig & Hubungkan 1 Klik", fontWeight = FontWeight.Bold)
                        }

                        Surface(
                            color = PrimaryBlueContainer.copy(alpha = 0.65f),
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
                                    text = "Supabase tidak menyediakan API login email/password atau Google langsung dari aplikasi. Login lewat browser di atas (mendukung Email & Google), salin token sbp_..., lalu klik Konfig & Hubungkan 1 Klik agar URL & Anon Key terisi otomatis.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextPrimary
                                )
                            }
                        }

                        TextButton(
                            onClick = { showManualFields = !showManualFields },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("toggle_manual_supabase_button")
                        ) {
                            Text(
                                text = if (showManualFields) "Sembunyikan Pengaturan Manual" else "Pengaturan Manual URL & Anon Key",
                                color = SlateTextSecondary
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                imageVector = if (showManualFields) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = SlateTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        AnimatedVisibility(visible = showManualFields) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = supabaseUrlDraft,
                                    onValueChange = { supabaseUrlDraft = it },
                                    label = { Text("Supabase Project URL") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("supabase_url_input"),
                                    shape = RoundedCornerShape(12.dp)
                                )

                                OutlinedTextField(
                                    value = supabaseKeyDraft,
                                    onValueChange = { supabaseKeyDraft = it },
                                    label = { Text("Supabase Anon / Publishable Key") },
                                    placeholder = { Text("Tempel eyJ... / sb_publishable_...") },
                                    maxLines = 2,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("supabase_key_input"),
                                    shape = RoundedCornerShape(12.dp)
                                )

                                Button(
                                    onClick = {
                                        viewModel.saveSupabaseManualCredentials(
                                            rawUrl = supabaseUrlDraft,
                                            rawAnonKey = supabaseKeyDraft
                                        ) { savedUrl, savedKey, syncedOnline ->
                                            supabaseUrlDraft = savedUrl
                                            supabaseKeyDraft = savedKey
                                            if (syncedOnline) {
                                                showConnectedCredentialsDialog = true
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("supabase_manual_save_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                                ) {
                                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Save Kode", fontWeight = FontWeight.Bold)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = { openBrowserUrl(SupabaseSyncClient.SUPABASE_API_SETTINGS_URL) }) {
                                        Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Buka Project Settings -> API")
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Card 3: Akun Owner Default (menggantikan Menu Demo)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, SlateBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setup_default_owner_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                color = PrimaryBlueContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = PrimaryBlue)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("3. Akun Owner Default", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    "Gunakan kredensial bawaan berikut saat login pertama kali sebagai Owner (bisa diubah di Pengaturan).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextSecondary
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SlateBackground, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Username Owner", style = MaterialTheme.typography.labelSmall, color = SlateTextMuted)
                                Text(
                                    text = "owner",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateTextPrimary
                                )
                            }
                            IconButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString("owner"))
                                    viewModel.emitMessage("Username 'owner' disalin ke clipboard!")
                                },
                                modifier = Modifier.testTag("copy_default_owner_user")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Salin Username", tint = PrimaryBlue)
                            }
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SlateBackground, RoundedCornerShape(10.dp))
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Password Owner", style = MaterialTheme.typography.labelSmall, color = SlateTextMuted)
                                Text(
                                    text = "owner123",
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateTextPrimary
                                )
                            }
                            IconButton(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString("owner123"))
                                    viewModel.emitMessage("Password 'owner123' disalin ke clipboard!")
                                },
                                modifier = Modifier.testTag("copy_default_owner_pass")
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Salin Password", tint = PrimaryBlue)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                OutlinedButton(
                    onClick = onOpenWelcomeRole,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("setup_welcome_role_button"),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.2.dp, PrimaryBlue)
                ) {
                    Icon(Icons.Default.Group, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Pilih Role (Setup / Owner / Karyawan / Demo)", color = PrimaryBlue, fontWeight = FontWeight.SemiBold)
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Offline-First Active: Semua perubahan tersimpan cepat di database lokal Room dan otomatis disinkronkan ke Supabase secara berkesinambungan saat jaringan tersedia.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextMuted,
                    textAlign = TextAlign.Center
                )
            }
        }
    }

    // Illustrated Step-by-Step Supabase Guide Dialog
    if (showGuideDialog) {
        AlertDialog(
            onDismissRequest = { showGuideDialog = false },
            icon = { Icon(Icons.Default.MenuBook, contentDescription = null, tint = PrimaryBlue) },
            title = { Text("Panduan Setup Supabase & Key") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (youtubeUrl.isNotBlank()) {
                        Surface(
                            color = DangerRedContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "Video Panduan Step-by-Step (YouTube)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateTextPrimary
                                )
                                Button(
                                    onClick = {
                                        val normalized = if (youtubeUrl.trim().startsWith("http")) {
                                            youtubeUrl.trim()
                                        } else {
                                            "https://${youtubeUrl.trim()}"
                                        }
                                        openBrowserUrl(normalized)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .testTag("setup_guide_youtube_button")
                                ) {
                                    Icon(Icons.Default.SmartDisplay, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Tonton Video Panduan di YouTube", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }

                    GuideStepItem(
                        stepNumber = "Langkah 1",
                        title = "Siapkan Skema Tabel Supabase",
                        description = "Pastikan proyek Supabase memiliki tabel inti (users, products, transactions, cash_flows, customers, store_settings) dan bucket foto.",
                        imageRes = R.drawable.img_guide_supabase_sql
                    )
                    HorizontalDivider(color = SlateBorder)
                    GuideStepItem(
                        stepNumber = "Langkah 2",
                        title = "Tempel & Jalankan di Supabase SQL Editor",
                        description = "Klik tombol \"Install Database\" untuk membuka SQL Editor Supabase di browser. Tempel seluruh script SQL lalu klik tombol RUN (hijau) hingga muncul status Success.",
                        imageRes = null
                    )
                    HorizontalDivider(color = SlateBorder)
                    GuideStepItem(
                        stepNumber = "Langkah 3",
                        title = "Buat Access Token Supabase (Login Email / Google)",
                        description = "Tekan \"Login Supabase (Email / Google) & Buat Token\" untuk membuka halaman Access Tokens. Login menggunakan akun Email atau Google Anda di Supabase, klik Generate New Token, lalu salin token (sbp_...). Alternatifnya, Anda juga bisa menyalin Anon Key manual di Project Settings -> API.",
                        imageRes = R.drawable.img_guide_supabase_keys
                    )
                    HorizontalDivider(color = SlateBorder)
                    GuideStepItem(
                        stepNumber = "Langkah 4",
                        title = "Konfigurasi Otomatis 1 Klik",
                        description = "Kembali ke aplikasi Kasir KU, tempel token sbp_... (atau cukup simpan di clipboard) lalu tekan \"Konfig & Hubungkan 1 Klik\". Supabase URL dan Anon Key akan terisi & tersinkronisasi otomatis. Login Owner default: username 'owner', sandi 'owner123'.",
                        imageRes = R.drawable.img_guide_supabase_config
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    showGuideDialog = false
                    openBrowserUrl(SupabaseSyncClient.SUPABASE_SQL_EDITOR_URL)
                }) {
                    Text("Buka SQL Editor")
                }
            },
            dismissButton = {
                TextButton(onClick = { showGuideDialog = false }) {
                    Text("Tutup")
                }
            }
        )
    }

    // Dialog input Access Token / Kode cepat saat tombol 1-Klik ditekan tanpa token
    if (showOneClickTokenDialog) {
        var modalTokenInput by remember(quickTokenDraft) { mutableStateOf(quickTokenDraft) }
        AlertDialog(
            onDismissRequest = { showOneClickTokenDialog = false },
            icon = { Icon(Icons.Default.Key, contentDescription = null, tint = PrimaryBlue) },
            title = { Text("Masukkan Token / Kode Supabase") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Tempel Access Token Supabase (sbp_...) untuk mengambil URL & Anon Key otomatis, atau tempel Anon Key langsung.",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextSecondary
                    )
                    OutlinedTextField(
                        value = modalTokenInput,
                        onValueChange = { modalTokenInput = it },
                        label = { Text("Token sbp_... atau Anon Key") },
                        singleLine = true,
                        trailingIcon = {
                            IconButton(onClick = {
                                val pasted = clipboardManager.getText()?.text.orEmpty().trim()
                                if (pasted.isNotBlank()) modalTokenInput = pasted
                            }) {
                                Icon(Icons.Default.ContentPaste, contentDescription = "Tempel dari Clipboard", tint = PrimaryBlue)
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("one_click_modal_token_input"),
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
                            viewModel.emitMessage("Masukkan token sbp_... atau Anon Key terlebih dahulu.")
                        } else {
                            quickTokenDraft = trimmed
                            showOneClickTokenDialog = false
                            viewModel.connectSupabaseOneClick(
                                rawUrl = supabaseUrlDraft,
                                rawAnonKey = trimmed,
                                clipboardSnippet = clipboardManager.getText()?.text.orEmpty(),
                                onFieldsResolved = { resolvedUrl, resolvedKey ->
                                    supabaseUrlDraft = resolvedUrl
                                    supabaseKeyDraft = resolvedKey
                                },
                                onSuccess = {
                                    showConnectedCredentialsDialog = true
                                }
                            )
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                    modifier = Modifier.testTag("one_click_modal_confirm_button")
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

    // Modal Kode Koneksi Kasir setelah Supabase Berhasil Terhubung
    if (showConnectedCredentialsDialog) {
        val activeUrl = session.supabaseUrl.ifBlank { savedSupabaseUrl }.ifBlank { supabaseUrlDraft }
        val activeKey = savedSupabaseKey.ifBlank { supabaseKeyDraft }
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
                        text = "Informasi Kode untuk Karyawan: Salin Supabase URL dan Anon Key berikut agar bisa ditempel di perangkat akun Karyawan:",
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextSecondary
                    )
                    SupabaseKasirShareBox(
                        supabaseUrl = activeUrl,
                        anonKey = activeKey,
                        onCopyText = { label, value ->
                            clipboardManager.setText(AnnotatedString(value))
                            viewModel.emitMessage("$label berhasil disalin ke clipboard!")
                        }
                    )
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
                        .testTag("connected_dialog_login_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Login, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Masuk Sekarang", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConnectedCredentialsDialog = false }) {
                    Text("Tetap di Setup")
                }
            }
        )
    }
}

@Composable
internal fun SupabaseKasirShareBox(
    supabaseUrl: String,
    anonKey: String,
    onCopyText: (label: String, value: String) -> Unit
) {
    Surface(
        color = PureWhite,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Kode Koneksi untuk Perangkat Karyawan",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = PrimaryBlue
            )

            // URL Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SlateBackground, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Supabase URL", style = MaterialTheme.typography.labelSmall, color = SlateTextMuted)
                    Text(
                        text = supabaseUrl,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextPrimary
                    )
                }
                IconButton(
                    onClick = { onCopyText("Supabase URL", supabaseUrl) },
                    modifier = Modifier.testTag("copy_supabase_url_button")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Salin URL Supabase", tint = PrimaryBlue)
                }
            }

            // Anon Key Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SlateBackground, RoundedCornerShape(8.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Supabase Anon Key", style = MaterialTheme.typography.labelSmall, color = SlateTextMuted)
                    Text(
                        text = anonKey,
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.bodySmall,
                        color = SlateTextPrimary,
                        maxLines = 3
                    )
                }
                IconButton(
                    onClick = { onCopyText("Supabase Anon Key", anonKey) },
                    modifier = Modifier.testTag("copy_supabase_anon_key_button")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "Salin Anon Key", tint = PrimaryBlue)
                }
            }

            // Combined 1-Click Copy for Karyawan
            OutlinedButton(
                onClick = {
                    val snippet = SupabaseSyncClient.buildKasirShareSnippet(supabaseUrl, anonKey)
                    onCopyText("Kode URL & Anon Key untuk Karyawan", snippet)
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("copy_kasir_credentials_button"),
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.2.dp, PrimaryBlue)
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copy URL & Anon Key (Untuk Karyawan)", color = PrimaryBlue, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun GuideStepItem(
    stepNumber: String,
    title: String,
    description: String,
    imageRes: Int?
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "$stepNumber: $title",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = PrimaryBlue
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = SlateTextPrimary
        )
        if (imageRes != null) {
            Image(
                painter = painterResource(id = imageRes),
                contentDescription = "$stepNumber - $title",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
            )
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
