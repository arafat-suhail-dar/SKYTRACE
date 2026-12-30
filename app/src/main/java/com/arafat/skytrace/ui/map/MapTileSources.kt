package com.arafat.skytrace.ui.map

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import com.arafat.skytrace.data.model.MapLayer
import org.osmdroid.tileprovider.tilesource.ITileSource
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.MapTileIndex

object MapTileSources {

    /**
     * Esri World Dark Gray Base — free, no API key required, crisp aviation dark basemap.
     * ArcGIS tile servers expect /{z}/{y}/{x} order.
     */
    val ESRI_DARK_GRAY: ITileSource = object : OnlineTileSourceBase(
        "EsriDarkGrayV2",
        0,
        16,
        256,
        ".jpg",
        arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Base/MapServer/tile/"),
        "Tiles © Esri"
    ) {
        override fun getTileURLString(pMapTileIndex: Long): String {
            return baseUrl +
                MapTileIndex.getZoom(pMapTileIndex) + "/" +
                MapTileIndex.getY(pMapTileIndex) + "/" +
                MapTileIndex.getX(pMapTileIndex)
        }
    }

    /**
     * Esri World Light Gray Base — free, no API key required, clean minimal light basemap.
     */
    val ESRI_LIGHT_GRAY: ITileSource = object : OnlineTileSourceBase(
        "EsriLightGrayV2",
        0,
        16,
        256,
        ".jpg",
        arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Light_Gray_Base/MapServer/tile/"),
        "Tiles © Esri"
    ) {
        override fun getTileURLString(pMapTileIndex: Long): String {
            return baseUrl +
                MapTileIndex.getZoom(pMapTileIndex) + "/" +
                MapTileIndex.getY(pMapTileIndex) + "/" +
                MapTileIndex.getX(pMapTileIndex)
        }
    }

    val ESRI_SATELLITE: ITileSource = object : OnlineTileSourceBase(
        "EsriImageryV2",
        0,
        18,
        256,
        ".jpg",
        arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/"),
        "Tiles © Esri"
    ) {
        override fun getTileURLString(pMapTileIndex: Long): String {
            return baseUrl +
                MapTileIndex.getZoom(pMapTileIndex) + "/" +
                MapTileIndex.getY(pMapTileIndex) + "/" +
                MapTileIndex.getX(pMapTileIndex)
        }
    }

    /**
     * Transparent borders, country & city labels overlaid cleanly on Esri World Imagery.
     */
    val ESRI_LABELS_OVERLAY: ITileSource = object : OnlineTileSourceBase(
        "EsriBoundariesPlacesV1",
        0,
        16,
        256,
        ".png",
        arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/Reference/World_Boundaries_and_Places/MapServer/tile/"),
        "Labels © Esri"
    ) {
        override fun getTileURLString(pMapTileIndex: Long): String {
            return baseUrl +
                MapTileIndex.getZoom(pMapTileIndex) + "/" +
                MapTileIndex.getY(pMapTileIndex) + "/" +
                MapTileIndex.getX(pMapTileIndex)
        }
    }

    val OPEN_TOPO: ITileSource = XYTileSource(
        "OpenTopoMap",
        0,
        17,
        256,
        ".png",
        arrayOf(
            "https://a.tile.opentopomap.org/",
            "https://b.tile.opentopomap.org/",
            "https://c.tile.opentopomap.org/"
        ),
        "© OpenStreetMap contributors, SRTM | © OpenTopoMap"
    )

    val OSM_NIGHT: ITileSource = XYTileSource(
        "OSMNightChart",
        0,
        19,
        256,
        ".png",
        arrayOf("https://tile.openstreetmap.org/"),
        "© OpenStreetMap contributors"
    )

    /**
     * Deep navy aviation night-radar color matrix applied to OpenStreetMap tiles
     * for the Night Chart layer (zero API keys, full streets/airports/coastlines!).
     */
    val NIGHT_RADAR_FILTER: ColorMatrixColorFilter by lazy {
        val invert = ColorMatrix(
            floatArrayOf(
                -1f, 0f, 0f, 0f, 255f,
                0f, -1f, 0f, 0f, 255f,
                0f, 0f, -1f, 0f, 255f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        val tintNavy = ColorMatrix(
            floatArrayOf(
                0.55f, 0f, 0f, 0f, 6f,
                0f, 0.70f, 0f, 0f, 14f,
                0f, 0f, 0.96f, 0f, 28f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        tintNavy.preConcat(invert)
        ColorMatrixColorFilter(tintNavy)
    }

    fun forLayer(layer: MapLayer): ITileSource = when (layer) {
        MapLayer.DARK_RADAR -> ESRI_DARK_GRAY
        MapLayer.NIGHT_OSM -> OSM_NIGHT
        MapLayer.LIGHT_CANVAS -> ESRI_LIGHT_GRAY
        MapLayer.STANDARD_OSM -> TileSourceFactory.MAPNIK
        MapLayer.TERRAIN -> OPEN_TOPO
        MapLayer.SATELLITE -> ESRI_SATELLITE
    }

    fun colorFilterFor(layer: MapLayer): ColorMatrixColorFilter? =
        if (layer == MapLayer.NIGHT_OSM) NIGHT_RADAR_FILTER else null

    fun isDarkBase(layer: MapLayer): Boolean =
        layer == MapLayer.DARK_RADAR || layer == MapLayer.NIGHT_OSM || layer == MapLayer.SATELLITE
}
