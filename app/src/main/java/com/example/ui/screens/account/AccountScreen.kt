package com.example.ui.screens.account

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.NestedCardShape
import com.example.ui.theme.PrimaryActionButtonShape
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.withTabularFigures

@Composable
fun AccountScreen(
    onBack: () -> Unit,
    onOpenPlan: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val app = context.applicationContext as DawnRideApplication
    val viewModel: AccountViewModel = viewModel(
        factory = AccountViewModel.Factory(app.container),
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
                        .testTag("account_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.action_back),
                        tint = TextPrimary,
                    )
                }
                Icon(
                    imageVector = Icons.Outlined.Person,
                    contentDescription = null,
                    tint = AccentCrimson,
                    modifier = Modifier.size(22.dp),
                )
                Text(
                    text = stringResource(R.string.screen_title_account),
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary,
                    modifier = Modifier.semantics { heading() },
                )
            }

            when (val content = uiState.contentState) {
                is AccountContentState.Loading -> DawnRideLoadingSkeleton(itemCount = 2)

                is AccountContentState.Error -> DawnRideErrorState(
                    message = content.message,
                    onRetry = viewModel::retryLoad,
                    retryTestTag = "account_retry_button",
                )

                is AccountContentState.Ready -> {
                    DawnRideCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DawnRideMicroEyebrow(text = "Status Paket")
                            DawnRideBadge(
                                text = if (content.entitlement.isProActive) {
                                    stringResource(R.string.plan_pro_badge)
                                } else {
                                    stringResource(R.string.plan_free_label)
                                },
                                highlighted = content.entitlement.isProActive,
                            )
                        }

                        Text(
                            text = if (content.entitlement.isProActive) {
                                "PRO aktif — rute & kendaraan tanpa batas."
                            } else if (content.entitlement.isDowngradedFromPro) {
                                "Paket PRO berakhir — data lama tetap aman (read-only untuk kendaraan tambahan)."
                            } else {
                                "Free — ${content.savedRideCount} / ${content.entitlement.maxSavedRides} rute tersimpan."
                            },
                            style = MaterialTheme.typography.bodyMedium.withTabularFigures(),
                            color = TextSecondary,
                        )

                        DawnRideSecondaryButton(
                            text = "Kelola Plan",
                            onClick = onOpenPlan,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    DawnRideCard(modifier = Modifier.fillMaxWidth()) {
                        DawnRideMicroEyebrow(text = "Profil Rider")

                        OutlinedTextField(
                            value = uiState.displayNameInput,
                            onValueChange = viewModel::onDisplayNameChange,
                            label = { Text("Nama Tampilan") },
                            singleLine = true,
                            shape = PrimaryActionButtonShape,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = TextPrimary,
                                unfocusedBorderColor = BorderHairline,
                                focusedLabelColor = TextPrimary,
                                unfocusedLabelColor = TextSecondary,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                cursorColor = AccentCrimson,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("account_name_input"),
                        )

                        OutlinedTextField(
                            value = uiState.emailInput,
                            onValueChange = viewModel::onEmailChange,
                            label = { Text("Email") },
                            singleLine = true,
                            shape = PrimaryActionButtonShape,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = TextPrimary,
                                unfocusedBorderColor = BorderHairline,
                                focusedLabelColor = TextPrimary,
                                unfocusedLabelColor = TextSecondary,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary,
                                cursorColor = AccentCrimson,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("account_email_input"),
                        )

                        if (uiState.saveError != null) {
                            Surface(
                                shape = NestedCardShape,
                                color = BackgroundObsidian,
                                border = BorderStroke(1.dp, ErrorCoral),
                            ) {
                                Text(
                                    text = uiState.saveError.orEmpty(),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ErrorCoral,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }

                        if (uiState.saveSuccess) {
                            Text(
                                text = "Profil berhasil diperbarui.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = AccentCrimson,
                            )
                        }

                        DawnRidePrimaryButton(
                            text = "Simpan Profil",
                            onClick = viewModel::saveProfile,
                            isLoading = uiState.isSaving,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("account_save_button"),
                        )
                    }
                }
            }
        }
    }
}
