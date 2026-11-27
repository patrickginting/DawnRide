package com.example.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Route
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Route
import androidx.compose.material.icons.outlined.TwoWheeler
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.windowsizeclass.WindowSizeClass
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.R
import com.example.ui.components.ivoryFocusRing
import com.example.ui.screens.garage.GarageScreen
import com.example.ui.screens.map.MapScreen
import com.example.ui.screens.offlinemaps.OfflineMapsScreen
import com.example.ui.screens.openmaps.OpenMapWizardScreen
import com.example.ui.screens.openmaps.OpenMapsScreen
import com.example.ui.screens.openmaps.PurchasedMapScreen
import com.example.ui.screens.plan.PlanScreen
import com.example.ui.screens.rides.RidesScreen
import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute {
    @Serializable
    data class Map(val rideId: Long? = null) : AppRoute

    @Serializable
    data object Rides : AppRoute

    @Serializable
    data object Garage : AppRoute

    @Serializable
    data object OpenMaps : AppRoute

    @Serializable
    data object Plan : AppRoute

    @Serializable
    data object OfflineMaps : AppRoute

    @Serializable
    data object OpenMapWizard : AppRoute

    @Serializable
    data class PurchasedMap(val openMapId: Long) : AppRoute
}

// Five top-level destinations per Blueprint Section 6.0 (S1, S2, S3, S4, S8)
enum class TopLevelDestination(
    val route: AppRoute,
    @StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
) {
    MAP(
        route = AppRoute.Map(),
        labelRes = R.string.nav_map,
        selectedIcon = Icons.Filled.Map,
        unselectedIcon = Icons.Outlined.Map,
        testTag = "nav_item_map",
    ),
    RIDES(
        route = AppRoute.Rides,
        labelRes = R.string.nav_rides,
        selectedIcon = Icons.Filled.Route,
        unselectedIcon = Icons.Outlined.Route,
        testTag = "nav_item_rides",
    ),
    GARAGE(
        route = AppRoute.Garage,
        labelRes = R.string.nav_garage,
        selectedIcon = Icons.Filled.TwoWheeler,
        unselectedIcon = Icons.Outlined.TwoWheeler,
        testTag = "nav_item_garage",
    ),
    OPEN_MAPS(
        route = AppRoute.OpenMaps,
        labelRes = R.string.nav_open_maps,
        selectedIcon = Icons.Filled.Explore,
        unselectedIcon = Icons.Outlined.Explore,
        testTag = "nav_item_open_maps",
    ),
    PLAN(
        route = AppRoute.Plan,
        labelRes = R.string.nav_plan,
        selectedIcon = Icons.Filled.Layers,
        unselectedIcon = Icons.Outlined.Layers,
        testTag = "nav_item_plan",
    ),
}

@Composable
fun AppNavigationShell(
    windowSizeClass: WindowSizeClass,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    val useNavigationRail = windowSizeClass.widthSizeClass != WindowWidthSizeClass.Compact
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val isTopLevel = currentDestination.isTopLevelDestination()

    val navigateToTopLevel: (TopLevelDestination) -> Unit = { destination ->
        navController.navigate(destination.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    if (useNavigationRail) {
        Row(modifier = modifier.fillMaxSize()) {
            if (isTopLevel) {
                SunriseNavigationRail(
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
                AppNavHost(navController = navController)
            }
        }
    } else {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (isTopLevel) {
                    SunriseNavigationBar(
                        currentDestination = currentDestination,
                        onSelect = navigateToTopLevel,
                    )
                }
            },
        ) { innerPadding ->
            AppNavHost(
                navController = navController,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
            )
        }
    }
}

@Composable
private fun SunriseNavigationBar(
    currentDestination: NavDestination?,
    onSelect: (TopLevelDestination) -> Unit,
) {
    Column {
        HorizontalDivider(
            thickness = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant,
        )
        NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            windowInsets = NavigationBarDefaults.windowInsets,
        ) {
            TopLevelDestination.entries.forEach { destination ->
                val selected = currentDestination.isDestinationSelected(destination)
                val label = stringResource(destination.labelRes)
                NavigationBarItem(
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
                    colors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                        indicatorColor = MaterialTheme.colorScheme.primary,
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .ivoryFocusRing(MaterialTheme.shapes.small)
                        .testTag(destination.testTag),
                )
            }
        }
    }
}

@Composable
private fun SunriseNavigationRail(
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
    modifier: Modifier = Modifier,
) {
    val navigateToPlan: () -> Unit = {
        navController.navigate(AppRoute.Plan) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = AppRoute.Map(),
        modifier = modifier,
    ) {
        composable<AppRoute.Map> { backStackEntry ->
            val route: AppRoute.Map = backStackEntry.toRoute()
            MapScreen(
                focusedRideId = route.rideId,
                onOpenOfflineMaps = { navController.navigate(AppRoute.OfflineMaps) },
                onClearFocusedRide = {
                    navController.navigate(AppRoute.Map(rideId = null)) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = false
                        }
                        launchSingleTop = true
                    }
                },
            )
        }
        composable<AppRoute.Rides> {
            RidesScreen(
                onOpenRideOnMap = { rideId ->
                    navController.navigate(AppRoute.Map(rideId = rideId)) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                    }
                },
                onUpgradeToPro = navigateToPlan,
            )
        }
        composable<AppRoute.Garage> {
            GarageScreen(
                onUpgradeToPro = navigateToPlan,
            )
        }
        composable<AppRoute.OpenMaps> {
            OpenMapsScreen(
                onStartOpenMapWizard = { navController.navigate(AppRoute.OpenMapWizard) },
                onOpenPurchasedMap = { mapId ->
                    navController.navigate(AppRoute.PurchasedMap(openMapId = mapId))
                },
            )
        }
        composable<AppRoute.Plan> {
            PlanScreen(
                onOpenOfflineMaps = { navController.navigate(AppRoute.OfflineMaps) },
            )
        }
        composable<AppRoute.OfflineMaps> {
            OfflineMapsScreen(
                onBack = { navController.popBackStack() },
                onUpgradeToPro = navigateToPlan,
            )
        }
        composable<AppRoute.OpenMapWizard> {
            OpenMapWizardScreen(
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

private fun NavDestination?.isDestinationSelected(destination: TopLevelDestination): Boolean {
    if (this == null) return false
    return hierarchy.any { it.hasRoute(destination.route::class) }
}

private fun NavDestination?.isTopLevelDestination(): Boolean {
    if (this == null) return true
    return TopLevelDestination.entries.any { destination ->
        hierarchy.any { it.hasRoute(destination.route::class) }
    }
}
