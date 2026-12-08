package com.autoclicker.pro.domain

import android.graphics.Path
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

object HumanizerMath {
    fun clampPoint(x: Float, y: Float, width: Int, height: Int): Pair<Float, Float> {
        val maxX = (width - 1).coerceAtLeast(0).toFloat()
        val maxY = (height - 1).coerceAtLeast(0).toFloat()
        return x.coerceIn(0f, maxX) to y.coerceIn(0f, maxY)
    }

    fun randomizePoint(
        x: Float,
        y: Float,
        config: AntiDetectConfig,
        screenWidth: Int,
        screenHeight: Int
    ): Pair<Float, Float> {
        if (!config.enabled || config.randomPositionRadiusPx <= 0) {
            return clampPoint(x, y, screenWidth, screenHeight)
        }
        val r = config.randomPositionRadiusPx * sqrt(Random.nextDouble())
        val theta = 2.0 * PI * Random.nextDouble()
        val x2 = (x + r * cos(theta)).toFloat()
        val y2 = (y + r * sin(theta)).toFloat()
        return clampPoint(x2, y2, screenWidth, screenHeight)
    }

    fun jitterDuration(baseMs: Long, config: AntiDetectConfig): Long {
        val base = baseMs.coerceAtLeast(1L)
        if (!config.enabled || config.randomDurationMaxMs <= 0L) return base
        val extra = Random.nextLong(0L, config.randomDurationMaxMs + 1L)
        return (base + extra).coerceAtLeast(1L)
    }

    fun jitterDelay(baseMs: Long, config: AntiDetectConfig): Long {
        val base = baseMs.coerceAtLeast(1L)
        if (!config.enabled || config.randomDelayMaxMs <= 0L) return base
        val extra = Random.nextLong(0L, config.randomDelayMaxMs + 1L)
        return (base + extra).coerceAtLeast(1L)
    }

    fun buildSwipePath(
        startX: Float,
        startY: Float,
        endX: Float,
        endY: Float
    ): Path {
        val path = Path()
        path.moveTo(startX, startY)
        val dx = endX - startX
        val dy = endY - startY
        val len = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
        val midX = (startX + endX) / 2f
        val midY = (startY + endY) / 2f
        val nx = -dy / len
        val ny = dx / len
        val factor = Random.nextDouble(-0.08, 0.08).toFloat()
        val offset = len * factor
        val cx = midX + nx * offset
        val cy = midY + ny * offset
        path.quadTo(cx, cy, endX, endY)
        return path
    }
}
