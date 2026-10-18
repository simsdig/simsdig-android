package com.android.feature.attendance.ui.components

import android.content.Context
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.android.core.designsystem.theme.BackgroundPaperLight
import com.android.core.designsystem.theme.BorderRadius
import com.android.core.designsystem.theme.Primary
import com.android.core.designsystem.theme.SurfaceContainerHigh
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polygon
import org.osmdroid.views.overlay.TilesOverlay
import java.io.File

/** A point to centre the map card on. */
data class MapPoint(val latitude: Double, val longitude: Double)

/**
 * Figma "Card / Map": 240dp of OpenStreetMap, radius 16, with the reader's position as a brand dot.
 *
 * Read-only on purpose — it answers "where does the phone think I am", and panning it away would
 * only hide that. With no fix yet it shows the school's first zone, and with neither it is an
 * empty tile of the same size, so the cards under it never jump.
 *
 * In a preview there is no map engine to draw with, so the card is its own placeholder block.
 * In dark mode the tiles are inverted, which is what the dark Figma frame's map reads as.
 */
@Composable
internal fun AttendanceMapCard(
    position: MapPoint?,
    fallbackCentre: MapPoint?,
    isDark: Boolean,
    modifier: Modifier = Modifier,
    zones: List<List<MapPoint>> = emptyList(),
    height: Dp = MAP_HEIGHT,
    shape: Shape = RoundedCornerShape(BorderRadius.lg)
) {
    val cardModifier = modifier
        .fillMaxWidth()
        .height(height)
        .clip(shape)
        .background(SurfaceContainerHigh)
        .semantics {
            contentDescription = if (position != null) "Peta lokasi kamu saat ini" else "Peta sekolah"
        }

    if (LocalInspectionMode.current) {
        Box(modifier = cardModifier)
        return
    }

    val context = LocalContext.current
    val dotColor = Primary.toArgb()
    val ringColor = BackgroundPaperLight.toArgb()
    val zoneColor = Primary.toArgb()
    val mapView = remember { createMapView(context) }
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onDetach()
        }
    }

    Box(modifier = cardModifier) {
        AndroidView(
            factory = { mapView },
            modifier = Modifier.matchParentSize(),
            update = { view ->
                view.overlayManager.tilesOverlay.setColorFilter(if (isDark) TilesOverlay.INVERT_COLORS else null)
                view.overlays.removeAll { it is Marker || it is Polygon }
                val strokeWidth = ZONE_STROKE_WIDTH_DP * view.context.resources.displayMetrics.density
                zones.forEach { zone -> view.overlays.add(zoneOverlay(zone, zoneColor, strokeWidth)) }
                // The fix, else the school's first zone, else the country, as iOS frames it: the map
                // never sits on an empty tile.
                val centre = position ?: fallbackCentre ?: INDONESIA
                view.controller.setZoom(
                    when {
                        position != null -> POSITION_ZOOM
                        fallbackCentre != null -> ZONE_ZOOM
                        else -> COUNTRY_ZOOM
                    }
                )
                view.controller.setCenter(GeoPoint(centre.latitude, centre.longitude))
                if (position != null) {
                    view.overlays.add(
                        Marker(view).apply {
                            this.position = GeoPoint(position.latitude, position.longitude)
                            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                            icon = locationDot(view.context, dotColor, ringColor)
                            setInfoWindow(null)
                            setOnMarkerClickListener { _, _ -> true }
                        }
                    )
                }
                view.invalidate()
            }
        )
        // Read-only: this layer takes every touch before the map can, without consuming it, so a drag
        // that starts on the map still scrolls the page instead of panning the map away.
        Box(
            modifier = Modifier
                .matchParentSize()
                .pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent() } }
        )
    }
}

/** Figma "Zone": the allowed area, a 2dp brand-coloured outline over a 15 % brand fill. */
private fun zoneOverlay(zone: List<MapPoint>, color: Int, strokeWidth: Float): Polygon = Polygon().apply {
    points = zone.map { GeoPoint(it.latitude, it.longitude) }
    fillPaint.color = (color and 0x00FFFFFF) or (ZONE_FILL_ALPHA shl 24)
    outlinePaint.color = color
    outlinePaint.strokeWidth = strokeWidth
    outlinePaint.strokeJoin = Paint.Join.ROUND
    setOnClickListener { _, _, _ -> true }
}

private fun createMapView(context: Context): MapView {
    // OSM's tile policy asks every client to identify itself; the package name is what it wants.
    Configuration.getInstance().apply {
        userAgentValue = context.packageName
        osmdroidBasePath = File(context.cacheDir, "osmdroid")
        osmdroidTileCache = File(context.cacheDir, "osmdroid/tiles")
    }
    return MapView(context).apply {
        setTileSource(TileSourceFactory.MAPNIK)
        setMultiTouchControls(false)
        zoomController.setVisibility(org.osmdroid.views.CustomZoomButtonsController.Visibility.NEVER)
        isTilesScaledToDpi = true
    }
}

/** The brand dot with a surface ring, the same dot the Figma map bitmap carries. */
private fun locationDot(context: Context, fill: Int, ring: Int): GradientDrawable {
    val density = context.resources.displayMetrics.density
    return GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(fill)
        setStroke((2 * density).toInt(), ring)
        setSize((DOT_SIZE_DP * density).toInt(), (DOT_SIZE_DP * density).toInt())
    }
}

private const val POSITION_ZOOM = 17.0
private const val ZONE_ZOOM = 16.0
private const val COUNTRY_ZOOM = 4.5
/** Where the map sits with no fix and no zone: the middle of Indonesia. */
private val INDONESIA = MapPoint(-2.5, 118.0)
/** 15 % of 255. */
private const val ZONE_FILL_ALPHA = 0x26
private const val ZONE_STROKE_WIDTH_DP = 2f
private const val DOT_SIZE_DP = 12
