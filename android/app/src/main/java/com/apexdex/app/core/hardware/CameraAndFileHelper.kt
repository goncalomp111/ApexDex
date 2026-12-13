package com.apexdex.app.core.hardware

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import com.apexdex.app.core.device.BatteryMonitor
import com.apexdex.app.core.device.ConnectionType
import com.apexdex.app.core.device.ConnectivityObserver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

enum class MediaFitMode(val fragmentValue: String, val labelPt: String) {
    CROP("crop", "Preencher 3:4"),
    FIT("fit", "Ajustar inteiro");

    companion object {
        fun fromUrlFragment(url: String?): MediaFitMode {
            if (url.isNullOrBlank()) return CROP
            val frag = url.substringAfter("#", "")
            return if (frag.contains("fit=fit", ignoreCase = true)) FIT else CROP
        }
    }
}

class CameraAndFileHelper(
    private val context: Context,
    private val connectivityObserver: ConnectivityObserver,
    private val batteryMonitor: BatteryMonitor
) {
    fun createTempCameraUri(): Uri {
        val dir = File(context.cacheDir, "images").apply { mkdirs() }
        val file = File(dir, "capture_${UUID.randomUUID()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    suspend fun compressUriAdaptively(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val network = connectivityObserver.networkStatus.value
            val battery = batteryMonitor.batteryState.value
            val constrained = !network.isConnected ||
                network.isMetered ||
                network.connectionType == ConnectionType.CELLULAR ||
                battery.isLowBattery

            val maxDimension = if (constrained) 1024 else 1600
            val jpegQuality = if (constrained) 68 else 85

            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }

            val sampleSize = calculateInSampleSize(
                boundsOptions.outWidth,
                boundsOptions.outHeight,
                maxDimension,
                maxDimension
            )

            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return@runCatching null

            val scaled = scaleDownIfNeeded(decoded, maxDimension)
            if (scaled !== decoded) decoded.recycle()

            val outDir = File(context.filesDir, "media").apply { mkdirs() }
            val outFile = File(outDir, "apexdex_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.JPEG, jpegQuality, fos)
            }
            scaled.recycle()
            outFile.absolutePath
        }.getOrNull()
    }

    /**
     * Renderiza e guarda um ficheiro JPG real em proporção exata 3:4 aplicando
     * zoom, deslocamento (pan), rotação (90° passos) e modo Crop vs Fit (fundo #111820).
     */
    suspend fun saveCroppedImage(
        sourcePath: String,
        fitMode: MediaFitMode,
        scale: Float,
        offsetXFraction: Float,
        offsetYFraction: Float,
        rotationDegrees: Int,
        targetWidth: Int = 1080,
        targetHeight: Int = 1440
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(sourcePath)
            if (!file.exists()) return@runCatching null

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(sourcePath, bounds)
            val sampleSize = calculateInSampleSize(
                bounds.outWidth,
                bounds.outHeight,
                targetHeight,
                targetHeight
            )
            val rawBitmap = BitmapFactory.decodeFile(
                sourcePath,
                BitmapFactory.Options().apply { inSampleSize = sampleSize }
            ) ?: return@runCatching null

            val normalizedRot = ((rotationDegrees % 360) + 360) % 360
            val srcBitmap = if (normalizedRot != 0) {
                val rotMatrix = Matrix().apply { postRotate(normalizedRot.toFloat()) }
                Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, rotMatrix, true).also {
                    if (it !== rawBitmap) rawBitmap.recycle()
                }
            } else {
                rawBitmap
            }

            val output = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            // Fundo Midnight Editorial (#111820) para modo Fit ou margens
            canvas.drawColor(Color.parseColor("#111820"))

            val srcW = srcBitmap.width.toFloat().coerceAtLeast(1f)
            val srcH = srcBitmap.height.toFloat().coerceAtLeast(1f)
            val dstW = targetWidth.toFloat()
            val dstH = targetHeight.toFloat()

            val baseScale = when (fitMode) {
                MediaFitMode.CROP -> maxOf(dstW / srcW, dstH / srcH)
                MediaFitMode.FIT -> minOf(dstW / srcW, dstH / srcH)
            }
            val finalScale = baseScale * scale.coerceIn(1f, 3.5f)

            val matrix = Matrix().apply {
                postTranslate(-srcW / 2f, -srcH / 2f)
                postScale(finalScale, finalScale)
                postTranslate(
                    dstW / 2f + offsetXFraction * dstW,
                    dstH / 2f + offsetYFraction * dstH
                )
            }

            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(srcBitmap, matrix, paint)
            srcBitmap.recycle()

            val outDir = File(context.filesDir, "media").apply { mkdirs() }
            val outFile = File(outDir, "apexdex_framed_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { fos ->
                output.compress(Bitmap.CompressFormat.JPEG, 88, fos)
            }
            output.recycle()
            outFile.absolutePath
        }.getOrNull()
    }

    /**
     * Desenha um selo minimalista de telemetria / ficha técnica (estilo Strava / Motorsport)
     * sobre uma cópia da foto principal com barra gradiente subtil na base e assinatura APEXDEX.
     */
    suspend fun applyTelemetryOverlay(
        sourcePath: String,
        primaryLine: String,
        secondaryTag: String = "APEXDEX"
    ): String? = withContext(Dispatchers.IO) {
        if (primaryLine.isBlank()) return@withContext sourcePath
        runCatching {
            val file = File(sourcePath)
            if (!file.exists()) return@runCatching null

            val decoded = BitmapFactory.decodeFile(sourcePath) ?: return@runCatching null
            val mutable = decoded.copy(Bitmap.Config.ARGB_8888, true)
            if (mutable !== decoded) decoded.recycle()

            val canvas = Canvas(mutable)
            val w = mutable.width.toFloat()
            val h = mutable.height.toFloat()
            val barHeight = (h * 0.145f).coerceIn(110f, 240f)
            val topY = h - barHeight

            val gradientPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f,
                    topY,
                    0f,
                    h,
                    intArrayOf(
                        Color.TRANSPARENT,
                        Color.argb(165, 17, 24, 32),
                        Color.argb(228, 17, 24, 32)
                    ),
                    floatArrayOf(0f, 0.45f, 1f),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, topY, w, h, gradientPaint)

            val padH = w * 0.045f
            val padBottom = barHeight * 0.28f
            val textBaselineY = h - padBottom

            // Risco técnico Performance Orange (#E87532) à esquerda
            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E87532")
            }
            val barW = (w * 0.008f).coerceAtLeast(5f)
            val primaryTextSize = (w * 0.036f).coerceIn(26f, 46f)
            val tagTextSize = (w * 0.025f).coerceIn(18f, 30f)

            canvas.drawRoundRect(
                padH,
                textBaselineY - primaryTextSize * 0.92f,
                padH + barW,
                textBaselineY + primaryTextSize * 0.14f,
                barW / 2f,
                barW / 2f,
                accentPaint
            )

            val primaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F3F4F2")
                textSize = primaryTextSize
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                fontFeatureSettings = "tnum"
            }

            val tagPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(215, 243, 244, 242)
                textSize = tagTextSize
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                letterSpacing = 0.16f
                textAlign = Paint.Align.RIGHT
            }

            val tagWidth = tagPaint.measureText(secondaryTag)
            val textStartX = padH + barW + w * 0.022f
            val maxPrimaryWidth = (w - textStartX - padH - tagWidth - w * 0.03f).coerceAtLeast(100f)
            var fittedLine = primaryLine.trim()
            while (fittedLine.length > 4 && primaryPaint.measureText(fittedLine) > maxPrimaryWidth) {
                fittedLine = fittedLine.dropLast(2).trimEnd() + "…"
            }

            canvas.drawText(fittedLine, textStartX, textBaselineY, primaryPaint)
            canvas.drawText(secondaryTag, w - padH, textBaselineY, tagPaint)

            val outDir = File(context.filesDir, "media").apply { mkdirs() }
            val outFile = File(outDir, "apexdex_stamped_${UUID.randomUUID()}.jpg")
            FileOutputStream(outFile).use { fos ->
                mutable.compress(Bitmap.CompressFormat.JPEG, 88, fos)
            }
            mutable.recycle()
            outFile.absolutePath
        }.getOrNull()
    }

    suspend fun copyVideoLocally(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val outDir = File(context.filesDir, "media").apply { mkdirs() }
            val outFile = File(outDir, "apexdex_video_${UUID.randomUUID()}.mp4")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return@runCatching null
            outFile.absolutePath
        }.getOrNull()
    }

    private fun calculateInSampleSize(
        width: Int,
        height: Int,
        reqWidth: Int,
        reqHeight: Int
    ): Int {
        var inSampleSize = 1
        if (height > reqHeight || width > reqWidth) {
            val halfHeight = height / 2
            val halfWidth = width / 2
            while (halfHeight / inSampleSize >= reqHeight && halfWidth / inSampleSize >= reqWidth) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDimension && h <= maxDimension) return bitmap
        val ratio = minOf(maxDimension.toFloat() / w, maxDimension.toFloat() / h)
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }
}
