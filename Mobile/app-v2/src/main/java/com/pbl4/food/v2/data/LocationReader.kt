package com.pbl4.food.v2.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Đọc vị trí điện thoại 1 lần khi mở Trang 8 (spec 1.8: không dùng GPS chạy nền). Chỉ dùng LocationManager có sẵn của
 * Android, không thêm thư viện Google Play Services. Chưa cấp quyền / tắt định vị / quá [TIMEOUT_MS]: trả null.
 */
object LocationReader {
    private const val TIMEOUT_MS = 8_000L

    /** Vị trí cũ hơn mức này thì xin vị trí mới (quán cách nhau vài trăm mét, vị trí cũ dễ sai thứ tự). */
    private const val FRESH_MS = 2 * 60_000L

    fun hasPermission(context: Context): Boolean =
        listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION).any {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        }

    /** Vị trí gần nhất máy đã biết (có thể cũ), trả ngay không chờ: để xếp "Gần nhất" từ đầu trong lúc chờ [current]. */
    fun lastKnown(context: Context): LatLng? {
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        return lastFix(lm, providers(context, lm))?.toLatLng()
    }

    private fun providers(context: Context, lm: LocationManager): List<String> =
        if (!hasPermission(context)) emptyList()
        else buildList {
            if (Build.VERSION.SDK_INT >= 31) add(LocationManager.FUSED_PROVIDER)
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
        }.filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }

    @SuppressLint("MissingPermission") // providers() rỗng khi chưa có quyền
    private fun lastFix(lm: LocationManager, providers: List<String>): Location? =
        providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull() }.maxByOrNull { it.time }

    @SuppressLint("MissingPermission") // providers() rỗng khi chưa có quyền
    suspend fun current(context: Context): LatLng? {
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val providers = providers(context, lm)
        if (providers.isEmpty()) return null

        val last = lastFix(lm, providers)
        if (last != null && System.currentTimeMillis() - last.time < FRESH_MS) return last.toLatLng()
        // Android 11+: xin 1 vị trí mới; máy cũ hơn dùng vị trí gần nhất đã biết
        if (Build.VERSION.SDK_INT < 30) return last?.toLatLng()
        val fresh = withTimeoutOrNull(TIMEOUT_MS) {
            suspendCancellableCoroutine<Location?> { cont ->
                val cancel = CancellationSignal()
                cont.invokeOnCancellation { cancel.cancel() }
                lm.getCurrentLocation(providers.first(), cancel, context.mainExecutor) { cont.resume(it) }
            }
        }
        return (fresh ?: last)?.toLatLng()
    }

    private fun Location.toLatLng() = LatLng(latitude, longitude)
}
