package com.apexdex.app.ui.components

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.view.MotionEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.apexdex.app.core.util.formatDistance
import com.apexdex.app.data.model.ContentItem
import com.apexdex.app.ui.theme.ApexDexThemeTokens
import com.apexdex.app.ui.theme.TabularMetricStyle
import org.json.JSONArray
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.Polyline
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class RoutePoint(
    val lat: Double,
    val lng: Double,
    val alt: Double = 0.0,
    val speedKmh: Double = 0.0,
    val gForce: Double = 0.0,
    val timestamp: Long = 0L
)

fun parseRoutePoints(rawJson: String?): List<RoutePoint> {
    if (rawJson.isNullOrBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(rawJson)
        buildList(arr.length()) {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                if (!obj.has("lat") || !obj.has("lng")) continue
                val lat = obj.optDouble("lat", Double.NaN)
                val lng = obj.optDouble("lng", Double.NaN)
                if (lat.isNaN() || lng.isNaN()) continue
                val speed = when {
                    obj.has("speedKmh") -> obj.optDouble("speedKmh", 0.0)
                    obj.has("speed") -> obj.optDouble("speed", 0.0)
                    else -> 0.0
                }
                add(
                    RoutePoint(
                        lat = lat,
                        lng = lng,
                        alt = obj.optDouble("alt", 0.0),
                        speedKmh = speed,
                        gForce = obj.optDouble("g", 0.0),
                        timestamp = obj.optLong("timestamp", 0L)
                    )
                )
            }
        }
    }.getOrDefault(emptyList())
}

fun buildGoogleMapsDirectionsUri(routePoints: List<RoutePoint>): Uri? {
    if (routePoints.size < 2) return null
    val origin = routePoints.first()
    val destination = routePoints.last()

    // Amostra até 8 waypoints intermédios distribuídos uniformemente ao longo da estrada gravada
    val middle = if (routePoints.size > 2) {
        val inner = routePoints.subList(1, routePoints.lastIndex)
        val maxWaypoints = 8
        if (inner.size <= maxWaypoints) {
            inner
        } else {
            val step = (inner.size - 1).toDouble() / (maxWaypoints - 1).toDouble()
            (0 until maxWaypoints).map { idx -> inner[(idx * step).toInt().coerceIn(0, inner.lastIndex)] }
        }
    } else {
        emptyList()
    }

    val url = buildString {
        append("https://www.google.com/maps/dir/?api=1")
        append(String.format(Locale.US, "&origin=%.6f,%.6f", origin.lat, origin.lng))
        append(String.format(Locale.US, "&destination=%.6f,%.6f", destination.lat, destination.lng))
        if (middle.isNotEmpty()) {
            append("&waypoints=")
            append(
                middle.joinToString("|") { pt ->
                    String.format(Locale.US, "%.6f,%.6f", pt.lat, pt.lng)
                }
            )
        }
        append("&travelmode=driving")
    }
    return Uri.parse(url)
}

fun launchRouteWaypointsNavigation(
    context: Context,
    routePoints: List<RoutePoint>,
    fallbackLat: Double?,
    fallbackLng: Double?,
    label: String? = null
): Boolean {
    val dirUri = buildGoogleMapsDirectionsUri(routePoints)
    if (dirUri != null) {
        return try {
            context.startActivity(Intent(Intent.ACTION_VIEW, dirUri))
            true
        } catch (_: ActivityNotFoundException) {
            if (fallbackLat != null && fallbackLng != null) {
                launchGpsNavigation(context, fallbackLat, fallbackLng, label)
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }
    if (fallbackLat != null && fallbackLng != null) {
        return launchGpsNavigation(context, fallbackLat, fallbackLng, label)
    }
    return false
}

fun buildGpxXml(item: ContentItem, routePoints: List<RoutePoint>): String {
    val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    val safeName = item.title
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")

    val effectivePoints = if (routePoints.isNotEmpty()) {
        routePoints
    } else if (item.latitude != null && item.longitude != null) {
        listOf(RoutePoint(lat = item.latitude, lng = item.longitude))
    } else {
        emptyList()
    }

    return buildString {
        appendLine("""<?xml version="1.0" encoding="UTF-8"?>""")
        appendLine("""<gpx version="1.1" creator="ApexDex Android" xmlns="http://www.topografix.com/GPX/1/1">""")
        appendLine("  <metadata>")
        appendLine("    <name>$safeName</name>")
        appendLine("  </metadata>")
        appendLine("  <trk>")
        appendLine("    <name>$safeName</name>")
        appendLine("    <trkseg>")
        effectivePoints.forEach { pt ->
            appendLine(String.format(Locale.US, """      <trkpt lat="%.6f" lon="%.6f">""", pt.lat, pt.lng))
            if (pt.alt != 0.0) {
                appendLine(String.format(Locale.US, "        <ele>%.1f</ele>", pt.alt))
            }
            if (pt.timestamp > 0L) {
                appendLine("        <time>${isoFormat.format(Date(pt.timestamp))}</time>")
            }
            appendLine("      </trkpt>")
        }
        appendLine("    </trkseg>")
        appendLine("  </trk>")
        appendLine("</gpx>")
    }
}

fun exportRouteGpx(context: Context, item: ContentItem, routePoints: List<RoutePoint>): Boolean {
    val xml = buildGpxXml(item, routePoints)
    return runCatching {
        val gpxDir = File(context.cacheDir, "gpx").apply { mkdirs() }
        val gpxFile = File(gpxDir, "apexdex_route_${item.id}.gpx")
        gpxFile.writeText(xml, Charsets.UTF_8)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            gpxFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/gpx+xml"
            putExtra(Intent.EXTRA_SUBJECT, "${item.title}.gpx")
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, "Traçado GPS exportado do ApexDex: ${item.title}")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Exportar ficheiro GPX"))
        true
    }.getOrElse {
        runCatching {
            val fallback = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "${item.title}.gpx")
                putExtra(Intent.EXTRA_TEXT, xml)
            }
            context.startActivity(Intent.createChooser(fallback, "Exportar ficheiro GPX"))
            true
        }.getOrDefault(false)
    }
}

@SuppressLint("ClickableViewAccessibility")
@Composable
fun RouteVectorMapCard(
    routePoints: List<RoutePoint>,
    distanceKm: Double,
    modifier: Modifier = Modifier,
    onFollowRouteGps: (() -> Unit)? = null,
    onExportGpx: (() -> Unit)? = null
) {
    if (routePoints.size < 2) return
    val colors = ApexDexThemeTokens.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val geoPoints = remember(routePoints) {
        routePoints.map { GeoPoint(it.lat, it.lng) }
    }
    val boundingBox = remember(geoPoints) {
        val rawMinLat = geoPoints.minOf { it.latitude }
        val rawMaxLat = geoPoints.maxOf { it.latitude }
        val rawMinLng = geoPoints.minOf { it.longitude }
        val rawMaxLng = geoPoints.maxOf { it.longitude }
        val latPad = maxOf((rawMaxLat - rawMinLat) * 0.16, 0.0018)
        val lngPad = maxOf((rawMaxLng - rawMinLng) * 0.16, 0.0018)
        BoundingBox(
            (rawMaxLat + latPad).coerceAtMost(85.0),
            (rawMaxLng + lngPad).coerceAtMost(180.0),
            (rawMinLat - latPad).coerceAtLeast(-85.0),
            (rawMinLng - lngPad).coerceAtLeast(-180.0)
        )
    }

    val mapView = remember(context) {
        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            isTilesScaledToDpi = true
            minZoomLevel = 4.0
            maxZoomLevel = 19.0
            setOnTouchListener { v, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE ->
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL ->
                        v.parent?.requestDisallowInterceptTouchEvent(false)
                }
                false
            }
        }
    }

    DisposableEffect(lifecycleOwner, mapView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        mapView.onResume()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            mapView.onPause()
            mapView.onDetach()
        }
    }

    val startPinColor = android.graphics.Color.parseColor("#075DB8")
    val endPinColor = android.graphics.Color.parseColor("#E87532")

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "MAPA DO TRAÇADO GPS",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary
            )
            Text(
                text = buildString {
                    if (distanceKm > 0.0) {
                        append(formatDistance(distanceKm))
                        append(" · ")
                    }
                    append("${routePoints.size} pts")
                },
                style = TabularMetricStyle,
                color = colors.textSecondary
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(4f / 3f)
                .clip(RoundedCornerShape(12.dp))
                .background(colors.surfaceSecondary)
        ) {
            AndroidView(
                factory = { mapView },
                update = { view ->
                    view.overlays.clear()

                    val polyline = Polyline(view).apply {
                        setPoints(geoPoints)
                        outlinePaint.color = startPinColor
                        outlinePaint.strokeWidth = 10f
                        outlinePaint.strokeCap = Paint.Cap.ROUND
                        outlinePaint.strokeJoin = Paint.Join.ROUND
                        outlinePaint.isAntiAlias = true
                    }
                    view.overlays.add(polyline)

                    val startMarker = Marker(view).apply {
                        position = geoPoints.first()
                        title = "Partida"
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        icon = createRoutePinDrawable(context, startPinColor)
                    }
                    val endMarker = Marker(view).apply {
                        position = geoPoints.last()
                        title = "Chegada"
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                        icon = createRoutePinDrawable(context, endPinColor)
                    }
                    view.overlays.add(startMarker)
                    view.overlays.add(endMarker)

                    view.post {
                        runCatching {
                            view.zoomToBoundingBox(boundingBox, false, 48)
                        }.onFailure {
                            view.controller.setZoom(13.0)
                            view.controller.setCenter(geoPoints.first())
                        }
                        view.invalidate()
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Legenda discreta Partida / Chegada
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(Color(0xFF075DB8), CircleShape)
                        )
                        Text("Partida", style = MaterialTheme.typography.labelSmall, color = colors.textPrimary)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .background(colors.accentTelemetry, CircleShape)
                        )
                        Text("Chegada", style = MaterialTheme.typography.labelSmall, color = colors.textPrimary)
                    }
                }
            }
        }

        if (onFollowRouteGps != null || onExportGpx != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (onFollowRouteGps != null) {
                    Button(
                        onClick = onFollowRouteGps,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Navigation,
                            contentDescription = "Seguir Rota no GPS",
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Seguir Rota no GPS", maxLines = 1)
                    }
                }
                if (onExportGpx != null) {
                    OutlinedButton(
                        onClick = onExportGpx,
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, colors.borderSubtle),
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier.height(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileDownload,
                            contentDescription = "Exportar GPX",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("GPX", color = colors.textPrimary, maxLines = 1)
                    }
                }
            }
        }
    }
}

private fun createRoutePinDrawable(context: Context, fillColor: Int): GradientDrawable {
    val density = context.resources.displayMetrics.density
    val sizePx = (16f * density).toInt().coerceAtLeast(16)
    val strokePx = (2.5f * density).toInt().coerceAtLeast(2)
    return GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(fillColor)
        setStroke(strokePx, android.graphics.Color.WHITE)
        setSize(sizePx, sizePx)
    }
}
