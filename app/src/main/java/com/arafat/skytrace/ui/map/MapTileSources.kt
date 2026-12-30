package com.arafat.skytrace.ui.map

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
        "EsriWorldDarkGrayBase",
        0,
        16,
        256,
        "",
        arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Base/MapServer/tile/")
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
        "EsriWorldLightGrayBase",
        0,
        16,
        256,
        "",
        arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Light_Gray_Base/MapServer/tile/")
    ) {
        override fun getTileURLString(pMapTileIndex: Long): String {
            return baseUrl +
                MapTileIndex.getZoom(pMapTileIndex) + "/" +
                MapTileIndex.getY(pMapTileIndex) + "/" +
                MapTileIndex.getX(pMapTileIndex)
        }
    }

    val ESRI_SATELLITE: ITileSource = object : OnlineTileSourceBase(
        "EsriWorldImagery",
        0,
        18,
        256,
        "",
        arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/")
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

    fun forLayer(layer: MapLayer): ITileSource = when (layer) {
        MapLayer.DARK_RADAR -> ESRI_DARK_GRAY
        MapLayer.LIGHT_CANVAS -> ESRI_LIGHT_GRAY
        MapLayer.STANDARD_OSM -> TileSourceFactory.MAPNIK
        MapLayer.TERRAIN -> OPEN_TOPO
        MapLayer.SATELLITE -> ESRI_SATELLITE
    }
}
