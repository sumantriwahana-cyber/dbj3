package com.example.core.network

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.core.database.DapurDatabase
import java.util.concurrent.TimeUnit

class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val db = DapurDatabase.getInstance(applicationContext)
        val settings = db.authAndSettingsDao().getBusinessSettingsOnce() ?: return Result.success()
        if (!settings.cloudSyncEnabled || settings.cloudApiBaseUrl.isBlank()) {
            return Result.success()
        }
        val opsDao = db.operationsAndSyncDao()
        val pending = opsDao.getPendingSyncItems()
        if (pending.isEmpty()) return Result.success()

        return try {
            val api = SyncApiService.create(settings.cloudApiBaseUrl)
            val payload = mapOf(
                "clientTimestamp" to System.currentTimeMillis(),
                "items" to pending.map {
                    mapOf(
                        "uuid" to it.id,
                        "entityType" to it.entityType,
                        "entityId" to it.entityId,
                        "operation" to it.operation,
                        "payloadJson" to it.payloadJson
                    )
                }
            )
            val token = if (settings.cloudApiKeyRef.isNotBlank()) "Bearer ${settings.cloudApiKeyRef}" else ""
            val response = api.pushSyncBatch(token, payload)
            val now = System.currentTimeMillis()
            if (response.isSuccessful) {
                val body = response.body()
                pending.forEach { item ->
                    val newStatus = when {
                        body?.conflictUuids?.contains(item.id) == true -> "CONFLICT"
                        else -> "SYNCED"
                    }
                    opsDao.updateSyncItemStatus(item.id, newStatus, item.retryCount, null, now)
                }
                Result.success()
            } else {
                pending.forEach { item ->
                    opsDao.updateSyncItemStatus(
                        item.id,
                        "FAILED",
                        item.retryCount + 1,
                        "HTTP ${response.code()}",
                        now
                    )
                }
                Result.retry()
            }
        } catch (e: Exception) {
            val now = System.currentTimeMillis()
            pending.forEach { item ->
                opsDao.updateSyncItemStatus(
                    item.id,
                    "FAILED",
                    item.retryCount + 1,
                    e.message ?: "Network error",
                    now
                )
            }
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "dbj_background_cloud_sync"

        fun schedulePeriodicSync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES)
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
