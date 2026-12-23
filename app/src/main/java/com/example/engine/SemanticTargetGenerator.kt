package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Generates clean, shaded, recognizable semantic target bitmaps on Android Canvas
 * for text-to-image bootstrapping and real dataset folder seeding (cat, dog, house, sunset, etc.),
 * plus real Img2Img pixel-level editing filters.
 */
object SemanticTargetGenerator {

    fun generateBitmap(prompt: String, size: Int): Bitmap {
        val safeSize = size.coerceIn(16, 512)
        val bitmap = Bitmap.createBitmap(safeSize, safeSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val s = safeSize.toFloat()
        val p = prompt.trim().lowercase()
        val conceptId = TextEncoder.matchConceptId(p)

        when (conceptId) {
            "cat" -> drawCat(canvas, s, p)
            "dog" -> drawDog(canvas, s, p)
            "sunset" -> drawSunset(canvas, s)
            "forest" -> drawForest(canvas, s)
            "space" -> drawSpace(canvas, s)
            "fire" -> drawFire(canvas, s)
            "house" -> drawHouse(canvas, s)
            "car" -> drawCar(canvas, s, p)
            "flower" -> drawFlower(canvas, s, p)
            "mountain" -> drawMountain(canvas, s)
            "robot" -> drawRobot(canvas, s)
            "sea" -> drawSea(canvas, s)
            "moon" -> drawMoon(canvas, s)
            "apple" -> drawApple(canvas, s)
            "heart" -> drawHeart(canvas, s)
            "city" -> drawCity(canvas, s)
            else -> drawAbstractPrompt(canvas, s, p)
        }
        return bitmap
    }

    private fun fillGradientBg(canvas: Canvas, s: Float, c1: Int, c2: Int, c3: Int? = null) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val colors = if (c3 != null) intArrayOf(c1, c2, c3) else intArrayOf(c1, c2)
        val positions = if (c3 != null) floatArrayOf(0f, 0.58f, 1f) else floatArrayOf(0f, 1f)
        paint.shader = LinearGradient(0f, 0f, 0f, s, colors, positions, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, s, s, paint)
    }

    private fun drawCat(canvas: Canvas, s: Float, prompt: String) {
        // Soft warm studio background
        val isNight = prompt.contains("ноч") || prompt.contains("космос")
        if (isNight) {
            fillGradientBg(canvas, s, Color.rgb(15, 23, 52), Color.rgb(55, 28, 92), Color.rgb(20, 26, 48))
        } else {
            fillGradientBg(canvas, s, Color.rgb(186, 230, 253), Color.rgb(224, 242, 254), Color.rgb(254, 243, 199))
        }

        val furMain = when {
            prompt.contains("черн") || prompt.contains("чёрн") || prompt.contains("black") -> Color.rgb(42, 46, 58)
            prompt.contains("бел") || prompt.contains("white") -> Color.rgb(242, 244, 248)
            prompt.contains("сер") || prompt.contains("gray") -> Color.rgb(148, 163, 184)
            prompt.contains("син") || prompt.contains("голуб") -> Color.rgb(96, 165, 250)
            else -> Color.rgb(244, 140, 54) // classic ginger cat
        }
        val furLight = when {
            prompt.contains("черн") || prompt.contains("чёрн") -> Color.rgb(80, 86, 104)
            prompt.contains("бел") -> Color.rgb(255, 255, 255)
            prompt.contains("сер") -> Color.rgb(203, 213, 225)
            else -> Color.rgb(253, 212, 160)
        }
        val furDark = when {
            prompt.contains("черн") || prompt.contains("чёрн") -> Color.rgb(20, 24, 34)
            prompt.contains("бел") -> Color.rgb(210, 218, 230)
            prompt.contains("сер") -> Color.rgb(95, 108, 128)
            else -> Color.rgb(194, 92, 22)
        }
        val innerEar = Color.rgb(248, 165, 180)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Shoulders / body
        paint.color = furMain
        canvas.drawOval(RectF(s * 0.24f, s * 0.66f, s * 0.76f, s * 1.12f), paint)
        paint.color = furLight
        canvas.drawOval(RectF(s * 0.37f, s * 0.74f, s * 0.63f, s * 1.06f), paint)

        // Collar
        paint.color = Color.rgb(239, 68, 68)
        canvas.drawRoundRect(RectF(s * 0.34f, s * 0.72f, s * 0.66f, s * 0.78f), s * 0.03f, s * 0.03f, paint)
        paint.color = Color.rgb(250, 204, 21)
        canvas.drawCircle(s * 0.50f, s * 0.775f, s * 0.035f, paint)

        // Ears
        val leftEar = Path().apply {
            moveTo(s * 0.22f, s * 0.44f)
            lineTo(s * 0.25f, s * 0.14f)
            lineTo(s * 0.44f, s * 0.30f)
            close()
        }
        val rightEar = Path().apply {
            moveTo(s * 0.78f, s * 0.44f)
            lineTo(s * 0.75f, s * 0.14f)
            lineTo(s * 0.56f, s * 0.30f)
            close()
        }
        paint.color = furMain
        canvas.drawPath(leftEar, paint)
        canvas.drawPath(rightEar, paint)

        // Inner ears
        paint.color = innerEar
        canvas.drawPath(Path().apply {
            moveTo(s * 0.27f, s * 0.39f)
            lineTo(s * 0.285f, s * 0.22f)
            lineTo(s * 0.40f, s * 0.32f)
            close()
        }, paint)
        canvas.drawPath(Path().apply {
            moveTo(s * 0.73f, s * 0.39f)
            lineTo(s * 0.715f, s * 0.22f)
            lineTo(s * 0.60f, s * 0.32f)
            close()
        }, paint)

        // Head with shading
        paint.shader = RadialGradient(
            s * 0.45f, s * 0.42f, s * 0.36f,
            intArrayOf(furLight, furMain, furDark),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawOval(RectF(s * 0.19f, s * 0.28f, s * 0.81f, s * 0.76f), paint)
        paint.shader = null

        // Tabby forehead stripes
        paint.color = furDark
        paint.strokeWidth = s * 0.025f
        paint.strokeCap = Paint.Cap.ROUND
        canvas.drawLine(s * 0.50f, s * 0.31f, s * 0.50f, s * 0.39f, paint)
        canvas.drawLine(s * 0.42f, s * 0.32f, s * 0.44f, s * 0.38f, paint)
        canvas.drawLine(s * 0.58f, s * 0.32f, s * 0.56f, s * 0.38f, paint)

        // Cream muzzle cheeks
        paint.color = furLight
        canvas.drawOval(RectF(s * 0.35f, s * 0.54f, s * 0.65f, s * 0.71f), paint)

        // Eyes (emerald glowing cat eyes)
        val eyeColor = Color.rgb(34, 197, 94)
        for (cx in floatArrayOf(s * 0.36f, s * 0.64f)) {
            paint.color = Color.rgb(15, 23, 42)
            canvas.drawCircle(cx, s * 0.49f, s * 0.072f, paint)
            paint.color = eyeColor
            canvas.drawCircle(cx, s * 0.49f, s * 0.058f, paint)
            paint.color = Color.rgb(15, 23, 42)
            canvas.drawOval(RectF(cx - s * 0.018f, s * 0.445f, cx + s * 0.018f, s * 0.535f), paint)
            paint.color = Color.WHITE
            canvas.drawCircle(cx - s * 0.022f, s * 0.468f, s * 0.018f, paint)
        }

        // Cute pink nose
        paint.color = Color.rgb(244, 114, 182)
        canvas.drawPath(Path().apply {
            moveTo(s * 0.46f, s * 0.575f)
            lineTo(s * 0.54f, s * 0.575f)
            lineTo(s * 0.50f, s * 0.618f)
            close()
        }, paint)

        // Mouth smile
        paint.color = Color.rgb(60, 40, 30)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = s * 0.018f
        val mouth = Path().apply {
            moveTo(s * 0.50f, s * 0.618f)
            quadTo(s * 0.45f, s * 0.675f, s * 0.41f, s * 0.635f)
            moveTo(s * 0.50f, s * 0.618f)
            quadTo(s * 0.55f, s * 0.675f, s * 0.59f, s * 0.635f)
        }
        canvas.drawPath(mouth, paint)

        // Whiskers
        paint.color = Color.rgb(248, 250, 252)
        paint.strokeWidth = s * 0.013f
        canvas.drawLine(s * 0.34f, s * 0.60f, s * 0.11f, s * 0.56f, paint)
        canvas.drawLine(s * 0.34f, s * 0.63f, s * 0.10f, s * 0.64f, paint)
        canvas.drawLine(s * 0.66f, s * 0.60f, s * 0.89f, s * 0.56f, paint)
        canvas.drawLine(s * 0.66f, s * 0.63f, s * 0.90f, s * 0.64f, paint)
    }

    private fun drawDog(canvas: Canvas, s: Float, prompt: String) {
        fillGradientBg(canvas, s, Color.rgb(254, 249, 195), Color.rgb(187, 247, 208), Color.rgb(134, 239, 172))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val coat = if (prompt.contains("черн")) Color.rgb(55, 65, 81) else Color.rgb(180, 120, 62)
        val coatDark = if (prompt.contains("черн")) Color.rgb(31, 41, 55) else Color.rgb(120, 72, 32)
        val snout = Color.rgb(245, 222, 185)

        // Body
        paint.color = coat
        canvas.drawOval(RectF(s * 0.25f, s * 0.66f, s * 0.75f, s * 1.1f), paint)

        // Floppy ears
        paint.color = coatDark
        canvas.drawOval(RectF(s * 0.12f, s * 0.30f, s * 0.34f, s * 0.68f), paint)
        canvas.drawOval(RectF(s * 0.66f, s * 0.30f, s * 0.88f, s * 0.68f), paint)

        // Head
        paint.color = coat
        canvas.drawOval(RectF(s * 0.23f, s * 0.23f, s * 0.77f, s * 0.76f), paint)

        // Snout
        paint.color = snout
        canvas.drawOval(RectF(s * 0.34f, s * 0.50f, s * 0.66f, s * 0.73f), paint)

        // Tongue
        paint.color = Color.rgb(244, 114, 182)
        canvas.drawOval(RectF(s * 0.455f, s * 0.64f, s * 0.545f, s * 0.76f), paint)

        // Eyes
        for (cx in floatArrayOf(s * 0.38f, s * 0.62f)) {
            paint.color = Color.rgb(20, 20, 24)
            canvas.drawCircle(cx, s * 0.44f, s * 0.055f, paint)
            paint.color = Color.WHITE
            canvas.drawCircle(cx - s * 0.018f, s * 0.42f, s * 0.018f, paint)
        }

        // Big black nose
        paint.color = Color.rgb(18, 22, 28)
        canvas.drawOval(RectF(s * 0.43f, s * 0.54f, s * 0.57f, s * 0.63f), paint)
        paint.color = Color.argb(140, 255, 255, 255)
        canvas.drawOval(RectF(s * 0.46f, s * 0.555f, s * 0.52f, s * 0.58f), paint)
    }

    private fun drawSunset(canvas: Canvas, s: Float) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // Sky
        paint.shader = LinearGradient(
            0f, 0f, 0f, s * 0.62f,
            intArrayOf(Color.rgb(30, 27, 75), Color.rgb(157, 23, 77), Color.rgb(249, 115, 22), Color.rgb(253, 224, 71)),
            floatArrayOf(0f, 0.38f, 0.74f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, s, s * 0.62f, paint)
        paint.shader = null

        // Sun glow
        paint.shader = RadialGradient(
            s * 0.5f, s * 0.54f, s * 0.35f,
            intArrayOf(Color.rgb(254, 249, 195), Color.rgb(251, 146, 60), Color.TRANSPARENT),
            floatArrayOf(0f, 0.38f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(s * 0.5f, s * 0.54f, s * 0.35f, paint)
        paint.shader = null

        // Sun disk
        paint.color = Color.rgb(254, 240, 138)
        canvas.drawCircle(s * 0.5f, s * 0.56f, s * 0.17f, paint)

        // Ocean
        paint.shader = LinearGradient(
            0f, s * 0.60f, 0f, s,
            intArrayOf(Color.rgb(180, 83, 9), Color.rgb(67, 20, 70), Color.rgb(15, 23, 42)),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, s * 0.60f, s, s, paint)
        paint.shader = null

        // Reflection ripples
        paint.color = Color.argb(200, 253, 224, 71)
        for (i in 0 until 8) {
            val y = s * (0.63f + i * 0.042f)
            val halfW = s * (0.20f - i * 0.015f).coerceAtLeast(0.05f)
            canvas.drawRoundRect(RectF(s * 0.5f - halfW, y, s * 0.5f + halfW, y + s * 0.018f), s * 0.01f, s * 0.01f, paint)
        }
    }

    private fun drawForest(canvas: Canvas, s: Float) {
        fillGradientBg(canvas, s, Color.rgb(14, 165, 233), Color.rgb(186, 230, 253), Color.rgb(220, 252, 231))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // Distant mountains
        paint.color = Color.rgb(71, 85, 105)
        canvas.drawPath(Path().apply {
            moveTo(0f, s * 0.7f); lineTo(s * 0.25f, s * 0.36f); lineTo(s * 0.55f, s * 0.7f); close()
        }, paint)
        paint.color = Color.rgb(51, 65, 85)
        canvas.drawPath(Path().apply {
            moveTo(s * 0.38f, s * 0.7f); lineTo(s * 0.72f, s * 0.30f); lineTo(s, s * 0.7f); close()
        }, paint)
        // Ground
        paint.color = Color.rgb(21, 128, 61)
        canvas.drawRect(0f, s * 0.68f, s, s, paint)
        // Pine trees
        val treeData = listOf(
            Triple(0.18f, 0.76f, 0.14f),
            Triple(0.45f, 0.80f, 0.18f),
            Triple(0.76f, 0.75f, 0.15f),
            Triple(0.90f, 0.86f, 0.13f)
        )
        for ((tx, baseY, width) in treeData) {
            paint.color = Color.rgb(92, 64, 51)
            canvas.drawRect(s * (tx - 0.02f), s * baseY, s * (tx + 0.02f), s * (baseY + 0.14f), paint)
            for (tier in 0..2) {
                val tw = width * (1f - tier * 0.2f)
                val ty = baseY - tier * 0.11f
                paint.color = if (tier == 2) Color.rgb(34, 197, 94) else if (tier == 1) Color.rgb(22, 163, 74) else Color.rgb(20, 83, 45)
                canvas.drawPath(Path().apply {
                    moveTo(s * tx, s * (ty - 0.22f))
                    lineTo(s * (tx - tw), s * ty)
                    lineTo(s * (tx + tw), s * ty)
                    close()
                }, paint)
            }
        }
    }

    private fun drawSpace(canvas: Canvas, s: Float) {
        fillGradientBg(canvas, s, Color.rgb(5, 8, 22), Color.rgb(46, 16, 101), Color.rgb(12, 15, 36))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // Nebula glow
        paint.shader = RadialGradient(s * 0.35f, s * 0.45f, s * 0.5f, intArrayOf(Color.argb(140, 236, 72, 153), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
        canvas.drawCircle(s * 0.35f, s * 0.45f, s * 0.5f, paint)
        paint.shader = RadialGradient(s * 0.72f, s * 0.65f, s * 0.45f, intArrayOf(Color.argb(130, 56, 189, 248), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
        canvas.drawCircle(s * 0.72f, s * 0.65f, s * 0.45f, paint)
        paint.shader = null
        // Stars
        val rng = Random(42)
        paint.color = Color.WHITE
        for (i in 0 until 45) {
            val r = s * (0.005f + rng.nextFloat() * 0.012f)
            paint.alpha = 140 + rng.nextInt(115)
            canvas.drawCircle(rng.nextFloat() * s, rng.nextFloat() * s, r, paint)
        }
        paint.alpha = 255
        // Ringed planet
        paint.color = Color.rgb(167, 139, 250)
        canvas.save()
        canvas.rotate(-22f, s * 0.52f, s * 0.50f)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = s * 0.045f
        paint.color = Color.argb(200, 56, 189, 248)
        canvas.drawOval(RectF(s * 0.16f, s * 0.42f, s * 0.88f, s * 0.58f), paint)
        paint.style = Paint.Style.FILL
        canvas.restore()

        paint.shader = RadialGradient(s * 0.45f, s * 0.42f, s * 0.25f, intArrayOf(Color.rgb(244, 114, 182), Color.rgb(109, 40, 217), Color.rgb(23, 15, 52)), null, Shader.TileMode.CLAMP)
        canvas.drawCircle(s * 0.52f, s * 0.50f, s * 0.20f, paint)
        paint.shader = null
    }

    private fun drawFire(canvas: Canvas, s: Float) {
        fillGradientBg(canvas, s, Color.rgb(15, 10, 12), Color.rgb(69, 10, 10), Color.rgb(124, 45, 18))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // Outer red flame
        paint.color = Color.rgb(239, 68, 68)
        canvas.drawPath(Path().apply {
            moveTo(s * 0.50f, s * 0.12f)
            cubicTo(s * 0.85f, s * 0.42f, s * 0.82f, s * 0.88f, s * 0.50f, s * 0.90f)
            cubicTo(s * 0.18f, s * 0.88f, s * 0.15f, s * 0.42f, s * 0.50f, s * 0.12f)
            close()
        }, paint)
        // Mid orange flame
        paint.color = Color.rgb(249, 115, 22)
        canvas.drawPath(Path().apply {
            moveTo(s * 0.50f, s * 0.28f)
            cubicTo(s * 0.75f, s * 0.52f, s * 0.72f, s * 0.86f, s * 0.50f, s * 0.88f)
            cubicTo(s * 0.28f, s * 0.86f, s * 0.25f, s * 0.52f, s * 0.50f, s * 0.28f)
            close()
        }, paint)
        // Inner yellow core
        paint.color = Color.rgb(254, 240, 138)
        canvas.drawPath(Path().apply {
            moveTo(s * 0.50f, s * 0.50f)
            cubicTo(s * 0.64f, s * 0.66f, s * 0.62f, s * 0.86f, s * 0.50f, s * 0.88f)
            cubicTo(s * 0.38f, s * 0.86f, s * 0.36f, s * 0.66f, s * 0.50f, s * 0.50f)
            close()
        }, paint)
    }

    private fun drawHouse(canvas: Canvas, s: Float) {
        fillGradientBg(canvas, s, Color.rgb(56, 189, 248), Color.rgb(186, 230, 253), Color.rgb(240, 253, 244))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // Sun
        paint.color = Color.rgb(253, 224, 71)
        canvas.drawCircle(s * 0.80f, s * 0.20f, s * 0.10f, paint)
        // Lawn
        paint.color = Color.rgb(34, 197, 94)
        canvas.drawRect(0f, s * 0.74f, s, s, paint)
        // Chimney
        paint.color = Color.rgb(120, 53, 15)
        canvas.drawRect(s * 0.64f, s * 0.26f, s * 0.73f, s * 0.45f, paint)
        // Wall
        paint.color = Color.rgb(254, 243, 199)
        canvas.drawRect(s * 0.22f, s * 0.48f, s * 0.78f, s * 0.82f, paint)
        // Roof
        paint.color = Color.rgb(220, 38, 38)
        canvas.drawPath(Path().apply {
            moveTo(s * 0.14f, s * 0.50f); lineTo(s * 0.50f, s * 0.20f); lineTo(s * 0.86f, s * 0.50f); close()
        }, paint)
        // Door
        paint.color = Color.rgb(146, 64, 14)
        canvas.drawRoundRect(RectF(s * 0.43f, s * 0.60f, s * 0.57f, s * 0.82f), s * 0.02f, s * 0.02f, paint)
        // Glowing windows
        paint.color = Color.rgb(250, 204, 21)
        canvas.drawRect(s * 0.28f, s * 0.58f, s * 0.39f, s * 0.69f, paint)
        canvas.drawRect(s * 0.61f, s * 0.58f, s * 0.72f, s * 0.69f, paint)
    }

    private fun drawCar(canvas: Canvas, s: Float, prompt: String) {
        fillGradientBg(canvas, s, Color.rgb(56, 189, 248), Color.rgb(224, 242, 254), Color.rgb(148, 163, 184))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // Road
        paint.color = Color.rgb(30, 41, 59)
        canvas.drawRect(0f, s * 0.68f, s, s, paint)
        paint.color = Color.rgb(250, 204, 21)
        for (i in 0..3) {
            canvas.drawRect(s * (0.05f + i * 0.26f), s * 0.83f, s * (0.18f + i * 0.26f), s * 0.86f, paint)
        }
        // Car body
        val bodyColor = when {
            prompt.contains("син") -> Color.rgb(37, 99, 235)
            prompt.contains("зел") -> Color.rgb(22, 163, 74)
            prompt.contains("желт") -> Color.rgb(234, 179, 8)
            else -> Color.rgb(239, 68, 68)
        }
        paint.color = bodyColor
        canvas.drawRoundRect(RectF(s * 0.12f, s * 0.52f, s * 0.88f, s * 0.70f), s * 0.06f, s * 0.06f, paint)
        canvas.drawPath(Path().apply {
            moveTo(s * 0.26f, s * 0.54f)
            lineTo(s * 0.36f, s * 0.36f)
            lineTo(s * 0.68f, s * 0.36f)
            lineTo(s * 0.78f, s * 0.54f)
            close()
        }, paint)
        // Windows
        paint.color = Color.rgb(186, 230, 253)
        canvas.drawPath(Path().apply {
            moveTo(s * 0.31f, s * 0.52f)
            lineTo(s * 0.38f, s * 0.40f)
            lineTo(s * 0.65f, s * 0.40f)
            lineTo(s * 0.72f, s * 0.52f)
            close()
        }, paint)
        // Headlight
        paint.color = Color.rgb(254, 240, 138)
        canvas.drawCircle(s * 0.86f, s * 0.59f, s * 0.035f, paint)
        // Wheels
        for (wx in floatArrayOf(s * 0.28f, s * 0.72f)) {
            paint.color = Color.rgb(15, 23, 42)
            canvas.drawCircle(wx, s * 0.70f, s * 0.095f, paint)
            paint.color = Color.rgb(203, 213, 225)
            canvas.drawCircle(wx, s * 0.70f, s * 0.048f, paint)
        }
    }

    private fun drawFlower(canvas: Canvas, s: Float, prompt: String) {
        fillGradientBg(canvas, s, Color.rgb(186, 230, 253), Color.rgb(240, 253, 244), Color.rgb(134, 239, 172))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // Stem & leaf
        paint.color = Color.rgb(22, 163, 74)
        paint.strokeWidth = s * 0.045f
        canvas.drawLine(s * 0.50f, s * 0.48f, s * 0.50f, s * 0.92f, paint)
        canvas.drawOval(RectF(s * 0.50f, s * 0.64f, s * 0.74f, s * 0.78f), paint)
        canvas.drawOval(RectF(s * 0.26f, s * 0.70f, s * 0.50f, s * 0.83f), paint)
        // Petals
        val petalColor = when {
            prompt.contains("син") -> Color.rgb(59, 130, 246)
            prompt.contains("красн") -> Color.rgb(239, 68, 68)
            else -> Color.rgb(236, 72, 153)
        }
        paint.color = petalColor
        for (i in 0 until 6) {
            val angle = i * Math.PI / 3.0
            val px = s * 0.50f + (cos(angle) * s * 0.19f).toFloat()
            val py = s * 0.42f + (sin(angle) * s * 0.19f).toFloat()
            canvas.drawCircle(px, py, s * 0.12f, paint)
        }
        // Center
        paint.color = Color.rgb(250, 204, 21)
        canvas.drawCircle(s * 0.50f, s * 0.42f, s * 0.12f, paint)
    }

    private fun drawMountain(canvas: Canvas, s: Float) {
        fillGradientBg(canvas, s, Color.rgb(2, 132, 199), Color.rgb(125, 211, 252), Color.rgb(224, 242, 254))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // Back peak
        paint.color = Color.rgb(51, 65, 85)
        canvas.drawPath(Path().apply { moveTo(s * 0.30f, s * 0.72f); lineTo(s * 0.72f, s * 0.18f); lineTo(s * 1.05f, s * 0.72f); close() }, paint)
        // Snow cap back
        paint.color = Color.WHITE
        canvas.drawPath(Path().apply { moveTo(s * 0.59f, s * 0.35f); lineTo(s * 0.72f, s * 0.18f); lineTo(s * 0.84f, s * 0.38f); close() }, paint)
        // Front peak
        paint.color = Color.rgb(30, 41, 59)
        canvas.drawPath(Path().apply { moveTo(-s * 0.05f, s * 0.72f); lineTo(s * 0.36f, s * 0.28f); lineTo(s * 0.74f, s * 0.72f); close() }, paint)
        paint.color = Color.rgb(241, 245, 249)
        canvas.drawPath(Path().apply { moveTo(s * 0.23f, s * 0.42f); lineTo(s * 0.36f, s * 0.28f); lineTo(s * 0.49f, s * 0.43f); close() }, paint)
        // Alpine lake
        paint.shader = LinearGradient(0f, s * 0.72f, 0f, s, Color.rgb(14, 165, 233), Color.rgb(3, 105, 161), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, s * 0.72f, s, s, paint)
        paint.shader = null
    }

    private fun drawRobot(canvas: Canvas, s: Float) {
        fillGradientBg(canvas, s, Color.rgb(15, 23, 42), Color.rgb(30, 41, 59), Color.rgb(15, 23, 42))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        // Antenna
        paint.color = Color.rgb(148, 163, 184)
        paint.strokeWidth = s * 0.03f
        canvas.drawLine(s * 0.50f, s * 0.14f, s * 0.50f, s * 0.28f, paint)
        paint.color = Color.rgb(56, 189, 248)
        canvas.drawCircle(s * 0.50f, s * 0.12f, s * 0.05f, paint)
        // Head
        paint.color = Color.rgb(148, 163, 184)
        canvas.drawRoundRect(RectF(s * 0.22f, s * 0.26f, s * 0.78f, s * 0.68f), s * 0.08f, s * 0.08f, paint)
        // Visor
        paint.color = Color.rgb(15, 23, 42)
        canvas.drawRoundRect(RectF(s * 0.29f, s * 0.36f, s * 0.71f, s * 0.54f), s * 0.05f, s * 0.05f, paint)
        // Glowing eyes
        paint.color = Color.rgb(56, 189, 248)
        canvas.drawCircle(s * 0.40f, s * 0.45f, s * 0.05f, paint)
        canvas.drawCircle(s * 0.60f, s * 0.45f, s * 0.05f, paint)
        // Mouth grid
        paint.color = Color.rgb(34, 197, 94)
        canvas.drawRoundRect(RectF(s * 0.36f, s * 0.58f, s * 0.64f, s * 0.63f), s * 0.02f, s * 0.02f, paint)
        // Body
        paint.color = Color.rgb(100, 116, 139)
        canvas.drawRoundRect(RectF(s * 0.28f, s * 0.72f, s * 0.72f, s * 0.98f), s * 0.06f, s * 0.06f, paint)
        paint.color = Color.rgb(250, 204, 21)
        canvas.drawCircle(s * 0.50f, s * 0.84f, s * 0.06f, paint)
    }

    private fun drawSea(canvas: Canvas, s: Float) {
        fillGradientBg(canvas, s, Color.rgb(14, 165, 233), Color.rgb(186, 230, 253), Color.rgb(254, 249, 195))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.rgb(253, 224, 71)
        canvas.drawCircle(s * 0.75f, s * 0.22f, s * 0.12f, paint)
        // Sea
        paint.shader = LinearGradient(0f, s * 0.48f, 0f, s * 0.82f, Color.rgb(2, 132, 199), Color.rgb(34, 211, 238), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, s * 0.48f, s, s * 0.82f, paint)
        paint.shader = null
        // Beach sand
        paint.color = Color.rgb(253, 230, 138)
        canvas.drawRect(0f, s * 0.80f, s, s, paint)
        // White foam wave
        paint.color = Color.argb(220, 255, 255, 255)
        canvas.drawOval(RectF(-s * 0.1f, s * 0.76f, s * 1.1f, s * 0.84f), paint)
    }

    private fun drawMoon(canvas: Canvas, s: Float) {
        fillGradientBg(canvas, s, Color.rgb(2, 6, 23), Color.rgb(15, 23, 42), Color.rgb(30, 27, 75))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(7)
        paint.color = Color.WHITE
        for (i in 0 until 32) {
            canvas.drawCircle(rng.nextFloat() * s, rng.nextFloat() * s, s * 0.009f, paint)
        }
        // Moon glow
        paint.shader = RadialGradient(s * 0.5f, s * 0.48f, s * 0.42f, intArrayOf(Color.argb(110, 226, 232, 240), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
        canvas.drawCircle(s * 0.5f, s * 0.48f, s * 0.42f, paint)
        paint.shader = null
        paint.color = Color.rgb(241, 245, 249)
        canvas.drawCircle(s * 0.5f, s * 0.48f, s * 0.25f, paint)
        paint.color = Color.rgb(203, 213, 225)
        canvas.drawCircle(s * 0.42f, s * 0.40f, s * 0.055f, paint)
        canvas.drawCircle(s * 0.58f, s * 0.54f, s * 0.07f, paint)
        canvas.drawCircle(s * 0.46f, s * 0.59f, s * 0.035f, paint)
    }

    private fun drawApple(canvas: Canvas, s: Float) {
        fillGradientBg(canvas, s, Color.rgb(254, 243, 199), Color.rgb(255, 251, 235), Color.rgb(220, 252, 231))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.color = Color.rgb(120, 53, 15)
        paint.strokeWidth = s * 0.04f
        canvas.drawLine(s * 0.50f, s * 0.16f, s * 0.50f, s * 0.34f, paint)
        paint.color = Color.rgb(34, 197, 94)
        canvas.drawOval(RectF(s * 0.50f, s * 0.16f, s * 0.72f, s * 0.29f), paint)
        paint.shader = RadialGradient(s * 0.40f, s * 0.44f, s * 0.36f, intArrayOf(Color.rgb(252, 165, 165), Color.rgb(220, 38, 38), Color.rgb(127, 29, 29)), null, Shader.TileMode.CLAMP)
        canvas.drawCircle(s * 0.42f, s * 0.56f, s * 0.22f, paint)
        canvas.drawCircle(s * 0.58f, s * 0.56f, s * 0.22f, paint)
        paint.shader = null
        paint.color = Color.argb(170, 255, 255, 255)
        canvas.drawOval(RectF(s * 0.28f, s * 0.41f, s * 0.36f, s * 0.55f), paint)
    }

    private fun drawHeart(canvas: Canvas, s: Float) {
        fillGradientBg(canvas, s, Color.rgb(30, 10, 36), Color.rgb(76, 5, 25), Color.rgb(15, 23, 42))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = RadialGradient(s * 0.42f, s * 0.38f, s * 0.45f, intArrayOf(Color.rgb(253, 164, 175), Color.rgb(225, 29, 72), Color.rgb(136, 19, 55)), null, Shader.TileMode.CLAMP)
        val path = Path().apply {
            moveTo(s * 0.50f, s * 0.84f)
            cubicTo(s * 0.12f, s * 0.58f, s * 0.08f, s * 0.20f, s * 0.34f, s * 0.20f)
            cubicTo(s * 0.44f, s * 0.20f, s * 0.49f, s * 0.28f, s * 0.50f, s * 0.34f)
            cubicTo(s * 0.51f, s * 0.28f, s * 0.56f, s * 0.20f, s * 0.66f, s * 0.20f)
            cubicTo(s * 0.92f, s * 0.20f, s * 0.88f, s * 0.58f, s * 0.50f, s * 0.84f)
            close()
        }
        canvas.drawPath(path, paint)
        paint.shader = null
    }

    private fun drawCity(canvas: Canvas, s: Float) {
        fillGradientBg(canvas, s, Color.rgb(9, 13, 28), Color.rgb(49, 16, 66), Color.rgb(30, 27, 75))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val buildings = listOf(
            floatArrayOf(0.02f, 0.42f, 0.20f),
            floatArrayOf(0.18f, 0.26f, 0.36f),
            floatArrayOf(0.35f, 0.48f, 0.52f),
            floatArrayOf(0.50f, 0.18f, 0.68f),
            floatArrayOf(0.66f, 0.36f, 0.84f),
            floatArrayOf(0.82f, 0.28f, 0.99f)
        )
        for ((idx, b) in buildings.withIndex()) {
            paint.color = if (idx % 2 == 0) Color.rgb(15, 23, 42) else Color.rgb(30, 41, 59)
            canvas.drawRect(s * b[0], s * b[1], s * b[2], s, paint)
            // Windows
            var wy = b[1] + 0.05f
            while (wy < 0.92f) {
                var wx = b[0] + 0.03f
                while (wx < b[2] - 0.03f) {
                    val lit = ((wx * 37 + wy * 53 + idx).toInt() % 3) != 0
                    if (lit) {
                        paint.color = if (idx % 2 == 0) Color.rgb(56, 189, 248) else Color.rgb(250, 204, 21)
                        canvas.drawRect(s * wx, s * wy, s * (wx + 0.035f), s * (wy + 0.045f), paint)
                    }
                    wx += 0.06f
                }
                wy += 0.08f
            }
        }
    }

    private fun drawAbstractPrompt(canvas: Canvas, s: Float, prompt: String) {
        val hash = abs(prompt.hashCode())
        val h1 = (hash % 360).toFloat()
        val h2 = ((hash / 7 + 85) % 360).toFloat()
        val h3 = ((hash / 13 + 175) % 360).toFloat()
        val c1 = Color.HSVToColor(floatArrayOf(h1, 0.72f, 0.35f))
        val c2 = Color.HSVToColor(floatArrayOf(h2, 0.80f, 0.65f))
        val c3 = Color.HSVToColor(floatArrayOf(h3, 0.75f, 0.45f))
        fillGradientBg(canvas, s, c1, c2, c3)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val rng = Random(hash.toLong())
        for (i in 0 until 5) {
            paint.color = Color.HSVToColor(180, floatArrayOf((h1 + i * 55f) % 360f, 0.8f, 0.9f))
            canvas.drawCircle(
                s * (0.2f + rng.nextFloat() * 0.6f),
                s * (0.2f + rng.nextFloat() * 0.6f),
                s * (0.10f + rng.nextFloat() * 0.14f),
                paint
            )
        }
    }

    /**
     * Applies real pixel-level Img2Img text command editing directly on the RGB float buffer.
     */
    fun applyTextEdit(srcRgb: FloatArray, size: Int, command: String): FloatArray {
        val cmd = command.trim().lowercase()
        val out = srcRgb.copyOf()
        val total = size * size

        if (cmd.contains("зеркал") || cmd.contains("отраз") || cmd.contains("mirror") || cmd.contains("flip")) {
            for (y in 0 until size) {
                for (x in 0 until size) {
                    val src = (y * size + (size - 1 - x)) * 3
                    val dst = (y * size + x) * 3
                    out[dst] = srcRgb[src]
                    out[dst + 1] = srcRgb[src + 1]
                    out[dst + 2] = srcRgb[src + 2]
                }
            }
            return out
        }

        if (cmd.contains("размыт") || cmd.contains("blur")) {
            for (y in 1 until size - 1) {
                for (x in 1 until size - 1) {
                    var sr = 0f; var sg = 0f; var sb = 0f
                    for (dy in -1..1) {
                        for (dx in -1..1) {
                            val idx = ((y + dy) * size + (x + dx)) * 3
                            sr += srcRgb[idx]; sg += srcRgb[idx + 1]; sb += srcRgb[idx + 2]
                        }
                    }
                    val dst = (y * size + x) * 3
                    out[dst] = sr / 9f; out[dst + 1] = sg / 9f; out[dst + 2] = sb / 9f
                }
            }
            return out
        }

        if (cmd.contains("резк") || cmd.contains("sharpen")) {
            for (y in 1 until size - 1) {
                for (x in 1 until size - 1) {
                    val c = (y * size + x) * 3
                    val u = ((y - 1) * size + x) * 3
                    val d = ((y + 1) * size + x) * 3
                    val l = (y * size + (x - 1)) * 3
                    val r = (y * size + (x + 1)) * 3
                    for (ch in 0..2) {
                        val v = 5f * srcRgb[c + ch] - srcRgb[u + ch] - srcRgb[d + ch] - srcRgb[l + ch] - srcRgb[r + ch]
                        out[c + ch] = v.coerceIn(0f, 1f)
                    }
                }
            }
            return out
        }

        if (cmd.contains("края") || cmd.contains("контур") || cmd.contains("edge")) {
            for (y in 1 until size - 1) {
                for (x in 1 until size - 1) {
                    val c = (y * size + x) * 3
                    val r = (y * size + (x + 1)) * 3
                    val d = ((y + 1) * size + x) * 3
                    val gx = abs(srcRgb[r] - srcRgb[c]) + abs(srcRgb[r + 1] - srcRgb[c + 1]) + abs(srcRgb[r + 2] - srcRgb[c + 2])
                    val gy = abs(srcRgb[d] - srcRgb[c]) + abs(srcRgb[d + 1] - srcRgb[c + 1]) + abs(srcRgb[d + 2] - srcRgb[c + 2])
                    val e = ((gx + gy) * 1.4f).coerceIn(0f, 1f)
                    out[c] = e * 0.25f; out[c + 1] = e * 0.85f; out[c + 2] = e
                }
            }
            return out
        }

        if (cmd.contains("пиксел") || cmd.contains("pixel")) {
            val step = maxOf(2, size / 12)
            for (y in 0 until size step step) {
                for (x in 0 until size step step) {
                    val ref = (y * size + x) * 3
                    val rr = srcRgb[ref]; val rg = srcRgb[ref + 1]; val rb = srcRgb[ref + 2]
                    for (dy in 0 until step) {
                        for (dx in 0 until step) {
                            if (y + dy < size && x + dx < size) {
                                val dst = ((y + dy) * size + (x + dx)) * 3
                                out[dst] = rr; out[dst + 1] = rg; out[dst + 2] = rb
                            }
                        }
                    }
                }
            }
            return out
        }

        val rng = Random(cmd.hashCode())
        for (y in 0 until size) {
            for (x in 0 until size) {
                val p = (y * size + x) * 3
                var r = srcRgb[p]
                var g = srcRgb[p + 1]
                var b = srcRgb[p + 2]

                when {
                    cmd.contains("инверс") || cmd.contains("негатив") -> {
                        r = 1f - r; g = 1f - g; b = 1f - b
                    }
                    cmd.contains("чб") || cmd.contains("ч/б") || cmd.contains("черно") || cmd.contains("чёрно") -> {
                        var lum = 0.299f * r + 0.587f * g + 0.114f * b
                        lum = if (lum > 0.5f) (lum * 1.18f).coerceAtMost(1f) else (lum * 0.82f).coerceAtLeast(0f)
                        r = lum; g = lum; b = lum
                    }
                    cmd.contains("сепи") || cmd.contains("винтаж") || cmd.contains("sepia") -> {
                        val nr = (r * 0.393f + g * 0.769f + b * 0.189f).coerceIn(0f, 1f)
                        val ng = (r * 0.349f + g * 0.686f + b * 0.168f).coerceIn(0f, 1f)
                        val nb = (r * 0.272f + g * 0.534f + b * 0.131f).coerceIn(0f, 1f)
                        r = nr; g = ng; b = nb
                    }
                    cmd.contains("неон") || cmd.contains("кибер") -> {
                        r = (r * 1.35f + 0.12f).coerceIn(0f, 1f)
                        g = (g * 0.72f).coerceIn(0f, 1f)
                        b = (b * 1.45f + 0.16f).coerceIn(0f, 1f)
                    }
                    cmd.contains("холод") || cmd.contains("син") || cmd.contains("ноч") -> {
                        r *= 0.62f; g *= 0.84f; b = (b * 1.38f + 0.08f).coerceIn(0f, 1f)
                    }
                    cmd.contains("тепл") || cmd.contains("ярч") -> {
                        r = (r * 1.25f + 0.07f).coerceIn(0f, 1f)
                        g = (g * 1.12f + 0.03f).coerceIn(0f, 1f)
                        b *= 0.80f
                    }
                    cmd.contains("темн") -> {
                        r *= 0.68f; g *= 0.68f; b *= 0.68f
                    }
                    cmd.contains("шум") || cmd.contains("глитч") -> {
                        val n = (rng.nextFloat() - 0.5f) * 0.25f
                        r = (r + n).coerceIn(0f, 1f)
                        g = (g - n * 0.5f).coerceIn(0f, 1f)
                        b = (b + n).coerceIn(0f, 1f)
                    }
                    cmd.contains("солн") && cmd.contains("добав") -> { /* handled below */ }
                    cmd.contains("лун") && cmd.contains("добав") -> { /* handled below */ }
                    cmd.contains("звезд") || cmd.contains("звёзд") -> {
                        if (y < size / 2 && rng.nextFloat() > 0.985f) {
                            r = 1f; g = 1f; b = 0.92f
                        }
                    }
                    else -> {
                        // Balanced contrast & saturation boost
                        r = (0.5f + (r - 0.5f) * 1.18f).coerceIn(0f, 1f)
                        g = (0.5f + (g - 0.5f) * 1.18f).coerceIn(0f, 1f)
                        b = (0.5f + (b - 0.5f) * 1.18f).coerceIn(0f, 1f)
                    }
                }

                // Add sun overlay
                if (cmd.contains("солн")) {
                    val dx = x.toFloat() / size - 0.22f
                    val dy = y.toFloat() / size - 0.22f
                    val d = sqrt(dx * dx + dy * dy)
                    if (d < 0.14f) {
                        r = 1f; g = 0.95f; b = 0.35f
                    } else if (d < 0.24f) {
                        val glow = (1f - (d - 0.14f) / 0.10f) * 0.45f
                        r = (r + glow).coerceAtMost(1f)
                        g = (g + glow * 0.85f).coerceAtMost(1f)
                    }
                }

                // Add moon overlay
                if (cmd.contains("лун")) {
                    val dx = x.toFloat() / size - 0.76f
                    val dy = y.toFloat() / size - 0.22f
                    val d = sqrt(dx * dx + dy * dy)
                    if (d < 0.11f) {
                        r = 0.94f; g = 0.96f; b = 1f
                    }
                }

                // Subtle vignette
                if (cmd.contains("виньет")) {
                    val dx = (x.toFloat() / size) - 0.5f
                    val dy = (y.toFloat() / size) - 0.5f
                    val vig = (1f - (dx * dx + dy * dy) * 2.2f).coerceIn(0.25f, 1f)
                    r *= vig; g *= vig; b *= vig
                }

                out[p] = r; out[p + 1] = g; out[p + 2] = b
            }
        }
        return out
    }

    fun bitmapToRgbFloat(bitmap: Bitmap, size: Int): FloatArray {
        val scaled = if (bitmap.width != size || bitmap.height != size) {
            Bitmap.createScaledBitmap(bitmap, size, size, true)
        } else bitmap
        val pixels = IntArray(size * size)
        scaled.getPixels(pixels, 0, size, 0, 0, size, size)
        val out = FloatArray(size * size * 3)
        for (i in pixels.indices) {
            val c = pixels[i]
            val p = i * 3
            out[p] = Color.red(c) / 255f
            out[p + 1] = Color.green(c) / 255f
            out[p + 2] = Color.blue(c) / 255f
        }
        if (scaled !== bitmap) scaled.recycle()
        return out
    }

    fun rgbFloatToBitmap(rgb: FloatArray, size: Int): Bitmap {
        val pixels = IntArray(size * size)
        for (i in pixels.indices) {
            val p = i * 3
            val r = (rgb[p].coerceIn(0f, 1f) * 255f).toInt()
            val g = (rgb[p + 1].coerceIn(0f, 1f) * 255f).toInt()
            val b = (rgb[p + 2].coerceIn(0f, 1f) * 255f).toInt()
            pixels[i] = Color.rgb(r, g, b)
        }
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        bmp.setPixels(pixels, 0, size, 0, 0, size, size)
        return bmp
    }
}
