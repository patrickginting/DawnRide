package com.example.ui.screens.promote

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.DawnRideApplication
import com.example.R
import com.example.domain.PromotionPackageOption
import com.example.domain.PromotionPricingCalculator
import com.example.ui.components.DawnRideBadge
import com.example.ui.components.DawnRideCard
import com.example.ui.components.DawnRideEmptyState
import com.example.ui.components.DawnRideErrorState
import com.example.ui.components.DawnRideLoadingSkeleton
import com.example.ui.components.DawnRideMicroEyebrow
import com.example.ui.components.DawnRidePrimaryButton
import com.example.ui.components.DawnRideSecondaryButton
import com.example.ui.components.ivoryFocusRing
import com.example.ui.theme.AccentCrimson
import com.example.ui.theme.BackgroundObsidian
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.NestedCardShape
import com.example.ui.theme.PrimaryActionButtonShape
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.withTabularFigures

@Composable
fun PromoteRouteScreen(
    onBack: () -> Unit,
    onStartPublishMap: () -> Unit,
    onUpgradeToPro: () -> Unit,
    onPromotionActivated: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as DawnRideApplication
    val viewModel: PromoteRouteViewModel = viewModel(
        factory = PromoteRouteViewModel.Factory(app.container),
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BackgroundObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top Bar with Back + PRO badge if active
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .ivoryFocusRing(PrimaryActionButtonShape)
                            .testTag("promote_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = TextPrimary,
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.Campaign,
                        contentDescription = null,
                        tint = AccentCrimson,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = stringResource(R.string.screen_title_promote_route),
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                        modifier = Modifier.semantics { heading() },
                    )
                }

                if (uiState.entitlement.isProActive) {
                    DawnRideBadge(
                        text = stringResource(R.string.plan_pro_badge),
                        highlighted = true,
                        modifier = Modifier.testTag("promote_pro_badge"),
                    )
                }
            }

            // Info Banner
            DawnRideCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.promote_info_banner),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
            }

            // Section 1: RUTE TERPUBLIKASI
            DawnRideMicroEyebrow(text = stringResource(R.string.promote_section_routes))

            when (val routesState = uiState.routesContentState) {
                is PromoteRoutesContentState.Loading -> DawnRideLoadingSkeleton(itemCount = 2)

                is PromoteRoutesContentState.Empty -> DawnRideEmptyState(
                    message = stringResource(R.string.promote_empty_routes),
                    actionLabel = stringResource(R.string.action_open_a_map),
                    onAction = onStartPublishMap,
                    actionTestTag = "promote_publish_map_button",
                )

                is PromoteRoutesContentState.Error -> DawnRideErrorState(
                    message = routesState.message,
                    onRetry = viewModel::retryLoad,
                    retryTestTag = "promote_retry_button",
                )

                is PromoteRoutesContentState.Ready -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        routesState.routes.forEach { openMap ->
                            val selected = openMap.id == uiState.selectedOpenMapId
                            val alreadyPromoted = openMap.id in uiState.activePromotedOpenMapIds
                            DawnRideCard(
                                nested = true,
                                borderColor = if (selected) AccentCrimson else BorderHairline,
                                borderWidth = if (selected) 1.5.dp else 1.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(NestedCardShape)
                                    .clickable { viewModel.selectOpenMap(openMap.id) }
                                    .testTag("promote_route_option_${openMap.id}"),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = openMap.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = TextPrimary,
                                        )
                                        Text(
                                            text = "Harga dasar: ${openMap.openerPriceAmount}",
                                            style = MaterialTheme.typography.bodyMedium.withTabularFigures(),
                                            color = TextSecondary,
                                        )
                                    }
                                    if (alreadyPromoted) {
                                        DawnRideBadge(
                                            text = stringResource(R.string.badge_top),
                                            highlighted = true,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Section 2: PAKET PROMOSI (2-column grid)
            DawnRideMicroEyebrow(text = stringResource(R.string.promote_section_packages))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                uiState.packages.take(2).forEach { pkg ->
                    val selected = pkg.id == uiState.selectedPackageId
                    PromotionPackageCard(
                        option = pkg,
                        isSelected = selected,
                        isProActive = uiState.entitlement.isProActive,
                        discountPercent = uiState.entitlement.promotionDiscountPercent,
                        onClick = { viewModel.selectPackage(pkg.id) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("promote_package_${pkg.id}"),
                    )
                }
            }

            if (!uiState.entitlement.isProActive) {
                DawnRideCard(
                    nested = true,
                    contentPadding = PaddingValues(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Pengguna PRO mendapat potongan [DISKON_PRO] untuk promosi rute.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.weight(1f),
                        )
                        DawnRideSecondaryButton(
                            text = stringResource(R.string.plan_pro_badge),
                            onClick = onUpgradeToPro,
                            modifier = Modifier.padding(start = 8.dp),
                        )
                    }
                }
            }

            // Section 3: Ringkasan Biaya
            DawnRideCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.promote_section_summary),
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                )

                val normalFeeDisplay = if (uiState.quote.isLivePriceConfigured) {
                    uiState.quote.normalFee.toString()
                } else {
                    "[Biaya Promosi]"
                }
                SummaryRow(
                    label = stringResource(R.string.promote_normal_fee),
                    value = normalFeeDisplay,
                )

                if (uiState.entitlement.isProActive) {
                    val discountDisplay = if (uiState.quote.isLivePriceConfigured) {
                        "-${uiState.quote.discountAmount}"
                    } else {
                        "-[DISKON_PRO]"
                    }
                    SummaryRow(
                        label = stringResource(
                            R.string.promote_pro_discount,
                            stringResource(R.string.plan_discount_placeholder),
                        ),
                        value = discountDisplay,
                        valueColor = AccentCrimson,
                    )
                }

                HorizontalDivider(color = BorderHairline)

                val totalDisplay = if (uiState.quote.isLivePriceConfigured) {
                    uiState.quote.finalFee.toString()
                } else if (uiState.entitlement.isProActive) {
                    "[Biaya Promosi] - [DISKON_PRO]"
                } else {
                    "[Biaya Promosi]"
                }
                SummaryRow(
                    label = stringResource(R.string.promote_total_fee),
                    value = totalDisplay,
                    emphasize = true,
                )
            }

            if (uiState.submitError != null) {
                Surface(
                    shape = NestedCardShape,
                    color = BackgroundObsidian,
                    border = BorderStroke(1.dp, ErrorCoral),
                ) {
                    Text(
                        text = uiState.submitError.orEmpty(),
                        style = MaterialTheme.typography.bodyMedium,
                        color = ErrorCoral,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            DawnRidePrimaryButton(
                text = stringResource(R.string.promote_cta_pay),
                onClick = { viewModel.submitPromotion(onSuccess = onPromotionActivated) },
                enabled = uiState.selectedOpenMapId != null,
                isLoading = uiState.isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("promote_pay_button"),
            )
        }
    }
}

@Composable
private fun PromotionPackageCard(
    option: PromotionPackageOption,
    isSelected: Boolean,
    isProActive: Boolean,
    discountPercent: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pkgQuote = PromotionPricingCalculator.calculateQuote(
        normalFee = option.normalFeeAmount ?: 0L,
        discountPercent = discountPercent,
        isProActive = isProActive,
        isLivePriceConfigured = option.normalFeeAmount != null,
    )
    val normalLabel = option.normalFeeAmount?.toString() ?: option.feePlaceholder

    DawnRideCard(
        nested = true,
        borderColor = if (isSelected) AccentCrimson else BorderHairline,
        borderWidth = if (isSelected) 1.5.dp else 1.dp,
        modifier = modifier
            .clip(NestedCardShape)
            .clickable(onClick = onClick),
    ) {
        Text(
            text = option.durationLabel,
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
        )
        if (isProActive) {
            Text(
                text = normalLabel,
                style = MaterialTheme.typography.bodyMedium.withTabularFigures().copy(
                    textDecoration = TextDecoration.LineThrough,
                ),
                color = TextSecondary,
            )
            Text(
                text = if (pkgQuote.isLivePriceConfigured) {
                    pkgQuote.finalFee.toString()
                } else {
                    "Diskon [DISKON_PRO]"
                },
                style = MaterialTheme.typography.titleSmall.withTabularFigures(),
                color = AccentCrimson,
            )
        } else {
            Text(
                text = normalLabel,
                style = MaterialTheme.typography.titleSmall.withTabularFigures(),
                color = TextPrimary,
            )
        }
    }
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = TextPrimary,
    emphasize: Boolean = false,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = if (emphasize) {
                MaterialTheme.typography.titleSmall
            } else {
                MaterialTheme.typography.bodyMedium
            },
            color = if (emphasize) TextPrimary else TextSecondary,
        )
        Text(
            text = value,
            style = (if (emphasize) {
                MaterialTheme.typography.titleSmall
            } else {
                MaterialTheme.typography.bodyMedium
            }).withTabularFigures(),
            color = valueColor,
        )
    }
}
