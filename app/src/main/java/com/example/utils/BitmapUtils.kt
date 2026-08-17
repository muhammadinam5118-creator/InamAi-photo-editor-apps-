package com.example.utils

import android.content.Context
import android.graphics.*
import android.net.Uri
import android.util.Base64
import com.example.data.model.AspectRatioOption
import com.example.data.model.BasicEditorAdjustments
import com.example.data.model.ColorFilterType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object BitmapUtils {

    /**
     * Downsamples and compresses bitmap to keep network cost minimal for AI API.
     */
    fun optimizeBitmapForAi(original: Bitmap, maxDimension: Int = 1024): Bitmap {
        val width = original.width
        val height = original.height

        if (width <= maxDimension && height <= maxDimension) {
            return original
        }

        val ratio = min(maxDimension.toFloat() / width, maxDimension.toFloat() / height)
        val targetWidth = (width * ratio).toInt().coerceAtLeast(1)
        val targetHeight = (height * ratio).toInt().coerceAtLeast(1)

        return Bitmap.createScaledBitmap(original, targetWidth, targetHeight, true)
    }

    fun bitmapToBase64(bitmap: Bitmap, quality: Int = 80): String {
        val outputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, quality, outputStream)
        return Base64.encodeToString(outputStream.toByteArray(), Base64.NO_WRAP)
    }

    fun base64ToBitmap(base64String: String): Bitmap? {
        return try {
            val cleanBase64 = base64String.substringAfter("base64,")
            val decodedBytes = Base64.decode(cleanBase64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(decodedBytes, 0, decodedBytes.size)
        } catch (e: Exception) {
            null
        }
    }

    suspend fun saveBitmapToFile(context: Context, bitmap: Bitmap, prefix: String = "inam_"): String = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "projects")
        if (!dir.exists()) dir.mkdirs()
        val file = File(dir, "${prefix}${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        file.absolutePath
    }

    suspend fun loadBitmapFromFile(path: String): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val file = File(path)
            if (file.exists()) {
                BitmapFactory.decodeFile(file.absolutePath)
            } else null
        } catch (e: Exception) {
            null
        }
    }

    fun loadBitmapFromUri(context: Context, uri: Uri): Bitmap? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri)
            val bitmap = BitmapFactory.decodeStream(inputStream)
            inputStream?.close()
            bitmap
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Applies full non-AI basic editing pipeline on Bitmap (Adjustments, Filters, Crop, Rotation, Overlays).
     */
    fun applyAdjustments(source: Bitmap, adjustments: BasicEditorAdjustments): Bitmap {
        var current = source

        // 1. Transform / Rotate & Flip
        val matrix = Matrix()
        if (adjustments.rotationDegrees != 0) {
            matrix.postRotate(adjustments.rotationDegrees.toFloat())
        }
        val scaleX = if (adjustments.flipHorizontal) -1f else 1f
        val scaleY = if (adjustments.flipVertical) -1f else 1f
        if (scaleX != 1f || scaleY != 1f) {
            matrix.postScale(scaleX, scaleY)
        }
        if (adjustments.rotationDegrees != 0 || adjustments.flipHorizontal || adjustments.flipVertical) {
            current = Bitmap.createBitmap(current, 0, 0, current.width, current.height, matrix, true)
        }

        // 2. Crop ratio
        current = applyCrop(current, adjustments.cropRatio)

        // 3. Color Adjustments & Color Filter using ColorMatrix
        val result = Bitmap.createBitmap(current.width, current.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val combinedColorMatrix = ColorMatrix()

        // Filter preset matrix
        val filterMatrix = getFilterColorMatrix(adjustments.filter)
        combinedColorMatrix.postConcat(filterMatrix)

        // Brightness & Contrast
        val bcMatrix = getBrightnessContrastMatrix(adjustments.brightness, adjustments.contrast)
        combinedColorMatrix.postConcat(bcMatrix)

        // Saturation
        if (adjustments.saturation != 0f) {
            val satMatrix = ColorMatrix()
            val satValue = 1f + (adjustments.saturation / 100f)
            satMatrix.setSaturation(satValue.coerceAtLeast(0f))
            combinedColorMatrix.postConcat(satMatrix)
        }

        // Warmth (tint red/blue)
        if (adjustments.warmth != 0f) {
            val warmthMatrix = getWarmthMatrix(adjustments.warmth)
            combinedColorMatrix.postConcat(warmthMatrix)
        }

        paint.colorFilter = ColorMatrixColorFilter(combinedColorMatrix)
        canvas.drawBitmap(current, 0f, 0f, paint)

        // 4. Blur effect (software box blur approximation if requested)
        var finalBitmap = result
        if (adjustments.blur > 0f) {
            finalBitmap = applyFastBlur(finalBitmap, (adjustments.blur / 10f).toInt().coerceIn(1, 15))
        }

        // 5. Vignette effect
        if (adjustments.vignette > 0f) {
            finalBitmap = applyVignette(finalBitmap, adjustments.vignette / 100f)
        }

        // 6. Draw Doodles and Text Overlays
        if (adjustments.doodles.isNotEmpty() || adjustments.textOverlays.isNotEmpty()) {
            val overlayCanvas = Canvas(finalBitmap)

            // Doodles
            for (doodle in adjustments.doodles) {
                if (doodle.points.size < 2) continue
                val doodlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = doodle.color
                    strokeWidth = doodle.strokeWidth * (finalBitmap.width / 400f)
                    style = Paint.Style.STROKE
                    strokeCap = Paint.Cap.ROUND
                    strokeJoin = Paint.Join.ROUND
                }
                val path = Path()
                val first = doodle.points.first()
                path.moveTo(first.first * finalBitmap.width, first.second * finalBitmap.height)
                for (i in 1 until doodle.points.size) {
                    val pt = doodle.points[i]
                    path.lineTo(pt.first * finalBitmap.width, pt.second * finalBitmap.height)
                }
                overlayCanvas.drawPath(path, doodlePaint)
            }

            // Text overlays
            for (textItem in adjustments.textOverlays) {
                val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = textItem.color
                    textSize = textItem.textSizeSp * (finalBitmap.width / 400f)
                    typeface = if (textItem.isBold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    textAlign = Paint.Align.CENTER
                }
                val x = textItem.xPercent * finalBitmap.width
                val y = textItem.yPercent * finalBitmap.height

                if (textItem.backgroundColor != Color.TRANSPARENT) {
                    val bounds = Rect()
                    textPaint.getTextBounds(textItem.text, 0, textItem.text.length, bounds)
                    val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = textItem.backgroundColor
                        style = Paint.Style.FILL
                    }
                    val pad = 16f * (finalBitmap.width / 400f)
                    val rectF = RectF(
                        x - bounds.width() / 2f - pad,
                        y - bounds.height() - pad / 2f,
                        x + bounds.width() / 2f + pad,
                        y + pad / 2f
                    )
                    overlayCanvas.drawRoundRect(rectF, pad, pad, bgPaint)
                }

                overlayCanvas.drawText(textItem.text, x, y, textPaint)
            }
        }

        return finalBitmap
    }

    private fun applyCrop(source: Bitmap, cropRatio: AspectRatioOption): Bitmap {
        val targetRatio = cropRatio.ratio ?: return source
        val srcWidth = source.width.toFloat()
        val srcHeight = source.height.toFloat()
        val srcRatio = srcWidth / srcHeight

        return if (srcRatio > targetRatio) {
            // Cut width
            val newWidth = (srcHeight * targetRatio).toInt()
            val xOffset = ((srcWidth - newWidth) / 2).toInt()
            Bitmap.createBitmap(source, xOffset, 0, newWidth, source.height)
        } else {
            // Cut height
            val newHeight = (srcWidth / targetRatio).toInt()
            val yOffset = ((srcHeight - newHeight) / 2).toInt()
            Bitmap.createBitmap(source, 0, yOffset, source.width, newHeight)
        }
    }

    private fun getBrightnessContrastMatrix(brightness: Float, contrast: Float): ColorMatrix {
        // Brightness: -100 to 100 -> offset -255 to 255
        // Contrast: -100 to 100 -> scale 0.0 to 2.0
        val c = ((contrast + 100f) / 100f).coerceAtLeast(0f)
        val b = (brightness * 2.55f)

        val t = (1.0f - c) * 128f + b

        return ColorMatrix(floatArrayOf(
            c, 0f, 0f, 0f, t,
            0f, c, 0f, 0f, t,
            0f, 0f, c, 0f, t,
            0f, 0f, 0f, 1f, 0f
        ))
    }

    private fun getWarmthMatrix(warmth: Float): ColorMatrix {
        val factor = warmth / 100f // -1.0 to 1.0
        val r = if (factor > 0) 1f + (factor * 0.3f) else 1f
        val b = if (factor < 0) 1f + (-factor * 0.3f) else 1f - (factor * 0.15f)
        return ColorMatrix(floatArrayOf(
            r, 0f, 0f, 0f, 0f,
            0f, 1f, 0f, 0f, 0f,
            0f, 0f, b, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        ))
    }

    private fun getFilterColorMatrix(filter: ColorFilterType): ColorMatrix {
        return when (filter) {
            ColorFilterType.NONE -> ColorMatrix()
            ColorFilterType.VIVID -> ColorMatrix(floatArrayOf(
                1.25f, 0f, 0f, 0f, 10f,
                0f, 1.25f, 0f, 0f, 10f,
                0f, 0f, 1.25f, 0f, 10f,
                0f, 0f, 0f, 1f, 0f
            ))
            ColorFilterType.VINTAGE -> ColorMatrix(floatArrayOf(
                1.1f, 0.2f, 0f, 0f, 20f,
                0f, 0.95f, 0.1f, 0f, 15f,
                0f, 0.1f, 0.75f, 0f, -10f,
                0f, 0f, 0f, 1f, 0f
            ))
            ColorFilterType.BLACK_WHITE -> {
                val cm = ColorMatrix()
                cm.setSaturation(0f)
                val highContrast = ColorMatrix(floatArrayOf(
                    1.3f, 0f, 0f, 0f, -25f,
                    0f, 1.3f, 0f, 0f, -25f,
                    0f, 0f, 1.3f, 0f, -25f,
                    0f, 0f, 0f, 1f, 0f
                ))
                cm.postConcat(highContrast)
                cm
            }
            ColorFilterType.SEPIA -> ColorMatrix(floatArrayOf(
                0.393f, 0.769f, 0.189f, 0f, 0f,
                0.349f, 0.686f, 0.168f, 0f, 0f,
                0.272f, 0.534f, 0.131f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            ))
            ColorFilterType.CYBERPUNK -> ColorMatrix(floatArrayOf(
                1.4f, 0f, 0.2f, 0f, 15f,
                0f, 0.8f, 0.3f, 0f, 5f,
                0.3f, 0.2f, 1.5f, 0f, 20f,
                0f, 0f, 0f, 1f, 0f
            ))
            ColorFilterType.CINEMATIC -> ColorMatrix(floatArrayOf(
                1.3f, 0.1f, 0f, 0f, 10f,
                0f, 1.0f, 0.2f, 0f, 0f,
                0f, 0.2f, 1.3f, 0f, 15f,
                0f, 0f, 0f, 1f, 0f
            ))
            ColorFilterType.MOODY_DARK -> ColorMatrix(floatArrayOf(
                0.9f, 0f, 0f, 0f, -20f,
                0f, 0.9f, 0f, 0f, -20f,
                0f, 0f, 0.95f, 0f, -10f,
                0f, 0f, 0f, 1f, 0f
            ))
            ColorFilterType.PASTEL -> ColorMatrix(floatArrayOf(
                0.85f, 0.1f, 0.1f, 0f, 40f,
                0.1f, 0.85f, 0.1f, 0f, 40f,
                0.1f, 0.1f, 0.85f, 0f, 40f,
                0f, 0f, 0f, 1f, 0f
            ))
            ColorFilterType.WARM_SUN -> ColorMatrix(floatArrayOf(
                1.2f, 0.1f, 0f, 0f, 25f,
                0f, 1.1f, 0f, 0f, 15f,
                0f, 0f, 0.8f, 0f, -15f,
                0f, 0f, 0f, 1f, 0f
            ))
            ColorFilterType.COLD_BREEZE -> ColorMatrix(floatArrayOf(
                0.8f, 0f, 0f, 0f, -10f,
                0f, 0.95f, 0f, 0f, 5f,
                0.1f, 0.1f, 1.3f, 0f, 25f,
                0f, 0f, 0f, 1f, 0f
            ))
            ColorFilterType.EMERALD -> ColorMatrix(floatArrayOf(
                0.8f, 0.1f, 0f, 0f, 0f,
                0.1f, 1.3f, 0.1f, 0f, 20f,
                0f, 0.2f, 0.9f, 0f, 5f,
                0f, 0f, 0f, 1f, 0f
            ))
        }
    }

    private fun applyVignette(source: Bitmap, intensity: Float): Bitmap {
        val out = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(out)
        val w = out.width.toFloat()
        val h = out.height.toFloat()
        val radius = (w / 2f).coerceAtLeast(h / 2f)

        val colors = intArrayOf(Color.TRANSPARENT, Color.argb((intensity * 220).toInt(), 0, 0, 0))
        val stops = floatArrayOf(0.4f, 1.0f)
        val gradient = RadialGradient(w / 2f, h / 2f, radius, colors, stops, Shader.TileMode.CLAMP)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = gradient
        }
        canvas.drawRect(0f, 0f, w, h, paint)
        return out
    }

    private fun applyFastBlur(source: Bitmap, radius: Int): Bitmap {
        if (radius <= 0) return source
        val small = Bitmap.createScaledBitmap(source, (source.width / 4).coerceAtLeast(1), (source.height / 4).coerceAtLeast(1), true)
        return Bitmap.createScaledBitmap(small, source.width, source.height, true)
    }

    /**
     * Generates rich procedural image presets so users can immediately test all AI & Basic tools without external files.
     */
    fun createSamplePresetBitmap(style: String, width: Int = 800, height: Int = 800): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        when (style) {
            "portrait" -> {
                // Studio portrait backdrop
                val bgGradient = LinearGradient(0f, 0f, 0f, height.toFloat(), 0xFF312E81.toInt(), 0xFF0F172A.toInt(), Shader.TileMode.CLAMP)
                paint.shader = bgGradient
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
                paint.shader = null

                // Rim light circle
                val rimGradient = RadialGradient(width * 0.7f, height * 0.3f, 300f, 0x55EC4899.toInt(), Color.TRANSPARENT, Shader.TileMode.CLAMP)
                paint.shader = rimGradient
                canvas.drawCircle(width * 0.7f, height * 0.3f, 300f, paint)
                paint.shader = null

                // Portrait Silhouette / Model avatar
                paint.color = 0xFFFCD34D.toInt()
                canvas.drawCircle(width / 2f, height * 0.42f, width * 0.22f, paint) // Head

                paint.color = 0xFFF59E0B.toInt()
                val bodyPath = Path().apply {
                    moveTo(width * 0.2f, height.toFloat())
                    quadTo(width * 0.25f, height * 0.65f, width * 0.35f, height * 0.65f)
                    lineTo(width * 0.65f, height * 0.65f)
                    quadTo(width * 0.75f, height * 0.65f, width * 0.8f, height.toFloat())
                    close()
                }
                paint.color = 0xFF4338CA.toInt()
                canvas.drawPath(bodyPath, paint)

                // Face features & sunglasses
                paint.color = 0xFF1E1B4B.toInt()
                canvas.drawRoundRect(width * 0.38f, height * 0.39f, width * 0.62f, height * 0.44f, 20f, 20f, paint)

                // Studio Badge
                paint.color = Color.WHITE
                paint.textSize = 32f
                paint.typeface = Typeface.DEFAULT_BOLD
                paint.textAlign = Paint.Align.CENTER
                canvas.drawText("Studio Portrait Shot", width / 2f, height * 0.92f, paint)
            }
            "product" -> {
                // Minimalist e-commerce sneaker / gadget backdrop
                paint.color = 0xFFF1F5F9.toInt()
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)

                // Soft podium shadow
                val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0x22000000.toInt()
                }
                canvas.drawOval(width * 0.2f, height * 0.65f, width * 0.8f, height * 0.75f, shadowPaint)

                // Product / Sneaker graphic
                val productPath = Path().apply {
                    moveTo(width * 0.25f, height * 0.62f)
                    quadTo(width * 0.3f, height * 0.45f, width * 0.5f, height * 0.42f)
                    lineTo(width * 0.7f, height * 0.5f)
                    quadTo(width * 0.8f, height * 0.55f, width * 0.78f, height * 0.62f)
                    close()
                }
                val shoeGradient = LinearGradient(width * 0.25f, height * 0.4f, width * 0.8f, height * 0.65f, 0xFF06B6D4.toInt(), 0xFF6366F1.toInt(), Shader.TileMode.CLAMP)
                paint.shader = shoeGradient
                canvas.drawPath(productPath, paint)
                paint.shader = null

                // Product details
                paint.color = 0xFF0F172A.toInt()
                paint.textSize = 30f
                paint.typeface = Typeface.DEFAULT_BOLD
                paint.textAlign = Paint.Align.CENTER
                canvas.drawText("E-Commerce Product Shot", width / 2f, height * 0.88f, paint)
            }
            "landscape" -> {
                // Twilight neon city
                val skyGradient = LinearGradient(0f, 0f, 0f, height * 0.7f, 0xFF1E1B4B.toInt(), 0xFFEC4899.toInt(), Shader.TileMode.CLAMP)
                paint.shader = skyGradient
                canvas.drawRect(0f, 0f, width.toFloat(), height * 0.7f, paint)
                paint.shader = null

                // Sun / Moon
                paint.color = 0xFFFDE047.toInt()
                canvas.drawCircle(width * 0.7f, height * 0.3f, 60f, paint)

                // Skyline buildings
                paint.color = 0xFF0B0F19.toInt()
                canvas.drawRect(width * 0.1f, height * 0.35f, width * 0.25f, height * 0.7f, paint)
                canvas.drawRect(width * 0.27f, height * 0.25f, width * 0.45f, height * 0.7f, paint)
                canvas.drawRect(width * 0.48f, height * 0.4f, width * 0.65f, height * 0.7f, paint)
                canvas.drawRect(width * 0.68f, height * 0.3f, width * 0.85f, height * 0.7f, paint)

                // Neon windows
                paint.color = 0xFF38BDF8.toInt()
                for (x in 290..430 step 30) {
                    for (y in 230..500 step 40) {
                        canvas.drawRect(x.toFloat(), y.toFloat(), (x + 15).toFloat(), (y + 20).toFloat(), paint)
                    }
                }

                // Water reflection
                val waterGradient = LinearGradient(0f, height * 0.7f, 0f, height.toFloat(), 0xFF0F172A.toInt(), 0xFF020617.toInt(), Shader.TileMode.CLAMP)
                paint.shader = waterGradient
                canvas.drawRect(0f, height * 0.7f, width.toFloat(), height.toFloat(), paint)
                paint.shader = null
            }
            "nature" -> {
                // Botanical Green Scene
                val natureBg = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), 0xFF064E3B.toInt(), 0xFF022C22.toInt(), Shader.TileMode.CLAMP)
                paint.shader = natureBg
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
                paint.shader = null

                // Large monstera leaves
                paint.color = 0xFF10B981.toInt()
                canvas.drawOval(width * 0.2f, height * 0.2f, width * 0.8f, height * 0.8f, paint)
                paint.color = 0xFF059669.toInt()
                canvas.drawOval(width * 0.3f, height * 0.3f, width * 0.7f, height * 0.7f, paint)

                // Dew drops
                paint.color = 0xAAFFFFFF.toInt()
                canvas.drawCircle(width * 0.45f, height * 0.4f, 15f, paint)
                canvas.drawCircle(width * 0.55f, height * 0.5f, 22f, paint)

                paint.color = Color.WHITE
                paint.textSize = 28f
                paint.typeface = Typeface.DEFAULT_BOLD
                paint.textAlign = Paint.Align.CENTER
                canvas.drawText("Nature Botanical Macro", width / 2f, height * 0.9f, paint)
            }
            else -> {
                // Modern Automotive / Abstract
                val carBg = LinearGradient(0f, 0f, width.toFloat(), height.toFloat(), 0xFF1E293B.toInt(), 0xFF0F172A.toInt(), Shader.TileMode.CLAMP)
                paint.shader = carBg
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
                paint.shader = null

                paint.color = 0xFFF59E0B.toInt()
                canvas.drawRoundRect(width * 0.15f, height * 0.45f, width * 0.85f, height * 0.65f, 40f, 40f, paint)
                paint.color = 0xFF111827.toInt()
                canvas.drawCircle(width * 0.3f, height * 0.65f, 50f, paint)
                canvas.drawCircle(width * 0.7f, height * 0.65f, 50f, paint)
            }
        }

        return bitmap
    }
}
