package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface OperationsAndSyncDao {
    // Expenses
    @Query("SELECT * FROM expenses ORDER BY expense_date DESC")
    fun observeAllExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses")
    suspend fun getAllExpensesOnce(): List<ExpenseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExpense(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :id")
    suspend fun deleteExpense(id: String)

    // Inventory & BOM
    @Query("SELECT * FROM inventory ORDER BY ingredient_name ASC")
    fun observeAllInventory(): Flow<List<InventoryEntity>>

    @Query("SELECT * FROM inventory")
    suspend fun getAllInventoryOnce(): List<InventoryEntity>

    @Query("SELECT * FROM inventory WHERE id = :id LIMIT 1")
    suspend fun getInventoryById(id: String): InventoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertInventory(item: InventoryEntity)

    @Query("DELETE FROM inventory WHERE id = :id")
    suspend fun deleteInventory(id: String)

    @Query("SELECT * FROM stock_movements ORDER BY created_at DESC LIMIT 300")
    fun observeStockMovements(): Flow<List<StockMovementEntity>>

    @Query("SELECT * FROM stock_movements")
    suspend fun getAllStockMovementsOnce(): List<StockMovementEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertStockMovement(movement: StockMovementEntity)

    @Query("SELECT * FROM product_recipes")
    fun observeAllRecipes(): Flow<List<ProductRecipeEntity>>

    @Query("SELECT * FROM product_recipes WHERE product_id = :productId")
    suspend fun getRecipesForProduct(productId: String): List<ProductRecipeEntity>

    @Query("SELECT * FROM product_recipes")
    suspend fun getAllRecipesOnce(): List<ProductRecipeEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecipe(recipe: ProductRecipeEntity)

    @Query("DELETE FROM product_recipes WHERE id = :id")
    suspend fun deleteRecipe(id: String)

    // Backup History
    @Query("SELECT * FROM backup_history ORDER BY backup_date DESC")
    fun observeBackupHistory(): Flow<List<BackupHistoryEntity>>

    @Query("SELECT * FROM backup_history")
    suspend fun getAllBackupHistoryOnce(): List<BackupHistoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBackupHistory(entry: BackupHistoryEntity)

    // Sync Queue
    @Query("SELECT * FROM sync_queue ORDER BY created_at DESC")
    fun observeSyncQueue(): Flow<List<SyncQueueEntity>>

    @Query("SELECT * FROM sync_queue WHERE status IN ('PENDING', 'FAILED') ORDER BY created_at ASC")
    suspend fun getPendingSyncItems(): List<SyncQueueEntity>

    @Query("SELECT COUNT(*) FROM sync_queue WHERE status IN ('PENDING', 'FAILED')")
    fun observePendingSyncCount(): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSyncQueueItem(item: SyncQueueEntity)

    @Query("UPDATE sync_queue SET status = :status, retry_count = :retryCount, last_error = :lastError, updated_at = :updatedAt WHERE id = :id")
    suspend fun updateSyncItemStatus(
        id: String,
        status: String,
        retryCount: Int,
        lastError: String?,
        updatedAt: Long
    )
}
