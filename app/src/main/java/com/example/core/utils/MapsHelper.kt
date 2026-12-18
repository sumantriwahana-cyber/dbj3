package com.example.core.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import java.net.URLEncoder

object MapsHelper {
    fun openAddressInMaps(context: Context, fullAddress: String): Result<Unit> {
        return try {
            if (fullAddress.isBlank()) {
                return Result.failure(IllegalArgumentException("Alamat pengiriman masih kosong."))
            }
            val encoded = URLEncoder.encode(fullAddress, "UTF-8")
            val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (geoIntent.resolveActivity(context.packageManager) != null) {
                context.startActivity(geoIntent)
            } else {
                val webIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://maps.google.com/?q=$encoded")
                ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
                context.startActivity(webIntent)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
