package com.example.feature.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Logout
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.common.AppModule
import com.example.core.common.Formatters
import com.example.core.common.PermissionAction
import com.example.core.common.UserSession
import com.example.core.database.AuditLogEntity
import com.example.core.database.BackupHistoryEntity
import com.example.core.database.BusinessSettingsEntity
import com.example.core.database.LoginHistoryEntity
import com.example.core.database.PermissionEntity
import com.example.core.database.RoleEntity
import com.example.core.database.RolePermissionEntity
import com.example.core.database.SyncQueueEntity
import com.example.core.database.UserEntity
import com.example.core.designsystem.BrandLogoImage
import com.example.core.designsystem.ConfirmActionDialog
import com.example.core.designsystem.DbjCard
import com.example.core.designsystem.StatusBlue
import com.example.core.designsystem.StatusGreen
import com.example.core.designsystem.StatusOrange
import com.example.core.designsystem.StatusPill
import com.example.core.designsystem.StatusRed
import com.example.core.security.ThemeModePreference
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

@Composable
fun AdminSettingsScreen(
    session: UserSession,
    settings: BusinessSettingsEntity,
    themeMode: ThemeModePreference,
    users: List<UserEntity>,
    roles: List<RoleEntity>,
    permissions: List<PermissionEntity>,
    rolePermissions: List<RolePermissionEntity>,
    backupHistory: List<BackupHistoryEntity>,
    syncQueue: List<SyncQueueEntity>,
    auditLogs: List<AuditLogEntity>,
    loginHistory: List<LoginHistoryEntity>,
    onChangeThemeMode: (ThemeModePreference) -> Unit,
    onChangeOwnPassword: (current: String, newPass: String) -> Unit,
    onLogout: () -> Unit,
    onCreateUser: (String, String, String, String, String) -> Unit,
    onToggleUserActive: (String, Boolean) -> Unit,
    onResetPassword: (String, String) -> Unit,
    onCreateCustomRole: (String, String, List<String>) -> Unit,
    onUpdateRolePermissions: (String, List<String>) -> Unit,
    onUpdateSettings: (BusinessSettingsEntity) -> Unit,
    onTriggerSync: () -> Unit,
    onCreateBackup: (Boolean) -> Unit,
    onRestoreBackupJson: (String) -> Unit
) {
    val tabs = buildList {
        add("PROFILE" to "Profil & Tema")
        if (session.canViewModule(AppModule.USERS) || session.canViewModule(AppModule.ROLES)) add("USERS" to "Staff & Role")
        if (session.canViewModule(AppModule.SETTINGS) || session.isOwner) add("BRANDING" to "Bisnis & Branding")
        if (session.canViewModule(AppModule.CLOUD) || session.isOwner) add("CLOUD" to "Cloud & Sync")
        if (session.canViewModule(AppModule.BACKUP) || session.isOwner) add("BACKUP" to "Backup & Restore")
        if (session.canViewModule(AppModule.AUDIT) || session.isOwner) add("AUDIT" to "Audit & Login")
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val safeIdx = selectedTab.coerceIn(0, tabs.lastIndex)

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = safeIdx, edgePadding = 12.dp) {
            tabs.forEachIndexed { idx, (_, title) ->
                Tab(selected = safeIdx == idx, onClick = { selectedTab = idx }, text = { Text(title) })
            }
        }

        when (tabs[safeIdx].first) {
            "PROFILE" -> ProfileAndThemeTab(
                session = session,
                settings = settings,
                themeMode = themeMode,
                onChangeThemeMode = onChangeThemeMode,
                onChangeOwnPassword = onChangeOwnPassword,
                onLogout = onLogout
            )
            "USERS" -> UsersAndRolesTab(
                session = session,
                users = users,
                roles = roles,
                permissions = permissions,
                rolePermissions = rolePermissions,
                onCreateUser = onCreateUser,
                onToggleUserActive = onToggleUserActive,
                onResetPassword = onResetPassword,
                onCreateCustomRole = onCreateCustomRole,
                onUpdateRolePermissions = onUpdateRolePermissions
            )
            "BRANDING" -> BusinessBrandingTab(settings = settings, onSave = onUpdateSettings)
            "CLOUD" -> CloudSyncTab(settings = settings, syncQueue = syncQueue, onSave = onUpdateSettings, onTriggerSync = onTriggerSync)
            "BACKUP" -> BackupRestoreTab(
                backupHistory = backupHistory,
                onCreateBackup = onCreateBackup,
                onRestoreBackupJson = onRestoreBackupJson
            )
            "AUDIT" -> AuditAndLoginTab(auditLogs = auditLogs, loginHistory = loginHistory)
        }
    }
}

@Composable
private fun ProfileAndThemeTab(
    session: UserSession,
    settings: BusinessSettingsEntity,
    themeMode: ThemeModePreference,
    onChangeThemeMode: (ThemeModePreference) -> Unit,
    onChangeOwnPassword: (String, String) -> Unit,
    onLogout: () -> Unit
) {
    var showChangePass by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        DbjCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BrandLogoImage(logoUri = settings.logoUrl, size = 56.dp)
                Column {
                    Text(session.name, style = MaterialTheme.typography.titleLarge)
                    Text("@${session.username} • ${session.email}", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(4.dp))
                    StatusPill(session.roleName, MaterialTheme.colorScheme.primary)
                }
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { showChangePass = true }, modifier = Modifier.weight(1f).height(48.dp)) {
                    Text("Ganti Password")
                }
                Button(
                    onClick = onLogout,
                    modifier = Modifier.weight(1f).height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusRed)
                ) {
                    Icon(Icons.Outlined.Logout, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Keluar")
                }
            }
        }

        DbjCard {
            Text("Mode Tampilan Aplikasi", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ThemeModePreference.entries.forEach { m ->
                    FilterChip(
                        selected = themeMode == m,
                        onClick = { onChangeThemeMode(m) },
                        label = { Text(m.label) }
                    )
                }
            }
        }
    }

    if (showChangePass) {
        var oldP by remember { mutableStateOf("") }
        var newP by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showChangePass = false },
            title = { Text("Ganti Password") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = oldP, onValueChange = { oldP = it }, label = { Text("Password Saat Ini") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                    OutlinedTextField(value = newP, onValueChange = { newP = it }, label = { Text("Password Baru (min 6)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onChangeOwnPassword(oldP, newP)
                    showChangePass = false
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showChangePass = false }) { Text("Batal") } }
        )
    }
}

@Composable
private fun BusinessBrandingTab(
    settings: BusinessSettingsEntity,
    onSave: (BusinessSettingsEntity) -> Unit
) {
    val context = LocalContext.current
    var name by remember(settings) { mutableStateOf(settings.businessName) }
    var address by remember(settings) { mutableStateOf(settings.address) }
    var wa by remember(settings) { mutableStateOf(settings.whatsapp) }
    var prefix by remember(settings) { mutableStateOf(settings.orderNumberPrefix) }
    var taxEnabled by remember(settings) { mutableStateOf(settings.taxEnabled) }
    var taxPercent by remember(settings) { mutableStateOf(settings.taxPercent.toString()) }
    var maxHourly by remember(settings) { mutableStateOf(settings.maxHourlyOrders.toString()) }
    var opHours by remember(settings) { mutableStateOf(settings.operatingHours) }
    var primaryHex by remember(settings) { mutableStateOf(settings.primaryColorHex) }
    var secondaryHex by remember(settings) { mutableStateOf(settings.secondaryColorHex) }
    var footer by remember(settings) { mutableStateOf(settings.receiptFooter) }
    var waConfirm by remember(settings) { mutableStateOf(settings.waTemplateConfirm) }
    var waPay by remember(settings) { mutableStateOf(settings.waTemplatePayment) }
    var waSched by remember(settings) { mutableStateOf(settings.waTemplateSchedule) }
    var logoUrl by remember(settings) { mutableStateOf(settings.logoUrl) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            val dest = File(File(context.filesDir, "media").apply { mkdirs() }, "logo_${UUID.randomUUID()}.png")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            }
            logoUrl = dest.absolutePath
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        DbjCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BrandLogoImage(logoUri = logoUrl, size = 64.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text("Logo Usaha", style = MaterialTheme.typography.titleMedium)
                    Text("Dapat diganti kapan saja tanpa mengubah kode atau transaksi.", style = MaterialTheme.typography.bodySmall)
                }
                OutlinedButton(
                    onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Outlined.Image, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Ganti Logo")
                }
            }
        }

        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Usaha") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Alamat Usaha") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = wa, onValueChange = { wa = it }, label = { Text("Nomor WhatsApp Bisnis") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = prefix, onValueChange = { prefix = it.uppercase() }, label = { Text("Prefix Nomor Order") }, modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = maxHourly, onValueChange = { maxHourly = it.filter { c -> c.isDigit() } }, label = { Text("Kapasitas/Jam") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f), singleLine = true)
        }
        OutlinedTextField(value = opHours, onValueChange = { opHours = it }, label = { Text("Jam Operasional") }, modifier = Modifier.fillMaxWidth(), singleLine = true)

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("Aktifkan Pajak Otomatis")
            Switch(checked = taxEnabled, onCheckedChange = { taxEnabled = it })
        }
        if (taxEnabled) {
            OutlinedTextField(
                value = taxPercent,
                onValueChange = { taxPercent = it },
                label = { Text("Persentase Pajak (%)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = primaryHex, onValueChange = { primaryHex = it }, label = { Text("Warna Utama (Hex)") }, modifier = Modifier.weight(1f), singleLine = true)
            OutlinedTextField(value = secondaryHex, onValueChange = { secondaryHex = it }, label = { Text("Warna Sekunder (Hex)") }, modifier = Modifier.weight(1f), singleLine = true)
        }
        OutlinedTextField(value = footer, onValueChange = { footer = it }, label = { Text("Footer Nota") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = waConfirm, onValueChange = { waConfirm = it }, label = { Text("Template WA Konfirmasi Order") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = waPay, onValueChange = { waPay = it }, label = { Text("Template WA Pengingat Pembayaran") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = waSched, onValueChange = { waSched = it }, label = { Text("Template WA Pengingat Jadwal") }, modifier = Modifier.fillMaxWidth())

        Button(
            onClick = {
                onSave(
                    settings.copy(
                        businessName = name.trim(),
                        address = address.trim(),
                        whatsapp = wa.trim(),
                        logoUrl = logoUrl,
                        orderNumberPrefix = prefix.trim().ifBlank { "DBJ" },
                        taxEnabled = taxEnabled,
                        taxPercent = taxPercent.toDoubleOrNull() ?: 11.0,
                        maxHourlyOrders = maxHourly.toIntOrNull() ?: 5,
                        operatingHours = opHours.trim(),
                        primaryColorHex = primaryHex.trim(),
                        secondaryColorHex = secondaryHex.trim(),
                        receiptFooter = footer,
                        waTemplateConfirm = waConfirm,
                        waTemplatePayment = waPay,
                        waTemplateSchedule = waSched
                    )
                )
            },
            modifier = Modifier.fillMaxWidth().height(50.dp)
        ) {
            Text("Simpan Pengaturan & Branding")
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun CloudSyncTab(
    settings: BusinessSettingsEntity,
    syncQueue: List<SyncQueueEntity>,
    onSave: (BusinessSettingsEntity) -> Unit,
    onTriggerSync: () -> Unit
) {
    var apiUrl by remember(settings) { mutableStateOf(settings.cloudApiBaseUrl) }
    var apiKey by remember(settings) { mutableStateOf(settings.cloudApiKeyRef) }
    var enabled by remember(settings) { mutableStateOf(settings.cloudSyncEnabled) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            DbjCard {
                Text("Konfigurasi Backend Cloud (REST / Supabase)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Isi URL endpoint backend Anda untuk mengaktifkan sinkronisasi multi-perangkat. Tanpa konfigurasi cloud, aplikasi tetap berjalan penuh secara lokal (offline-first).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(value = apiUrl, onValueChange = { apiUrl = it }, label = { Text("Base URL Backend (https://...)") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = apiKey, onValueChange = { apiKey = it }, label = { Text("Anon / Client API Token") }, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Aktifkan Sinkronisasi Latar Belakang")
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onSave(settings.copy(cloudApiBaseUrl = apiUrl.trim(), cloudApiKeyRef = apiKey.trim(), cloudSyncEnabled = enabled))
                        },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) { Text("Simpan Cloud") }
                    OutlinedButton(onClick = onTriggerSync, modifier = Modifier.weight(1f).height(48.dp)) {
                        Icon(Icons.Outlined.CloudSync, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Sync Sekarang")
                    }
                }
            }
        }

        item { Text("Antrean Sinkronisasi (${syncQueue.size})", style = MaterialTheme.typography.titleMedium) }
        items(syncQueue.take(50), key = { it.id }) { sq ->
            val stColor = when (sq.status) {
                "SYNCED" -> StatusGreen
                "CONFLICT", "FAILED" -> StatusRed
                else -> StatusOrange
            }
            DbjCard(contentPadding = PaddingValues(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${sq.entityType} • ${sq.operation}", fontWeight = FontWeight.SemiBold)
                    StatusPill(sq.status, stColor)
                }
                Text("UUID: ${sq.id.take(12)}... • Retry: ${sq.retryCount}", style = MaterialTheme.typography.bodySmall)
                if (!sq.lastError.isNullOrBlank()) Text("Error: ${sq.lastError}", style = MaterialTheme.typography.bodySmall, color = StatusRed)
            }
        }
    }
}

@Composable
private fun BackupRestoreTab(
    backupHistory: List<BackupHistoryEntity>,
    onCreateBackup: (Boolean) -> Unit,
    onRestoreBackupJson: (String) -> Unit
) {
    val context = LocalContext.current
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }

    val openBackupDoc = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            if (!content.isNullOrBlank()) {
                pendingRestoreJson = content
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            DbjCard {
                Text("Backup & Restore Relasional", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Mencakup seluruh tabel: pengguna, role, pelanggan, menu, resep, inventory, pesanan, ledger pembayaran, pengeluaran, dan pengaturan.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onCreateBackup(false) }, modifier = Modifier.weight(1f).height(48.dp)) {
                        Icon(Icons.Outlined.Backup, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Backup Lokal")
                    }
                    OutlinedButton(onClick = { onCreateBackup(true) }, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Backup & Share")
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { openBackupDoc.launch(arrayOf("application/json", "*/*")) },
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Outlined.Restore, null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Pilih File Backup untuk Restore")
                }
            }
        }

        item { Text("Riwayat Backup (${backupHistory.size})", style = MaterialTheme.typography.titleMedium) }
        items(backupHistory, key = { it.id }) { bh ->
            DbjCard(contentPadding = PaddingValues(12.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${bh.backupType} • ${bh.recordCount} record", fontWeight = FontWeight.SemiBold)
                    StatusPill(bh.status, StatusGreen)
                }
                Text("${Formatters.formatDateTime(bh.backupDate)} oleh ${bh.createdBy}", style = MaterialTheme.typography.bodySmall)
                Text(bh.backupLocation, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    pendingRestoreJson?.let { raw ->
        ConfirmActionDialog(
            title = "Peringatan Restore Database",
            message = "Restore akan mengganti seluruh data saat ini dengan isi file backup yang dipilih. Lanjutkan?",
            confirmText = "Ya, Pulihkan Data",
            isDestructive = true,
            onConfirm = {
                onRestoreBackupJson(raw)
                pendingRestoreJson = null
            },
            onDismiss = { pendingRestoreJson = null }
        )
    }
}

@Composable
private fun AuditAndLoginTab(
    auditLogs: List<AuditLogEntity>,
    loginHistory: List<LoginHistoryEntity>
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item { Text("Riwayat Login (${loginHistory.size})", style = MaterialTheme.typography.titleMedium) }
        items(loginHistory.take(25), key = { it.id }) { lh ->
            DbjCard(contentPadding = PaddingValues(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(lh.identifierUsed, fontWeight = FontWeight.SemiBold)
                    StatusPill(if (lh.success) "Sukses" else "Gagal", if (lh.success) StatusGreen else StatusRed)
                }
                Text("${Formatters.formatDateTime(lh.loginAt)} • ${lh.reason} • ${lh.deviceInfo}", style = MaterialTheme.typography.bodySmall)
            }
        }

        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Text("Audit Trail Aktivitas (${auditLogs.size})", style = MaterialTheme.typography.titleMedium)
        }
        items(auditLogs.take(60), key = { it.id }) { al ->
            DbjCard(contentPadding = PaddingValues(10.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${al.module} • ${al.action}", fontWeight = FontWeight.SemiBold, color = StatusBlue)
                    Text(Formatters.formatDateTime(al.timestamp), style = MaterialTheme.typography.labelSmall)
                }
                Text("${al.userName}: ${al.metadata}", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
