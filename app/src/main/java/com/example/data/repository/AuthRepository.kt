package com.example.data.repository

import android.os.Build
import com.example.core.common.AppModule
import com.example.core.common.PermissionAction
import com.example.core.common.SystemRoleNames
import com.example.core.common.UserSession
import com.example.core.database.AuditLogEntity
import com.example.core.database.AuthAndSettingsDao
import com.example.core.database.DapurDatabase
import com.example.core.database.LoginHistoryEntity
import com.example.core.database.PermissionEntity
import com.example.core.database.RoleEntity
import com.example.core.database.RolePermissionEntity
import com.example.core.database.UserEntity
import com.example.core.security.PasswordHasher
import com.example.core.security.SessionManager
import com.example.core.security.ThemeModePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.util.UUID

class AuthRepository(
    private val db: DapurDatabase,
    private val authDao: AuthAndSettingsDao,
    private val sessionManager: SessionManager
) {
    val needsOwnerBootstrap: Flow<Boolean> = authDao.observeOwnerCount().map { it == 0 }

    val themeModeFlow: Flow<ThemeModePreference> = sessionManager.sessionFlow.map { it.themeMode }

    val currentSession: Flow<UserSession?> = combine(
        sessionManager.sessionFlow,
        authDao.observeAllUsers(),
        authDao.observeAllRoles(),
        authDao.observeAllPermissions(),
        authDao.observeAllRolePermissions()
    ) { stored, users, roles, perms, rolePerms ->
        val uid = stored.userId ?: return@combine null
        val user = users.find { it.id == uid } ?: return@combine null
        if (!user.isActive) return@combine null
        val role = roles.find { it.id == user.roleId } ?: return@combine null
        val permMap = perms.associateBy { it.id }
        val userPermKeys = rolePerms
            .filter { it.roleId == role.id }
            .mapNotNull { rp -> permMap[rp.permissionId]?.let { "${it.module}:${it.action}" } }
            .toSet()

        UserSession(
            userId = user.id,
            name = user.name,
            username = user.username,
            email = user.email,
            roleId = role.id,
            roleName = role.name,
            isOwner = user.isOwner,
            permissions = userPermKeys
        )
    }

    fun observeAllUsers(): Flow<List<UserEntity>> = authDao.observeAllUsers()
    fun observeAllRoles(): Flow<List<RoleEntity>> = authDao.observeAllRoles()
    fun observeAllPermissions(): Flow<List<PermissionEntity>> = authDao.observeAllPermissions()
    fun observeAllRolePermissions(): Flow<List<RolePermissionEntity>> = authDao.observeAllRolePermissions()
    fun observeLoginHistory(): Flow<List<LoginHistoryEntity>> = authDao.observeLoginHistory()
    fun observeAuditLogs(): Flow<List<AuditLogEntity>> = authDao.observeAuditLogs()

    suspend fun setThemeMode(mode: ThemeModePreference) = sessionManager.setThemeMode(mode)

    suspend fun bootstrapOwner(
        name: String,
        username: String,
        email: String,
        password: String
    ): Result<UserSession> = runCatching {
        DapurDatabase.seedInitialStructure(db)
        require(authDao.countOwners() == 0) { "Akun Owner sudah terdaftar dan tidak dapat ditimpa." }
        require(name.isNotBlank()) { "Nama lengkap wajib diisi." }
        require(username.trim().length >= 3) { "Username minimal 3 karakter." }
        require(email.contains("@")) { "Format email tidak valid." }
        require(password.length >= 6) { "Password minimal 6 karakter." }

        val now = System.currentTimeMillis()
        val ownerId = UUID.randomUUID().toString()
        val hashed = PasswordHasher.hashPassword(password)
        val owner = UserEntity(
            id = ownerId,
            name = name.trim(),
            email = email.trim().lowercase(),
            username = username.trim().lowercase(),
            passwordAuthReference = hashed,
            roleId = "role_owner",
            isActive = true,
            isOwner = true,
            createdAt = now,
            updatedAt = now
        )
        authDao.insertUser(owner)
        sessionManager.saveSession(owner.id, rememberMe = true)
        authDao.insertLoginHistory(
            LoginHistoryEntity(
                id = UUID.randomUUID().toString(),
                userId = owner.id,
                identifierUsed = owner.username,
                success = true,
                reason = "Owner bootstrap pertama kali",
                deviceInfo = "${Build.MANUFACTURER} ${Build.MODEL}",
                loginAt = now
            )
        )
        logAudit(owner.id, owner.name, "BOOTSTRAP_OWNER", AppModule.USERS.name, owner.id, "Akun Owner dibuat")
        buildSessionForUser(owner)
    }

    suspend fun login(
        identifier: String,
        password: String,
        rememberMe: Boolean
    ): Result<UserSession> = runCatching {
        val lockSeconds = sessionManager.getLockoutRemainingSeconds()
        if (lockSeconds > 0) {
            throw IllegalStateException("Terlalu banyak percobaan login gagal. Coba lagi dalam $lockSeconds detik.")
        }
        val cleanId = identifier.trim()
        require(cleanId.isNotEmpty() && password.isNotEmpty()) { "Username/email dan password wajib diisi." }

        val now = System.currentTimeMillis()
        val deviceInfo = "${Build.MANUFACTURER} ${Build.MODEL}"
        val user = authDao.findUserByIdentifier(cleanId)
        if (user == null || !PasswordHasher.verifyPassword(password, user.passwordAuthReference)) {
            sessionManager.recordFailedLogin()
            authDao.insertLoginHistory(
                LoginHistoryEntity(
                    id = UUID.randomUUID().toString(),
                    userId = user?.id,
                    identifierUsed = cleanId,
                    success = false,
                    reason = "Kredensial salah",
                    deviceInfo = deviceInfo,
                    loginAt = now
                )
            )
            throw IllegalArgumentException("Username/email atau password salah.")
        }
        if (!user.isActive) {
            authDao.insertLoginHistory(
                LoginHistoryEntity(
                    id = UUID.randomUUID().toString(),
                    userId = user.id,
                    identifierUsed = cleanId,
                    success = false,
                    reason = "Akun dinonaktifkan",
                    deviceInfo = deviceInfo,
                    loginAt = now
                )
            )
            throw IllegalStateException("Akun Anda berstatus nonaktif. Hubungi Owner.")
        }

        sessionManager.resetFailedAttempts()
        sessionManager.saveSession(user.id, rememberMe)
        authDao.insertLoginHistory(
            LoginHistoryEntity(
                id = UUID.randomUUID().toString(),
                userId = user.id,
                identifierUsed = cleanId,
                success = true,
                reason = "Login berhasil",
                deviceInfo = deviceInfo,
                loginAt = now
            )
        )
        logAudit(user.id, user.name, "LOGIN", AppModule.USERS.name, user.id, "Login berhasil ($deviceInfo)")
        buildSessionForUser(user)
    }

    suspend fun logout(session: UserSession?) {
        if (session != null) {
            logAudit(session.userId, session.name, "LOGOUT", AppModule.USERS.name, session.userId, "Logout dari aplikasi")
        }
        sessionManager.clearSession()
    }

    suspend fun changeOwnPassword(
        session: UserSession,
        currentPassword: String,
        newPassword: String
    ): Result<Unit> = runCatching {
        require(newPassword.length >= 6) { "Password baru minimal 6 karakter." }
        val user = authDao.findUserById(session.userId) ?: error("User tidak ditemukan.")
        require(PasswordHasher.verifyPassword(currentPassword, user.passwordAuthReference)) {
            "Password saat ini tidak cocok."
        }
        val updated = user.copy(
            passwordAuthReference = PasswordHasher.hashPassword(newPassword),
            updatedAt = System.currentTimeMillis()
        )
        authDao.updateUser(updated)
        logAudit(session.userId, session.name, "CHANGE_PASSWORD", AppModule.USERS.name, user.id, "Ganti password mandiri")
    }

    suspend fun createStaffUser(
        actor: UserSession,
        name: String,
        username: String,
        email: String,
        password: String,
        roleId: String
    ): Result<UserEntity> = runCatching {
        require(actor.hasPermission(AppModule.USERS, PermissionAction.CREATE)) {
            "Anda tidak memiliki izin menambah pengguna."
        }
        require(name.isNotBlank()) { "Nama wajib diisi." }
        require(username.trim().length >= 3) { "Username minimal 3 karakter." }
        require(email.contains("@")) { "Format email tidak valid." }
        require(password.length >= 6) { "Password minimal 6 karakter." }
        val role = authDao.getRoleById(roleId) ?: error("Role tidak ditemukan.")
        if (role.name == SystemRoleNames.OWNER && !actor.isOwner) {
            error("Hanya Owner yang dapat menetapkan role Owner.")
        }
        val now = System.currentTimeMillis()
        val user = UserEntity(
            id = UUID.randomUUID().toString(),
            name = name.trim(),
            email = email.trim().lowercase(),
            username = username.trim().lowercase(),
            passwordAuthReference = PasswordHasher.hashPassword(password),
            roleId = roleId,
            isActive = true,
            isOwner = false,
            createdAt = now,
            updatedAt = now
        )
        authDao.insertUser(user)
        logAudit(actor.userId, actor.name, "CREATE_USER", AppModule.USERS.name, user.id, "Tambah user ${user.username} (${role.name})")
        user
    }

    suspend fun toggleUserActive(
        actor: UserSession,
        targetUserId: String,
        isActive: Boolean
    ): Result<Unit> = runCatching {
        require(actor.hasPermission(AppModule.USERS, PermissionAction.EDIT)) {
            "Tidak memiliki izin mengubah status user."
        }
        val target = authDao.findUserById(targetUserId) ?: error("User tidak ditemukan.")
        require(!target.isOwner) { "Akun Owner utama tidak dapat dinonaktifkan." }
        authDao.updateUser(target.copy(isActive = isActive, updatedAt = System.currentTimeMillis()))
        logAudit(
            actor.userId,
            actor.name,
            if (isActive) "ACTIVATE_USER" else "DEACTIVATE_USER",
            AppModule.USERS.name,
            target.id,
            "Status ${target.username}: ${if (isActive) "Aktif" else "Nonaktif"}"
        )
    }

    suspend fun resetStaffPassword(
        actor: UserSession,
        targetUserId: String,
        newPassword: String
    ): Result<Unit> = runCatching {
        require(actor.hasPermission(AppModule.USERS, PermissionAction.EDIT)) {
            "Tidak memiliki izin reset password."
        }
        require(newPassword.length >= 6) { "Password baru minimal 6 karakter." }
        val target = authDao.findUserById(targetUserId) ?: error("User tidak ditemukan.")
        if (target.isOwner && !actor.isOwner) {
            error("Password Owner tidak dapat diubah oleh user lain.")
        }
        authDao.updateUser(
            target.copy(
                passwordAuthReference = PasswordHasher.hashPassword(newPassword),
                updatedAt = System.currentTimeMillis()
            )
        )
        logAudit(actor.userId, actor.name, "RESET_PASSWORD", AppModule.USERS.name, target.id, "Reset password untuk ${target.username}")
    }

    suspend fun updateUserRole(
        actor: UserSession,
        targetUserId: String,
        newRoleId: String
    ): Result<Unit> = runCatching {
        require(actor.hasPermission(AppModule.ROLES, PermissionAction.EDIT) || actor.isOwner) {
            "Hanya Owner / pemegang izin Role yang dapat mengubah role user."
        }
        val target = authDao.findUserById(targetUserId) ?: error("User tidak ditemukan.")
        require(!target.isOwner) { "Role Owner utama tidak dapat diubah." }
        val newRole = authDao.getRoleById(newRoleId) ?: error("Role tidak ditemukan.")
        if (newRole.name == SystemRoleNames.OWNER && !actor.isOwner) {
            error("Tidak dapat menaikkan user ke role Owner.")
        }
        authDao.updateUser(target.copy(roleId = newRoleId, updatedAt = System.currentTimeMillis()))
        logAudit(actor.userId, actor.name, "UPDATE_USER_ROLE", AppModule.USERS.name, target.id, "Role ${target.username} -> ${newRole.name}")
    }

    suspend fun createCustomRole(
        actor: UserSession,
        name: String,
        description: String,
        permissionIds: List<String>
    ): Result<RoleEntity> = runCatching {
        require(actor.hasPermission(AppModule.ROLES, PermissionAction.CREATE) || actor.isOwner) {
            "Tidak memiliki izin membuat role kustom."
        }
        val cleanName = name.trim().uppercase().replace(" ", "_")
        require(cleanName.length >= 2) { "Nama role minimal 2 karakter." }
        val role = RoleEntity(
            id = "role_custom_${UUID.randomUUID().toString().take(8)}",
            name = cleanName,
            description = description.trim(),
            isSystemRole = false,
            createdAt = System.currentTimeMillis()
        )
        authDao.insertRole(role)
        authDao.replaceRolePermissions(role.id, permissionIds)
        logAudit(actor.userId, actor.name, "CREATE_ROLE", AppModule.ROLES.name, role.id, "Role kustom $cleanName dibuat")
        role
    }

    suspend fun updateRolePermissions(
        actor: UserSession,
        roleId: String,
        permissionIds: List<String>
    ): Result<Unit> = runCatching {
        require(actor.hasPermission(AppModule.ROLES, PermissionAction.EDIT) || actor.isOwner) {
            "Tidak memiliki izin mengubah permission role."
        }
        val role = authDao.getRoleById(roleId) ?: error("Role tidak ditemukan.")
        require(role.name != SystemRoleNames.OWNER) { "Permission Owner tidak boleh dikurangi." }
        authDao.replaceRolePermissions(roleId, permissionIds)
        logAudit(actor.userId, actor.name, "UPDATE_ROLE_PERMS", AppModule.ROLES.name, roleId, "Update ${permissionIds.size} permission untuk ${role.name}")
    }

    suspend fun logAudit(
        userId: String,
        userName: String,
        action: String,
        module: String,
        entityId: String,
        metadata: String
    ) {
        authDao.insertAuditLog(
            AuditLogEntity(
                id = UUID.randomUUID().toString(),
                userId = userId,
                userName = userName,
                action = action,
                module = module,
                entityId = entityId,
                timestamp = System.currentTimeMillis(),
                metadata = metadata
            )
        )
    }

    private suspend fun buildSessionForUser(user: UserEntity): UserSession {
        val role = authDao.getRoleById(user.roleId) ?: error("Role tidak ditemukan.")
        val keys = authDao.getPermissionKeysForRole(role.id).toSet()
        return UserSession(
            userId = user.id,
            name = user.name,
            username = user.username,
            email = user.email,
            roleId = role.id,
            roleName = role.name,
            isOwner = user.isOwner,
            permissions = keys
        )
    }
}
