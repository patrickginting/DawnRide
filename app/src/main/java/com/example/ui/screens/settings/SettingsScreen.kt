package com.example.ui.screens.settings

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.ui.components.DawnRideBadge
import com.example.ui.components.DawnRideCard
import com.example.ui.components.DawnRideErrorState
import com.example.ui.components.DawnRideLoadingSkeleton
import com.example.ui.components.DawnRideMicroEyebrow
import com.example.ui.components.DawnRidePrimaryButton
import com.example.ui.components.DawnRideSecondaryButton
import com.example.ui.components.ivoryFocusRing
import com.example.ui.theme.AccentCrimson
import com.example.ui.theme.BackgroundObsidian
import com.example.ui.theme.PrimaryActionButtonShape
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenOfflineMaps: () -> Unit,
    onOpenPlan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as DawnRideApplication
    val viewModel: SettingsViewModel = viewModel(
        factory = SettingsViewModel.Factory(
            appContext = context.applicationContext,
            container = app.container,
        ),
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
                        .testTag("settings_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = TextPrimary,
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = null,
                    tint = AccentCrimson,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(R.string.screen_title_settings),
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                    modifier = Modifier.semantics { heading() },
                )
            }

            when (val content = uiState.contentState) {
                is SettingsContentState.Loading -> DawnRideLoadingSkeleton(itemCount = 2)

                is SettingsContentState.Error -> DawnRideErrorState(
                    message = content.message,
                    onRetry = viewModel::retryLoad,
                    retryTestTag = "settings_retry_button",
                )

                is SettingsContentState.Ready -> {
                    DawnRideCard(modifier = Modifier.fillMaxWidth()) {
                        DawnRideMicroEyebrow(text = "Izin & Navigasi")
                        PermissionRow(
                            label = "Izin Lokasi GPS",
                            granted = content.hasLocationPermission,
                        )
                        PermissionRow(
                            label = "Izin Notifikasi Tracking",
                            granted = content.hasNotificationPermission,
                        )
                        DawnRideSecondaryButton(
                            text = "Buka Pengaturan Aplikasi",
                            onClick = {
                                val intent = Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null),
                                )
                                context.startActivity(intent)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    DawnRideCard(modifier = Modifier.fillMaxWidth()) {
                        DawnRideMicroEyebrow(text = "Peta & Backup")
                        DawnRideSecondaryButton(
                            text = stringResource(R.string.action_offline_maps),
                            onClick = onOpenOfflineMaps,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        if (content.entitlement.canUseCloudBackup) {
                            DawnRideSecondaryButton(
                                text = "Sinkronkan Cloud Backup Sekarang",
                                onClick = viewModel::triggerManualCloudBackup,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        } else {
                            DawnRideSecondaryButton(
                                text = stringResource(R.string.action_upgrade_to_pro),
                                onClick = onOpenPlan,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    // Local Dev Plan Simulator for testing FREE, PRO, and Downgrade flows
                    DawnRideCard(modifier = Modifier.fillMaxWidth()) {
                        DawnRideMicroEyebrow(text = "Simulasi Paket (Dev Lokal)")
                        Text(
                            text = "Gunakan kontrol lokal ini untuk menguji perilaku kuota Free, fitur PRO, serta aturan downgrade.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            DawnRideSecondaryButton(
                                text = "Set Free",
                                onClick = viewModel::setDevPlanFree,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_dev_free_button"),
                            )
                            DawnRidePrimaryButton(
                                text = "Set PRO",
                                onClick = viewModel::setDevPlanProActive,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_dev_pro_button"),
                            )
                        }
                        DawnRideSecondaryButton(
                            text = "Simulasi PRO Berakhir (Downgrade)",
                            onClick = viewModel::simulateDevProExpired,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_dev_expired_button"),
                        )
                    }

                    if (uiState.statusNotice != null) {
                        Text(
                            text = uiState.statusNotice.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = AccentCrimson,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = TextPrimary,
        )
        DawnRideBadge(
            text = if (granted) "Aktif" else "Belum Aktif",
            highlighted = granted,
        )
    }
}
