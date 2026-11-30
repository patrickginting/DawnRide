package com.example.domain

data class PromotionPackageOption(
    val id: String,
    val durationLabel: String,
    val durationDays: Int,
    val normalFeeAmount: Long?,
    val feePlaceholder: String = "[Biaya Promosi]",
)

data class PromotionQuote(
    val normalFee: Long,
    val discountAmount: Long,
    val finalFee: Long,
    val discountPercent: Int,
    val isProDiscountApplied: Boolean,
    val isLivePriceConfigured: Boolean,
)

/**
 * Deterministic promotion fee & PRO discount calculator for PromoteRouteScreen.
 */
object PromotionPricingCalculator {
    val defaultPackages: List<PromotionPackageOption> = listOf(
        PromotionPackageOption(
            id = "promo_pkg_1",
            durationLabel = "[Durasi 1]",
            durationDays = 3,
            normalFeeAmount = null,
            feePlaceholder = "[Biaya Promosi]",
        ),
        PromotionPackageOption(
            id = "promo_pkg_2",
            durationLabel = "[Durasi 2]",
            durationDays = 7,
            normalFeeAmount = null,
            feePlaceholder = "[Biaya Promosi]",
        ),
    )

    fun calculateQuote(
        normalFee: Long,
        discountPercent: Int,
        isProActive: Boolean,
        isLivePriceConfigured: Boolean = normalFee > 0L,
    ): PromotionQuote {
        val sanitizedFee = normalFee.coerceAtLeast(0L)
        val sanitizedPercent = if (isProActive) discountPercent.coerceIn(0, 100) else 0
        val discountAmount = if (isProActive && sanitizedPercent > 0 && sanitizedFee > 0L) {
            (sanitizedFee * sanitizedPercent) / 100L
        } else {
            0L
        }
        val finalFee = (sanitizedFee - discountAmount).coerceAtLeast(0L)
        return PromotionQuote(
            normalFee = sanitizedFee,
            discountAmount = discountAmount,
            finalFee = finalFee,
            discountPercent = sanitizedPercent,
            isProDiscountApplied = isProActive && sanitizedPercent > 0,
            isLivePriceConfigured = isLivePriceConfigured,
        )
    }
}
