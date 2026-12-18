package com.example.core.network

import kotlinx.serialization.Serializable
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import java.util.concurrent.TimeUnit

@Serializable
data class SyncBatchRequest(
    val deviceId: String,
    val clientTimestamp: Long,
    val items: List<SyncItemDto>
)

@Serializable
data class SyncItemDto(
    val uuid: String,
    val entityType: String,
    val entityId: String,
    val operation: String,
    val payloadJson: String
)

data class SyncBatchResponse(
    val acceptedUuids: List<String> = emptyList(),
    val conflictUuids: List<String> = emptyList(),
    val message: String = ""
)

interface SyncApiService {
    @POST("api/v1/sync/batch")
    suspend fun pushSyncBatch(
        @Header("Authorization") bearerToken: String,
        @Body payload: Map<String, Any>
    ): Response<SyncBatchResponse>

    companion object {
        fun create(baseUrl: String): SyncApiService {
            val normalizedUrl = if (baseUrl.endsWith("/")) baseUrl else "$baseUrl/"
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            val client = OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .readTimeout(20, TimeUnit.SECONDS)
                .addInterceptor(logging)
                .build()
            return Retrofit.Builder()
                .baseUrl(normalizedUrl)
                .client(client)
                .addConverterFactory(MoshiConverterFactory.create())
                .build()
                .create(SyncApiService::class.java)
        }
    }
}
