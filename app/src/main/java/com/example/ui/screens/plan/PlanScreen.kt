package com.example.ui.screens.plan

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Layers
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.DawnRideApplication
import com.example.R
import com.example.data.local.entity.PlanTier
import com.example.ui.components.DawnRideBadge
import com.example.ui.components.DawnRideErrorState
import com.example.ui.components.DawnRideLoadingSkeleton
import com.example.ui.components.DawnRidePrimaryButton
import com.example.ui.components.DawnRideSecondaryButton
import com.example.ui.components.ivoryFocusRing
import com.example.ui.theme.AccentCrimson
import com.example.ui.theme.BackgroundObsidian
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.NestedCardShape
import com.example.ui.theme.PrimaryActionButtonShape
import com.example.ui.theme.PrimaryCardShape
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.withTabularFigures

@Composable
fun PlanScreen(
    onBack: () -> Unit,
    onOpenOfflineMaps: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as DawnRideApplication
    val viewModel: PlanViewModel = viewModel(
        factory = PlanViewModel.Factory(app.container),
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .ivoryFocusRing(PrimaryActionButtonShape)
                        .testTag("plan_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = TextPrimary,
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.Layers,
                    contentDescription = null,
                    tint = AccentCrimson,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(R.string.screen_title_plan),
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                    modifier = Modifier.semantics { heading() },
                )
            }

            when (val content = uiState.contentState) {
                is PlanContentState.Loading -> DawnRideLoadingSkeleton(itemCount = 2)

                is PlanContentState.Error -> DawnRideErrorState(
                    message = content.message,
                    onRetry = viewModel::retryLoad,
                    retryTestTag = "plan_retry_load_button",
                )

                is PlanContentState.Ready -> {
                    val currentPlan = content.currentPlan

                    // Two-column comparison table (FREE vs PRO)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PlanColumnCard(
                            title = stringResource(R.string.plan_free_label),
                            priceLabel = "Free",
                            isCurrent = currentPlan == PlanTier.FREE,
                            isProCard = false,
                            rows = listOf(
                                stringResource(R.string.plan_row_tracking_title) to
                                    stringResource(R.string.plan_row_tracking_free),
                                stringResource(R.string.plan_row_vehicles_title) to
                                    stringResource(R.string.plan_row_vehicles_free),
                                stringResource(R.string.plan_row_promo_discount_title) to
                                    stringResource(R.string.plan_row_promo_discount_free),
                                stringResource(R.string.plan_row_map_title) to
                                    stringResource(R.string.plan_row_map_free),
                                stringResource(R.string.plan_row_history_title) to
                                    stringResource(R.string.plan_row_history_free),
                                stringResource(R.string.plan_row_saved_limit_title) to
                                    stringResource(R.string.plan_row_saved_limit_free),
                                stringResource(R.string.plan_row_crew_title) to
                                    stringResource(R.string.plan_row_crew_free),
                                stringResource(R.string.plan_row_dawn_call_title) to
                                    stringResource(R.string.plan_row_dawn_call_free),
                                stringResource(R.string.plan_row_review_title) to
                                    stringResource(R.string.plan_row_review_free),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("plan_free_column"),
                        )

                        PlanColumnCard(
                            title = stringResource(R.string.plan_pro_badge),
                            priceLabel = "${content.proProduct.displayPrice} / ${content.proProduct.displayDuration}",
                            isCurrent = currentPlan == PlanTier.PRO,
                            isProCard = true,
                            rows = listOf(
                                stringResource(R.string.plan_row_tracking_title) to
                                    stringResource(R.string.plan_row_tracking_pro),
                                stringResource(R.string.plan_row_vehicles_title) to
                                    stringResource(R.string.plan_row_vehicles_pro),
                                stringResource(R.string.plan_row_promo_discount_title) to
                                    stringResource(R.string.plan_row_promo_discount_pro),
                                stringResource(R.string.plan_row_map_title) to
                                    stringResource(R.string.plan_row_map_pro),
                                stringResource(R.string.plan_row_history_title) to
                                    stringResource(R.string.plan_row_history_pro),
                                stringResource(R.string.plan_row_saved_limit_title) to
                                    stringResource(R.string.plan_row_saved_limit_pro),
                                stringResource(R.string.plan_row_crew_title) to
                                    stringResource(R.string.plan_row_crew_pro),
                                stringResource(R.string.plan_row_dawn_call_title) to
                                    stringResource(R.string.plan_row_dawn_call_pro),
                                stringResource(R.string.plan_row_review_title) to
                                    stringResource(R.string.plan_row_review_pro),
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .testTag("plan_pro_column"),
                        )
                    }

                    if (uiState.upgradeError != null) {
                        Surface(
                            shape = NestedCardShape,
                            color = BackgroundObsidian,
                            border = BorderStroke(1.dp, ErrorCoral),
                        ) {
                            Text(
                                text = uiState.upgradeError.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = ErrorCoral,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }

                    if (currentPlan == PlanTier.FREE) {
                        DawnRidePrimaryButton(
                            text = stringResource(R.string.plan_coming_soon_label),
                            onClick = viewModel::activateProPlan,
                            isLoading = uiState.isUpgrading,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("plan_upgrade_button"),
                        )
                    } else {
                        DawnRideBadge(
                            text = stringResource(R.string.plan_active_pro_label),
                            highlighted = true,
                            modifier = Modifier.testTag("plan_active_badge"),
                        )
                    }

                    DawnRideSecondaryButton(
                        text = stringResource(R.string.action_offline_maps),
                        onClick = onOpenOfflineMaps,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("plan_offline_maps_button"),
                    )
                }
            }
        }
    }
}

@Composable
private fun PlanColumnCard(
    title: String,
    priceLabel: String,
    isCurrent: Boolean,
    isProCard: Boolean,
    rows: List<Pair<String, String>>,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = PrimaryCardShape,
        color = SurfaceGraphite,
        border = BorderStroke(
            width = if (isProCard) 1.5.dp else 1.dp,
            color = if (isProCard) AccentCrimson else BorderHairline,
        ),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (isProCard) {
                // Clean AccentCrimson top strip (#FA3E32)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(AccentCrimson),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        color = TextPrimary,
                    )
                    if (isCurrent) {
                        DawnRideBadge(
                            text = stringResource(R.string.plan_current_badge),
                            highlighted = isProCard,
                        )
                    }
                }

                Text(
                    text = priceLabel,
                    style = MaterialTheme.typography.titleSmall.withTabularFigures(),
                    color = if (isProCard) AccentCrimson else TextSecondary,
                )

                HorizontalDivider(color = BorderHairline)

                rows.forEachIndexed { index, (capability, value) ->
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = capability,
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary,
                        )
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                        )
                    }
                    if (index < rows.lastIndex) {
                        HorizontalDivider(color = BorderHairline)
                    }
                }
            }
        }
    }
}
