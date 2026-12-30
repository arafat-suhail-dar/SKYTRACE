package com.arafat.skytrace.ui.map

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Point
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import com.arafat.skytrace.data.model.AircraftState
import com.arafat.skytrace.data.model.AircraftTrackPoint
import com.arafat.skytrace.data.model.Airport
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay
import kotlin.math.hypot

/**
 * High-performance custom osmdroid overlay that renders:
 * - Genuine aircraft markers rotated to their true_track heading
 * - Screen-space grid clustering when zoomed out
 * - Airport beacons when enabled
 * - Optional flight trajectory polyline
 */
class AircraftMapOverlay(
    private val density: Float,
    private val onAircraftClick: (AircraftState) -> Unit,
    private val onClusterClick: (GeoPoint, Double) -> Unit,
    private val onAirportClick: (Airport) -> Unit
) : Overlay() {

    var aircraft: List<AircraftState> = emptyList()
    var airports: List<Airport> = emptyList()
    var trackPoints: List<AircraftTrackPoint> = emptyList()
    var selectedIcao24: String? = null
    var showAirports: Boolean = true
    var enableClustering: Boolean = true
    var isDarkBase: Boolean = true

    private val reusePoint = Point()

    private val planePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val planeStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.2f * density
        color = Color.parseColor("#CC071426")
    }
    private val selectedRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.6f * density
        color = Color.parseColor("#FFFFFFFF")
    }
    private val selectedGlowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#380EA5E9")
    }
    private val clusterFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#E60B1F3A")
    }
    private val clusterRingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        color = Color.parseColor("#FF38BDF8")
    }
    private val clusterTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 11.5f * density
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 10f * density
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
        strokeWidth = 1.5f * density
        color = Color.parseColor("#FF071426")
    }
    private val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        color = Color.parseColor("#FF38BDF8")
    }

    // Reusable jet silhouette pointing North (0°)
    private val jetPath = Path().apply {
        val s = 1.0f * density
        moveTo(0f, -11f * s)
        lineTo(1.7f * s, -4f * s)
        lineTo(9.5f * s, 1.8f * s)
        lineTo(9.5f * s, 4f * s)
        lineTo(1.8f * s, 1.3f * s)
        lineTo(1.6f * s, 6.8f * s)
        lineTo(4.5f * s, 9.2f * s)
        lineTo(4.5f * s, 10.6f * s)
        lineTo(0f, 9f * s)
        lineTo(-4.5f * s, 10.6f * s)
        lineTo(-4.5f * s, 9.2f * s)
        lineTo(-1.6f * s, 6.8f * s)
        lineTo(-1.8f * s, 1.3f * s)
        lineTo(-9.5f * s, 4f * s)
        lineTo(-9.5f * s, 1.8f * s)
        lineTo(-1.7f * s, -4f * s)
        close()
    }

    private data class RenderedAircraft(val state: AircraftState, val x: Float, val y: Float)
    private data class RenderedCluster(val center: GeoPoint, val x: Float, val y: Float, val count: Int)
    private data class RenderedAirport(val airport: Airport, val x: Float, val y: Float)

    private var lastAircraftHits: List<RenderedAircraft> = emptyList()
    private var lastClusterHits: List<RenderedCluster> = emptyList()
    private var lastAirportHits: List<RenderedAirport> = emptyList()

    override fun draw(canvas: Canvas, mapView: MapView, shadow: Boolean) {
        if (shadow) return
        val proj = mapView.projection
        val zoom = mapView.zoomLevelDouble
        val width = mapView.width
        val height = mapView.height
        val pad = 48f * density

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
            labelBgPaint.color = if (isDarkBase) Color.parseColor("#AA071426") else Color.parseColor("#DDF8FAFC")
            for (ap in airports) {
                proj.toPixels(GeoPoint(ap.latitude, ap.longitude), reusePoint)
                val x = reusePoint.x.toFloat()
                val y = reusePoint.y.toFloat()
                if (x < -pad || x > width + pad || y < -pad || y > height + pad) continue
                val r = if (zoom >= 7.0) 5f * density else 3.5f * density
                canvas.drawCircle(x, y, r, airportPaint)
                canvas.drawCircle(x, y, r, airportRingPaint)
                if (zoom >= 5.5) {
                    val text = ap.iata
                    val tw = labelPaint.measureText(text)
                    val rect = RectF(x + r + 3f, y - 8f * density, x + r + tw + 9f, y + 4f * density)
                    canvas.drawRoundRect(rect, 4f * density, 4f * density, labelBgPaint)
                    canvas.drawText(text, x + r + 6f, y + 1.5f * density, labelPaint)
                }
                airportHits.add(RenderedAirport(ap, x, y))
            }
        }
        lastAirportHits = airportHits

        // 3. Aircraft clustering & markers
        val acHits = mutableListOf<RenderedAircraft>()
        val clHits = mutableListOf<RenderedCluster>()
        val shouldCluster = enableClustering && zoom < 6.8 && aircraft.size > 40

        if (shouldCluster) {
            val cellSize = 64f * density
            val buckets = HashMap<Long, MutableList<Pair<AircraftState, Pair<Float, Float>>>>()
            for (ac in aircraft) {
                val lat = ac.latitude ?: continue
                val lon = ac.longitude ?: continue
                // Always draw selected aircraft individually
                if (ac.icao24.equals(selectedIcao24, ignoreCase = true)) {
                    proj.toPixels(GeoPoint(lat, lon), reusePoint)
                    acHits.add(RenderedAircraft(ac, reusePoint.x.toFloat(), reusePoint.y.toFloat()))
                    continue
                }
                proj.toPixels(GeoPoint(lat, lon), reusePoint)
                val x = reusePoint.x.toFloat()
                val y = reusePoint.y.toFloat()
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
            val radius = (15f + (cl.count.coerceAtMost(200) / 25f)) * density
            canvas.drawCircle(cl.x, cl.y, radius, clusterFillPaint)
            canvas.drawCircle(cl.x, cl.y, radius, clusterRingPaint)
            val textY = cl.y - (clusterTextPaint.descent() + clusterTextPaint.ascent()) / 2f
            canvas.drawText(cl.count.toString(), cl.x, textY, clusterTextPaint)
        }
        lastClusterHits = clHits

        // Draw aircraft (selected last so it stays on top)
        val sortedHits = acHits.sortedBy { if (it.state.icao24.equals(selectedIcao24, true)) 1 else 0 }
        labelPaint.color = if (isDarkBase) Color.WHITE else Color.parseColor("#0B1F3A")
        labelBgPaint.color = if (isDarkBase) Color.parseColor("#B3071426") else Color.parseColor("#CCF8FAFC")

        for (hit in sortedHits) {
            val ac = hit.state
            val isSelected = ac.icao24.equals(selectedIcao24, ignoreCase = true)
            if (isSelected) {
                canvas.drawCircle(hit.x, hit.y, 18f * density, selectedGlowPaint)
                canvas.drawCircle(hit.x, hit.y, 14f * density, selectedRingPaint)
            }
            planePaint.color = markerColorInt(ac)
            canvas.save()
            canvas.translate(hit.x, hit.y)
            canvas.rotate((ac.trueTrackDeg ?: 0.0).toFloat())
            val scale = if (isSelected) 1.28f else if (zoom >= 8.0) 1.08f else 0.92f
            canvas.scale(scale, scale)
            canvas.drawPath(jetPath, planePaint)
            canvas.drawPath(jetPath, planeStrokePaint)
            canvas.restore()

            if (zoom >= 7.6 || isSelected) {
                val text = ac.displayCallsign
                val tw = labelPaint.measureText(text)
                val topOffset = if (isSelected) 19f * density else 13f * density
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

        // 1. Check aircraft hits first (top-most)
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

        // 2. Check clusters
        for (cl in lastClusterHits) {
            val d = hypot(tapX - cl.x, tapY - cl.y)
            if (d < 28f * density) {
                onClusterClick(cl.center, (mapView.zoomLevelDouble + 2.0).coerceAtMost(12.0))
                return true
            }
        }

        // 3. Check airports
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
        val altM = aircraft.effectiveAltitudeM ?: return Color.parseColor("#0EA5E9")
        return when {
            altM < 3048.0 -> Color.parseColor("#38BDF8")
            altM < 7620.0 -> Color.parseColor("#0EA5E9")
            altM < 10668.0 -> Color.parseColor("#818CF8")
            else -> Color.parseColor("#FBBF24")
        }
    }
}
