package com.typecraft.ime

import android.graphics.PointF
import android.graphics.RectF
import kotlin.math.abs
import kotlin.math.hypot

data class KeyHitbox(val label: String, val rect: RectF, val hint: String? = null) {
    val cx: Float get() = rect.centerX()
    val cy: Float get() = rect.centerY()
}

object GlideDecoder {
    private const val RESAMPLE_COUNT = 18

    private fun pathLength(pts: List<PointF>): Float {
        var total = 0f
        for (i in 1 until pts.size) {
            total += hypot(pts[i].x - pts[i - 1].x, pts[i].y - pts[i - 1].y)
        }
        return total
    }

    private fun resample(pts: List<PointF>): List<PointF> {
        if (pts.isEmpty()) return emptyList()
        if (pts.size == 1) return List(RESAMPLE_COUNT) { PointF(pts[0].x, pts[0].y) }
        val total = pathLength(pts)
        if (total < 1f) return List(RESAMPLE_COUNT) { PointF(pts[0].x, pts[0].y) }

        val step = total / (RESAMPLE_COUNT - 1)
        val out = mutableListOf(PointF(pts[0].x, pts[0].y))
        var accum = 0f
        var prev = pts[0]
        var i = 1
        while (i < pts.size && out.size < RESAMPLE_COUNT) {
            val curr = pts[i]
            val d = hypot(curr.x - prev.x, curr.y - prev.y)
            if (accum + d >= step && d > 0f) {
                val t = (step - accum) / d
                val np = PointF(prev.x + t * (curr.x - prev.x), prev.y + t * (curr.y - prev.y))
                out.add(np)
                prev = np
                accum = 0f
            } else {
                accum += d
                prev = curr
                i++
            }
        }
        while (out.size < RESAMPLE_COUNT) {
            out.add(PointF(pts.last().x, pts.last().y))
        }
        return out
    }

    fun decode(path: List<PointF>, keys: List<KeyHitbox>, vocab: List<String>): List<String> {
        if (path.size < 3 || keys.isEmpty()) return emptyList()
        val inputLen = pathLength(path)
        if (inputLen < 40f) return emptyList()

        val keyMap = keys.filter { it.label.length == 1 }.associateBy { it.label.lowercase() }
        val inputSampled = resample(path)
        val start = path.first()
        val end = path.last()
        val maxEndpointDist = keys.filter { it.label.length == 1 }.map { it.rect.width() }.average().toFloat() * 2.2f

        val results = mutableListOf<Pair<String, Float>>()
        for (word in vocab) {
            if (word.length < 2) continue
            val pts = mutableListOf<PointF>()
            var prevCh: Char? = null
            var valid = true
            for (ch in word.lowercase()) {
                if (ch == prevCh) continue
                prevCh = ch
                val key = keyMap[ch.toString()]
                if (key == null) {
                    valid = false
                    break
                }
                pts.add(PointF(key.cx, key.cy))
            }
            if (!valid || pts.isEmpty()) continue

            val dStart = hypot(start.x - pts.first().x, start.y - pts.first().y)
            val dEnd = hypot(end.x - pts.last().x, end.y - pts.last().y)
            if (dStart > maxEndpointDist || dEnd > maxEndpointDist) continue

            val wordSampled = resample(pts)
            var shapeDist = 0f
            for (i in 0 until RESAMPLE_COUNT) {
                shapeDist += hypot(inputSampled[i].x - wordSampled[i].x, inputSampled[i].y - wordSampled[i].y)
            }
            shapeDist /= RESAMPLE_COUNT
            val score = dStart * 0.6f + dEnd * 0.6f + shapeDist * 1.15f + abs(inputLen - pathLength(pts)) * 0.08f
            results.add(word to score)
        }
        return results.sortedBy { it.second }.take(6).map { it.first }
    }
}
