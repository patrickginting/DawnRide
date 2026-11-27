package com.example.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.local.entity.PlanTier
import com.example.data.local.entity.RideWithPoints
import com.example.data.local.entity.RouteHintEntity
import com.example.data.local.entity.TrackPointEntity
import com.example.ui.theme.IvoryMist
import com.example.ui.theme.MapColors
import com.example.ui.theme.MidnightLapis
import com.example.ui.theme.PlumBloom
import org.maplibre.android.MapLibre
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.camera.CameraUpdateFactory
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.geometry.LatLngBounds
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.MapView
import org.maplibre.android.maps.Style
import org.maplibre.android.style.expressions.Expression
import org.maplibre.android.style.layers.CircleLayer
import org.maplibre.android.style.layers.LineLayer
import org.maplibre.android.style.layers.Property
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

private const val ONLINE_STYLE_URI = "https://tiles.openfreemap.org/styles/liberty"
private const val EXPLORED_SOURCE_ID = "dawnride-explored-source"
private const val EXPLORED_LAYER_ID = "dawnride-explored-layer"
private const val NEW_ROAD_SOURCE_ID = "dawnride-new-road-source"
private const val NEW_ROAD_LAYER_ID = "dawnride-new-road-layer"
private const val RIDER_SOURCE_ID = "dawnride-rider-source"
private const val RIDER_LAYER_ID = "dawnride-rider-layer"
private const val HINTS_SOURCE_ID = "dawnride-hints-source"
private const val HINTS_LAYER_ID = "dawnride-hints-layer"

@Composable
fun DawnRideMapView(
    historicalRides: List<RideWithPoints>,
    livePoints: List<TrackPointEntity>,
    planTier: PlanTier,
    isOffline: Boolean,
    hasOfflineMap: Boolean = false,
    focusedRide: RideWithPoints? = null,
    hints: List<RouteHintEntity> = emptyList(),
    centerRequestKey: Int = 0,
    onMapLoadFailed: () -> Unit = {},
    onMapLoaded: () -> Unit = {},
    onHintClick: (RouteHintEntity) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val latestOnMapLoadFailed by rememberUpdatedState(onMapLoadFailed)
    val latestOnMapLoaded by rememberUpdatedState(onMapLoaded)
    val latestOnHintClick by rememberUpdatedState(onHintClick)
    val latestHints by rememberUpdatedState(hints)

    remember(context) {
        MapLibre.getInstance(context.applicationContext)
    }

    val mapView = remember {
        MapView(context).apply {
            onCreate(null)
        }
    }

    var mapLibreMap by remember { mutableStateOf<MapLibreMap?>(null) }
    var loadedStyle by remember { mutableStateOf<Style?>(null) }

    val fallbackStyleJson = remember {
        val bgHex = MidnightLapis.toHexRgb()
        """{"version":8,"name":"DawnRideOfflineFallback","sources":{},"layers":[{"id":"dawnride-bg","type":"background","paint":{"background-color":"$bgHex"}}]}"""
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                Lifecycle.Event.ON_DESTROY -> mapView.onDestroy()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDestroy()
        }
    }

    DisposableEffect(mapView) {
        val failListener = MapView.OnDidFailLoadingMapListener {
            latestOnMapLoadFailed()
            mapLibreMap?.setStyle(Style.Builder().fromJson(fallbackStyleJson)) { style ->
                ensureRouteLayers(style)
                loadedStyle = style
            }
        }
        mapView.addOnDidFailLoadingMapListener(failListener)
        mapView.getMapAsync { map ->
            mapLibreMap = map
            map.uiSettings.isAttributionEnabled = false
            map.uiSettings.isLogoEnabled = false
            map.cameraPosition = CameraPosition.Builder()
                .target(LatLng(-6.9175, 107.6191))
                .zoom(13.0)
                .build()

            map.addOnMapClickListener { latLng ->
                val currentHints = latestHints
                if (currentHints.isEmpty()) return@addOnMapClickListener false
                val screenPoint = map.projection.toScreenLocation(latLng)
                val features = map.queryRenderedFeatures(screenPoint, HINTS_LAYER_ID)
                val clickedId = features.firstOrNull()?.getNumberProperty("hintId")?.toLong()
                val matched = currentHints.firstOrNull { it.id == clickedId }
                if (matched != null) {
                    latestOnHintClick(matched)
                    true
                } else {
                    false
                }
            }

            val useFallbackStyle = isOffline && !hasOfflineMap
            val styleBuilder = if (useFallbackStyle) {
                Style.Builder().fromJson(fallbackStyleJson)
            } else {
                Style.Builder().fromUri(ONLINE_STYLE_URI)
            }
            map.setStyle(styleBuilder) { style ->
                ensureRouteLayers(style)
                loadedStyle = style
                if (!useFallbackStyle) {
                    latestOnMapLoaded()
                }
            }
        }
        onDispose {
            mapView.removeOnDidFailLoadingMapListener(failListener)
        }
    }

    // Reload style when connectivity or downloaded offline map availability changes
    LaunchedEffect(isOffline, hasOfflineMap, mapLibreMap) {
        val map = mapLibreMap ?: return@LaunchedEffect
        val useFallbackStyle = isOffline && !hasOfflineMap
        val builder = if (useFallbackStyle) {
            Style.Builder().fromJson(fallbackStyleJson)
        } else {
            Style.Builder().fromUri(ONLINE_STYLE_URI)
        }
        map.setStyle(builder) { style ->
            ensureRouteLayers(style)
            loadedStyle = style
            if (!useFallbackStyle) {
                latestOnMapLoaded()
            }
        }
    }

    // Push route geometries, live rider position, and hints whenever state updates
    LaunchedEffect(loadedStyle, historicalRides, livePoints, planTier, hints) {
        val style = loadedStyle ?: return@LaunchedEffect
        updateRouteSources(
            style = style,
            historicalRides = historicalRides,
            livePoints = livePoints,
            planTier = planTier,
            hints = hints,
        )
    }

    // Move camera when viewing a specific ride or centering on live rider position
    LaunchedEffect(mapLibreMap, focusedRide, centerRequestKey) {
        val map = mapLibreMap ?: return@LaunchedEffect
        val targetPoints = focusedRide?.points?.takeIf { it.isNotEmpty() }
            ?: livePoints.takeIf { it.isNotEmpty() }
            ?: historicalRides.firstOrNull()?.points?.takeIf { it.isNotEmpty() }
            ?: return@LaunchedEffect

        if (focusedRide != null && targetPoints.size >= 2) {
            val boundsBuilder = LatLngBounds.Builder()
            targetPoints.forEach { pt ->
                boundsBuilder.include(LatLng(pt.latitude, pt.longitude))
            }
            map.animateCamera(
                CameraUpdateFactory.newLatLngBounds(boundsBuilder.build(), 96),
                400,
            )
        } else {
            val last = targetPoints.last()
            map.animateCamera(
                CameraUpdateFactory.newLatLngZoom(
                    LatLng(last.latitude, last.longitude),
                    15.0,
                ),
                400,
            )
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier,
    )
}

private fun ensureRouteLayers(style: Style) {
    if (style.getSource(EXPLORED_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(EXPLORED_SOURCE_ID, FeatureCollection.fromFeatures(emptyList())))
    }
    if (style.getLayer(EXPLORED_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(EXPLORED_LAYER_ID, EXPLORED_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(Expression.get("color")),
                PropertyFactory.lineWidth(3.5f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }

    if (style.getSource(NEW_ROAD_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(NEW_ROAD_SOURCE_ID, FeatureCollection.fromFeatures(emptyList())))
    }
    if (style.getLayer(NEW_ROAD_LAYER_ID) == null) {
        style.addLayer(
            LineLayer(NEW_ROAD_LAYER_ID, NEW_ROAD_SOURCE_ID).withProperties(
                PropertyFactory.lineColor(MapColors.NewRoad.toArgb()),
                PropertyFactory.lineWidth(5.5f),
                PropertyFactory.lineCap(Property.LINE_CAP_ROUND),
                PropertyFactory.lineJoin(Property.LINE_JOIN_ROUND),
            ),
        )
    }

    if (style.getSource(HINTS_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(HINTS_SOURCE_ID, FeatureCollection.fromFeatures(emptyList())))
    }
    if (style.getLayer(HINTS_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(HINTS_LAYER_ID, HINTS_SOURCE_ID).withProperties(
                PropertyFactory.circleColor(PlumBloom.toArgb()),
                PropertyFactory.circleRadius(7f),
                PropertyFactory.circleStrokeColor(IvoryMist.toArgb()),
                PropertyFactory.circleStrokeWidth(2f),
            ),
        )
    }

    if (style.getSource(RIDER_SOURCE_ID) == null) {
        style.addSource(GeoJsonSource(RIDER_SOURCE_ID, FeatureCollection.fromFeatures(emptyList())))
    }
    if (style.getLayer(RIDER_LAYER_ID) == null) {
        style.addLayer(
            CircleLayer(RIDER_LAYER_ID, RIDER_SOURCE_ID).withProperties(
                PropertyFactory.circleColor(MapColors.NewRoad.toArgb()),
                PropertyFactory.circleRadius(7.5f),
                PropertyFactory.circleStrokeColor(IvoryMist.toArgb()),
                PropertyFactory.circleStrokeWidth(2.5f),
            ),
        )
    }
}

private fun updateRouteSources(
    style: Style,
    historicalRides: List<RideWithPoints>,
    livePoints: List<TrackPointEntity>,
    planTier: PlanTier,
    hints: List<RouteHintEntity>,
) {
    val exploredFeatures = mutableListOf<Feature>()
    val newRoadFeatures = mutableListOf<Feature>()

    historicalRides.forEach { rideWithPoints ->
        val rideColor = if (planTier == PlanTier.PRO) {
            val idx = rideWithPoints.ride.vehicleColorIndex.coerceAtLeast(0) % MapColors.Vehicles.size
            MapColors.Vehicles[idx]
        } else {
            MapColors.Explored
        }
        appendSegmentedFeatures(
            points = rideWithPoints.points.sortedBy { it.sequenceIndex },
            exploredColorHex = rideColor.toHexRgb(),
            exploredOut = exploredFeatures,
            newRoadOut = newRoadFeatures,
        )
    }

    if (livePoints.isNotEmpty()) {
        val liveExploredColor = MapColors.Explored.toHexRgb()
        appendSegmentedFeatures(
            points = livePoints.sortedBy { it.sequenceIndex },
            exploredColorHex = liveExploredColor,
            exploredOut = exploredFeatures,
            newRoadOut = newRoadFeatures,
        )
    }

    style.getSourceAs<GeoJsonSource>(EXPLORED_SOURCE_ID)
        ?.setGeoJson(FeatureCollection.fromFeatures(exploredFeatures))
    style.getSourceAs<GeoJsonSource>(NEW_ROAD_SOURCE_ID)
        ?.setGeoJson(FeatureCollection.fromFeatures(newRoadFeatures))

    val riderFeatures = livePoints.lastOrNull()?.let { last ->
        listOf(Feature.fromGeometry(Point.fromLngLat(last.longitude, last.latitude)))
    } ?: emptyList()
    style.getSourceAs<GeoJsonSource>(RIDER_SOURCE_ID)
        ?.setGeoJson(FeatureCollection.fromFeatures(riderFeatures))

    val hintFeatures = hints.map { hint ->
        Feature.fromGeometry(Point.fromLngLat(hint.longitude, hint.latitude)).apply {
            addNumberProperty("hintId", hint.id)
        }
    }
    style.getSourceAs<GeoJsonSource>(HINTS_SOURCE_ID)
        ?.setGeoJson(FeatureCollection.fromFeatures(hintFeatures))
}

private fun appendSegmentedFeatures(
    points: List<TrackPointEntity>,
    exploredColorHex: String,
    exploredOut: MutableList<Feature>,
    newRoadOut: MutableList<Feature>,
) {
    if (points.size < 2) return

    var currentIsNew = points.first().isNewRoad
    var currentSegment = mutableListOf(Point.fromLngLat(points.first().longitude, points.first().latitude))

    for (i in 1 until points.size) {
        val pt = points[i]
        val geoPt = Point.fromLngLat(pt.longitude, pt.latitude)
        if (pt.isNewRoad == currentIsNew) {
            currentSegment.add(geoPt)
        } else {
            // Connect boundary smoothly by including transition vertex
            currentSegment.add(geoPt)
            emitLineFeature(currentSegment, currentIsNew, exploredColorHex, exploredOut, newRoadOut)
            currentIsNew = pt.isNewRoad
            currentSegment = mutableListOf(geoPt)
        }
    }
    if (currentSegment.size >= 2) {
        emitLineFeature(currentSegment, currentIsNew, exploredColorHex, exploredOut, newRoadOut)
    }
}

private fun emitLineFeature(
    segment: List<Point>,
    isNewRoad: Boolean,
    exploredColorHex: String,
    exploredOut: MutableList<Feature>,
    newRoadOut: MutableList<Feature>,
) {
    if (segment.size < 2) return
    val feature = Feature.fromGeometry(LineString.fromLngLats(segment))
    if (isNewRoad) {
        newRoadOut.add(feature)
    } else {
        feature.addStringProperty("color", exploredColorHex)
        exploredOut.add(feature)
    }
}

private fun Color.toHexRgb(): String {
    val rgb = toArgb() and 0xFFFFFF
    return String.format("#%06X", rgb)
}
