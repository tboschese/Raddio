package app.raddio.core.util

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.math.min

data class Ring(val xs: FloatArray, val ys: FloatArray)

data class MapRegion(val code: String, val name: String, val rings: List<Ring>)

data class MapTransform(val scale: Float, val originX: Float, val originY: Float)

fun parseSvgPath(d: String): List<Ring> {
    val rings = mutableListOf<Ring>()
    val xs = ArrayList<Float>()
    val ys = ArrayList<Float>()
    var i = 0
    fun flush() {
        if (xs.size >= 3) rings += Ring(xs.toFloatArray(), ys.toFloatArray())
        xs.clear()
        ys.clear()
    }
    fun readNum(): Float? {
        while (i < d.length && (d[i].isWhitespace() || d[i] == ',')) i++
        if (i >= d.length) return null
        val start = i
        if (d[i] == '-' || d[i] == '+') i++
        var dot = false
        var digits = false
        while (i < d.length) {
            val c = d[i]
            if (c.isDigit()) {
                digits = true
                i++
            } else if (c == '.' && !dot) {
                dot = true
                i++
            } else break
        }
        if (!digits) return null
        return d.substring(start, i).toFloatOrNull()
    }
    while (i < d.length) {
        when (d[i]) {
            'M' -> {
                flush()
                i++
                val x = readNum()
                val y = readNum()
                if (x != null && y != null) {
                    xs += x
                    ys += y
                }
            }
            'L' -> {
                i++
                while (true) {
                    val mark = i
                    val x = readNum() ?: break
                    val y = readNum()
                    if (y == null) {
                        i = mark
                        break
                    }
                    xs += x
                    ys += y
                }
            }
            'Z', 'z' -> {
                flush()
                i++
            }
            else -> i++
        }
    }
    flush()
    return rings
}

fun ringContains(xs: FloatArray, ys: FloatArray, x: Float, y: Float): Boolean {
    var inside = false
    var j = xs.lastIndex
    for (i in xs.indices) {
        val yi = ys[i]
        val yj = ys[j]
        val xi = xs[i]
        val xj = xs[j]
        val crosses = (yi > y) != (yj > y)
        if (crosses && x < (xj - xi) * (y - yi) / (yj - yi) + xi) inside = !inside
        j = i
    }
    return inside
}

fun regionContains(region: MapRegion, x: Float, y: Float): Boolean =
    region.rings.any { ringContains(it.xs, it.ys, x, y) }

fun regionSpanOk(region: MapRegion, limit: Float = 300f): Boolean = region.rings.all { ring ->
    val xs = ring.xs
    if (xs.size < 2) return@all true
    for (i in xs.indices) {
        val next = xs[(i + 1) % xs.size]
        if (kotlin.math.abs(xs[i] - next) >= limit) return@all false
    }
    true
}

fun fitTransform(viewW: Float, viewH: Float, zoom: Float, panX: Float, panY: Float): MapTransform {
    val safeW = viewW.coerceAtLeast(1f)
    val safeH = viewH.coerceAtLeast(1f)
    val fit = min(safeW / 1000f, safeH / 500f)
    val scale = fit * zoom.coerceIn(1f, 6f)
    val originX = (safeW - 1000f * scale) / 2f + panX
    val originY = (safeH - 500f * scale) / 2f + panY
    return MapTransform(scale, originX, originY)
}

fun screenToMap(sx: Float, sy: Float, transform: MapTransform): Pair<Float, Float> =
    (sx - transform.originX) / transform.scale to (sy - transform.originY) / transform.scale

@Serializable
private data class MapDto(val code: String, val name: String, val d: String)

private val mapJson = Json { ignoreUnknownKeys = true }

fun parseMap(text: String): List<MapRegion> {
    val rows = mapJson.decodeFromString<List<MapDto>>(text)
    return rows.map { row -> MapRegion(row.code, row.name, parseSvgPath(row.d)) }
}

fun hitCountry(regions: List<MapRegion>, x: Float, y: Float): String? {
    var best: MapRegion? = null
    var bestArea = Float.MAX_VALUE
    for (region in regions) {
        if (!regionContains(region, x, y)) continue
        val area = region.rings.sumOf { ring ->
            val width = (ring.xs.maxOrNull() ?: 0f) - (ring.xs.minOrNull() ?: 0f)
            val height = (ring.ys.maxOrNull() ?: 0f) - (ring.ys.minOrNull() ?: 0f)
            (width * height).toDouble()
        }.toFloat()
        if (area < bestArea) {
            best = region
            bestArea = area
        }
    }
    return best?.code
}
