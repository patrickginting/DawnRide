package com.example.domain

import com.example.data.local.entity.RiderEntity
import com.example.data.repository.OpenMapRepository
import com.example.data.repository.RiderDefaults
import com.example.data.repository.RiderRepository
import java.util.concurrent.TimeUnit

data class ProSubscriptionProduct(
    val productId: String = "dawnride_pro_subscription",
    val displayPrice: String = "[Harga PRO]",
    val displayDuration: String = "[Durasi]",
    val discountLabel: String = "[DISKON_PRO]",
    val durationDays: Int = 30,
    val isLiveBillingAvailable: Boolean = false,
)

sealed interface BillingPurchaseResult {
    data object Success : BillingPurchaseResult
    data class Error(val message: String) : BillingPurchaseResult
    data object NotConfigured : BillingPurchaseResult
}

/**
 * Billing abstraction for PRO subscriptions and seller route promotions.
 */
interface BillingRepository {
    fun getProProduct(): ProSubscriptionProduct
    fun getPromotionPackages(): List<PromotionPackageOption>

    suspend fun purchaseProSubscription(
        riderId: String = RiderDefaults.LOCAL_RIDER_ID,
    ): BillingPurchaseResult

    suspend fun purchaseRoutePromotion(
        openMapId: Long,
        packageOption: PromotionPackageOption,
        rider: RiderEntity,
    ): BillingPurchaseResult
}

/**
 * Local development billing implementation that activates PRO entitlements
 * and persists RoutePromotionEntity records locally in Room.
 */
class LocalMockBillingRepository(
    private val riderRepository: RiderRepository,
    private val openMapRepository: OpenMapRepository,
) : BillingRepository {

    override fun getProProduct(): ProSubscriptionProduct = ProSubscriptionProduct()

    override fun getPromotionPackages(): List<PromotionPackageOption> =
        PromotionPricingCalculator.defaultPackages

    override suspend fun purchaseProSubscription(riderId: String): BillingPurchaseResult {
        val now = System.currentTimeMillis()
        val expiresAt = now + TimeUnit.DAYS.toMillis(getProProduct().durationDays.toLong())
        riderRepository.activateProSubscription(
            startsAtMillis = now,
            expiresAtMillis = expiresAt,
            riderId = riderId,
        )
        return BillingPurchaseResult.Success
    }

    override suspend fun purchaseRoutePromotion(
        openMapId: Long,
        packageOption: PromotionPackageOption,
        rider: RiderEntity,
    ): BillingPurchaseResult {
        val now = System.currentTimeMillis()
        val entitlement = PlanEntitlementResolver.resolve(rider = rider, nowMillis = now)
        val quote = PromotionPricingCalculator.calculateQuote(
            normalFee = packageOption.normalFeeAmount ?: 0L,
            discountPercent = entitlement.promotionDiscountPercent,
            isProActive = entitlement.isProActive,
            isLivePriceConfigured = packageOption.normalFeeAmount != null,
        )
        openMapRepository.promoteOpenMap(
            openMapId = openMapId,
            sellerRiderId = rider.id,
            durationDays = packageOption.durationDays,
            quote = quote,
            startsAtMillis = now,
        )
        return BillingPurchaseResult.Success
    }
}

/**
 * Production Google Play Billing stub until Play Console SKUs and backend verification are active.
 */
class PlayBillingStubRepository : BillingRepository {
    override fun getProProduct(): ProSubscriptionProduct = ProSubscriptionProduct()

    override fun getPromotionPackages(): List<PromotionPackageOption> =
        PromotionPricingCalculator.defaultPackages

    override suspend fun purchaseProSubscription(riderId: String): BillingPurchaseResult =
        BillingPurchaseResult.NotConfigured

    override suspend fun purchaseRoutePromotion(
        openMapId: Long,
        packageOption: PromotionPackageOption,
        rider: RiderEntity,
    ): BillingPurchaseResult = BillingPurchaseResult.NotConfigured
}
