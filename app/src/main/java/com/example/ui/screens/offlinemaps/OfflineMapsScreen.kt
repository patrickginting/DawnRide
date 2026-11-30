package com.example.ui.screens.offlinemaps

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.data.local.entity.OfflineMapRegionEntity
import com.example.data.local.entity.OfflineRegionStatus
import com.example.ui.components.DawnRideCard
import com.example.ui.components.DawnRideEmptyState
import com.example.ui.components.DawnRideErrorState
import com.example.ui.components.DawnRideLoadingSkeleton
import com.example.ui.components.DawnRidePrimaryButton
import com.example.ui.components.DawnRideSecondaryButton
import com.example.ui.components.ivoryFocusRing
import com.example.ui.theme.AccentCrimson
import com.example.ui.theme.BackgroundObsidian
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.PrimaryActionButtonShape
import com.example.ui.theme.StatusBadgeShape
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.withTabularFigures

@Composable
fun OfflineMapsScreen(
    onBack: () -> Unit,
    onUpgradeToPro: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as DawnRideApplication
    val viewModel: OfflineMapsViewModel = viewModel(
        factory = OfflineMapsViewModel.Factory(
            appContext = context.applicationContext,
            container = app.container,
        ),
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val completeTemplate = stringResource(R.string.offline_download_complete_toast)
    val failedTemplate = stringResource(R.string.offline_download_failed_toast)

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            val msg = when (event) {
                is OfflineDownloadEvent.Complete -> "$completeTemplate: ${event.regionName}"
                is OfflineDownloadEvent.Failed -> "$failedTemplate: ${event.regionName}"
            }
            snackbarHostState.showSnackbar(msg)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = BackgroundObsidian,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    containerColor = SurfaceElevated,
                    contentColor = TextPrimary,
                )
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .widthIn(max = 600.dp)
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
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
                            .testTag("offline_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.action_back),
                            tint = TextPrimary,
                        )
                    }
                    Icon(
                        imageVector = Icons.Outlined.CloudDownload,
                        contentDescription = null,
                        tint = AccentCrimson,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = stringResource(R.string.screen_title_offline_maps),
                        style = MaterialTheme.typography.headlineSmall,
                        color = TextPrimary,
                        modifier = Modifier.semantics { heading() },
                    )
                }

                Text(
                    text = stringResource(R.string.offline_pro_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )

                if (!uiState.canDownloadOfflineMaps) {
                    DawnRideCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (uiState.isDowngradedFromPro) {
                                "Paket PRO berakhir. Unduhan area baru dikunci sampai PRO aktif kembali."
                            } else {
                                "Fitur PRO. Upgrade ke PRO untuk mengunduh peta vektor area lokal."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextPrimary,
                        )
                        DawnRidePrimaryButton(
                            text = stringResource(R.string.action_upgrade_to_pro),
                            onClick = onUpgradeToPro,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("offline_upgrade_button"),
                        )
                    }
                } else {
                    OutlinedTextField(
                        value = uiState.regionNameInput,
                        onValueChange = viewModel::onRegionNameChange,
                        label = { Text(text = stringResource(R.string.offline_region_name_label)) },
                        isError = uiState.inputError != null,
                        supportingText = uiState.inputError?.let { err ->
                            { Text(text = err, color = ErrorCoral) }
                        },
                        singleLine = true,
                        shape = PrimaryActionButtonShape,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = TextPrimary,
                            unfocusedBorderColor = BorderHairline,
                            errorBorderColor = ErrorCoral,
                            focusedLabelColor = TextPrimary,
                            unfocusedLabelColor = TextSecondary,
                            focusedTextColor = TextPrimary,
                            unfocusedTextColor = TextPrimary,
                            cursorColor = AccentCrimson,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .ivoryFocusRing(PrimaryActionButtonShape)
                            .testTag("offline_region_name_input"),
                    )

                    DawnRidePrimaryButton(
                        text = stringResource(R.string.action_download_offline_map),
                        onClick = viewModel::startDownloadNewRegion,
                        isLoading = uiState.isPreparingDownload,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("offline_download_button"),
                    )
                }

                when (val content = uiState.contentState) {
                    is OfflineMapsContentState.Loading -> DawnRideLoadingSkeleton(itemCount = 2)

                    is OfflineMapsContentState.Empty -> {
                        if (uiState.canDownloadOfflineMaps) {
                            DawnRideEmptyState(message = stringResource(R.string.empty_offline_maps))
                        }
                    }

                    is OfflineMapsContentState.Error -> DawnRideErrorState(
                        message = content.message,
                        onRetry = viewModel::retryLoad,
                        retryTestTag = "offline_retry_load_button",
                    )

                    is OfflineMapsContentState.Ready -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 24.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(
                                items = content.regions,
                                key = { it.id },
                            ) { region ->
                                OfflineRegionCard(
                                    region = region,
                                    canRetry = uiState.canDownloadOfflineMaps,
                                    onRetry = { viewModel.retryRegionDownload(region) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineRegionCard(
    region: OfflineMapRegionEntity,
    canRetry: Boolean,
    onRetry: () -> Unit,
) {
    DawnRideCard(
        borderColor = if (region.status == OfflineRegionStatus.FAILED) ErrorCoral else BorderHairline,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offline_region_${region.id}"),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = region.regionName,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
            )

            val statusText = when (region.status) {
                OfflineRegionStatus.DOWNLOADED -> stringResource(R.string.offline_status_downloaded)
                OfflineRegionStatus.DOWNLOADING ->
                    "${stringResource(R.string.offline_status_downloading)} ${region.progressPercent}%"
                OfflineRegionStatus.FAILED -> stringResource(R.string.offline_status_failed)
                OfflineRegionStatus.NOT_DOWNLOADED ->
                    stringResource(R.string.offline_status_not_downloaded)
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium.withTabularFigures(),
                color = TextSecondary,
            )
        }

        if (region.status == OfflineRegionStatus.DOWNLOADING) {
            if (region.progressPercent > 0) {
                LinearProgressIndicator(
                    progress = { region.progressPercent / 100f },
                    color = AccentCrimson,
                    trackColor = SurfaceGraphite,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(StatusBadgeShape),
                )
            } else {
                LinearProgressIndicator(
                    color = AccentCrimson,
                    trackColor = SurfaceGraphite,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(StatusBadgeShape),
                )
            }
        }

        if (region.status == OfflineRegionStatus.FAILED && canRetry) {
            DawnRideSecondaryButton(
                text = stringResource(R.string.offline_retry_download),
                onClick = onRetry,
                borderColor = ErrorCoral,
                modifier = Modifier.testTag("offline_retry_${region.id}"),
            )
        }
    }
}
