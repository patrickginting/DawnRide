package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.local.entity.TrackPointEntity
import com.example.ui.theme.AccentCrimson
import com.example.ui.theme.BackgroundObsidian
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BottomSheetTopShape
import com.example.ui.theme.MapColors
import com.example.ui.theme.MapExplored
import com.example.ui.theme.NestedCardShape
import com.example.ui.theme.PrimaryActionButtonShape
import com.example.ui.theme.PrimaryCardShape
import com.example.ui.theme.StatusBadgeShape
import com.example.ui.theme.SurfaceElevated
import com.example.ui.theme.SurfaceGraphite
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.withTabularFigures
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.cos

enum class ShareCardMode {
    TRANSPARENT_STICKER,
    OBSIDIAN_CARD,
}

enum class StickerInkMode {
    LIGHT_INK,
    DARK_INK,
}

data class RideShareCardData(
    val rideId: Long,
    val rideTitle: String,
    val riderName: String,
    val vehicleName: String,
    val vehicleColorIndex: Int,
    val points: List<TrackPointEntity>,
    val durationMillis: Long,
    val distanceMeters: Double,
    val avgSpeedKmh: Double,
    val hasNewRoads: Boolean,
    val openMapId: Long? = null,
    val openMapCode: String? = null,
    val openMapTitle: String? = null,
    val rank: Int? = null,
    val isVerifiedFinisher: Boolean = false,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RideShareCardSheet(
    data: RideShareCardData,
    onDismiss: () -> Unit,
    onPublishToOpenMaps: ((Long) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = BottomSheetTopShape,
        containerColor = SurfaceGraphite,
        contentColor = TextPrimary,
        modifier = modifier,
    ) {
        RideShareCardSheetContent(
            data = data,
            onDismiss = onDismiss,
            onPublishToOpenMaps = onPublishToOpenMaps,
        )
    }
}

@Composable
fun RideShareCardSheetContent(
    data: RideShareCardData,
    onDismiss: () -> Unit,
    onPublishToOpenMaps: ((Long) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val graphicsLayer = rememberGraphicsLayer()

    var mode by remember { mutableStateOf(ShareCardMode.TRANSPARENT_STICKER) }
    var inkMode by remember { mutableStateOf(StickerInkMode.LIGHT_INK) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var isExporting by remember { mutableStateOf(false) }

    val savedPngLabel = stringResource(R.string.share_card_saved_to_gallery)
    val exportFailedLabel = stringResource(R.string.share_card_export_failed)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 600.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.share_card_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                color = TextPrimary,
            )
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("share_card_close_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.action_close),
                    tint = TextSecondary,
                )
            }
        }

        // Mode selector pill
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ModeSelectorPill(
                label = stringResource(R.string.share_card_mode_transparent),
                selected = mode == ShareCardMode.TRANSPARENT_STICKER,
                onClick = {
                    mode = ShareCardMode.TRANSPARENT_STICKER
                    statusMessage = null
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("share_mode_transparent"),
            )
            ModeSelectorPill(
                label = stringResource(R.string.share_card_mode_obsidian),
                selected = mode == ShareCardMode.OBSIDIAN_CARD,
                onClick = {
                    mode = ShareCardMode.OBSIDIAN_CARD
                    statusMessage = null
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("share_mode_obsidian"),
            )
        }

        // Light Ink / Dark Ink toggle (Transparent Sticker mode only)
        if (mode == ShareCardMode.TRANSPARENT_STICKER) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                InkSelectorPill(
                    label = stringResource(R.string.share_card_ink_light),
                    swatchColor = TextPrimary,
                    selected = inkMode == StickerInkMode.LIGHT_INK,
                    onClick = { inkMode = StickerInkMode.LIGHT_INK },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("share_ink_light"),
                )
                InkSelectorPill(
                    label = stringResource(R.string.share_card_ink_dark),
                    swatchColor = BackgroundObsidian,
                    selected = inkMode == StickerInkMode.DARK_INK,
                    onClick = { inkMode = StickerInkMode.DARK_INK },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("share_ink_dark"),
                )
            }
        }

        // Preview Box: checkerboard is outside GraphicsLayer capture in Transparent Sticker mode
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            if (mode == ShareCardMode.TRANSPARENT_STICKER) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(PrimaryCardShape)
                        .border(1.dp, BorderHairline, PrimaryCardShape)
                        .drawBehind {
                            val tile = 12.dp.toPx()
                            val darkTile = Color(0xFF1A1C22)
                            val lightTile = Color(0xFF252832)
                            var y = 0f
                            var row = 0
                            while (y < size.height) {
                                var x = 0f
                                var col = 0
                                while (x < size.width) {
                                    drawRect(
                                        color = if ((row + col) % 2 == 0) darkTile else lightTile,
                                        topLeft = Offset(x, y),
                                        size = Size(tile, tile),
                                    )
                                    x += tile
                                    col++
                                }
                                y += tile
                                row++
                            }
                        }
                        .padding(12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    TransparentStickerCard(
                        data = data,
                        inkMode = inkMode,
                        modifier = Modifier
                            .fillMaxWidth()
                            .drawWithContent {
                                graphicsLayer.record {
                                    this@drawWithContent.drawContent()
                                }
                                drawLayer(graphicsLayer)
                            }
                            .testTag("share_card_preview_transparent"),
                    )
                }
            } else {
                ObsidianTelemetryCard(
                    data = data,
                    modifier = Modifier
                        .widthIn(max = 280.dp)
                        .fillMaxWidth()
                        .drawWithContent {
                            graphicsLayer.record {
                                this@drawWithContent.drawContent()
                            }
                            drawLayer(graphicsLayer)
                        }
                        .testTag("share_card_preview_obsidian"),
                )
            }
        }

        if (statusMessage != null) {
            Text(
                text = statusMessage.orEmpty(),
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                modifier = Modifier.testTag("share_card_status_message"),
            )
        }

        // Share Actions
        DawnRidePrimaryButton(
            text = stringResource(R.string.share_card_action_ig_story),
            enabled = !isExporting,
            isLoading = isExporting,
            onClick = {
                if (isExporting) return@DawnRidePrimaryButton
                scope.launch {
                    isExporting = true
                    statusMessage = null
                    try {
                        val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
                        val uri = RideShareExporter.writePngToCache(context, bitmap)
                        RideShareExporter.shareToInstagramStory(context, uri)
                    } catch (_: Exception) {
                        statusMessage = exportFailedLabel
                    } finally {
                        isExporting = false
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("share_ig_story_button"),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            DawnRideSecondaryButton(
                text = stringResource(R.string.share_card_action_share_image),
                enabled = !isExporting,
                onClick = {
                    if (isExporting) return@DawnRideSecondaryButton
                    scope.launch {
                        isExporting = true
                        statusMessage = null
                        try {
                            val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
                            val uri = RideShareExporter.writePngToCache(context, bitmap)
                            RideShareExporter.shareImageViaChooser(context, uri)
                        } catch (_: Exception) {
                            statusMessage = exportFailedLabel
                        } finally {
                            isExporting = false
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("share_image_button"),
            )
            DawnRideSecondaryButton(
                text = stringResource(R.string.share_card_action_save_png),
                enabled = !isExporting,
                onClick = {
                    if (isExporting) return@DawnRideSecondaryButton
                    scope.launch {
                        isExporting = true
                        statusMessage = null
                        try {
                            val bitmap = graphicsLayer.toImageBitmap().asAndroidBitmap()
                            val saved = RideShareExporter.savePngToGallery(context, bitmap)
                            statusMessage = if (saved) savedPngLabel else exportFailedLabel
                        } catch (_: Exception) {
                            statusMessage = exportFailedLabel
                        } finally {
                            isExporting = false
                        }
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("share_save_png_button"),
            )
        }

        // Conversion CTA to Open Maps Marketplace when ride is not yet published
        if (data.openMapId == null && onPublishToOpenMaps != null) {
            DawnRideCard(
                nested = true,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.share_card_publish_prompt_title),
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                )
                Text(
                    text = stringResource(R.string.share_card_publish_prompt_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                )
                DawnRideSecondaryButton(
                    text = stringResource(R.string.share_card_action_publish_open_maps),
                    borderColor = AccentCrimson,
                    onClick = {
                        onPublishToOpenMaps(data.rideId)
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("share_publish_open_maps_button"),
                )
            }
        }
    }
}

@Composable
private fun TransparentStickerCard(
    data: RideShareCardData,
    inkMode: StickerInkMode,
    modifier: Modifier = Modifier,
) {
    val inkColor = if (inkMode == StickerInkMode.LIGHT_INK) TextPrimary else BackgroundObsidian
    val mutedInk = if (inkMode == StickerInkMode.LIGHT_INK) {
        TextPrimary.copy(alpha = 0.72f)
    } else {
        BackgroundObsidian.copy(alpha = 0.72f)
    }
    val badgeText = buildShareBadgeLabel(data)
    val badgeBg = if (inkMode == StickerInkMode.LIGHT_INK) {
        BackgroundObsidian.copy(alpha = 0.72f)
    } else {
        TextPrimary.copy(alpha = 0.86f)
    }

    Column(
        modifier = modifier
            .background(Color.Transparent)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Surface(
                shape = StatusBadgeShape,
                color = if (data.rank != null || data.hasNewRoads) AccentCrimson else badgeBg,
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (data.rank != null || data.hasNewRoads) TextPrimary else inkColor,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
            Text(
                text = "DAWNRIDE",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                ),
                color = inkColor,
            )
        }

        RoutePolylineCanvas(
            points = data.points,
            exploredColor = MapExplored,
            newRoadColor = AccentCrimson,
            strokeWidthDp = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp),
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            StickerMetricBlock(
                label = "DISTANCE",
                value = formatShareDistanceKm(data.distanceMeters),
                inkColor = inkColor,
                mutedInk = mutedInk,
                modifier = Modifier.weight(1f),
            )
            StickerMetricBlock(
                label = "TIME",
                value = formatShareDuration(data.durationMillis),
                inkColor = inkColor,
                mutedInk = mutedInk,
                modifier = Modifier.weight(1f),
            )
            StickerMetricBlock(
                label = "AVG SPEED",
                value = formatShareAvgSpeedKmh(data.avgSpeedKmh),
                inkColor = inkColor,
                mutedInk = mutedInk,
                modifier = Modifier.weight(1f),
            )
        }

        if (data.openMapId != null) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = listOfNotNull(data.openMapCode, data.openMapTitle).joinToString(" • "),
                    style = MaterialTheme.typography.labelLarge.withTabularFigures(),
                    color = inkColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.share_card_challenge_callout),
                    style = MaterialTheme.typography.labelMedium,
                    color = AccentCrimson,
                )
            }
        }
    }
}

@Composable
private fun ObsidianTelemetryCard(
    data: RideShareCardData,
    modifier: Modifier = Modifier,
) {
    val vehicleColor = MapColors.Vehicles[
        data.vehicleColorIndex.coerceAtLeast(0) % MapColors.Vehicles.size,
    ]
    val badgeText = buildShareBadgeLabel(data)

    Surface(
        modifier = modifier.aspectRatio(9f / 16f),
        shape = PrimaryCardShape,
        color = BackgroundObsidian,
        border = BorderStroke(1.dp, BorderHairline),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "DAWNRIDE",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                        ),
                        color = TextPrimary,
                    )
                    DawnRideBadge(
                        text = data.openMapCode ?: "TELEMETRY",
                        highlighted = data.openMapCode != null,
                    )
                }

                Text(
                    text = data.openMapTitle ?: data.rideTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .background(vehicleColor, CircleShape),
                    )
                    Text(
                        text = "${data.riderName} • ${data.vehicleName}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 10.dp),
                shape = NestedCardShape,
                color = SurfaceGraphite,
                border = BorderStroke(1.dp, BorderHairline),
            ) {
                RoutePolylineCanvas(
                    points = data.points,
                    exploredColor = MapExplored,
                    newRoadColor = AccentCrimson,
                    strokeWidthDp = 3.5.dp,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(14.dp),
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    DawnRideBadge(
                        text = badgeText,
                        highlighted = data.rank != null || data.hasNewRoads,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    StickerMetricBlock(
                        label = "DISTANCE",
                        value = formatShareDistanceKm(data.distanceMeters),
                        inkColor = TextPrimary,
                        mutedInk = TextSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    StickerMetricBlock(
                        label = "TIME",
                        value = formatShareDuration(data.durationMillis),
                        inkColor = TextPrimary,
                        mutedInk = TextSecondary,
                        modifier = Modifier.weight(1f),
                    )
                    StickerMetricBlock(
                        label = "AVG SPEED",
                        value = formatShareAvgSpeedKmh(data.avgSpeedKmh),
                        inkColor = TextPrimary,
                        mutedInk = TextSecondary,
                        modifier = Modifier.weight(1f),
                    )
                }

                if (data.openMapId != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = NestedCardShape,
                        color = SurfaceElevated,
                        border = BorderStroke(1.dp, BorderHairline),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.share_card_challenge_callout),
                                style = MaterialTheme.typography.labelLarge,
                                color = AccentCrimson,
                            )
                            Text(
                                text = listOfNotNull(data.openMapCode, data.openMapTitle).joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall.withTabularFigures(),
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StickerMetricBlock(
    label: String,
    value: String,
    inkColor: Color,
    mutedInk: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = mutedInk,
            maxLines = 1,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
            ).withTabularFigures(),
            color = inkColor,
            maxLines = 1,
        )
    }
}

@Composable
fun RoutePolylineCanvas(
    points: List<TrackPointEntity>,
    exploredColor: Color,
    newRoadColor: Color,
    strokeWidthDp: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val sortedPoints = remember(points) { points.sortedBy { it.sequenceIndex } }
    Canvas(modifier = modifier) {
        if (sortedPoints.isEmpty()) return@Canvas

        val pad = 14.dp.toPx()
        val drawWidth = (size.width - pad * 2f).coerceAtLeast(1f)
        val drawHeight = (size.height - pad * 2f).coerceAtLeast(1f)

        val lats = sortedPoints.map { it.latitude }
        val lons = sortedPoints.map { it.longitude }
        val minLat = lats.min()
        val maxLat = lats.max()
        val minLon = lons.min()
        val maxLon = lons.max()
        val midLatRad = Math.toRadians((minLat + maxLat) / 2.0)
        val cosLat = cos(midLatRad).coerceAtLeast(0.2)

        val spanX = ((maxLon - minLon) * cosLat).coerceAtLeast(0.0005)
        val spanY = (maxLat - minLat).coerceAtLeast(0.0005)
        val scale = minOf(drawWidth / spanX.toFloat(), drawHeight / spanY.toFloat())
        val offsetX = pad + (drawWidth - spanX.toFloat() * scale) / 2f
        val offsetY = pad + (drawHeight - spanY.toFloat() * scale) / 2f

        fun toOffset(point: TrackPointEntity): Offset {
            val x = offsetX + ((point.longitude - minLon) * cosLat).toFloat() * scale
            val y = offsetY + (maxLat - point.latitude).toFloat() * scale
            return Offset(x, y)
        }

        val strokePx = strokeWidthDp.toPx()
        if (sortedPoints.size == 1) {
            val pt = toOffset(sortedPoints.first())
            drawCircle(
                color = if (sortedPoints.first().isNewRoad) newRoadColor else exploredColor,
                radius = strokePx * 1.5f,
                center = pt,
            )
            return@Canvas
        }

        for (i in 1 until sortedPoints.size) {
            val prev = sortedPoints[i - 1]
            val curr = sortedPoints[i]
            val isNew = prev.isNewRoad || curr.isNewRoad
            drawLine(
                color = if (isNew) newRoadColor else exploredColor,
                start = toOffset(prev),
                end = toOffset(curr),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
        }

        val startOffset = toOffset(sortedPoints.first())
        val endOffset = toOffset(sortedPoints.last())
        drawCircle(color = TextPrimary, radius = strokePx * 1.2f, center = startOffset)
        drawCircle(color = AccentCrimson, radius = strokePx * 1.2f, center = endOffset)
    }
}

@Composable
private fun ModeSelectorPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = PrimaryActionButtonShape,
        color = if (selected) AccentCrimson else SurfaceElevated,
        border = if (selected) null else BorderStroke(1.dp, BorderHairline),
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun InkSelectorPill(
    label: String,
    swatchColor: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 48.dp),
        shape = PrimaryActionButtonShape,
        color = SurfaceElevated,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) AccentCrimson else BorderHairline),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(
                modifier = Modifier
                    .size(12.dp)
                    .background(swatchColor, CircleShape)
                    .border(1.dp, BorderHairline, CircleShape),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) TextPrimary else TextSecondary,
                maxLines = 1,
            )
        }
    }
}

fun buildShareBadgeLabel(data: RideShareCardData): String {
    return when {
        data.openMapId != null && data.rank != null && data.isVerifiedFinisher ->
            "RANK #${data.rank} • VERIFIED"
        data.openMapId != null && data.rank != null ->
            "RANK #${data.rank}"
        data.hasNewRoads -> "NEW ROAD"
        else -> "EXPLORED"
    }
}

fun formatShareDuration(durationMillis: Long): String {
    val totalSeconds = (durationMillis / 1_000L).coerceAtLeast(0L)
    val hours = totalSeconds / 3_600L
    val minutes = (totalSeconds % 3_600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun formatShareDistanceKm(distanceMeters: Double): String {
    val km = (distanceMeters / 1000.0).coerceAtLeast(0.0)
    return String.format(Locale.US, "%.1f km", km)
}

fun formatShareAvgSpeedKmh(avgSpeedKmh: Double): String {
    return String.format(Locale.US, "%.1f km/h", avgSpeedKmh.coerceAtLeast(0.0))
}
