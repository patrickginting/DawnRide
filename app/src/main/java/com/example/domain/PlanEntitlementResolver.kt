package com.example.domain

import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.RiderEntity

data class PlanEntitlement(
    val effectivePlan: PlanTier,
    val isProActive: Boolean,
    val isDowngradedFromPro: Boolean,
    val maxVehicles: Int,
    val maxSavedRides: Int,
    val canUseOfflineMaps: Boolean,
    val canUseCloudBackup: Boolean,
    val historyWindowDays: Long?,
    val promotionDiscountPercent: Int,
)

/**
 * Resolves active entitlements and downgrade rules for FREE and PRO plans.
 */
object PlanEntitlementResolver {
    const val FREE_MAX_VEHICLES = 1
    const val FREE_MAX_SAVED_RIDES = 20
    const val FREE_HISTORY_WINDOW_DAYS = 30L
    const val DEFAULT_PRO_DISCOUNT_PERCENT = 20

    fun resolve(
        rider: RiderEntity,
        nowMillis: Long = System.currentTimeMillis(),
        proDiscountPercent: Int = DEFAULT_PRO_DISCOUNT_PERCENT,
    ): PlanEntitlement {
        val hasProTier = rider.plan == PlanTier.PRO
        val notExpired = rider.planExpiresAtMillis == null || rider.planExpiresAtMillis > nowMillis
        val isProActive = hasProTier && notExpired
        val isDowngradedFromPro = !isProActive && (hasProTier || rider.subscriptionStartedAtMillis != null)

        return if (isProActive) {
            PlanEntitlement(
                effectivePlan = PlanTier.PRO,
                isProActive = true,
                isDowngradedFromPro = false,
                maxVehicles = Int.MAX_VALUE,
                maxSavedRides = Int.MAX_VALUE,
                canUseOfflineMaps = true,
                canUseCloudBackup = true,
                historyWindowDays = null,
                promotionDiscountPercent = proDiscountPercent.coerceIn(0, 100),
            )
        } else {
            PlanEntitlement(
                effectivePlan = PlanTier.FREE,
                isProActive = false,
                isDowngradedFromPro = isDowngradedFromPro,
                maxVehicles = FREE_MAX_VEHICLES,
                maxSavedRides = FREE_MAX_SAVED_RIDES,
                canUseOfflineMaps = false,
                canUseCloudBackup = false,
                historyWindowDays = FREE_HISTORY_WINDOW_DAYS,
                promotionDiscountPercent = 0,
            )
        }
    }

    fun canSaveNewRide(
        entitlement: PlanEntitlement,
        savedRideCount: Int,
    ): Boolean {
        if (entitlement.isProActive) return true
        return savedRideCount < entitlement.maxSavedRides
    }

    fun isVehicleReadOnly(
        entitlement: PlanEntitlement,
        vehicleIndexInCreationOrder: Int,
    ): Boolean {
        if (entitlement.isProActive) return false
        return vehicleIndexInCreationOrder >= entitlement.maxVehicles
    }
}
