package com.example.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddModerator
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.core.common.AppModule
import com.example.core.common.PermissionAction
import com.example.core.common.SystemRoleNames
import com.example.core.common.UserSession
import com.example.core.database.PermissionEntity
import com.example.core.database.RoleEntity
import com.example.core.database.RolePermissionEntity
import com.example.core.database.UserEntity
import com.example.core.designsystem.DbjCard
import com.example.core.designsystem.StatusGreen
import com.example.core.designsystem.StatusPill
import com.example.core.designsystem.StatusRed

@Composable
fun UsersAndRolesTab(
    session: UserSession,
    users: List<UserEntity>,
    roles: List<RoleEntity>,
    permissions: List<PermissionEntity>,
    rolePermissions: List<RolePermissionEntity>,
    onCreateUser: (name: String, username: String, email: String, password: String, roleId: String) -> Unit,
    onToggleUserActive: (userId: String, active: Boolean) -> Unit,
    onResetPassword: (userId: String, newPass: String) -> Unit,
    onCreateCustomRole: (name: String, desc: String, permissionIds: List<String>) -> Unit,
    onUpdateRolePermissions: (roleId: String, permissionIds: List<String>) -> Unit
) {
    val canCreateUser = session.hasPermission(AppModule.USERS, PermissionAction.CREATE)
    val canEditUser = session.hasPermission(AppModule.USERS, PermissionAction.EDIT)
    val canManageRoles = session.isOwner || session.hasPermission(AppModule.ROLES, PermissionAction.EDIT)

    var showAddUserDialog by remember { mutableStateOf(false) }
    var resetTarget by remember { mutableStateOf<UserEntity?>(null) }
    var showCreateRoleDialog by remember { mutableStateOf(false) }
    var editingRole by remember { mutableStateOf<RoleEntity?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Daftar Akun Staff & Owner", style = MaterialTheme.typography.titleMedium)
                if (canCreateUser) {
                    Button(onClick = { showAddUserDialog = true }, modifier = Modifier.height(48.dp)) {
                        Icon(Icons.Outlined.PersonAdd, null)
                        Text("  Tambah User")
                    }
                }
            }
        }

        items(users, key = { it.id }) { u ->
            val roleName = roles.find { it.id == u.roleId }?.name ?: u.roleId
            DbjCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(u.name, style = MaterialTheme.typography.titleMedium)
                        Text("@${u.username} • ${u.email}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    StatusPill(
                        label = if (u.isActive) roleName else "$roleName (Nonaktif)",
                        color = if (u.isActive) StatusGreen else StatusRed
                    )
                }
                if (!u.isOwner && canEditUser) {
                    Spacer(Modifier.height(6.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Aktif", style = MaterialTheme.typography.bodySmall)
                            Switch(checked = u.isActive, onCheckedChange = { onToggleUserActive(u.id, it) })
                        }
                        IconButton(onClick = { resetTarget = u }) {
                            Icon(Icons.Outlined.LockReset, "Reset Password")
                        }
                    }
                }
            }
        }

        item {
            HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Role & Matriks Hak Akses (RBAC)", style = MaterialTheme.typography.titleMedium)
                if (canManageRoles) {
                    OutlinedButton(onClick = { showCreateRoleDialog = true }, modifier = Modifier.height(48.dp)) {
                        Icon(Icons.Outlined.AddModerator, null)
                        Text("  Role Kustom")
                    }
                }
            }
        }

        items(roles, key = { it.id }) { role ->
            val count = rolePermissions.count { it.roleId == role.id }
            DbjCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(role.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("${role.description} • $count izin aktif", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (canManageRoles && role.name != SystemRoleNames.OWNER) {
                        IconButton(onClick = { editingRole = role }) {
                            Icon(Icons.Outlined.Security, "Atur Hak Akses")
                        }
                    }
                }
            }
        }
    }

    if (showAddUserDialog) {
        var name by remember { mutableStateOf("") }
        var username by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var password by remember { mutableStateOf("") }
        val assignableRoles = roles.filter { it.name != SystemRoleNames.OWNER || session.isOwner }
        var selectedRole by remember { mutableStateOf(assignableRoles.firstOrNull { it.name == SystemRoleNames.KASIR } ?: assignableRoles.firstOrNull()) }
        var roleMenu by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showAddUserDialog = false },
            title = { Text("Tambah Staff Baru") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Lengkap") }, singleLine = true)
                    OutlinedTextField(value = username, onValueChange = { username = it }, label = { Text("Username") }, singleLine = true)
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, singleLine = true)
                    OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Password Awal (min 6)") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                    Box {
                        OutlinedButton(onClick = { roleMenu = true }, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Text("Role: ${selectedRole?.name ?: "-"}")
                        }
                        DropdownMenu(expanded = roleMenu, onDismissRequest = { roleMenu = false }) {
                            assignableRoles.forEach { r ->
                                DropdownMenuItem(text = { Text(r.name) }, onClick = { selectedRole = r; roleMenu = false })
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    val rid = selectedRole?.id ?: return@Button
                    onCreateUser(name, username, email, password, rid)
                    showAddUserDialog = false
                }) { Text("Buat Akun") }
            },
            dismissButton = { TextButton(onClick = { showAddUserDialog = false }) { Text("Batal") } }
        )
    }

    resetTarget?.let { target ->
        var newPass by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { resetTarget = null },
            title = { Text("Reset Password: ${target.username}") },
            text = {
                OutlinedTextField(
                    value = newPass,
                    onValueChange = { newPass = it },
                    label = { Text("Password Baru (min 6 karakter)") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onResetPassword(target.id, newPass)
                    resetTarget = null
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { resetTarget = null }) { Text("Batal") } }
        )
    }

    if (showCreateRoleDialog) {
        var rName by remember { mutableStateOf("") }
        var rDesc by remember { mutableStateOf("") }
        val selectedPermIds = remember { mutableStateListOf<String>() }
        AlertDialog(
            onDismissRequest = { showCreateRoleDialog = false },
            title = { Text("Buat Role Kustom") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = rName, onValueChange = { rName = it }, label = { Text("Nama Role (cth: ADMIN_CATERING)") }, singleLine = true)
                    OutlinedTextField(value = rDesc, onValueChange = { rDesc = it }, label = { Text("Deskripsi") })
                    Text("Pilih Permission Awal:", style = MaterialTheme.typography.labelMedium)
                    PermissionMatrixPicker(permissions = permissions, selectedIds = selectedPermIds)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onCreateCustomRole(rName, rDesc, selectedPermIds.toList())
                    showCreateRoleDialog = false
                }) { Text("Simpan Role") }
            },
            dismissButton = { TextButton(onClick = { showCreateRoleDialog = false }) { Text("Batal") } }
        )
    }

    editingRole?.let { role ->
        val existingIds = remember(role.id, rolePermissions) {
            rolePermissions.filter { it.roleId == role.id }.map { it.permissionId }
        }
        val selectedPermIds = remember(role.id) { mutableStateListOf<String>().apply { addAll(existingIds) } }
        AlertDialog(
            onDismissRequest = { editingRole = null },
            title = { Text("Atur Permission: ${role.name}") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    PermissionMatrixPicker(permissions = permissions, selectedIds = selectedPermIds)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onUpdateRolePermissions(role.id, selectedPermIds.toList())
                    editingRole = null
                }) { Text("Simpan Hak Akses") }
            },
            dismissButton = { TextButton(onClick = { editingRole = null }) { Text("Batal") } }
        )
    }
}

@Composable
private fun PermissionMatrixPicker(
    permissions: List<PermissionEntity>,
    selectedIds: MutableList<String>
) {
    val grouped = remember(permissions) { permissions.groupBy { it.module } }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        grouped.forEach { (moduleName, perms) ->
            val modLabel = runCatching { AppModule.valueOf(moduleName).label }.getOrDefault(moduleName)
            Text(modLabel, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            perms.chunked(2).forEach { pair ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    pair.forEach { p ->
                        val checked = p.id in selectedIds
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = {
                                    if (it) selectedIds.add(p.id) else selectedIds.remove(p.id)
                                }
                            )
                            Text(
                                runCatching { PermissionAction.valueOf(p.action).label }.getOrDefault(p.action),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }
            HorizontalDivider()
        }
    }
}
