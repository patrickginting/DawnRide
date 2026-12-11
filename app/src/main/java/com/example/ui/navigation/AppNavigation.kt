package com.example.ui.navigation

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import androidx.annotation.StringRes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.DawnRideApplication
import com.example.R
import com.example.data.local.entity.OfflineRegionStatus
import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.RiderEntity
import com.example.domain.PlanEntitlementResolver
import com.example.ui.components.DawnRideBottomBar
import com.example.ui.components.DawnRideSidebarContainer
import com.example.ui.components.SidebarDestination
import com.example.ui.components.ivoryFocusRing
import com.example.ui.components.rememberReducedMotion
import com.example.ui.screens.account.AccountScreen
import com.example.ui.screens.community.CommunityScreen
import com.example.ui.screens.community.CrewDetailScreen
import com.example.ui.screens.community.DawnCallDetailScreen
import com.example.ui.screens.dashboard.DashboardScreen
import com.example.ui.screens.garage.GarageScreen
import com.example.ui.screens.offlinemaps.OfflineMapsScreen
import com.example.ui.screens.openmaps.OpenMapWizardScreen
import com.example.ui.screens.openmaps.PurchasedMapScreen
import com.example.ui.screens.plan.PlanScreen
import com.example.ui.screens.promote.PromoteRouteScreen
import com.example.ui.screens.rides.RidesScreen
import com.example.ui.screens.settings.SettingsScreen
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlin.reflect.typeOf

data class RidesNavRequest(
    val requestId: Long,
    val tab: RidesTab,
    val focusRideId: Long?,
)

@Serializable
enum class RidesTab {
    LIVE_TRACK,
    MY_RIDES,
    OPEN_MAPS,
}

@Serializable
sealed interface AppRoute {
    @Serializable
    data object Dashboard : AppRoute

    @Serializable
    data class Rides(
        val initialTab: RidesTab = RidesTab.LIVE_TRACK,
        val focusRideId: Long? = null,
    ) : AppRoute

    @Serializable
    data object Garage : AppRoute

    @Serializable
    data object Community : AppRoute

    @Serializable
    data class CrewDetail(val crewId: Long) : AppRoute

    @Serializable
    data class DawnCallDetail(val dawnCallId: Long) : AppRoute

    @Serializable
    data object Plan : AppRoute

    @Serializable
    data object PromoteRoute : AppRoute

    @Serializable
    data object Account : AppRoute

    @Serializable
    data object Settings : AppRoute

    @Serializable
    data object OfflineMaps : AppRoute

    @Serializable
    data class OpenMapWizard(val preselectedRideId: Long? = null) : AppRoute

    @Serializable
    data class PurchasedMap(val openMapId: Long) : AppRoute
}

val NullableLongNavType = object : NavType<Long?>(isNullableAllowed = true) {
    override fun get(bundle: Bundle, key: String): Long? =
        bundle.getString(key)?.takeIf { it != "null" }?.toLongOrNull()

    override fun parseValue(value: String): Long? =
        value.takeIf { it != "null" }?.toLongOrNull()

    override fun put(bundle: Bundle, key: String, value: Long?) {
        if (value == null) {
            bundle.remove(key)
        } else {
            bundle.putString(key, value.toString())
        }
    }

    override fun serializeAsValue(value: Long?): String = value?.toString() ?: "null"
}

enum class TopLevelDestination(
    val route: AppRoute,
    @param:StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    DASHBOARD(
        route = AppRoute.Dashboard,
        labelRes = R.string.nav_dashboard,
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        testTag = "nav_item_dashboard",
    ),
    RIDES(
        route = AppRoute.Rides(),
        labelRes = R.string.nav_rides,
        selectedIcon = Icons.Filled.Route,
        unselectedIcon = Icons.Outlined.Route,
        testTag = "nav_item_rides",
    ),
    COMMUNITY(
        route = AppRoute.Community,
        labelRes = R.string.nav_community,
        selectedIcon = Icons.Filled.Groups,
        unselectedIcon = Icons.Outlined.Groups,
        testTag = "nav_item_community",
    ),
    GARAGE(
        route = AppRoute.Garage,
        labelRes = R.string.nav_garage,
        selectedIcon = Icons.Filled.TwoWheeler,
        unselectedIcon = Icons.Outlined.TwoWheeler,
        testTag = "nav_item_garage",
    ),
}

@Composable
fun AppNavigationShell(
    windowSizeClass: WindowSizeClass,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val context = LocalContext.current
    val app = context.applicationContext as DawnRideApplication
    val useNavigationRail = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isTopLevel = currentDestination.isTopLevelDestination()

    var isSidebarOpen by remember { mutableStateOf(false) }
    var pendingRidesRequest by remember { mutableStateOf<RidesNavRequest?>(null) }
    var nextRidesRequestId by remember { mutableLongStateOf(1L) }

    val rider by app.container.riderRepository.observeRider()
        .collectAsStateWithLifecycle(
            initialValue = RiderEntity(id = "local_rider", displayName = "Rider"),
        )
    val entitlement = remember(rider) { PlanEntitlementResolver.resolve(rider) }
    val activeRideState by app.container.trackingStateHolder.state.collectAsStateWithLifecycle()
    val historicalRides by remember(entitlement.effectivePlan) {
        app.container.rideRepository.observeRidesWithPoints(plan = entitlement.effectivePlan)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val hasOfflineMap by remember(entitlement.canUseOfflineMaps) {
        app.container.offlineMapRepository.observeRegions()
            .map { regions ->
                entitlement.canUseOfflineMaps &&
                    regions.any { it.status == OfflineRegionStatus.DOWNLOADED }
            }
    }.collectAsStateWithLifecycle(initialValue = false)

    val isOffline = remember(context, isSidebarOpen) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNetwork = cm?.activeNetwork
        val caps = activeNetwork?.let { cm.getNetworkCapabilities(it) }
        caps == null || !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    val navigateToTopLevel: (TopLevelDestination) -> Unit = { destination ->
        if (!currentDestination.isDestinationSelected(destination)) {
            navController.navigate(destination.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val navigateToRides: (RidesTab, Long?) -> Unit = { tab, rideId ->
        pendingRidesRequest = RidesNavRequest(
            requestId = nextRidesRequestId++,
            tab = tab,
            focusRideId = rideId,
        )
        if (!currentDestination.isDestinationSelected(TopLevelDestination.RIDES)) {
            navController.navigate(TopLevelDestination.RIDES.route) {
                popUpTo(navController.graph.findStartDestination().id) {
                    saveState = true
                }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val onOpenSidebar: () -> Unit = { isSidebarOpen = true }

    DawnRideSidebarContainer(
        isOpen = isSidebarOpen,
        onDismiss = { isSidebarOpen = false },
        rider = rider,
        activeRideState = activeRideState,
        historicalRides = historicalRides,
        isOffline = isOffline,
        hasOfflineMap = hasOfflineMap,
        onSelectDestination = { sidebarDest ->
            isSidebarOpen = false
            val targetRoute = when (sidebarDest) {
                SidebarDestination.ACCOUNT -> AppRoute.Account
                SidebarDestination.SETTINGS -> AppRoute.Settings
                SidebarDestination.PLAN -> AppRoute.Plan
                SidebarDestination.PROMOTE_ROUTE -> AppRoute.PromoteRoute
            }
            navController.navigate(targetRoute) {
                launchSingleTop = true
            }
        },
        modifier = modifier,
    ) {
        if (useNavigationRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                if (isTopLevel) {
                    DawnRideNavigationRail(
                        currentDestination = currentDestination,
                        onSelect = navigateToTopLevel,
                    )
                    VerticalDivider(
                        modifier = Modifier.fillMaxHeight(),
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                ) {
                    AppNavHost(
                        navController = navController,
                        onOpenSidebar = onOpenSidebar,
                        onNavigateToRides = navigateToRides,
                        pendingRidesRequest = pendingRidesRequest,
                        onConsumeRidesNavRequest = { pendingRidesRequest = null },
                    )
                }
            }
        } else {
            val currentTopLevelDestination = TopLevelDestination.entries.find {
                currentDestination.isDestinationSelected(it)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
            ) {
                AppNavHost(
                    navController = navController,
                    onOpenSidebar = onOpenSidebar,
                    onNavigateToRides = navigateToRides,
                    pendingRidesRequest = pendingRidesRequest,
                    onConsumeRidesNavRequest = { pendingRidesRequest = null },
                    modifier = Modifier.fillMaxSize(),
                )
                if (isTopLevel) {
                    DawnRideBottomBar(
                        currentDestination = currentTopLevelDestination,
                        onNavigate = navigateToTopLevel,
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
            }
        }
    }
}

@Composable
private fun DawnRideNavigationRail(
    currentDestination: NavDestination?,
    onSelect: (TopLevelDestination) -> Unit,
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        windowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Vertical + WindowInsetsSides.Start,
        ),
        modifier = Modifier.width(88.dp),
    ) {
        Spacer(modifier = Modifier.weight(1f))
        TopLevelDestination.entries.forEach { destination ->
            val selected = currentDestination.isDestinationSelected(destination)
            val label = stringResource(destination.labelRes)
            NavigationRailItem(
                selected = selected,
                onClick = { onSelect(destination) },
                icon = {
                    Icon(
                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                        contentDescription = label,
                    )
                },
                label = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                alwaysShowLabel = true,
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .ivoryFocusRing(MaterialTheme.shapes.small)
                    .windowInsetsPadding(WindowInsets(0))
                    .testTag(destination.testTag),
            )
        }
        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
private fun AppNavHost(
    navController: NavHostController,
    onOpenSidebar: () -> Unit,
    onNavigateToRides: (RidesTab, Long?) -> Unit,
    pendingRidesRequest: RidesNavRequest?,
    onConsumeRidesNavRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = rememberReducedMotion()
    val transitionDuration = if (reducedMotion) 0 else 160
    val navigateToPlan: () -> Unit = {
        navController.navigate(AppRoute.Plan) {
            launchSingleTop = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = AppRoute.Dashboard,
        enterTransition = { fadeIn(tween(transitionDuration)) },
        exitTransition = { fadeOut(tween(transitionDuration)) },
        popEnterTransition = { fadeIn(tween(transitionDuration)) },
        popExitTransition = { fadeOut(tween(transitionDuration)) },
        modifier = modifier,
    ) {
        composable<AppRoute.Dashboard> {
            DashboardScreen(
                onOpenSidebar = onOpenSidebar,
                onOpenGarage = {
                    navController.navigate(AppRoute.Garage) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
                onOpenRidesTab = { tab, focusRideId ->
                    onNavigateToRides(tab, focusRideId)
                },
                onOpenOfflineMaps = { navController.navigate(AppRoute.OfflineMaps) },
                onStartOpenMapWizard = { navController.navigate(AppRoute.OpenMapWizard()) },
                onOpenPurchasedMap = { mapId ->
                    navController.navigate(AppRoute.PurchasedMap(openMapId = mapId))
                },
            )
        }

        composable<AppRoute.Rides>(
            typeMap = mapOf(typeOf<Long?>() to NullableLongNavType),
        ) { backStackEntry ->
            val route: AppRoute.Rides = backStackEntry.toRoute()
            RidesScreen(
                initialTab = route.initialTab,
                focusedRideId = route.focusRideId,
                pendingNavRequest = pendingRidesRequest,
                onConsumeNavRequest = onConsumeRidesNavRequest,
                onOpenSidebar = onOpenSidebar,
                onOpenOfflineMaps = { navController.navigate(AppRoute.OfflineMaps) },
                onStartOpenMapWizard = { navController.navigate(AppRoute.OpenMapWizard()) },
                onPublishRideToOpenMaps = { rideId ->
                    navController.navigate(AppRoute.OpenMapWizard(preselectedRideId = rideId))
                },
                onOpenPurchasedMap = { mapId ->
                    navController.navigate(AppRoute.PurchasedMap(openMapId = mapId))
                },
                onUpgradeToPro = navigateToPlan,
            )
        }

        composable<AppRoute.Garage> {
            GarageScreen(
                onUpgradeToPro = navigateToPlan,
            )
        }

        composable<AppRoute.Community> {
            CommunityScreen(
                onOpenSidebar = onOpenSidebar,
                onOpenCrewDetail = { crewId ->
                    navController.navigate(AppRoute.CrewDetail(crewId = crewId))
                },
                onOpenDawnCallDetail = { dawnCallId ->
                    navController.navigate(AppRoute.DawnCallDetail(dawnCallId = dawnCallId))
                },
                onUpgradeToPro = navigateToPlan,
            )
        }

        composable<AppRoute.CrewDetail> { backStackEntry ->
            val route: AppRoute.CrewDetail = backStackEntry.toRoute()
            CrewDetailScreen(
                crewId = route.crewId,
                onBack = { navController.popBackStack() },
                onOpenDawnCallDetail = { dawnCallId ->
                    navController.navigate(AppRoute.DawnCallDetail(dawnCallId = dawnCallId))
                },
                onUpgradeToPro = navigateToPlan,
            )
        }

        composable<AppRoute.DawnCallDetail> { backStackEntry ->
            val route: AppRoute.DawnCallDetail = backStackEntry.toRoute()
            DawnCallDetailScreen(
                dawnCallId = route.dawnCallId,
                onBack = { navController.popBackStack() },
            )
        }

        composable<AppRoute.Plan> {
            PlanScreen(
                onBack = { navController.popBackStack() },
                onOpenOfflineMaps = { navController.navigate(AppRoute.OfflineMaps) },
            )
        }

        composable<AppRoute.PromoteRoute> {
            PromoteRouteScreen(
                onBack = { navController.popBackStack() },
                onStartPublishMap = { navController.navigate(AppRoute.OpenMapWizard()) },
                onUpgradeToPro = navigateToPlan,
                onPromotionActivated = {
                    onNavigateToRides(RidesTab.OPEN_MAPS, null)
                },
            )
        }

        composable<AppRoute.Account> {
            AccountScreen(
                onBack = { navController.popBackStack() },
                onOpenPlan = navigateToPlan,
            )
        }

        composable<AppRoute.Settings> {
            SettingsScreen(
                onBack = { navController.popBackStack() },
                onOpenOfflineMaps = { navController.navigate(AppRoute.OfflineMaps) },
                onOpenPlan = navigateToPlan,
            )
        }

        composable<AppRoute.OfflineMaps> {
            OfflineMapsScreen(
                onBack = { navController.popBackStack() },
                onUpgradeToPro = navigateToPlan,
            )
        }

        composable<AppRoute.OpenMapWizard>(
            typeMap = mapOf(typeOf<Long?>() to NullableLongNavType),
        ) { backStackEntry ->
            val route: AppRoute.OpenMapWizard = backStackEntry.toRoute()
            OpenMapWizardScreen(
                preselectedRideId = route.preselectedRideId,
                onBack = { navController.popBackStack() },
                onPublished = { navController.popBackStack() },
            )
        }

        composable<AppRoute.PurchasedMap> { backStackEntry ->
            val route: AppRoute.PurchasedMap = backStackEntry.toRoute()
            PurchasedMapScreen(
                openMapId = route.openMapId,
                onBack = { navController.popBackStack() },
            )
        }
    }
}

internal fun NavDestination?.isDestinationSelected(destination: TopLevelDestination): Boolean {
    if (this == null) return false
    return hierarchy.any { it.hasRoute(destination.route::class) }
}

private fun NavDestination?.isTopLevelDestination(): Boolean {
    if (this == null) return true
    return TopLevelDestination.entries.any { destination ->
        hierarchy.any { it.hasRoute(destination.route::class) }
    }
}
