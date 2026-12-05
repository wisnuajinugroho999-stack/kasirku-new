package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeveloperMode
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.theme.PrimaryBlue
import com.example.ui.theme.PrimaryBlueContainer
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SlateBackground
import com.example.ui.theme.SlateBorder
import com.example.ui.theme.SlateSurfaceVariant
import com.example.ui.theme.SlateTextMuted
import com.example.ui.theme.SlateTextPrimary
import com.example.ui.theme.SlateTextSecondary
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenContainer
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.ui.viewmodel.KasirViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DeveloperScreen(
    viewModel: KasirViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val devConfig by viewModel.devCodeConfig.collectAsStateWithLifecycle()
    val savedYoutubeUrl by viewModel.setupGuideYoutubeUrl.collectAsStateWithLifecycle()

    var hoursText by remember(devConfig.intervalMinutes) {
        mutableStateOf(devConfig.intervalHoursPart.toString())
    }
    var minutesText by remember(devConfig.intervalMinutes) {
        mutableStateOf(devConfig.intervalMinutesPart.toString())
    }
    var youtubeUrlInput by remember(savedYoutubeUrl) { mutableStateOf(savedYoutubeUrl) }

    LaunchedEffect(Unit) {
        viewModel.refreshSetupActivationCode()
    }

    BackHandler { onBack() }

    val expiresFormatted = remember(devConfig.expiresAtMs) {
        if (devConfig.expiresAtMs <= 0L) "-"
        else SimpleDateFormat("dd MMM yyyy, HH:mm:ss", Locale("id", "ID")).format(Date(devConfig.expiresAtMs))
    }

    Scaffold(
        containerColor = SlateBackground,
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Default.DeveloperMode, contentDescription = null, tint = PrimaryBlue)
                        Text("Mode Developer", fontWeight = FontWeight.Bold)
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("dev_back_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = PureWhite,
                    titleContentColor = SlateTextPrimary
                )
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .navigationBarsPadding(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 620.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Card 1: 6-digit rotating Setup Activation Code
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Key, contentDescription = null, tint = PrimaryBlue)
                            Text(
                                text = "Kode Aktivasi Setup Database",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = SlateTextPrimary
                            )
                        }
                        Text(
                            text = "Kode 6 angka acak ini wajib dimasukkan setiap kali ingin membuka halaman Setup Database.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextSecondary
                        )

                        Surface(
                            color = PrimaryBlueContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, PrimaryBlue.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 18.dp, horizontal = 16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = devConfig.code.chunked(3).joinToString(" "),
                                    fontSize = 36.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontFamily = FontFamily.Monospace,
                                    letterSpacing = 4.sp,
                                    color = PrimaryBlue,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.testTag("dev_activation_code_text")
                                )
                                Text(
                                    text = "Berlaku s/d: $expiresFormatted",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateTextSecondary
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    clipboard.setText(AnnotatedString(devConfig.code))
                                    viewModel.emitMessage("Kode aktivasi '${devConfig.code}' disalin ke clipboard!")
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dev_copy_code_button"),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Salin Kode")
                            }
                            OutlinedButton(
                                onClick = { viewModel.regenerateSetupActivationCode() },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dev_regenerate_code_button"),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.2.dp, PrimaryBlue)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = PrimaryBlue, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Buat Ulang", color = PrimaryBlue)
                            }
                        }
                    }
                }

                // Card 2: Rotation Interval Setting (Hours & Minutes)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Schedule, contentDescription = null, tint = WarningAmber)
                            Text(
                                text = "Interval Perubahan Kode Otomatis",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = SlateTextPrimary
                            )
                        }
                        Text(
                            text = "Atur berapa lama kode 6 angka berubah secara otomatis (default: 1 jam 0 menit).",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextSecondary
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                Triple("15 Menit", 0, 15),
                                Triple("30 Menit", 0, 30),
                                Triple("1 Jam (Default)", 1, 0),
                                Triple("3 Jam", 3, 0),
                                Triple("12 Jam", 12, 0)
                            ).forEach { (label, presetH, presetM) ->
                                val totalPreset = (presetH * 60 + presetM).toLong()
                                val selected = devConfig.intervalMinutes == totalPreset
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        hoursText = presetH.toString()
                                        minutesText = presetM.toString()
                                        viewModel.updateDevCodeInterval(presetH, presetM)
                                    },
                                    label = { Text(label) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = WarningAmberContainer,
                                        selectedLabelColor = SlateTextPrimary
                                    )
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = hoursText,
                                onValueChange = { hoursText = it.filter { ch -> ch.isDigit() }.take(3) },
                                label = { Text("Jam") },
                                suffix = { Text("jam") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dev_interval_hours_input"),
                                shape = RoundedCornerShape(12.dp)
                            )
                            OutlinedTextField(
                                value = minutesText,
                                onValueChange = { minutesText = it.filter { ch -> ch.isDigit() }.take(3) },
                                label = { Text("Menit") },
                                suffix = { Text("mnt") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("dev_interval_minutes_input"),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }

                        Button(
                            onClick = {
                                val h = hoursText.toIntOrNull() ?: 0
                                val m = minutesText.toIntOrNull() ?: 0
                                if (h <= 0 && m <= 0) {
                                    viewModel.emitMessage("Masukkan minimal 1 menit untuk durasi perubahan kode.")
                                } else {
                                    viewModel.updateDevCodeInterval(h, m)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("dev_save_interval_button"),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryBlue)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Simpan Pengaturan Waktu")
                        }
                    }
                }

                // Card 3: Panduan Setup YouTube Link
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, SlateBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.SmartDisplay, contentDescription = null, tint = SuccessGreen)
                            Text(
                                text = "Link YouTube Panduan Setup",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = SlateTextPrimary
                            )
                        }
                        Text(
                            text = "Link YouTube ini akan ditampilkan di halaman Pilih Role (di bawah tombol Mode Demo) serta di panduan Setup Database.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SlateTextSecondary
                        )

                        OutlinedTextField(
                            value = youtubeUrlInput,
                            onValueChange = { youtubeUrlInput = it },
                            label = { Text("URL Video YouTube Panduan Setup") },
                            placeholder = { Text("https://youtu.be/...") },
                            leadingIcon = { Icon(Icons.Default.Link, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dev_youtube_url_input"),
                            shape = RoundedCornerShape(12.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { viewModel.saveSetupGuideYoutubeUrl(youtubeUrlInput) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("dev_save_youtube_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen)
                            ) {
                                Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Simpan Link")
                            }
                            if (youtubeUrlInput.trim().startsWith("http")) {
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            val normalized = youtubeUrlInput.trim()
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(normalized)))
                                        }.onFailure {
                                            viewModel.emitMessage("Gagal membuka link: ${it.message}")
                                        }
                                    },
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("dev_open_youtube_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, SlateBorder)
                                ) {
                                    Icon(Icons.Default.OpenInNew, contentDescription = "Buka YouTube", modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Coba Buka")
                                }
                            }
                        }

                        if (savedYoutubeUrl.isNotBlank()) {
                            Surface(
                                color = SuccessGreenContainer.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Link tersimpan: $savedYoutubeUrl",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateTextPrimary,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        } else {
                            Surface(
                                color = SlateSurfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Belum ada link YouTube panduan yang diatur.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SlateTextMuted,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
