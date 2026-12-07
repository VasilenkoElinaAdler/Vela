package com.velaelina.cards

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.security.MessageDigest
import org.json.JSONArray
import org.json.JSONObject

internal data class M03Layer(val bitmap: ImageBitmap, val origin: Offset) {
    val center: Offset get() = origin + Offset(bitmap.width / 2f, bitmap.height / 2f)
}

internal class M03Artwork private constructor(
    val background: M03Layer,
    val ring: M03Layer,
    val windCircle: M03Layer,
    val arrows: M03Layer,
    val zones: List<M03Zone>
) {
    companion object {
        fun load(context: Context): M03Artwork? = runCatching {
            val assets = context.assets
            fun read(name: String): ByteArray =
                assets.open("missions/m03/$name").use { it.readBytes() }

            val layout = JSONObject(read("layers.json").decodeToString())
            checkFrame(layout)
            val entries = layout.getJSONObject("layers")
            fun layer(key: String, expectedName: String): M03Layer {
                val metadata = entries.getJSONObject(key)
                require(metadata.getString("file") == expectedName)
                val bytes = read(expectedName)
                require(bytes.size == metadata.getInt("bytes"))
                val hash = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
                require(hash == metadata.getString("sha256"))
                val bitmap = requireNotNull(BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
                val dimensions = metadata.getJSONArray("size_px")
                require(bitmap.width == dimensions.getInt(0) && bitmap.height == dimensions.getInt(1))
                val layerOrigin = metadata.getJSONArray("offset_px").toOffset()
                require(layerOrigin.x >= 0f && layerOrigin.y >= 0f &&
                    layerOrigin.x + bitmap.width <= m03Canvas.width &&
                    layerOrigin.y + bitmap.height <= m03Canvas.height)
                return M03Layer(bitmap.asImageBitmap(), layerOrigin)
            }

            val zoneMetadata = JSONObject(read("hit_zones.json").decodeToString())
            checkFrame(zoneMetadata)
            require(zoneMetadata.getInt("schema") == 1)
            val entriesByBoat = zoneMetadata.getJSONArray("zones")
            val zones = List(entriesByBoat.length()) { index ->
                val zone = entriesByBoat.getJSONObject(index)
                val vertices = zone.getJSONArray("polygon_px")
                require(vertices.length() >= 3)
                val points = List(vertices.length()) { vertices.getJSONArray(it).toOffset() }
                require(points.all { it.x in 0f..m03Canvas.width && it.y in 0f..m03Canvas.height })
                val result = M03Zone(zone.getString("id"), zone.getJSONArray("anchor_px").toOffset(), points)
                require(result.contains(result.anchor))
                result
            }
            require(zones.size == m03BoatIds.size && zones.map { it.id }.toSet() == m03BoatIds)
            M03Artwork(
                background = layer("background", "background_optimized.webp"),
                ring = layer("boats_ring", "boats_ring.webp"),
                windCircle = layer("wind_circle", "wind_circle.webp"),
                arrows = layer("wind_arrows", "wind_arrows.webp"),
                zones = zones
            )
        }.getOrNull()

        private fun checkFrame(metadata: JSONObject) {
            val bounds = metadata.getJSONArray("canvas_px").toOffset()
            require(bounds == Offset(m03Canvas.width, m03Canvas.height))
            require(metadata.getJSONArray("pivot_px").toOffset() == m03Pivot)
        }

        private fun JSONArray.toOffset(): Offset =
            Offset(getDouble(0).toFloat(), getDouble(1).toFloat())
    }
}
