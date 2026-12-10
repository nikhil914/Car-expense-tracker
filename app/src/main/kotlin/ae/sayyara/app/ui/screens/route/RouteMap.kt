package ae.sayyara.app.ui.screens.route

import ae.sayyara.app.R
import ae.sayyara.app.ui.theme.SayyaraTheme
import ae.sayyara.core.model.LatLon
import ae.sayyara.core.uae.TollGate
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import org.maplibre.android.style.layers.PropertyFactory
import org.maplibre.android.style.sources.GeoJsonSource
import org.maplibre.geojson.Feature
import org.maplibre.geojson.FeatureCollection
import org.maplibre.geojson.LineString
import org.maplibre.geojson.Point

/** OpenFreeMap vector style: free, no key, OSM data. */
private const val STYLE_URL = "https://tiles.openfreemap.org/styles/liberty"
private val UAE_CENTER = LatLng(24.9, 55.0)

/**
 * Trip map: tap to set the start, tap again to set the destination. Shows the routed polyline and
 * the toll gates it crosses. In previews a placeholder is drawn instead of the map.
 */
@Composable
fun RouteMap(
    from: LatLon?,
    to: LatLon?,
    polyline: List<LatLon>,
    chargedGates: List<TollGate>,
    onTap: (LatLon) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (LocalInspectionMode.current) {
        Box(modifier.background(SayyaraTheme.colors.nested), contentAlignment = Alignment.Center) {
            Text(stringResource(R.string.route_map_hint), style = MaterialTheme.typography.bodySmall)
        }
        return
    }
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val tap by rememberUpdatedState(onTap)
    var map by remember { mutableStateOf<MapLibreMap?>(null) }
    var style by remember { mutableStateOf<Style?>(null) }
    val routeColor = MaterialTheme.colorScheme.primary.toArgb()
    val startColor = SayyaraTheme.colors.success.toArgb()
    val endColor = SayyaraTheme.colors.alert.toArgb()
    val gateColor = MaterialTheme.colorScheme.secondary.toArgb()

    val mapView = remember {
        MapLibre.getInstance(context)
        MapView(context).apply {
            onCreate(null)
            getMapAsync { m ->
                m.cameraPosition = CameraPosition.Builder().target(UAE_CENTER).zoom(7.0).build()
                m.uiSettings.isRotateGesturesEnabled = false
                m.addOnMapClickListener { p -> tap(LatLon(p.latitude, p.longitude)); true }
                m.setStyle(Style.Builder().fromUri(STYLE_URL)) { s ->
                    s.addSource(GeoJsonSource(SRC_ROUTE))
                    s.addSource(GeoJsonSource(SRC_POINTS))
                    s.addLayer(
                        LineLayer(LYR_ROUTE, SRC_ROUTE).withProperties(
                            PropertyFactory.lineColor(routeColor),
                            PropertyFactory.lineWidth(5f),
                        ),
                    )
                    s.addLayer(
                        CircleLayer(LYR_POINTS, SRC_POINTS).withProperties(
                            PropertyFactory.circleColor(Expression.toColor(Expression.get("color"))),
                            PropertyFactory.circleRadius(7f),
                            PropertyFactory.circleStrokeColor(Color.White.toArgb()),
                            PropertyFactory.circleStrokeWidth(2f),
                        ),
                    )
                    map = m
                    style = s
                }
            }
        }
    }

    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> mapView.onStart()
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                Lifecycle.Event.ON_STOP -> mapView.onStop()
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            mapView.onDestroy()
        }
    }

    AndroidView(factory = { mapView }, modifier = modifier) {
        val s = style ?: return@AndroidView
        val m = map ?: return@AndroidView
        val points = buildList {
            chargedGates.forEach { add(point(LatLon(it.lat, it.lon), gateColor)) }
            from?.let { add(point(it, startColor)) }
            to?.let { add(point(it, endColor)) }
        }
        s.getSourceAs<GeoJsonSource>(SRC_POINTS)?.setGeoJson(FeatureCollection.fromFeatures(points))
        val line = if (polyline.size >= 2) {
            Feature.fromGeometry(LineString.fromLngLats(polyline.map { Point.fromLngLat(it.lon, it.lat) }))
        } else {
            null
        }
        s.getSourceAs<GeoJsonSource>(SRC_ROUTE)?.setGeoJson(FeatureCollection.fromFeatures(listOfNotNull(line)))
        val bounds = (polyline.ifEmpty { listOfNotNull(from, to) })
        if (bounds.size >= 2) {
            val b = LatLngBounds.Builder().apply { bounds.forEach { include(LatLng(it.lat, it.lon)) } }.build()
            m.easeCamera(CameraUpdateFactory.newLatLngBounds(b, 64))
        }
    }
}

private fun point(p: LatLon, color: Int): Feature =
    Feature.fromGeometry(Point.fromLngLat(p.lon, p.lat)).apply {
        addStringProperty("color", String.format(java.util.Locale.US, "#%06X", color and 0xFFFFFF))
    }

private const val SRC_ROUTE = "route-src"
private const val SRC_POINTS = "points-src"
private const val LYR_ROUTE = "route-line"
private const val LYR_POINTS = "route-points"
