package com.example.di

import android.content.Context
import com.example.core.database.DapurDatabase
import com.example.core.security.SessionManager
import com.example.data.repository.AuthRepository
import com.example.data.repository.CatalogAndCustomerRepository
import com.example.data.repository.OperationsRepository
import com.example.data.repository.OrderAndPaymentRepository
import com.example.data.repository.SettingsBackupRepository

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: DapurDatabase = DapurDatabase.getInstance(appContext)
    val sessionManager: SessionManager = SessionManager(appContext)

    val authRepository: AuthRepository = AuthRepository(
        db = database,
        authDao = database.authAndSettingsDao(),
        sessionManager = sessionManager
    )

    val catalogAndCustomerRepository: CatalogAndCustomerRepository = CatalogAndCustomerRepository(
        catalogDao = database.catalogAndCustomerDao(),
        opsDao = database.operationsAndSyncDao(),
        authRepo = authRepository
    )

    val orderAndPaymentRepository: OrderAndPaymentRepository = OrderAndPaymentRepository(
        orderDao = database.orderAndPaymentDao(),
        catalogDao = database.catalogAndCustomerDao(),
        authDao = database.authAndSettingsDao(),
        opsDao = database.operationsAndSyncDao(),
        authRepo = authRepository
    )

    val operationsRepository: OperationsRepository = OperationsRepository(
        orderDao = database.orderAndPaymentDao(),
        opsDao = database.operationsAndSyncDao(),
        authRepo = authRepository
    )

    val settingsBackupRepository: SettingsBackupRepository = SettingsBackupRepository(
        context = appContext,
        db = database,
        authRepo = authRepository
    )
}
