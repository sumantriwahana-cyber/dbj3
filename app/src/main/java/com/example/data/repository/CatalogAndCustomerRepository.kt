package com.example.data.repository

import com.example.core.common.AppModule
import com.example.core.common.CustomerTier
import com.example.core.common.Formatters
import com.example.core.common.OrderStatus
import com.example.core.common.PermissionAction
import com.example.core.common.UserSession
import com.example.core.database.CatalogAndCustomerDao
import com.example.core.database.CustomerEntity
import com.example.core.database.MenuCategoryEntity
import com.example.core.database.OperationsAndSyncDao
import com.example.core.database.OrderEntity
import com.example.core.database.ProductEntity
import com.example.core.database.ProductRecipeEntity
import com.example.core.database.SyncQueueEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

data class CustomerWithStats(
    val customer: CustomerEntity,
    val totalOrders: Int,
    val totalSpent: Double,
    val lastOrderDate: Long?,
    val tier: CustomerTier
)

class CatalogAndCustomerRepository(
    private val catalogDao: CatalogAndCustomerDao,
    private val opsDao: OperationsAndSyncDao,
    private val authRepo: AuthRepository
) {
    private val json = Json { ignoreUnknownKeys = true }

    fun observeCategories(): Flow<List<MenuCategoryEntity>> = catalogDao.observeAllCategories()
    fun observeProducts(): Flow<List<ProductEntity>> = catalogDao.observeAllProducts()
    fun observeActiveProducts(): Flow<List<ProductEntity>> = catalogDao.observeActiveProducts()
    fun observeCustomers(): Flow<List<CustomerEntity>> = catalogDao.observeAllCustomers()
    fun observeRecipes(): Flow<List<ProductRecipeEntity>> = opsDao.observeAllRecipes()

    suspend fun saveCategory(
        actor: UserSession,
        id: String?,
        name: String,
        description: String,
        isActive: Boolean
    ): Result<MenuCategoryEntity> = runCatching {
        val action = if (id == null) PermissionAction.CREATE else PermissionAction.EDIT
        require(actor.hasPermission(AppModule.MENU, action)) { "Tidak memiliki izin mengelola kategori." }
        require(name.isNotBlank()) { "Nama kategori wajib diisi." }
        val category = MenuCategoryEntity(
            id = id ?: "cat_${UUID.randomUUID().toString().take(8)}",
            name = name.trim(),
            description = description.trim(),
            isActive = isActive
        )
        catalogDao.upsertCategory(category)
        authRepo.logAudit(actor.userId, actor.name, "SAVE_CATEGORY", AppModule.MENU.name, category.id, category.name)
        category
    }

    suspend fun saveProduct(
        actor: UserSession,
        existingId: String?,
        sku: String,
        name: String,
        categoryId: String,
        description: String,
        imageUrl: String?,
        sellingPrice: Double,
        costPrice: Double,
        unit: String,
        isActive: Boolean,
        isAvailable: Boolean,
        isSeasonal: Boolean,
        isPackage: Boolean,
        isCustom: Boolean,
        estimatedPrepMinutes: Int,
        stockTrackingEnabled: Boolean,
        stockQty: Double,
        notes: String
    ): Result<ProductEntity> = runCatching {
        val action = if (existingId == null) PermissionAction.CREATE else PermissionAction.EDIT
        require(actor.hasPermission(AppModule.MENU, action)) { "Tidak memiliki izin mengelola menu." }
        require(name.isNotBlank()) { "Nama menu wajib diisi." }
        require(sellingPrice >= 0.0) { "Harga jual tidak valid." }

        val now = System.currentTimeMillis()
        val prev = existingId?.let { catalogDao.getProductById(it) }
        val entity = ProductEntity(
            id = existingId ?: UUID.randomUUID().toString(),
            sku = sku.trim().ifBlank { "MENU-${now % 100000}" },
            name = name.trim(),
            categoryId = categoryId,
            description = description.trim(),
            imageUrl = imageUrl,
            sellingPrice = sellingPrice,
            costPrice = costPrice,
            unit = unit.trim().ifBlank { "Porsi" },
            isActive = isActive,
            isAvailable = isAvailable,
            isSeasonal = isSeasonal,
            isPackage = isPackage,
            isCustom = isCustom,
            estimatedPrepMinutes = estimatedPrepMinutes.coerceAtLeast(1),
            stockTrackingEnabled = stockTrackingEnabled,
            stockQty = stockQty,
            notes = notes.trim(),
            createdAt = prev?.createdAt ?: now,
            updatedAt = now
        )
        catalogDao.upsertProduct(entity)
        enqueueSync("PRODUCT", entity.id, "UPSERT", json.encodeToString(entity))
        authRepo.logAudit(
            actor.userId,
            actor.name,
            if (existingId == null) "CREATE_PRODUCT" else "UPDATE_PRODUCT",
            AppModule.MENU.name,
            entity.id,
            "${entity.name} (${Formatters.formatRupiah(entity.sellingPrice)})"
        )
        entity
    }

    suspend fun duplicateProduct(actor: UserSession, source: ProductEntity): Result<ProductEntity> {
        return saveProduct(
            actor = actor,
            existingId = null,
            sku = "${source.sku}-COPY",
            name = "${source.name} (Salinan)",
            categoryId = source.categoryId,
            description = source.description,
            imageUrl = source.imageUrl,
            sellingPrice = source.sellingPrice,
            costPrice = source.costPrice,
            unit = source.unit,
            isActive = source.isActive,
            isAvailable = source.isAvailable,
            isSeasonal = source.isSeasonal,
            isPackage = source.isPackage,
            isCustom = source.isCustom,
            estimatedPrepMinutes = source.estimatedPrepMinutes,
            stockTrackingEnabled = source.stockTrackingEnabled,
            stockQty = source.stockQty,
            notes = source.notes
        )
    }

    suspend fun deleteProduct(actor: UserSession, productId: String): Result<Unit> = runCatching {
        require(actor.hasPermission(AppModule.MENU, PermissionAction.DELETE)) {
            "Tidak memiliki izin menghapus menu."
        }
        catalogDao.deleteProductById(productId)
        authRepo.logAudit(actor.userId, actor.name, "DELETE_PRODUCT", AppModule.MENU.name, productId, "Hapus menu")
    }

    suspend fun saveRecipeItem(
        actor: UserSession,
        productId: String,
        inventoryId: String,
        quantityPerUnit: Double
    ): Result<Unit> = runCatching {
        require(actor.hasPermission(AppModule.MENU, PermissionAction.EDIT)) {
            "Tidak memiliki izin mengatur resep menu."
        }
        require(quantityPerUnit > 0) { "Takaran resep harus > 0." }
        opsDao.upsertRecipe(
            ProductRecipeEntity(
                id = "${productId}_$inventoryId",
                productId = productId,
                inventoryId = inventoryId,
                quantityPerUnit = quantityPerUnit
            )
        )
    }

    suspend fun deleteRecipeItem(actor: UserSession, recipeId: String): Result<Unit> = runCatching {
        require(actor.hasPermission(AppModule.MENU, PermissionAction.EDIT)) {
            "Tidak memiliki izin menghapus resep."
        }
        opsDao.deleteRecipe(recipeId)
    }

    suspend fun saveCustomer(
        actor: UserSession,
        existingId: String?,
        name: String,
        whatsapp: String,
        address: String,
        subdistrict: String,
        district: String,
        city: String,
        postalCode: String,
        landmark: String,
        notes: String,
        isActive: Boolean = true
    ): Result<CustomerEntity> = runCatching {
        val action = if (existingId == null) PermissionAction.CREATE else PermissionAction.EDIT
        require(actor.hasPermission(AppModule.CUSTOMERS, action)) {
            "Tidak memiliki izin mengelola pelanggan."
        }
        require(name.isNotBlank()) { "Nama pelanggan wajib diisi." }
        val normalizedWa = Formatters.normalizeWhatsAppNumber(whatsapp)
        require(normalizedWa.length >= 9) { "Nomor WhatsApp minimal 9 digit." }

        if (existingId == null) {
            val dup = catalogDao.findCustomerByWhatsApp(normalizedWa)
                ?: catalogDao.findCustomerByWhatsApp(whatsapp.trim())
            require(dup == null) {
                "Pelanggan dengan nomor WhatsApp ini sudah terdaftar (${dup?.name})."
            }
        }

        val now = System.currentTimeMillis()
        val prev = existingId?.let { catalogDao.getCustomerById(it) }
        val customer = CustomerEntity(
            id = existingId ?: UUID.randomUUID().toString(),
            name = name.trim(),
            whatsapp = normalizedWa,
            address = address.trim(),
            subdistrict = subdistrict.trim(),
            district = district.trim(),
            city = city.trim().ifBlank { "Gresik" },
            postalCode = postalCode.trim(),
            landmark = landmark.trim(),
            notes = notes.trim(),
            isActive = isActive,
            createdAt = prev?.createdAt ?: now,
            updatedAt = now
        )
        catalogDao.upsertCustomer(customer)
        enqueueSync("CUSTOMER", customer.id, "UPSERT", json.encodeToString(customer))
        authRepo.logAudit(
            actor.userId,
            actor.name,
            if (existingId == null) "CREATE_CUSTOMER" else "UPDATE_CUSTOMER",
            AppModule.CUSTOMERS.name,
            customer.id,
            "${customer.name} (${customer.whatsapp})"
        )
        customer
    }

    fun computeCustomerStats(
        customers: List<CustomerEntity>,
        orders: List<OrderEntity>
    ): List<CustomerWithStats> {
        val validOrders = orders.filter {
            it.orderStatus != OrderStatus.DIBATALKAN.name && it.orderStatus != OrderStatus.REFUND.name
        }.groupBy { it.customerId }

        return customers.map { customer ->
            val custOrders = validOrders[customer.id].orEmpty()
            val totalSpent = custOrders.sumOf { it.total }
            val lastOrder = custOrders.maxOfOrNull { it.orderDate }
            val tier = when {
                custOrders.size >= 5 || totalSpent >= 1_500_000.0 -> CustomerTier.LOYAL
                custOrders.size >= 2 -> CustomerTier.AKTIF
                else -> CustomerTier.BARU
            }
            CustomerWithStats(
                customer = customer,
                totalOrders = custOrders.size,
                totalSpent = totalSpent,
                lastOrderDate = lastOrder,
                tier = tier
            )
        }
    }

    private suspend fun enqueueSync(entityType: String, entityId: String, operation: String, payload: String) {
        val now = System.currentTimeMillis()
        opsDao.upsertSyncQueueItem(
            SyncQueueEntity(
                id = UUID.randomUUID().toString(),
                entityType = entityType,
                entityId = entityId,
                operation = operation,
                payloadJson = payload,
                status = "PENDING",
                retryCount = 0,
                createdAt = now,
                updatedAt = now
            )
        )
    }
}
