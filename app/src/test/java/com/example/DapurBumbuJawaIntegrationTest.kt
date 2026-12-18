package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.AppModule
import com.example.core.common.OrderStatus
import com.example.core.common.OrderType
import com.example.core.common.PaymentMethod
import com.example.core.common.PaymentStatus
import com.example.core.common.PaymentType
import com.example.core.common.PermissionAction
import com.example.core.common.ReportBasis
import com.example.core.common.ReportPeriod
import com.example.core.common.SystemRoleNames
import com.example.core.database.DapurDatabase
import com.example.core.database.ExpenseEntity
import com.example.core.common.ExpenseCategory
import com.example.core.security.PasswordHasher
import com.example.core.security.SessionManager
import com.example.data.repository.AuthRepository
import com.example.data.repository.CatalogAndCustomerRepository
import com.example.data.repository.DeliveryFormInput
import com.example.data.repository.OperationsRepository
import com.example.data.repository.OrderAndPaymentRepository
import com.example.data.repository.OrderItemInput
import com.example.data.repository.ReportCalculator
import com.example.data.repository.SettingsBackupRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DapurBumbuJawaIntegrationTest {

    private fun createInMemoryContext(): Pair<Context, DapurDatabase> {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, DapurDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        return context to db
    }

    @Test
    fun `password hasher produces salted pbkdf2 hash and verifies safely`() {
        val hash1 = PasswordHasher.hashPassword("RahasiaDBJ2026")
        val hash2 = PasswordHasher.hashPassword("RahasiaDBJ2026")
        assertTrue(hash1 != hash2) // Distinct salts
        assertTrue(PasswordHasher.verifyPassword("RahasiaDBJ2026", hash1))
        assertFalse(PasswordHasher.verifyPassword("SalahPassword", hash1))
    }

    @Test
    fun `full auth, rbac, order, payment ledger, report, and backup restore flow`() = runTest {
        val (context, db) = createInMemoryContext()
        try {
            DapurDatabase.seedInitialStructure(db)
            val sessionManager = SessionManager(context)
            val authRepo = AuthRepository(db, db.authAndSettingsDao(), sessionManager)
            val catalogRepo = CatalogAndCustomerRepository(db.catalogAndCustomerDao(), db.operationsAndSyncDao(), authRepo)
            val orderRepo = OrderAndPaymentRepository(
                db.orderAndPaymentDao(),
                db.catalogAndCustomerDao(),
                db.authAndSettingsDao(),
                db.operationsAndSyncDao(),
                authRepo
            )
            val opsRepo = OperationsRepository(db.orderAndPaymentDao(), db.operationsAndSyncDao(), authRepo)
            val backupRepo = SettingsBackupRepository(context, db, authRepo)

            // 1. Owner Bootstrap
            val ownerSession = authRepo.bootstrapOwner("Pak Sumantri", "ownerdbj", "owner@dbj.id", "Secret123").getOrThrow()
            assertTrue(ownerSession.isOwner)
            assertTrue(ownerSession.hasPermission(AppModule.PROFIT, PermissionAction.VIEW))

            // Second owner bootstrap must fail
            val secondBootstrap = authRepo.bootstrapOwner("Hacker", "hack", "h@dbj.id", "123456")
            assertTrue(secondBootstrap.isFailure)

            // 2. Create Kasir & test RBAC isolation
            val kasirRole = db.authAndSettingsDao().getRoleByName(SystemRoleNames.KASIR)!!
            val kasirUser = authRepo.createStaffUser(ownerSession, "Kasir Satu", "kasir1", "kasir1@dbj.id", "Kasir123", kasirRole.id).getOrThrow()

            val kasirSession = authRepo.login("kasir1", "Kasir123", rememberMe = false).getOrThrow()
            assertFalse(kasirSession.hasPermission(AppModule.PROFIT, PermissionAction.VIEW))
            assertFalse(kasirSession.hasPermission(AppModule.USERS, PermissionAction.CREATE))
            assertTrue(kasirSession.hasPermission(AppModule.ORDERS, PermissionAction.CREATE))

            // Deactivated user cannot login
            authRepo.toggleUserActive(ownerSession, kasirUser.id, false).getOrThrow()
            assertTrue(authRepo.login("kasir1", "Kasir123", false).isFailure)

            // 3. Create Menu & Customer
            val product = catalogRepo.saveProduct(
                actor = ownerSession,
                existingId = null,
                sku = "AYB-01",
                name = "Ayam Bakar Bumbu Jawa",
                categoryId = "cat_2",
                description = "Ayam bakar bumbu khas",
                imageUrl = null,
                sellingPrice = 35_000.0,
                costPrice = 18_000.0,
                unit = "Porsi",
                isActive = true,
                isAvailable = true,
                isSeasonal = false,
                isPackage = false,
                isCustom = false,
                estimatedPrepMinutes = 30,
                stockTrackingEnabled = false,
                stockQty = 0.0,
                notes = ""
            ).getOrThrow()

            val customer = catalogRepo.saveCustomer(
                actor = ownerSession,
                existingId = null,
                name = "Ibu Ani",
                whatsapp = "081234567890",
                address = "Jl. Kalimantan 10",
                subdistrict = "Yosowilangun",
                district = "Manyar",
                city = "Gresik",
                postalCode = "61151",
                landmark = "Dekat masjid",
                notes = ""
            ).getOrThrow()
            assertEquals("6281234567890", customer.whatsapp)

            // Duplicate WA check
            assertTrue(
                catalogRepo.saveCustomer(ownerSession, null, "Duplikat", "081234567890", "", "", "", "Gresik", "", "", "").isFailure
            )

            // 4. Create Order with DP & Partial/Full Payments
            val created = orderRepo.createOrder(
                actor = ownerSession,
                customer = customer,
                orderType = OrderType.DELIVERY,
                scheduledDate = "2026-12-18",
                scheduledTime = "12:00",
                items = listOf(OrderItemInput(product, 10, "Sambal dipisah")),
                discount = 20_000.0,
                deliveryFee = 15_000.0,
                applyTax = false,
                customerNotes = "Antar tepat waktu",
                kitchenNotes = "Jangan terlalu gosong",
                deliveryInput = DeliveryFormInput("Ibu Ani", "081234567890", "Jl. Kalimantan 10"),
                pickupInput = null,
                initialPaymentAmount = 100_000.0,
                initialPaymentMethod = PaymentMethod.TRANSFER_BANK,
                initialPaymentType = PaymentType.DP,
                initialStatus = OrderStatus.DIKONFIRMASI,
                isUrgent = false
            ).getOrThrow()

            // Subtotal = 350_000 - 20_000 + 15_000 = 345_000
            assertEquals(350_000.0, created.order.subtotal, 0.01)
            assertEquals(345_000.0, created.order.total, 0.01)
            assertEquals(100_000.0, created.order.paidAmount, 0.01)
            assertEquals(245_000.0, created.order.remainingAmount, 0.01)
            assertEquals(PaymentStatus.DP.name, created.order.paymentStatus)

            // Record remaining payment
            orderRepo.recordPayment(
                ownerSession, created.order.id, 245_000.0,
                PaymentMethod.QRIS, PaymentType.PELUNASAN, "QR-991", "Pelunasan"
            ).getOrThrow()
            val afterPay = db.orderAndPaymentDao().getOrderWithDetailsOnce(created.order.id)!!
            assertEquals(PaymentStatus.LUNAS.name, afterPay.order.paymentStatus)
            assertEquals(0.0, afterPay.order.remainingAmount, 0.01)

            // 5. Record Expense & Verify Profit Calculation
            opsRepo.saveExpense(ownerSession, null, ExpenseCategory.GAS, "Tabung Gas 12kg", 25_000.0, PaymentMethod.TUNAI, "").getOrThrow()
            val allOrders = db.orderAndPaymentDao().observeAllOrdersWithDetails().first()
            val allPayments = db.orderAndPaymentDao().getAllPaymentsOnce()
            val allExpenses = db.operationsAndSyncDao().getAllExpensesOnce()
            val (s, e) = ReportCalculator.computeDateRange(ReportPeriod.BULANAN)
            val report = ReportCalculator.calculate(allOrders, allPayments, allExpenses, s, e, ReportBasis.DIKONFIRMASI)

            assertEquals(350_000.0, report.omzetBruto, 0.01)
            assertEquals(345_000.0, report.netRevenue, 0.01)
            assertEquals(345_000.0, report.cashIn, 0.01)
            assertEquals(180_000.0, report.hppCost, 0.01)
            assertEquals(165_000.0, report.grossProfit, 0.01)
            assertEquals(25_000.0, report.operatingExpense, 0.01)
            assertEquals(140_000.0, report.netProfit, 0.01)

            // 6. Backup & Restore Integrity
            val (backupFile, _) = backupRepo.createFullBackup(ownerSession, "MANUAL").getOrThrow()
            val rawJson = backupFile.readText()
            assertTrue(backupRepo.validateBackupJson(rawJson).isSuccess)
            val restoredCount = backupRepo.restoreFromBackupJson(ownerSession, rawJson).getOrThrow()
            assertTrue(restoredCount >= 4)
            assertNotNull(db.orderAndPaymentDao().getOrderById(created.order.id))
        } finally {
            db.close()
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainActivityLaunchTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `first install launches owner bootstrap screen cleanly`() {
        composeRule.waitUntil(timeoutMillis = 5000) {
            composeRule.onAllNodesWithText("Aktivasi Akun Owner Utama").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithText("Aktivasi Akun Owner Utama").assertIsDisplayed()
        composeRule.onNodeWithTag("bootstrap_name_input").performTextInput("Owner Uji")
        composeRule.onNodeWithTag("bootstrap_username_input").performTextInput("owneruji")
        composeRule.onNodeWithTag("bootstrap_email_input").performTextInput("owner@dbj.id")
        composeRule.onNodeWithTag("bootstrap_password_input").performTextInput("Password123")
        composeRule.onNodeWithTag("bootstrap_confirm_input").performTextInput("Password123")
        composeRule.onNodeWithTag("bootstrap_submit_button").performClick()
        composeRule.waitForIdle()
    }
}
