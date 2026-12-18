package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface AuthAndSettingsDao {
    @Query("SELECT COUNT(*) FROM users WHERE is_owner = 1")
    suspend fun countOwners(): Int

    @Query("SELECT COUNT(*) FROM users WHERE is_owner = 1")
    fun observeOwnerCount(): Flow<Int>

    @Query("SELECT * FROM users WHERE (LOWER(username) = LOWER(:identifier) OR LOWER(email) = LOWER(:identifier)) LIMIT 1")
    suspend fun findUserByIdentifier(identifier: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :userId LIMIT 1")
    suspend fun findUserById(userId: String): UserEntity?

    @Query("SELECT * FROM users ORDER BY is_owner DESC, name ASC")
    fun observeAllUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users")
    suspend fun getAllUsersOnce(): List<UserEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUser(user: UserEntity)

    @Update
    suspend fun updateUser(user: UserEntity)

    @Query("SELECT * FROM roles ORDER BY is_system_role DESC, name ASC")
    fun observeAllRoles(): Flow<List<RoleEntity>>

    @Query("SELECT * FROM roles")
    suspend fun getAllRolesOnce(): List<RoleEntity>

    @Query("SELECT * FROM roles WHERE id = :roleId LIMIT 1")
    suspend fun getRoleById(roleId: String): RoleEntity?

    @Query("SELECT * FROM roles WHERE name = :name LIMIT 1")
    suspend fun getRoleByName(name: String): RoleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRole(role: RoleEntity)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRoles(roles: List<RoleEntity>)

    @Query("DELETE FROM roles WHERE id = :roleId AND is_system_role = 0")
    suspend fun deleteCustomRole(roleId: String)

    @Query("SELECT * FROM permissions ORDER BY module ASC, action ASC")
    fun observeAllPermissions(): Flow<List<PermissionEntity>>

    @Query("SELECT * FROM permissions")
    suspend fun getAllPermissionsOnce(): List<PermissionEntity>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPermissions(permissions: List<PermissionEntity>)

    @Query("SELECT * FROM role_permissions")
    fun observeAllRolePermissions(): Flow<List<RolePermissionEntity>>

    @Query("SELECT * FROM role_permissions")
    suspend fun getAllRolePermissionsOnce(): List<RolePermissionEntity>

    @Query(
        """
        SELECT p.module || ':' || p.action
        FROM permissions p
        INNER JOIN role_permissions rp ON p.id = rp.permission_id
        WHERE rp.role_id = :roleId
        """
    )
    suspend fun getPermissionKeysForRole(roleId: String): List<String>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertRolePermissions(items: List<RolePermissionEntity>)

    @Query("DELETE FROM role_permissions WHERE role_id = :roleId")
    suspend fun clearPermissionsForRole(roleId: String)

    @Transaction
    suspend fun replaceRolePermissions(roleId: String, permissionIds: List<String>) {
        clearPermissionsForRole(roleId)
        insertRolePermissions(permissionIds.map { RolePermissionEntity(roleId, it) })
    }

    @Insert
    suspend fun insertLoginHistory(entry: LoginHistoryEntity)

    @Query("SELECT * FROM login_history ORDER BY login_at DESC LIMIT 200")
    fun observeLoginHistory(): Flow<List<LoginHistoryEntity>>

    @Query("SELECT * FROM login_history")
    suspend fun getAllLoginHistoryOnce(): List<LoginHistoryEntity>

    @Query("SELECT * FROM business_settings WHERE id = 'default' LIMIT 1")
    fun observeBusinessSettings(): Flow<BusinessSettingsEntity?>

    @Query("SELECT * FROM business_settings WHERE id = 'default' LIMIT 1")
    suspend fun getBusinessSettingsOnce(): BusinessSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBusinessSettings(settings: BusinessSettingsEntity)

    @Insert
    suspend fun insertAuditLog(log: AuditLogEntity)

    @Query("SELECT * FROM audit_logs ORDER BY timestamp DESC LIMIT 500")
    fun observeAuditLogs(): Flow<List<AuditLogEntity>>

    @Query("SELECT * FROM audit_logs")
    suspend fun getAllAuditLogsOnce(): List<AuditLogEntity>
}
