package com.kakao.taxi.brief

import android.app.Activity
import android.content.Context
import com.samsung.android.sdk.health.data.HealthDataService
import com.samsung.android.sdk.health.data.permission.AccessType
import com.samsung.android.sdk.health.data.permission.Permission
import com.samsung.android.sdk.health.data.request.DataType
import com.samsung.android.sdk.health.data.request.DataTypes
import com.samsung.android.sdk.health.data.request.LocalDateFilter
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException

private val PERMISSIONS = setOf(
    Permission.of(DataTypes.ENERGY_SCORE, AccessType.READ),
    Permission.of(DataTypes.USER_PROFILE, AccessType.READ),
)

/** Today's Energy Score, or null when it is missing, not permitted or unreadable. */
suspend fun Context.readEnergyScore(): Int? = try {
    val store = HealthDataService.getStore(applicationContext)
    val today = LocalDate.now(BANGKOK)
    val request = DataTypes.ENERGY_SCORE.readDataRequestBuilder
        .setLocalDateFilter(LocalDateFilter.of(today, today.plusDays(1)))
        .build()
    store.readData(request).dataList.lastOrNull()
        ?.getValue(DataType.EnergyScoreType.ENERGY_SCORE)?.roundToInt()
} catch (e: CancellationException) {
    throw e
} catch (e: Exception) {
    android.util.Log.w("EnergyScore", "read failed", e)
    null
}

suspend fun requestEnergyPermission(activity: Activity) {
    try {
        HealthDataService.getStore(activity.applicationContext).requestPermissions(PERMISSIONS, activity)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        android.util.Log.w("EnergyScore", "permission failed", e)
        android.widget.Toast.makeText(activity, "เชื่อมต่อ Samsung Health ไม่ได้: ${e.message}",
            android.widget.Toast.LENGTH_LONG).show()
    }
}

/** Samsung Health nickname. Only the nickname is read; the last one found is kept for offline use. */
suspend fun Context.readNickname(): String? {
    val prefs = getSharedPreferences("profile", Context.MODE_PRIVATE)
    try {
        val store = HealthDataService.getStore(applicationContext)
        val name = store.readData(DataTypes.USER_PROFILE.readDataRequestBuilder.build())
            .dataList.lastOrNull()?.getValue(DataType.UserProfileDataType.NICKNAME)
        if (!name.isNullOrBlank()) prefs.edit().putString("nickname", name.trim()).apply()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        android.util.Log.w("Nickname", "read failed", e)
    }
    return prefs.getString("nickname", null)
}
