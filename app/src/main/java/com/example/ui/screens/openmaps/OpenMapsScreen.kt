package com.example.ui.screens.openmaps

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.ui.components.ivoryFocusRing
import com.example.ui.components.sunriseRim
import com.example.ui.theme.withTabularFigures

@Composable
fun OpenMapsScreen(
    onStartOpenMapWizard: () -> Unit,
    onOpenPurchasedMap: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as DawnRideApplication
    val viewModel: OpenMapsViewModel = viewModel(
        factory = OpenMapsViewModel.Factory(app.container),
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val pendingPurchase = uiState.pendingPurchase
    if (pendingPurchase != null) {
        val map = pendingPurchase.mapWithHints.openMap
        val taxText = if (map.appTaxAmount == 0L) {
            stringResource(R.string.plan_price_placeholder)
        } else {
            map.appTaxAmount.toString()
        }
        AlertDialog(
            onDismissRequest = viewModel::dismissPurchaseDialog,
            shape = MaterialTheme.shapes.large,
            containerColor = MaterialTheme.colorScheme.surfaceContainer,
            titleContentColor = MaterialTheme.colorScheme.onSurface,
            textContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            title = {
                Text(
                    text = stringResource(R.string.open_maps_confirm_title),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = map.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    PriceBreakdownRow(
                        label = stringResource(R.string.open_maps_price_label),
                        value = map.openerPriceAmount.toString(),
                    )
                    PriceBreakdownRow(
                        label = stringResource(R.string.open_maps_tax_label),
                        value = taxText,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    PriceBreakdownRow(
                        label = stringResource(R.string.open_maps_total_label),
                        value = pendingPurchase.totalBuyerPays.toString(),
                        emphasize = true,
                    )
                    Text(
                        text = stringResource(R.string.open_maps_tax_note),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (uiState.paymentError != null) {
                        Text(
                            text = uiState.paymentError.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmPurchase(onPurchased = onOpenPurchasedMap) },
                    enabled = !uiState.isProcessingPayment,
                    shape = MaterialTheme.shapes.small,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .ivoryFocusRing(MaterialTheme.shapes.small)
                        .testTag("open_maps_confirm_purchase_button"),
                ) {
                    if (uiState.isProcessingPayment) {
                        CircularProgressIndicator(
                            modifier = Modifier
                                .padding(end = 8.dp)
                                .size(16.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                        )
                    }
                    Text(text = stringResource(R.string.open_maps_confirm_pay))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissPurchaseDialog,
                    enabled = !uiState.isProcessingPayment,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .ivoryFocusRing(MaterialTheme.shapes.small)
                        .testTag("open_maps_cancel_purchase_button"),
                ) {
                    Text(
                        text = stringResource(R.string.open_maps_cancel),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            },
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .widthIn(max = 600.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Explore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = stringResource(R.string.screen_title_open_maps),
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.semantics { heading() },
                    )
                }

                OutlinedButton(
                    onClick = onStartOpenMapWizard,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(48.dp)
                        .ivoryFocusRing(MaterialTheme.shapes.small)
                        .testTag("open_maps_start_wizard_button"),
                ) {
                    Text(
                        text = stringResource(R.string.action_open_a_map),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            when (val content = uiState.contentState) {
                is OpenMapsContentState.Loading -> {
                    OpenMapsLoadingSkeleton()
                }

                is OpenMapsContentState.Empty -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.empty_open_maps),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            val shape = MaterialTheme.shapes.small
                            Button(
                                onClick = onStartOpenMapWizard,
                                shape = shape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .height(48.dp)
                                    .sunriseRim(shape)
                                    .ivoryFocusRing(shape)
                                    .testTag("open_maps_empty_open_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.action_open_a_map),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }

                is OpenMapsContentState.Error -> {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = content.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            OutlinedButton(
                                onClick = viewModel::retryLoad,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .ivoryFocusRing(MaterialTheme.shapes.small)
                                    .testTag("open_maps_retry_load_button"),
                            ) {
                                Text(
                                    text = stringResource(R.string.action_retry),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }

                is OpenMapsContentState.Ready -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        itemsIndexed(
                            items = content.items,
                            key = { _, item -> item.mapWithHints.openMap.id },
                        ) { index, item ->
                            OpenMapListingCard(
                                item = item,
                                isFocal = index == 0,
                                onBuyClick = { viewModel.requestPurchase(item) },
                                onViewPurchasedClick = {
                                    onOpenPurchasedMap(item.mapWithHints.openMap.id)
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OpenMapListingCard(
    item: OpenMapListingItem,
    isFocal: Boolean,
    onBuyClick: () -> Unit,
    onViewPurchasedClick: () -> Unit,
) {
    val openMap = item.mapWithHints.openMap
    val taxLabel = if (openMap.appTaxAmount == 0L) {
        stringResource(R.string.plan_price_placeholder)
    } else {
        openMap.appTaxAmount.toString()
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("open_map_card_${openMap.id}"),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(
            width = if (isFocal) 1.5.dp else 1.dp,
            color = if (isFocal) {
                MaterialTheme.colorScheme.outline
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = openMap.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.open_maps_opener_label, openMap.openerName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            PriceBreakdownRow(
                label = stringResource(R.string.open_maps_price_label),
                value = openMap.openerPriceAmount.toString(),
            )
            PriceBreakdownRow(
                label = stringResource(R.string.open_maps_tax_label),
                value = taxLabel,
            )
            PriceBreakdownRow(
                label = stringResource(R.string.open_maps_total_label),
                value = item.totalBuyerPays.toString(),
                emphasize = true,
            )

            if (item.isPurchased) {
                OutlinedButton(
                    onClick = onViewPurchasedClick,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .height(48.dp)
                        .ivoryFocusRing(MaterialTheme.shapes.small)
                        .testTag("open_map_view_button_${openMap.id}"),
                ) {
                    Text(
                        text = stringResource(R.string.open_maps_view_purchased),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            } else {
                val shape = MaterialTheme.shapes.small
                Button(
                    onClick = onBuyClick,
                    shape = shape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .height(48.dp)
                        .then(if (isFocal) Modifier.sunriseRim(shape) else Modifier)
                        .ivoryFocusRing(shape)
                        .testTag("open_map_buy_button_${openMap.id}"),
                ) {
                    Text(
                        text = stringResource(R.string.action_buy_map),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@Composable
private fun PriceBreakdownRow(
    label: String,
    value: String,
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
            color = if (emphasize) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        Text(
            text = value,
            style = (if (emphasize) {
                MaterialTheme.typography.titleSmall
            } else {
                MaterialTheme.typography.bodyMedium
            }).withTabularFigures(),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun OpenMapsLoadingSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        repeat(2) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {}
        }
    }
}
