package com.example.ui.screens

import android.accounts.AccountManager
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Login
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.remote.StartupDestination
import com.example.data.remote.SupabaseSyncClient
import com.example.domain.model.OneClickSetupStage
import com.example.domain.model.CoinRuleHelper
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
import com.example.util.WhatsAppManager

@Composable
fun SetupDatabaseScreen(
    viewModel: KasirViewModel,
    onNavigateToLogin: () -> Unit,
    onNavigateToMain: (StartupDestination) -> Unit = {},
    onBackToModeSelect: () -> Unit = {},
    onChooseRole: () -> Unit = onBackToModeSelect,
    isEmbedded: Boolean = false
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val clipboardManager = LocalClipboardManager.current

    val session by viewModel.sessionState.collectAsStateWithLifecycle()
    val savedSupabaseUrl by viewModel.supabaseUrl.collectAsStateWithLifecycle()
    val savedSupabaseKey by viewModel.supabaseAnonKey.collectAsStateWithLifecycle()
    val connectionStatus by viewModel.supabaseConnectionStatus.collectAsStateWithLifecycle()
    val keepAliveStatus by viewModel.keepAliveStatus.collectAsStateWithLifecycle()
    val wizardState by viewModel.oneClickWizardState.collectAsStateWithLifecycle()
    val coinState by viewModel.coinUiState.collectAsStateWithLifecycle()
    val storeSettings by viewModel.storeSettings.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()

    val serverAdminWa = coinState.statusSnapshot?.paymentInfo?.adminWa
        ?.ifBlank { "081234567890" }
        ?: "081234567890"

    LaunchedEffect(
        session.isDatabaseConnected,
        session.databaseId,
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

    // Wizard Transient Inputs (never persisted to disk)
    var wizardEmailDraft by remember(wizardState.email) { mutableStateOf(wizardState.email) }
    var wizardSbpTokenDraft by remember { mutableStateOf("") }
    var showWizardToken by remember { mutableStateOf(false) }

    var newProjectName by remember { mutableStateOf("") }
    var selectedOrgId by remember(wizardState.organizations) {
        mutableStateOf(wizardState.organizations.firstOrNull()?.id.orEmpty())
    }
    var selectedRegion by remember { mutableStateOf("ap-southeast-1") }
    var newProjectDbPass by remember { mutableStateOf("") }
    var showNewDbPass by remember { mutableStateOf(false) }
    var showCreateProjectForm by remember(wizardState.projects) {
        mutableStateOf(wizardState.projects.isEmpty())
    }

    var showManualFields by remember { mutableStateOf(false) }
    var showKeepAliveCard by remember { mutableStateOf(false) }
    var showHelpCenterCard by remember { mutableStateOf(false) }
    var showGuideDialog by remember { mutableStateOf(false) }
    var showConnectedCredentialsDialog by remember { mutableStateOf(false) }

    val accountPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val pickedEmail = result.data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME).orEmpty().trim()
            if (pickedEmail.isNotBlank()) {
                wizardEmailDraft = pickedEmail
                viewModel.setWizardEmail(pickedEmail)
                viewModel.emitMessage("Email dipilih: $pickedEmail")
            }
        }
    }

    BackHandler(enabled = !isEmbedded && (!session.isDatabaseConnected || session.databaseId.isBlank())) {
        onBackToModeSelect()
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
            .let { mod -> if (isEmbedded) mod else mod.statusBarsPadding().navigationBarsPadding() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (!isEmbedded) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(
                            onClick = onBackToModeSelect,
                            modifier = Modifier.testTag("setup_back_to_mode_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Kembali",
                                tint = PrimaryBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Kembali", color = PrimaryBlue, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Text(
                    text = "Setup Cloud 1-Klik",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = SlateTextPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Hubungkan Kasir KU ke Supabase secara otomatis — seluruh tabel SQL & akses sinkronisasi dibuat otomatis dalam 1 klik.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateTextSecondary,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(16.dp))

                // CARD: AKUN LOGIN OWNER PERTAMA KALI (Diletakkan paling atas)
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
                                modifier = Modifier.size(40.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.AdminPanelSettings, contentDescription = null, tint = PrimaryBlue)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("Akun Login Owner Pertama Kali", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "Setelah terhubung, login menggunakan akun berikut lalu lengkapi profil Anda.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextSecondary
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(SlateBackground, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Username", style = MaterialTheme.typography.labelSmall, color = SlateTextMuted)
                                    Text("owner", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = SlateTextPrimary)
                                }
                                IconButton(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString("owner"))
                                        viewModel.emitMessage("Username 'owner' disalin!")
                                    },
                                    modifier = Modifier.size(36.dp).testTag("copy_default_owner_user")
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Salin Username", tint = PrimaryBlue, modifier = Modifier.size(16.dp))
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .background(SlateBackground, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Password", style = MaterialTheme.typography.labelSmall, color = SlateTextMuted)
                                    Text("owner123", fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = SlateTextPrimary)
                                }
                                IconButton(
                                    onClick = {
                                        clipboardManager.setText(AnnotatedString("owner123"))
                                        viewModel.emitMessage("Password 'owner123' disalin!")
                                    },
                                    modifier = Modifier.size(36.dp).testTag("copy_default_owner_pass")
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = "Salin Password", tint = PrimaryBlue, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))

                val activeSupabaseUrl = session.supabaseUrl
                    .ifBlank { savedSupabaseUrl }
                    .ifBlank { supabaseUrlDraft }
                    .ifBlank { SupabaseSyncClient.DEFAULT_SUPABASE_URL }
                val activeAnonKey = savedSupabaseKey.ifBlank { supabaseKeyDraft }

                val onQuickReconnect: () -> Unit = {
                    viewModel.reconnectSupabaseDatabase(
                        draftUrl = supabaseUrlDraft,
                        draftKey = supabaseKeyDraft.trim(),
                        clipboardSnippet = clipboardManager.getText()?.text.orEmpty(),
                        onFieldsResolved = { resolvedUrl, resolvedKey ->
                            supabaseUrlDraft = resolvedUrl
                            supabaseKeyDraft = resolvedKey
                        },
                        onNeedsCredentials = {
                            showManualFields = true
                        },
                        onSuccess = {
                            showConnectedCredentialsDialog = true
                        }
                    )
                }

                // Live Connection Indicator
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
                                                text = if (coinState.isCloudRegistered) "TERHUBUNG & VALID • TERDAFTAR / AKTIF" else "TERHUBUNG & VALID",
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
                                            text = "Terverifikasi ${status.checkedAt}",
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
                                    onClick = if (isEmbedded) onBackToModeSelect else onNavigateToLogin,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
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
                                        text = if (isEmbedded) "KEMBALI KE DASHBOARD" else "MASUK KE KASIR KU",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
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

                                OutlinedButton(
                                    onClick = { viewModel.disconnectDatabase() },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.2.dp, DangerRed),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("setup_disconnect_cloud_button")
                                ) {
                                    Icon(Icons.Default.CloudOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Putuskan Koneksi Cloud", fontWeight = FontWeight.SemiBold)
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
                                            text = "MEMERIKSA KONEKSI",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PureWhite,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Menguji server Supabase (${status.url})...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateTextPrimary
                                    )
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
                                                text = "DATABASE TERPUTUS",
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

                                if (status.hasSavedCredentials || activeAnonKey.isNotBlank()) {
                                    Button(
                                        onClick = onQuickReconnect,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .testTag("reconnect_database_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                                    ) {
                                        Icon(Icons.Default.Sync, contentDescription = null, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Hubungkan Kembali ke Database", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    is SupabaseConnectionStatus.NotConfigured -> {
                        Surface(
                            color = PrimaryBlueContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.2.dp, PrimaryBlue.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_connection_status_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "Siap Hubungkan Cloud",
                                    tint = PrimaryBlue,
                                    modifier = Modifier.size(26.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Surface(
                                        color = PrimaryBlue,
                                        shape = RoundedCornerShape(6.dp),
                                        modifier = Modifier.testTag("supabase_status_badge")
                                    ) {
                                        Text(
                                            text = "SIAP HUBUNGKAN CLOUD",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PureWhite,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Hubungkan Cloud Supabase 1-Klik di bawah agar seluruh data toko tersinkron multi-perangkat.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateTextPrimary
                                    )
                                }
                            }
                        }
                    }
                }

                val isCloudAlreadyConnected = connectionStatus is SupabaseConnectionStatus.ValidConnected

                if (!isCloudAlreadyConnected) {
                Spacer(Modifier.height(16.dp))

                Surface(
                    color = if (coinState.isCloudRegistered) SuccessGreenContainer.copy(alpha = 0.7f) else PrimaryBlueContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (coinState.isCloudRegistered) {
                            "Status Cloud Akun: Terdaftar / Aktif (koneksi ulang tidak memotong koin lagi)."
                        } else {
                            "Aktivasi Cloud pertama kali memotong ${CoinRuleHelper.REGISTER_CLOUD_COIN_COST} Koin (berlaku 1x per akun; selanjutnya 0 Koin)."
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (coinState.isCloudRegistered) SuccessGreen else PrimaryBlue,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }

                Spacer(Modifier.height(12.dp))

                if (!coinState.isCloudRegistered) {
                // CARD 1: ONE-CLICK SUPABASE SETUP WIZARD (4 STAGES)
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.2.dp, PrimaryBlue.copy(alpha = 0.35f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("one_click_wizard_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Surface(
                                color = PrimaryBlueContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = PrimaryBlue)
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "One-Click Supabase Setup",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateTextPrimary
                                )
                                Text(
                                    text = "Pilih / buat project & inisialisasi tabel otomatis tanpa copy-paste SQL.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextSecondary
                                )
                            }
                            if (wizardState.stage != OneClickSetupStage.AUTH) {
                                TextButton(
                                    onClick = {
                                        wizardSbpTokenDraft = ""
                                        viewModel.wizardReset()
                                    }
                                ) {
                                    Text("Reset")
                                }
                            }
                        }

                        // 4-Stage Visual Progress Stepper
                        OneClickWizardStepper(currentStage = wizardState.stage)

                        if (wizardState.errorMessage.isNotBlank()) {
                            Surface(
                                color = DangerRedContainer,
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, DangerRed.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("wizard_error_banner")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.Warning, contentDescription = null, tint = DangerRed, modifier = Modifier.size(18.dp))
                                        Text(
                                            text = wizardState.errorMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateTextPrimary
                                        )
                                    }
                                }
                            }
                        }

                        when (wizardState.stage) {
                            OneClickSetupStage.AUTH -> {
                                // Stage 1: Identitas Email (Android Account Picker atau Input Manual) + Access Token
                                Surface(
                                    color = SlateBackground,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = "1. Identitas Akun Supabase",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = SlateTextPrimary
                                        )
                                        OutlinedButton(
                                            onClick = {
                                                runCatching {
                                                    val intent = AccountManager.newChooseAccountIntent(
                                                        null,
                                                        null,
                                                        arrayOf("com.google"),
                                                        null,
                                                        null,
                                                        null,
                                                        null
                                                    )
                                                    accountPickerLauncher.launch(intent)
                                                }.onFailure {
                                                    viewModel.emitMessage("Pilih email perangkat tidak tersedia; silakan ketik email manual di bawah.")
                                                }
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("wizard_pick_device_email_button"),
                                            shape = RoundedCornerShape(10.dp),
                                            border = BorderStroke(1.dp, PrimaryBlue)
                                        ) {
                                            Icon(Icons.Default.AccountCircle, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = if (wizardEmailDraft.isNotBlank()) "Ganti Akun Email Perangkat" else "Pilih Email dari Perangkat",
                                                color = PrimaryBlue,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        OutlinedTextField(
                                            value = wizardEmailDraft,
                                            onValueChange = {
                                                wizardEmailDraft = it
                                                viewModel.setWizardEmail(it)
                                            },
                                            label = { Text("Email Akun Supabase (Opsional)") },
                                            placeholder = { Text("contoh: tokoanda@gmail.com") },
                                            singleLine = true,
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("wizard_email_input"),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                    }
                                }

                                // Sign up / Get Token links
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { openBrowserUrl(SupabaseSyncClient.SUPABASE_SIGNUP_URL) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("wizard_signup_supabase_button"),
                                        shape = RoundedCornerShape(10.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp)
                                    ) {
                                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Daftar Akun", maxLines = 1, style = MaterialTheme.typography.labelMedium)
                                    }
                                    OutlinedButton(
                                        onClick = { openBrowserUrl(SupabaseSyncClient.SUPABASE_TOKENS_URL) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("wizard_get_token_button"),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.2.dp, PrimaryBlue),
                                        contentPadding = PaddingValues(horizontal = 8.dp)
                                    ) {
                                        Icon(Icons.Default.Key, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Buat Token sbp_", color = PrimaryBlue, maxLines = 1, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                    }
                                }

                                Surface(
                                    color = PrimaryBlueContainer.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(10.dp),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Icon(Icons.Default.Security, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = "Belum punya akun? Tekan 'Daftar Akun' -> verifikasi email -> tekan 'Buat Token sbp_' -> kembali & tempel token di bawah. Token hanya diproses sementara di RAM dan tidak pernah disimpan.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateTextPrimary
                                        )
                                    }
                                }

                                OutlinedTextField(
                                    value = wizardSbpTokenDraft,
                                    onValueChange = { wizardSbpTokenDraft = it },
                                    label = { Text("Access Token Supabase (sbp_...)") },
                                    placeholder = { Text("Tempel token sbp_... di sini") },
                                    singleLine = true,
                                    visualTransformation = if (showWizardToken) VisualTransformation.None else PasswordVisualTransformation(),
                                    trailingIcon = {
                                        Row {
                                            IconButton(
                                                onClick = {
                                                    val clip = clipboardManager.getText()?.text.orEmpty().trim()
                                                    if (clip.isNotBlank()) {
                                                        wizardSbpTokenDraft = clip
                                                        viewModel.emitMessage("Token ditempel dari clipboard.")
                                                    } else {
                                                        viewModel.emitMessage("Clipboard kosong.")
                                                    }
                                                },
                                                modifier = Modifier.testTag("wizard_paste_token_button")
                                            ) {
                                                Icon(Icons.Default.ContentPaste, contentDescription = "Tempel Token", tint = PrimaryBlue)
                                            }
                                            IconButton(onClick = { showWizardToken = !showWizardToken }) {
                                                Icon(
                                                    imageVector = if (showWizardToken) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                    contentDescription = "Tampilkan Token"
                                                )
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("wizard_sbp_token_input"),
                                    shape = RoundedCornerShape(12.dp)
                                )

                                Button(
                                    onClick = {
                                        viewModel.wizardAuthenticateAndLoadProjects(
                                            email = wizardEmailDraft,
                                            rawSbpToken = wizardSbpTokenDraft
                                        )
                                    },
                                    enabled = !wizardState.isLoading,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(52.dp)
                                        .testTag("wizard_load_projects_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                                ) {
                                    if (wizardState.isLoading) {
                                        CircularProgressIndicator(
                                            color = PureWhite,
                                            strokeWidth = 2.2.dp,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Text("Memuat Project Supabase...", fontWeight = FontWeight.Bold)
                                    } else {
                                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(20.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Lanjut & Muat Daftar Project", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }

                            OneClickSetupStage.PROJECT -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "2. Pilih / Buat Project Supabase",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = SlateTextPrimary
                                        )
                                        if (wizardState.email.isNotBlank()) {
                                            Text(
                                                text = "Akun: ${wizardState.email}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = PrimaryBlue
                                            )
                                        }
                                    }
                                    TextButton(onClick = { viewModel.wizardReset() }) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Ganti Token")
                                    }
                                }

                                if (wizardState.projects.isNotEmpty()) {
                                    Text(
                                        text = "Project Tersedia (${wizardState.projects.size})",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SlateTextSecondary
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        wizardState.projects.forEach { project ->
                                            Surface(
                                                color = SlateBackground,
                                                shape = RoundedCornerShape(12.dp),
                                                border = BorderStroke(1.dp, SlateBorder),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("wizard_project_card_${project.ref}")
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = project.name,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = SlateTextPrimary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "${project.ref} • ${project.region.ifBlank { "cloud" }}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontFamily = FontFamily.Monospace,
                                                            color = SlateTextSecondary
                                                        )
                                                        Surface(
                                                            color = if (project.isHealthy) SuccessGreenContainer else WarningAmberContainer,
                                                            shape = RoundedCornerShape(6.dp),
                                                            modifier = Modifier.padding(top = 4.dp)
                                                        ) {
                                                            Text(
                                                                text = project.status.ifBlank { "READY" },
                                                                style = MaterialTheme.typography.labelSmall,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (project.isHealthy) SuccessGreen else WarningAmber,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                    Button(
                                                        onClick = { viewModel.wizardSelectExistingAndInit(project) },
                                                        shape = RoundedCornerShape(10.dp),
                                                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                                                        modifier = Modifier
                                                            .height(48.dp)
                                                            .testTag("wizard_connect_project_${project.ref}")
                                                    ) {
                                                        Text("Hubungkan\nSekarang", textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Surface(
                                        color = WarningAmberContainer,
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Akun ini belum memiliki project Supabase. Buat project baru di form bawah dan sistem akan menyiapkan seluruh tabel secara otomatis.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateTextPrimary,
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                }

                                HorizontalDivider(color = SlateBorder)

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { showCreateProjectForm = !showCreateProjectForm }
                                        .padding(vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Default.AddCircleOutline, contentDescription = null, tint = PrimaryBlue)
                                        Text(
                                            text = "Buat Project Supabase Baru",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PrimaryBlue
                                        )
                                    }
                                    Icon(
                                        imageVector = if (showCreateProjectForm) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = null,
                                        tint = PrimaryBlue
                                    )
                                }

                                AnimatedVisibility(visible = showCreateProjectForm) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        if (wizardState.organizations.isNotEmpty()) {
                                            Text(
                                                text = "Pilih Organisasi",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = SlateTextSecondary
                                            )
                                            Row(
                                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                wizardState.organizations.forEach { org ->
                                                    FilterChip(
                                                        selected = selectedOrgId == org.id,
                                                        onClick = { selectedOrgId = org.id },
                                                        label = { Text(org.name) },
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            selectedContainerColor = PrimaryBlue,
                                                            selectedLabelColor = PureWhite
                                                        )
                                                    )
                                                }
                                            }
                                        }

                                        OutlinedTextField(
                                            value = newProjectName,
                                            onValueChange = { newProjectName = it },
                                            label = { Text("Nama Project Baru *") },
                                            placeholder = { Text("Contoh: KasirKU Toko Berkah") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("wizard_new_project_name_input"),
                                            shape = RoundedCornerShape(10.dp)
                                        )

                                        Text(
                                            text = "Region Server Terdekat",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = SlateTextSecondary
                                        )
                                        val regionOptions = listOf(
                                            "ap-southeast-1" to "Singapore (Tercepat ID)",
                                            "ap-northeast-1" to "Tokyo",
                                            "us-east-1" to "US East",
                                            "eu-central-1" to "Frankfurt"
                                        )
                                        Row(
                                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            regionOptions.forEach { (code, label) ->
                                                FilterChip(
                                                    selected = selectedRegion == code,
                                                    onClick = { selectedRegion = code },
                                                    label = { Text(label) },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = PrimaryBlue,
                                                        selectedLabelColor = PureWhite
                                                    )
                                                )
                                            }
                                        }

                                        OutlinedTextField(
                                            value = newProjectDbPass,
                                            onValueChange = { newProjectDbPass = it },
                                            label = { Text("Password Database Postgres (Min. 6 Karakter) *") },
                                            placeholder = { Text("Masukkan password kuat") },
                                            singleLine = true,
                                            visualTransformation = if (showNewDbPass) VisualTransformation.None else PasswordVisualTransformation(),
                                            trailingIcon = {
                                                IconButton(onClick = { showNewDbPass = !showNewDbPass }) {
                                                    Icon(
                                                        imageVector = if (showNewDbPass) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                        contentDescription = "Lihat Password Database"
                                                    )
                                                }
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("wizard_new_project_dbpass_input"),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        Text(
                                            text = "Password database hanya dikirimkan ke API resmi Supabase untuk membuat project dan tidak disimpan oleh aplikasi.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SlateTextMuted
                                        )

                                        Button(
                                            onClick = {
                                                val orgId = selectedOrgId.ifBlank {
                                                    wizardState.organizations.firstOrNull()?.id.orEmpty()
                                                }
                                                viewModel.wizardCreateProjectAndInit(
                                                    projectName = newProjectName,
                                                    organizationId = orgId,
                                                    region = selectedRegion,
                                                    dbPassword = newProjectDbPass
                                                )
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp)
                                                .testTag("wizard_create_project_button"),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                                        ) {
                                            Icon(Icons.Default.Storage, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Buat Project & Inisialisasi Otomatis", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }

                            OneClickSetupStage.SCHEMA_INIT -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    if (wizardState.isLoading) {
                                        CircularProgressIndicator(
                                            color = PrimaryBlue,
                                            strokeWidth = 3.dp,
                                            modifier = Modifier.size(44.dp)
                                        )
                                        Text(
                                            text = wizardState.progressLabel.ifBlank { "Menyiapkan database otomatis..." },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = SlateTextPrimary,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = "Mohon tunggu, jangan tutup aplikasi selama proses inisialisasi.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateTextSecondary,
                                            textAlign = TextAlign.Center
                                        )
                                    } else {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { viewModel.wizardBackToProjects() },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp),
                                                shape = RoundedCornerShape(12.dp)
                                            ) {
                                                Text("Kembali")
                                            }
                                            val selectedProject = wizardState.projects.firstOrNull {
                                                it.ref == wizardState.selectedProjectRef
                                            }
                                            if (selectedProject != null) {
                                                Button(
                                                    onClick = { viewModel.wizardSelectExistingAndInit(selectedProject) },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(48.dp)
                                                        .testTag("wizard_retry_init_button"),
                                                    shape = RoundedCornerShape(12.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                                                ) {
                                                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                                    Spacer(Modifier.width(6.dp))
                                                    Text("Coba Lagi", fontWeight = FontWeight.Bold)
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            OneClickSetupStage.READY -> {
                                Surface(
                                    color = SuccessGreenContainer,
                                    shape = RoundedCornerShape(14.dp),
                                    border = BorderStroke(1.2.dp, SuccessGreen.copy(alpha = 0.5f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = SuccessGreen)
                                            Spacer(Modifier.width(8.dp))
                                            Text(
                                                text = "Database & Skema Siap Digunakan!",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = SuccessGreen
                                            )
                                        }
                                        Text(
                                            text = "Project URL: ${wizardState.connectedUrl}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = SlateTextPrimary
                                        )
                                        Text(
                                            text = "Seluruh 14 tabel, kebijakan akses, dan storage bucket foto telah terpasang otomatis. Tekan tombol di bawah untuk mengaktifkan.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateTextSecondary
                                        )
                                    }
                                }

                                Button(
                                    onClick = {
                                        viewModel.wizardFinalizeConnection { resolvedUrl, resolvedKey ->
                                            supabaseUrlDraft = resolvedUrl
                                            supabaseKeyDraft = resolvedKey
                                            wizardSbpTokenDraft = ""
                                            newProjectDbPass = ""
                                            showConnectedCredentialsDialog = true
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(54.dp)
                                        .testTag("wizard_finalize_connect_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                                ) {
                                    Icon(Icons.Default.CloudDone, contentDescription = null, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Hubungkan ke Aplikasi", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                } // end if (!coinState.isCloudRegistered)

                Spacer(Modifier.height(14.dp))

                // CARD 2: GABUNG PERANGKAT KARYAWAN / PENGATURAN MANUAL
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showManualFields = !showManualFields },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = PrimaryBlueContainer,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Default.Storage, contentDescription = null, tint = PrimaryBlue)
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = "Gabung Perangkat Karyawan / Manual Key",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = SlateTextPrimary
                                    )
                                    Text(
                                        text = "Tempel URL & Anon Key dari Owner atau isi manual",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SlateTextSecondary
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (showManualFields) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                tint = SlateTextSecondary
                            )
                        }

                        AnimatedVisibility(visible = showManualFields) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val clipText = clipboardManager.getText()?.text.orEmpty().trim()
                                        if (clipText.isBlank()) {
                                            viewModel.emitMessage("Clipboard kosong. Salin kode dari perangkat Owner terlebih dahulu.")
                                        } else {
                                            val parsedUrl = SupabaseSyncClient.extractSupabaseUrl(clipText)
                                            val parsedKey = SupabaseSyncClient.extractAnonKeyOnly(clipText)
                                            if (parsedUrl.isNotBlank()) supabaseUrlDraft = parsedUrl
                                            if (parsedKey.isNotBlank()) supabaseKeyDraft = parsedKey
                                            viewModel.emitMessage("URL & Anon Key ditempel dari clipboard!")
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("setup_paste_credentials_button"),
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, PrimaryBlue)
                                ) {
                                    Icon(Icons.Default.ContentPaste, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Tempel Kode URL & Anon Key", color = PrimaryBlue, fontWeight = FontWeight.SemiBold)
                                }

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
                                    Text("Simpan & Hubungkan", fontWeight = FontWeight.Bold)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    TextButton(onClick = { showGuideDialog = true }) {
                                        Icon(Icons.Default.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Panduan Manual")
                                    }
                                    TextButton(onClick = { openBrowserUrl(SupabaseSyncClient.SUPABASE_API_SETTINGS_URL) }) {
                                        Icon(Icons.Default.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Settings -> API")
                                    }
                                }
                            }
                        }
                    }
                }
                } // end if (!isCloudAlreadyConnected)

                if (session.isCloudDatabase) {
                    Spacer(Modifier.height(14.dp))

                    // CARD: PENJAGA SUPABASE AKTIF (ANTI-PAUSE) — tersembunyi default
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, SlateBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("setup_keep_alive_card")
                    ) {
                        val lastPingLabel = remember(keepAliveStatus.lastPingMs) {
                            if (keepAliveStatus.lastPingMs <= 0L) {
                                "Belum ada ping tercatat"
                            } else {
                                java.text.SimpleDateFormat("dd MMM yyyy HH:mm", java.util.Locale("id", "ID"))
                                    .format(java.util.Date(keepAliveStatus.lastPingMs))
                            }
                        }
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showKeepAliveCard = !showKeepAliveCard }
                                    .testTag("setup_toggle_keep_alive_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.CloudDone, contentDescription = null, tint = PrimaryBlue)
                                    Spacer(Modifier.width(8.dp))
                                    Column {
                                        Text(
                                            text = "Penjaga Supabase Aktif (Anti-Pause)",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = SlateTextPrimary
                                        )
                                        Text(
                                            text = if (showKeepAliveCard) "Ketuk untuk sembunyikan" else "Tampilkan status penjaga anti-pause",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SlateTextSecondary
                                        )
                                    }
                                }
                                Icon(
                                    imageVector = if (showKeepAliveCard) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (showKeepAliveCard) "Sembunyikan" else "Tampilkan",
                                    tint = SlateTextSecondary
                                )
                            }
                            AnimatedVisibility(visible = showKeepAliveCard) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Surface(
                                        color = when (keepAliveStatus.lastSuccess) {
                                            true -> SuccessGreenContainer
                                            false -> DangerRedContainer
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
                    }
                }

                Spacer(Modifier.height(14.dp))

                // CARD: PUSAT BANTUAN (WHATSAPP SERVER) — tersembunyi default
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.2.dp, SuccessGreen.copy(alpha = 0.45f)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("setup_help_center_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showHelpCenterCard = !showHelpCenterCard }
                                .testTag("setup_toggle_help_center_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                color = SuccessGreenContainer,
                                shape = CircleShape,
                                modifier = Modifier.size(42.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.SupportAgent,
                                        contentDescription = "Pusat Bantuan WhatsApp Server",
                                        tint = SuccessGreen,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pusat Bantuan Setup & Server",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = SlateTextPrimary
                                )
                                Text(
                                    text = if (showHelpCenterCard) "Ketuk untuk sembunyikan" else "Ketuk untuk tampilkan kontak Admin WA Server",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SlateTextSecondary
                                )
                            }
                            Icon(
                                imageVector = if (showHelpCenterCard) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (showHelpCenterCard) "Sembunyikan" else "Tampilkan",
                                tint = SlateTextSecondary
                            )
                        }

                        AnimatedVisibility(visible = showHelpCenterCard) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Surface(
                                    color = SlateBackground,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, SlateBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(
                                                text = "WhatsApp Server Resmi",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SlateTextMuted
                                            )
                                            Text(
                                                text = serverAdminWa,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                fontFamily = FontFamily.Monospace,
                                                color = SlateTextPrimary,
                                                modifier = Modifier.testTag("setup_server_wa_number")
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                clipboardManager.setText(AnnotatedString(serverAdminWa))
                                                viewModel.emitMessage("Nomor WA Pusat Bantuan ($serverAdminWa) disalin!")
                                            },
                                            modifier = Modifier.testTag("setup_copy_server_wa_button")
                                        ) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = "Salin Nomor WA Server", tint = PrimaryBlue)
                                        }
                                    }
                                }

                                Button(
                                    onClick = {
                                        val res = WhatsAppManager.openDirectWhatsAppChat(
                                            context = context,
                                            phone = serverAdminWa,
                                            message = "Halo Pusat Bantuan Kasir KU, saya butuh bantuan setup database Cloud / informasi Server.",
                                            preferBusiness = storeSettings.waPreferBusiness
                                        )
                                        res.onFailure {
                                            viewModel.emitMessage(it.message ?: "Gagal membuka WhatsApp.")
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("setup_chat_server_wa_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                                ) {
                                    Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Chat Pusat Bantuan via WhatsApp", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                Text(
                    text = "Resilient Cloud Sync Active: Transaksi tetap tersimpan di database lokal Room & otomatis disinkronkan saat koneksi kembali.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SlateTextMuted,
                    textAlign = TextAlign.Center
                )

                Spacer(Modifier.height(14.dp))

                OutlinedButton(
                    onClick = onChooseRole,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.2.dp, PrimaryBlue),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("setup_choose_role_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = null,
                        tint = PrimaryBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Pilih Role", color = PrimaryBlue, fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    if (showGuideDialog) {
        AlertDialog(
            onDismissRequest = { showGuideDialog = false },
            icon = { Icon(Icons.Default.MenuBook, contentDescription = null, tint = PrimaryBlue) },
            title = { Text("Panduan Setup Supabase Manual") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    GuideStepItem(
                        stepNumber = "Langkah 1",
                        title = "Buka Dashboard & Buat Token (Cara Termudah)",
                        description = "Gunakan Wizard One-Click Setup di atas: cukup tempel Token sbp_... dari halaman Account -> Access Tokens, lalu pilih atau buat project. Skema database berjalan otomatis.",
                        imageRes = R.drawable.img_guide_supabase_keys
                    )
                    HorizontalDivider(color = SlateBorder)
                    GuideStepItem(
                        stepNumber = "Langkah 2",
                        title = "Alternatif SQL Editor Manual",
                        description = "Jika ingin setup tabel secara manual, buka SQL Editor Supabase dan jalankan SQL skema aplikasi.",
                        imageRes = R.drawable.img_guide_supabase_sql
                    )
                    HorizontalDivider(color = SlateBorder)
                    GuideStepItem(
                        stepNumber = "Langkah 3",
                        title = "Salin URL & Anon Key untuk Karyawan",
                        description = "Setelah terhubung, bagikan URL & Anon Key kepada perangkat Karyawan melalui menu Pengaturan Manual.",
                        imageRes = R.drawable.img_guide_supabase_config
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    showGuideDialog = false
                    openBrowserUrl(SupabaseSyncClient.SUPABASE_TOKENS_URL)
                }) {
                    Text("Buka Tokens Supabase")
                }
            },
            dismissButton = {
                TextButton(onClick = { showGuideDialog = false }) {
                    Text("Tutup")
                }
            }
        )
    }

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
private fun OneClickWizardStepper(currentStage: OneClickSetupStage) {
    val stages = OneClickSetupStage.entries
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        stages.forEachIndexed { idx, stage ->
            val isDone = currentStage.stepNumber > stage.stepNumber
            val isActive = currentStage == stage
            val circleColor = when {
                isDone -> SuccessGreen
                isActive -> PrimaryBlue
                else -> SlateBorder
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                Surface(
                    color = circleColor,
                    shape = CircleShape,
                    modifier = Modifier.size(26.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (isDone) {
                            Icon(Icons.Default.Check, contentDescription = null, tint = PureWhite, modifier = Modifier.size(14.dp))
                        } else {
                            Text(
                                text = "${stage.stepNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isActive) PureWhite else SlateTextSecondary
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stage.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isActive || isDone) FontWeight.Bold else FontWeight.Normal,
                    color = when {
                        isDone -> SuccessGreen
                        isActive -> PrimaryBlue
                        else -> SlateTextMuted
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (idx < stages.lastIndex) {
                Box(
                    modifier = Modifier
                        .width(10.dp)
                        .height(2.dp)
                        .background(if (isDone) SuccessGreen else SlateBorder)
                )
            }
        }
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
