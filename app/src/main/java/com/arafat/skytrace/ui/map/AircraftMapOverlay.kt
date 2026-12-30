package com.arafat.skytrace.ui.map

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Point
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import com.arafat.skytrace.data.model.AircraftCategory
import com.arafat.skytrace.data.model.AircraftClassifier
import com.arafat.skytrace.data.model.AircraftMetadata
import com.arafat.skytrace.data.model.AircraftRouteInfo
import com.arafat.skytrace.data.model.AircraftState
import com.arafat.skytrace.data.model.AircraftTrackPoint
import com.arafat.skytrace.data.model.Airport
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * High-performance custom osmdroid overlay that renders:
 * - Distinct category-specific aircraft silhouettes (widebody, narrowbody, cargo, regional, bizjet, heli, prop)
 * - Screen-space grid clustering when zoomed out
 * - Airport beacons when enabled
 * - Flight trajectory polyline and origin->destination great-circle route arc
 */
class AircraftMapOverlay(
    private val density: Float,
    private val onAircraftClick: (AircraftState) -> Unit,
    private val onClusterClick: (GeoPoint, Double) -> Unit,
    private val onAirportClick: (Airport) -> Unit
) : Overlay() {

    var aircraft: List<AircraftState> = emptyList()
    var metadataMap: Map<String, AircraftMetadata> = emptyMap()
    var airports: List<Airport> = emptyList()
    var trackPoints: List<AircraftTrackPoint> = emptyList()
    var activeRoute: AircraftRouteInfo? = null
    var selectedIcao24: String? = null
    var showAirports: Boolean = true
    var enableClustering: Boolean = true
    var isDarkBase: Boolean = true

    private val reusePoint = Point()

    private val planePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val planeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.15f * density
        strokeJoin = Paint.Join.ROUND
        color = Color.parseColor("#DD071426")
    }
    private val selectedRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.4f * density
        color = Color.parseColor("#FFFFFFFF")
    }
    private val selectedGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#4038BDF8")
    }
    private val clusterFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#EB0A1C34")
    }
    private val clusterRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.8f * density
        color = Color.parseColor("#FF38BDF8")
    }
    private val clusterTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 11f * density
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 9.5f * density
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    }
    private val labelBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val airportPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#F59E0B")
    }
    private val airportRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.4f * density
        color = Color.parseColor("#FF071426")
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.parseColor("#FF38BDF8")
    }
    private val routePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        strokeCap = Paint.Cap.ROUND
        color = Color.parseColor("#BB38BDF8")
        pathEffect = DashPathEffect(floatArrayOf(8f * density, 6f * density), 0f)
    }
    private val routeEndpointPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#FF38BDF8")
    }

    // Distinct aviation vector silhouettes pointing North (0°)
    private val narrowbodyPath = Path().apply {
        val s = density
        moveTo(0f, -11.5f * s)
        lineTo(1.6f * s, -4.2f * s)
        lineTo(9.8f * s, 1.5f * s)
        lineTo(9.8f * s, 3.8f * s)
        lineTo(1.7f * s, 1.2f * s)
        lineTo(1.5f * s, 6.8f * s)
        lineTo(4.6f * s, 9.2f * s)
        lineTo(4.6f * s, 10.6f * s)
        lineTo(0f, 9.1f * s)
        lineTo(-4.6f * s, 10.6f * s)
        lineTo(-4.6f * s, 9.2f * s)
        lineTo(-1.5f * s, 6.8f * s)
        lineTo(-1.7f * s, 1.2f * s)
        lineTo(-9.8f * s, 3.8f * s)
        lineTo(-9.8f * s, 1.5f * s)
        lineTo(-1.6f * s, -4.2f * s)
        close()
    }

    private val widebodyPath = Path().apply {
        val s = density
        moveTo(0f, -13.5f * s)
        lineTo(2.1f * s, -5.0f * s)
        lineTo(12.2f * s, 1.8f * s)
        lineTo(12.2f * s, 4.4f * s)
        lineTo(2.1f * s, 1.6f * s)
        lineTo(1.9f * s, 7.6f * s)
        lineTo(5.6f * s, 10.2f * s)
        lineTo(5.6f * s, 11.8f * s)
        lineTo(0f, 10.0f * s)
        lineTo(-5.6f * s, 11.8f * s)
        lineTo(-5.6f * s, 10.2f * s)
        lineTo(-1.9f * s, 7.6f * s)
        lineTo(-2.1f * s, 1.6f * s)
        lineTo(-12.2f * s, 4.4f * s)
        lineTo(-12.2f * s, 1.8f * s)
        lineTo(-2.1f * s, -5.0f * s)
        close()
    }

    private val propPath = Path().apply {
        val s = density
        moveTo(0f, -9.5f * s)
        lineTo(1.3f * s, -2.5f * s)
        lineTo(9.2f * s, -0.8f * s)
        lineTo(9.2f * s, 1.4f * s)
        lineTo(1.3f * s, 1.2f * s)
        lineTo(1.1f * s, 6.2f * s)
        lineTo(3.8f * s, 7.6f * s)
        lineTo(3.8f * s, 8.9f * s)
        lineTo(0f, 8.0f * s)
        lineTo(-3.8f * s, 8.9f * s)
        lineTo(-3.8f * s, 7.6f * s)
        lineTo(-1.1f * s, 6.2f * s)
        lineTo(-1.3f * s, 1.2f * s)
        lineTo(-9.2f * s, 1.4f * s)
        lineTo(-9.2f * s, -0.8f * s)
        lineTo(-1.3f * s, -2.5f * s)
        close()
    }

    private val heliPath = Path().apply {
        val s = density
        // Body
        addOval(RectF(-2.6f * s, -5.5f * s, 2.6f * s, 3.5f * s), Path.Direction.CW)
        // Tail boom
        addRect(RectF(-0.9f * s, 3.0f * s, 0.9f * s, 9.8f * s), Path.Direction.CW)
        addRect(RectF(-2.8f * s, 8.4f * s, 2.8f * s, 9.8f * s), Path.Direction.CW)
        // Rotor blades
        addRect(RectF(-9.0f * s, -1.7f * s, 9.0f * s, -0.3f * s), Path.Direction.CW)
        addRect(RectF(-0.7f * s, -9.8f * s, 0.7f * s, 7.8f * s), Path.Direction.CW)
    }

    private val bizjetPath = Path().apply {
        val s = density
        moveTo(0f, -10.5f * s)
        lineTo(1.2f * s, -3.0f * s)
        lineTo(8.2f * s, 2.6f * s)
        lineTo(8.2f * s, 4.3f * s)
        lineTo(1.2f * s, 2.0f * s)
        lineTo(1.1f * s, 6.8f * s)
        lineTo(4.0f * s, 8.5f * s)
        lineTo(4.0f * s, 9.6f * s)
        lineTo(0f, 8.4f * s)
        lineTo(-4.0f * s, 9.6f * s)
        lineTo(-4.0f * s, 8.5f * s)
        lineTo(-1.1f * s, 6.8f * s)
        lineTo(-1.2f * s, 2.0f * s)
        lineTo(-8.2f * s, 4.3f * s)
        lineTo(-8.2f * s, 2.6f * s)
        lineTo(-1.2f * s, -3.0f * s)
        close()
    }

    private val quadJetPath = Path().apply {
        val s = density
        moveTo(0f, -14.2f * s)
        lineTo(2.3f * s, -5.2f * s)
        lineTo(13.2f * s, 2.0f * s)
        lineTo(13.2f * s, 4.8f * s)
        lineTo(2.3f * s, 1.8f * s)
        lineTo(2.1f * s, 8.0f * s)
        lineTo(6.0f * s, 10.6f * s)
        lineTo(6.0f * s, 12.2f * s)
        lineTo(0f, 10.4f * s)
        lineTo(-6.0f * s, 12.2f * s)
        lineTo(-6.0f * s, 10.6f * s)
        lineTo(-2.1f * s, 8.0f * s)
        lineTo(-2.3f * s, 1.8f * s)
        lineTo(-13.2f * s, 4.8f * s)
        lineTo(-13.2f * s, 2.0f * s)
        lineTo(-2.3f * s, -5.2f * s)
        close()
        // 4 engine pods
        addRect(RectF(-6.2f * s, -2.5f * s, -4.7f * s, 0.8f * s), Path.Direction.CW)
        addRect(RectF(-10.0f * s, -0.3f * s, -8.6f * s, 2.6f * s), Path.Direction.CW)
        addRect(RectF(4.7f * s, -2.5f * s, 6.2f * s, 0.8f * s), Path.Direction.CW)
        addRect(RectF(8.6f * s, -0.3f * s, 10.0f * s, 2.6f * s), Path.Direction.CW)
    }

    private val militaryPath = Path().apply {
        val s = density
        moveTo(0f, -12.5f * s)
        lineTo(1.8f * s, -3.5f * s)
        lineTo(9.8f * s, 5.2f * s)
        lineTo(9.8f * s, 7.2f * s)
        lineTo(1.9f * s, 5.6f * s)
        lineTo(1.8f * s, 8.4f * s)
        lineTo(4.5f * s, 10.4f * s)
        lineTo(4.5f * s, 11.6f * s)
        lineTo(0f, 10.4f * s)
        lineTo(-4.5f * s, 11.6f * s)
        lineTo(-4.5f * s, 10.4f * s)
        lineTo(-1.8f * s, 8.4f * s)
        lineTo(-1.9f * s, 5.6f * s)
        lineTo(-9.8f * s, 7.2f * s)
        lineTo(-9.8f * s, 5.2f * s)
        lineTo(-1.8f * s, -3.5f * s)
        close()
    }

    private val gliderPath = Path().apply {
        val s = density
        moveTo(0f, -8.5f * s)
        lineTo(0.8f * s, -2.0f * s)
        lineTo(13.5f * s, -2.0f * s)
        lineTo(13.5f * s, -0.6f * s)
        lineTo(0.8f * s, -0.6f * s)
        lineTo(0.7f * s, 8.0f * s)
        lineTo(3.2f * s, 8.0f * s)
        lineTo(3.2f * s, 9.2f * s)
        lineTo(-3.2f * s, 9.2f * s)
        lineTo(-3.2f * s, 8.0f * s)
        lineTo(-0.7f * s, 8.0f * s)
        lineTo(-0.8f * s, -0.6f * s)
        lineTo(-13.5f * s, -0.6f * s)
        lineTo(-13.5f * s, -2.0f * s)
        lineTo(-0.8f * s, -2.0f * s)
        close()
    }

    private val dronePath = Path().apply {
        val s = density
        moveTo(0f, -7.0f * s)
        lineTo(1.2f * s, -1.8f * s)
        lineTo(11.5f * s, -1.8f * s)
        lineTo(11.5f * s, 0.2f * s)
        lineTo(1.2f * s, 0.2f * s)
        lineTo(1.1f * s, 6.2f * s)
        lineTo(4.6f * s, 9.2f * s)
        lineTo(3.6f * s, 10.2f * s)
        lineTo(0f, 7.6f * s)
        lineTo(-3.6f * s, 10.2f * s)
        lineTo(-4.6f * s, 9.2f * s)
        lineTo(-1.1f * s, 6.2f * s)
        lineTo(-1.2f * s, 0.2f * s)
        lineTo(-11.5f * s, 0.2f * s)
        lineTo(-11.5f * s, -1.8f * s)
        lineTo(-1.2f * s, -1.8f * s)
        close()
    }

    private val quadJetCodes = setOf(
        "A388", "B741", "B742", "B743", "B744", "B748", "B74F", "B74S", "B74R",
        "A342", "A343", "A345", "A346", "IL96", "IL86", "A124", "A400", "C17", "IL76", "B703"
    )
    private val militaryCodes = setOf(
        "F16", "F15", "F18", "F22", "F35", "EUFI", "RFAL", "SU27", "SU30", "SU35", "MG29", "MIR2", "TEJA", "M346"
    )

    private data class RenderedAircraft(val state: AircraftState, val x: Float, val y: Float)
    private data class RenderedCluster(val center: GeoPoint, val x: Float, val y: Float, val count: Int)
    private data class RenderedAirport(val airport: Airport, val x: Float, val y: Float)

    private var lastAircraftHits: List<RenderedAircraft> = emptyList()
    private var lastClusterHits: List<RenderedCluster> = emptyList()
    private var lastAirportHits: List<RenderedAirport> = emptyList()

    override fun draw(canvas: Canvas, mapView: MapView, shadow: Boolean) {
        if (shadow) return
        val width = mapView.width
        val height = mapView.height
        if (width <= 0 || height <= 0) return

        val proj = mapView.projection ?: return
        val zoom = mapView.zoomLevelDouble
        val pad = 52f * density

        // 0. Great-circle route arc (if activeRoute has endpoints)
        val route = activeRoute
        if (route != null && route.hasCoordinates) {
            val arcPoints = greatCirclePoints(
                route.originLat!!,
                route.originLon!!,
                route.destinationLat!!,
                route.destinationLon!!,
                segments = 36
            )
            val routePath = Path()
            arcPoints.forEachIndexed { idx, gp ->
                proj.toPixels(gp, reusePoint)
                if (idx == 0) routePath.moveTo(reusePoint.x.toFloat(), reusePoint.y.toFloat())
                else routePath.lineTo(reusePoint.x.toFloat(), reusePoint.y.toFloat())
            }
            canvas.drawPath(routePath, routePaint)

            // Draw endpoint dots & IATA labels
            listOf(
                Triple(route.originLat, route.originLon, route.originIata),
                Triple(route.destinationLat, route.destinationLon, route.destinationIata)
            ).forEach { (lat, lon, iata) ->
                proj.toPixels(GeoPoint(lat, lon), reusePoint)
                val ex = reusePoint.x.toFloat()
                val ey = reusePoint.y.toFloat()
                canvas.drawCircle(ex, ey, 5.5f * density, routeEndpointPaint)
                canvas.drawCircle(ex, ey, 5.5f * density, airportRingPaint)
                if (!iata.isNullOrBlank()) {
                    labelPaint.color = Color.WHITE
                    labelBgPaint.color = Color.parseColor("#D9071426")
                    val tw = labelPaint.measureText(iata)
                    val rect = RectF(ex - tw / 2f - 4f * density, ey - 20f * density, ex + tw / 2f + 4f * density, ey - 7f * density)
                    canvas.drawRoundRect(rect, 4f * density, 4f * density, labelBgPaint)
                    canvas.drawText(iata, ex - tw / 2f, ey - 10.5f * density, labelPaint)
                }
            }
        }

        // 1. Track polyline (if selected aircraft track loaded)
        if (trackPoints.size >= 2) {
            val path = Path()
            trackPoints.forEachIndexed { idx, wp ->
                proj.toPixels(GeoPoint(wp.latitude, wp.longitude), reusePoint)
                if (idx == 0) path.moveTo(reusePoint.x.toFloat(), reusePoint.y.toFloat())
                else path.lineTo(reusePoint.x.toFloat(), reusePoint.y.toFloat())
            }
            canvas.drawPath(path, trackPaint)
        }

        // 2. Airports layer
        val airportHits = mutableListOf<RenderedAirport>()
        if (showAirports && zoom >= 4.0) {
            labelPaint.color = if (isDarkBase) Color.parseColor("#FDE68A") else Color.parseColor("#92400E")
            labelBgPaint.color = if (isDarkBase) Color.parseColor("#BA071426") else Color.parseColor("#E6F8FAFC")
            for (ap in airports) {
                proj.toPixels(GeoPoint(ap.latitude, ap.longitude), reusePoint)
                val x = reusePoint.x.toFloat()
                val y = reusePoint.y.toFloat()
                if (x < -pad || x > width + pad || y < -pad || y > height + pad) continue
                val r = if (zoom >= 7.0) 4.6f * density else 3.2f * density
                canvas.drawCircle(x, y, r, airportPaint)
                canvas.drawCircle(x, y, r, airportRingPaint)
                if (zoom >= 5.6) {
                    val text = ap.iata
                    val tw = labelPaint.measureText(text)
                    val rect = RectF(x + r + 3f, y - 7.5f * density, x + r + tw + 9f, y + 4.5f * density)
                    canvas.drawRoundRect(rect, 4f * density, 4f * density, labelBgPaint)
                    canvas.drawText(text, x + r + 6f, y + 1.8f * density, labelPaint)
                }
                airportHits.add(RenderedAirport(ap, x, y))
            }
        }
        lastAirportHits = airportHits

        // 3. Aircraft clustering & markers
        val acHits = mutableListOf<RenderedAircraft>()
        val clHits = mutableListOf<RenderedCluster>()
        val shouldCluster = enableClustering && zoom < 6.4 && aircraft.size > 60

        if (shouldCluster) {
            val cellSize = 62f * density
            val buckets = HashMap<Long, MutableList<Pair<AircraftState, Pair<Float, Float>>>>()
            for (ac in aircraft) {
                val lat = ac.latitude ?: continue
                val lon = ac.longitude ?: continue
                proj.toPixels(GeoPoint(lat, lon), reusePoint)
                val x = reusePoint.x.toFloat()
                val y = reusePoint.y.toFloat()
                if (ac.icao24.equals(selectedIcao24, ignoreCase = true)) {
                    acHits.add(RenderedAircraft(ac, x, y))
                    continue
                }
                if (x < -pad || x > width + pad || y < -pad || y > height + pad) continue
                val bx = (x / cellSize).toInt()
                val by = (y / cellSize).toInt()
                val key = (bx.toLong() shl 32) or (by.toLong() and 0xffffffffL)
                buckets.getOrPut(key) { mutableListOf() }.add(ac to (x to y))
            }
            for (items in buckets.values) {
                if (items.size == 1) {
                    val (ac, xy) = items[0]
                    acHits.add(RenderedAircraft(ac, xy.first, xy.second))
                } else {
                    val avgX = items.map { it.second.first }.average().toFloat()
                    val avgY = items.map { it.second.second }.average().toFloat()
                    val avgLat = items.mapNotNull { it.first.latitude }.average()
                    val avgLon = items.mapNotNull { it.first.longitude }.average()
                    clHits.add(RenderedCluster(GeoPoint(avgLat, avgLon), avgX, avgY, items.size))
                }
            }
        } else {
            for (ac in aircraft) {
                val lat = ac.latitude ?: continue
                val lon = ac.longitude ?: continue
                proj.toPixels(GeoPoint(lat, lon), reusePoint)
                val x = reusePoint.x.toFloat()
                val y = reusePoint.y.toFloat()
                if (x < -pad || x > width + pad || y < -pad || y > height + pad) continue
                acHits.add(RenderedAircraft(ac, x, y))
            }
        }

        // Draw clusters
        for (cl in clHits) {
            val radius = (14f + (cl.count.coerceAtMost(220) / 28f)) * density
            canvas.drawCircle(cl.x, cl.y, radius, clusterFillPaint)
            canvas.drawCircle(cl.x, cl.y, radius, clusterRingPaint)
            val textY = cl.y - (clusterTextPaint.descent() + clusterTextPaint.ascent()) / 2f
            canvas.drawText(cl.count.toString(), cl.x, textY, clusterTextPaint)
        }
        lastClusterHits = clHits

        // Draw aircraft (selected last so it stays on top)
        val sortedHits = acHits.sortedBy { if (it.state.icao24.equals(selectedIcao24, true)) 1 else 0 }
        labelPaint.color = if (isDarkBase) Color.WHITE else Color.parseColor("#0B1F3A")
        labelBgPaint.color = if (isDarkBase) Color.parseColor("#C2071426") else Color.parseColor("#E0F8FAFC")

        for (hit in sortedHits) {
            val ac = hit.state
            val meta = metadataMap[ac.icao24.lowercase()]
            val category = meta?.category?.takeIf { it != AircraftCategory.OTHER }
                ?: AircraftClassifier.classify(meta?.icaoTypeCode, meta?.model, meta?.operatorName, ac.category)
            val isSelected = ac.icao24.equals(selectedIcao24, ignoreCase = true)

            if (isSelected) {
                canvas.drawCircle(hit.x, hit.y, 19f * density, selectedGlowPaint)
                canvas.drawCircle(hit.x, hit.y, 15f * density, selectedRingPaint)
            }

            planePaint.color = markerColorInt(ac)
            val typeCode = meta?.icaoTypeCode?.trim()?.uppercase().orEmpty()
            val silhouette = when {
                typeCode in quadJetCodes -> quadJetPath
                typeCode in militaryCodes || ac.category == 7 -> militaryPath
                ac.category == 9 -> gliderPath
                ac.category == 14 -> dronePath
                category == AircraftCategory.WIDEBODY || category == AircraftCategory.CARGO -> widebodyPath
                category == AircraftCategory.REGIONAL || category == AircraftCategory.LIGHT_GA -> propPath
                category == AircraftCategory.HELICOPTER -> heliPath
                category == AircraftCategory.BUSINESS -> bizjetPath
                else -> narrowbodyPath
            }

            canvas.save()
            canvas.translate(hit.x, hit.y)
            canvas.rotate((ac.trueTrackDeg ?: 0.0).toFloat())
            val scale = when {
                isSelected -> 1.18f
                zoom >= 8.5 -> 1.04f
                zoom >= 6.5 -> 0.92f
                else -> 0.80f
            }
            canvas.scale(scale, scale)
            canvas.drawPath(silhouette, planePaint)
            canvas.drawPath(silhouette, planeStrokePaint)
            canvas.restore()

            if (zoom >= 7.6 || isSelected) {
                val typeSuffix = meta?.icaoTypeCode?.takeIf { it.isNotBlank() && isSelected }?.let { " · $it" } ?: ""
                val text = ac.displayCallsign + typeSuffix
                val tw = labelPaint.measureText(text)
                val topOffset = if (isSelected) 20f * density else 13f * density
                val rect = RectF(
                    hit.x - tw / 2f - 4.5f * density,
                    hit.y + topOffset,
                    hit.x + tw / 2f + 4.5f * density,
                    hit.y + topOffset + 13f * density
                )
                canvas.drawRoundRect(rect, 4f * density, 4f * density, labelBgPaint)
                canvas.drawText(text, hit.x - tw / 2f, hit.y + topOffset + 9.5f * density, labelPaint)
            }
        }
        lastAircraftHits = sortedHits
    }

    override fun onSingleTapConfirmed(e: MotionEvent, mapView: MapView): Boolean {
        val tapX = e.x
        val tapY = e.y
        val hitRadius = 26f * density

        var bestAc: RenderedAircraft? = null
        var bestAcDist = hitRadius
        for (hit in lastAircraftHits) {
            val d = hypot(tapX - hit.x, tapY - hit.y)
            if (d < bestAcDist) {
                bestAcDist = d
                bestAc = hit
            }
        }
        if (bestAc != null) {
            onAircraftClick(bestAc.state)
            return true
        }

        for (cl in lastClusterHits) {
            val d = hypot(tapX - cl.x, tapY - cl.y)
            if (d < 28f * density) {
                onClusterClick(cl.center, (mapView.zoomLevelDouble + 2.0).coerceAtMost(12.0))
                return true
            }
        }

        var bestAp: RenderedAirport? = null
        var bestApDist = 20f * density
        for (hit in lastAirportHits) {
            val d = hypot(tapX - hit.x, tapY - hit.y)
            if (d < bestApDist) {
                bestApDist = d
                bestAp = hit
            }
        }
        if (bestAp != null) {
            onAirportClick(bestAp.airport)
            return true
        }

        return false
    }

    private fun markerColorInt(aircraft: AircraftState): Int {
        if (aircraft.onGround) return Color.parseColor("#94A3B8")
        val altM = aircraft.effectiveAltitudeM ?: return Color.parseColor("#38BDF8")
        return when {
            altM < 3048.0 -> Color.parseColor("#38BDF8")
            altM < 7620.0 -> Color.parseColor("#0EA5E9")
            altM < 10668.0 -> Color.parseColor("#818CF8")
            else -> Color.parseColor("#FBBF24")
        }
    }

    private fun greatCirclePoints(
        lat1Deg: Double,
        lon1Deg: Double,
        lat2Deg: Double,
        lon2Deg: Double,
        segments: Int
    ): List<GeoPoint> {
        val lat1 = Math.toRadians(lat1Deg)
        val lon1 = Math.toRadians(lon1Deg)
        val lat2 = Math.toRadians(lat2Deg)
        val lon2 = Math.toRadians(lon2Deg)

        val d = 2.0 * Math.asin(
            sqrt(
                sin((lat2 - lat1) / 2.0) * sin((lat2 - lat1) / 2.0) +
                    cos(lat1) * cos(lat2) * sin((lon2 - lon1) / 2.0) * sin((lon2 - lon1) / 2.0)
            )
        )
        if (d < 1e-6) return listOf(GeoPoint(lat1Deg, lon1Deg), GeoPoint(lat2Deg, lon2Deg))

        val sinD = sin(d)
        val pts = ArrayList<GeoPoint>(segments + 1)
        for (i in 0..segments) {
            val f = i.toDouble() / segments.toDouble()
            val a = sin((1.0 - f) * d) / sinD
            val b = sin(f * d) / sinD
            val x = a * cos(lat1) * cos(lon1) + b * cos(lat2) * cos(lon2)
            val y = a * cos(lat1) * sin(lon1) + b * cos(lat2) * sin(lon2)
            val z = a * sin(lat1) + b * sin(lat2)
            val lat = Math.toDegrees(atan2(z, sqrt(x * x + y * y)))
            val lon = Math.toDegrees(atan2(y, x))
            pts.add(GeoPoint(lat, lon))
        }
        return pts
    }
}
