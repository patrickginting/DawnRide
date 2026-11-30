package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.RideWithPoints
import com.example.data.local.entity.RiderEntity
import com.example.domain.PlanEntitlementResolver
import com.example.domain.RouteComparator
import com.example.location.ActiveRideState
import com.example.ui.theme.AccentCrimson
import com.example.ui.theme.BackgroundObsidian
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.NestedCardShape
import com.example.ui.theme.PrimaryActionButtonShape
import com.example.ui.theme.StatusBadgeShape
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.withTabularFigures

enum class SidebarDestination {
    ACCOUNT,
    SETTINGS,
    PLAN,
    PROMOTE_ROUTE,
}

@Composable
fun DawnRideSidebarContainer(
    isOpen: Boolean,
    onDismiss: () -> Unit,
    rider: RiderEntity,
    activeRideState: ActiveRideState,
    historicalRides: List<RideWithPoints>,
    isOffline: Boolean,
    hasOfflineMap: Boolean,
    onSelectDestination: (SidebarDestination) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val isTracking = activeRideState.isTracking
    val entitlement = remember(rider) { PlanEntitlementResolver.resolve(rider) }
    var liveMapCenterKey by remember { mutableIntStateOf(0) }

    BackHandler(enabled = isOpen) {
        onDismiss()
    }

    Box(modifier = modifier.fillMaxSize()) {
        content()

        if (isOpen) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("dawnride_sidebar_overlay"),
            ) {
                // Left 50% Drawer Panel
                Surface(
                    modifier = Modifier
                        .fillMaxWidth(0.5f)
                        .fillMaxHeight()
                        .testTag("dawnride_sidebar_panel"),
                    color = SurfaceGraphite,
                    contentColor = TextPrimary,
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            DawnRideMicroEyebrow(text = stringResource(R.string.app_name))
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .ivoryFocusRing(PrimaryActionButtonShape)
                                    .testTag("sidebar_close_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.sidebar_close),
                                    tint = TextSecondary,
                                )
                            }
                        }

                        // Compact Profile Header (#24252A)
                        DawnRideCard(
                            nested = true,
                            shape = NestedCardShape,
                            contentPadding = PaddingValues(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sidebar_profile_header"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Surface(
                                    modifier = Modifier.size(34.dp),
                                    shape = CircleShape,
                                    color = SurfaceGraphite,
                                    border = BorderStroke(1.dp, BorderHairline),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Outlined.Person,
                                            contentDescription = null,
                                            tint = TextPrimary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = rider.displayName.ifBlank { "Rider" },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = rider.email.ifBlank {
                                            stringResource(R.string.sidebar_email_unset)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = TextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            DawnRideBadge(
                                text = if (entitlement.isProActive) {
                                    stringResource(R.string.plan_pro_badge)
                                } else {
                                    stringResource(R.string.plan_free_label)
                                },
                                highlighted = entitlement.isProActive,
                                modifier = Modifier.testTag("sidebar_plan_badge"),
                            )
                        }

                        HorizontalDivider(color = BorderHairline)

                        SidebarMenuItem(
                            icon = Icons.Outlined.Person,
                            label = stringResource(R.string.sidebar_menu_account),
                            onClick = { onSelectDestination(SidebarDestination.ACCOUNT) },
                            testTag = "sidebar_item_account",
                        )
                        SidebarMenuItem(
                            icon = Icons.Outlined.Settings,
                            label = stringResource(R.string.sidebar_menu_settings),
                            onClick = { onSelectDestination(SidebarDestination.SETTINGS) },
                            testTag = "sidebar_item_settings",
                        )
                        SidebarMenuItem(
                            icon = Icons.Outlined.Layers,
                            label = stringResource(R.string.sidebar_menu_plan),
                            onClick = { onSelectDestination(SidebarDestination.PLAN) },
                            testTag = "sidebar_item_plan",
                        )
                        SidebarMenuItem(
                            icon = Icons.Outlined.Campaign,
                            label = stringResource(R.string.sidebar_menu_promote),
                            onClick = { onSelectDestination(SidebarDestination.PROMOTE_ROUTE) },
                            testTag = "sidebar_item_promote_route",
                        )

                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                VerticalDivider(
                    modifier = Modifier.fillMaxHeight(),
                    thickness = 1.dp,
                    color = BorderHairline,
                )

                // Right 50% Adaptive Pane
                if (isTracking) {
                    val distanceText = remember(activeRideState.livePoints) {
                        val meters = RouteComparator.calculateTotalDistanceMeters(
                            activeRideState.livePoints,
                        )
                        RouteComparator.formatDistanceKm(meters)
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(BackgroundObsidian)
                            .semantics { stateDescription = "Live map visible" }
                            .testTag("sidebar_live_map_pane"),
                    ) {
                        DawnRideMapView(
                            historicalRides = historicalRides,
                            livePoints = activeRideState.livePoints,
                            planTier = if (entitlement.isProActive) PlanTier.PRO else PlanTier.FREE,
                            isOffline = isOffline,
                            hasOfflineMap = hasOfflineMap,
                            centerRequestKey = liveMapCenterKey,
                            interactive = true,
                            modifier = Modifier.fillMaxSize(),
                        )

                        // LIVE + running distance pill (no dark scrim)
                        Surface(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            shape = StatusBadgeShape,
                            color = SurfaceGraphite,
                            border = BorderStroke(1.dp, BorderHairline),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                DawnRideBadge(
                                    text = stringResource(R.string.badge_live),
                                    highlighted = true,
                                    modifier = Modifier.testTag("sidebar_live_badge"),
                                )
                                Text(
                                    text = distanceText,
                                    style = MaterialTheme.typography.labelMedium.withTabularFigures(),
                                    color = TextPrimary,
                                    maxLines = 1,
                                )
                            }
                        }

                        // MyLocation button on right 50% Live Map pane
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                                .padding(12.dp),
                            shape = CircleShape,
                            color = SurfaceGraphite,
                            border = BorderStroke(1.dp, BorderHairline),
                        ) {
                            IconButton(
                                onClick = { liveMapCenterKey += 1 },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .ivoryFocusRing(CircleShape)
                                    .testTag("sidebar_live_map_my_location"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.MyLocation,
                                    contentDescription = stringResource(R.string.map_center_on_rider),
                                    tint = TextPrimary,
                                )
                            }
                        }
                    }
                } else {
                    // Idle: subtle scrim over remaining 50% of active screen; tap to close
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .background(BackgroundObsidian.copy(alpha = 0.58f))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onDismiss,
                            )
                            .testTag("sidebar_idle_scrim"),
                    )
                }
            }
        }
    }
}

@Composable
private fun SidebarMenuItem(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(PrimaryActionButtonShape)
            .background(SurfaceElevated)
            .clickable(onClick = onClick)
            .ivoryFocusRing(PrimaryActionButtonShape)
            .padding(horizontal = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = AccentCrimson,
            modifier = Modifier.size(20.dp),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
