package com.example.sticker

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Movie
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

enum class StickerCropShape(val labelAr: String) {
    FIT("ملائمة كاملة"),
    SQUARE("مربع ممتلئ"),
    ROUNDED("زوايا ناعمة"),
    CIRCLE("دائري")
}

data class ProcessedStickerResult(
    val webpFile: File,
    val previewFile: File,
    val sourceVideoFile: File?,
    val hasAudio: Boolean,
    val durationMs: Long
)

class StickerProcessor(private val context: Context) {

    fun packDirectory(packId: String): File {
        return File(context.filesDir, "sticker_packs/$packId").apply { mkdirs() }
    }

    fun ensureDefaultTrayIcon(packId: String): File {
        val dir = packDirectory(packId)
        val trayFile = File(dir, "tray_icon.png")
        if (!trayFile.exists()) {
            val bitmap = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2EAD9C")
            }
            canvas.drawRoundRect(RectF(0f, 0f, 96f, 96f), 28f, 28f, bgPaint)

            val facePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            canvas.drawCircle(48f, 48f, 30f, facePaint)

            val featurePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2EAD9C")
                style = Paint.Style.STROKE
                strokeWidth = 4.5f
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawArc(RectF(31f, 36f, 42f, 46f), 190f, 160f, false, featurePaint)
            canvas.drawArc(RectF(54f, 36f, 65f, 46f), 190f, 160f, false, featurePaint)

            val mouthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2EAD9C")
                style = Paint.Style.FILL
            }
            canvas.drawArc(RectF(35f, 46f, 61f, 66f), 0f, 180f, true, mouthPaint)

            FileOutputStream(trayFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
            }
            bitmap.recycle()
        }
        return trayFile
    }

    fun updateTrayIconFromBitmap(packId: String, source: Bitmap): File {
        val dir = packDirectory(packId)
        val trayFile = File(dir, "tray_icon.png")
        val scaled = Bitmap.createScaledBitmap(source, 96, 96, true)
        FileOutputStream(trayFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        if (scaled !== source) scaled.recycle()
        return trayFile
    }

    /**
     * Supports ALL image formats supported by Android (PNG, JPG, JPEG, WEBP, GIF, BMP, HEIC/HEIF, AVIF).
     */
    fun createStaticSticker(
        packId: String,
        stickerId: String,
        sourceUri: Uri,
        cropShape: StickerCropShape,
        captionText: String,
        captionColor: Int
    ): ProcessedStickerResult {
        val rawBitmap = decodeAnyImage(sourceUri)
            ?: throw IllegalArgumentException("تعذر قراءة الصورة المختارة، تأكد من صيغة الملف.")
        val styled = renderStickerFrame(rawBitmap, cropShape, captionText, captionColor)
        if (rawBitmap !== styled) rawBitmap.recycle()

        val dir = packDirectory(packId)
        val webpFile = File(dir, "$stickerId.webp")
        val previewFile = File(dir, "${stickerId}_preview.png")

        val webpBytes = AnimatedWebpMuxer.encodeStaticWebp(styled)
        webpFile.writeBytes(webpBytes)
        FileOutputStream(previewFile).use { fos ->
            styled.compress(Bitmap.CompressFormat.PNG, 92, fos)
        }
        styled.recycle()

        return ProcessedStickerResult(
            webpFile = webpFile,
            previewFile = previewFile,
            sourceVideoFile = null,
            hasAudio = false,
            durationMs = 0L
        )
    }

    /**
     * Converts animated GIF / WebP (or animates any image if single-frame) into a 512x512 animated WebP.
     */
    fun createAnimatedSticker(
        packId: String,
        stickerId: String,
        sourceUri: Uri,
        cropShape: StickerCropShape,
        captionText: String,
        captionColor: Int
    ): ProcessedStickerResult {
        val frames = decodeGifOrImageFrames(sourceUri)
        val styledFrames = frames.map { frame ->
            val rendered = renderStickerFrame(frame, cropShape, captionText, captionColor)
            if (frame !== rendered) frame.recycle()
            rendered
        }

        val dir = packDirectory(packId)
        val webpFile = File(dir, "$stickerId.webp")
        val previewFile = File(dir, "${stickerId}_preview.png")

        val webpBytes = AnimatedWebpMuxer.encodeAnimatedWebp(styledFrames, frameDurationMs = 110)
        webpFile.writeBytes(webpBytes)
        FileOutputStream(previewFile).use { fos ->
            styledFrames.first().compress(Bitmap.CompressFormat.PNG, 92, fos)
        }
        styledFrames.forEach { it.recycle() }

        return ProcessedStickerResult(
            webpFile = webpFile,
            previewFile = previewFile,
            sourceVideoFile = null,
            hasAudio = false,
            durationMs = 2400L
        )
    }

    /**
     * Extracts frames from a video (max 5s segment) into a WhatsApp-compliant 512x512 animated WebP,
     * while preserving the local video+audio file for in-app playback with sound.
     */
    fun createVideoSticker(
        packId: String,
        stickerId: String,
        sourceUri: Uri,
        cropShape: StickerCropShape,
        captionText: String,
        captionColor: Int,
        clipStartMs: Long = 0L
    ): ProcessedStickerResult {
        val dir = packDirectory(packId)
        val videosDir = File(dir, "videos").apply { mkdirs() }
        val localVideoFile = File(videosDir, "$stickerId.mp4")

        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(localVideoFile).use { output ->
                input.copyTo(output)
            }
        } ?: throw IllegalArgumentException("تعذر قراءة ملف الفيديو.")

        val hasAudio = checkVideoHasAudio(localVideoFile.absolutePath)
        val retriever = MediaMetadataRetriever()
        val frames = mutableListOf<Bitmap>()
        var totalDurationMs = 3000L

        try {
            retriever.setDataSource(localVideoFile.absolutePath)
            totalDurationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 3000L

            val startMs = clipStartMs.coerceIn(0L, (totalDurationMs - 400L).coerceAtLeast(0L))
            val clipDuration = min(4000L, (totalDurationMs - startMs).coerceAtLeast(500L))
            val frameCount = 12
            val stepUs = (clipDuration * 1000L) / frameCount

            for (i in 0 until frameCount) {
                val timeUs = (startMs * 1000L) + (i * stepUs)
                val rawFrame = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                    retriever.getScaledFrameAtTime(
                        timeUs,
                        MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                        AnimatedWebpMuxer.STICKER_SIZE,
                        AnimatedWebpMuxer.STICKER_SIZE
                    )
                } else {
                    retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }
                if (rawFrame != null) {
                    val rendered = renderStickerFrame(rawFrame, cropShape, captionText, captionColor)
                    if (rawFrame !== rendered) rawFrame.recycle()
                    frames.add(rendered)
                }
            }
        } finally {
            retriever.release()
        }

        if (frames.isEmpty()) {
            throw IllegalStateException("لم نتمكن من استخراج إطارات الفيديو.")
        }

        val webpFile = File(dir, "$stickerId.webp")
        val previewFile = File(dir, "${stickerId}_preview.png")

        val frameDuration = (min(totalDurationMs, 4000L) / frames.size).toInt().coerceIn(80, 260)
        val webpBytes = AnimatedWebpMuxer.encodeAnimatedWebp(frames, frameDurationMs = frameDuration)
        webpFile.writeBytes(webpBytes)
        FileOutputStream(previewFile).use { fos ->
            frames.first().compress(Bitmap.CompressFormat.PNG, 92, fos)
        }
        frames.forEach { it.recycle() }

        return ProcessedStickerResult(
            webpFile = webpFile,
            previewFile = previewFile,
            sourceVideoFile = localVideoFile,
            hasAudio = hasAudio,
            durationMs = totalDurationMs
        )
    }

    /**
     * WhatsApp requires every sticker in an animated pack to be animated WebP.
     * If a pack mixes static and animated/video stickers, wraps static stickers into a 2-frame animated WebP.
     */
    fun ensureAnimatedWebpCopy(staticWebpFile: File, targetAnimatedFile: File): File {
        if (targetAnimatedFile.exists() && targetAnimatedFile.lastModified() >= staticWebpFile.lastModified()) {
            return targetAnimatedFile
        }
        val bitmap = BitmapFactory.decodeFile(staticWebpFile.absolutePath)
            ?: return staticWebpFile
        val bytes = AnimatedWebpMuxer.encodeAnimatedWebp(listOf(bitmap, bitmap), frameDurationMs = 500)
        bitmap.recycle()
        targetAnimatedFile.writeBytes(bytes)
        return targetAnimatedFile
    }

    private fun decodeAnyImage(uri: Uri): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    if (w > 1024 || h > 1024) {
                        val scale = 1024f / maxOf(w, h)
                        decoder.setTargetSize((w * scale).toInt().coerceAtLeast(1), (h * scale).toInt().coerceAtLeast(1))
                    }
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            }
        } catch (_: Exception) {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }
    }

    private fun decodeGifOrImageFrames(uri: Uri): List<Bitmap> {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return emptyList()

        @Suppress("DEPRECATION")
        val movie = Movie.decodeByteArray(bytes, 0, bytes.size)
        if (movie != null && movie.width() > 0 && movie.height() > 0) {
            val duration = movie.duration().takeIf { it > 0 } ?: 1000
            val frameCount = 14
            val result = ArrayList<Bitmap>(frameCount)
            for (i in 0 until frameCount) {
                val time = ((i * duration) / frameCount).coerceAtMost(duration - 1)
                movie.setTime(time)
                val bmp = Bitmap.createBitmap(movie.width(), movie.height(), Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bmp)
                canvas.drawColor(Color.TRANSPARENT)
                movie.draw(canvas, 0f, 0f)
                result.add(bmp)
            }
            return result
        }

        // Fallback if input is a static image or WebP: build gentle 6-frame pulse animation
        val single = decodeAnyImage(uri) ?: return emptyList()
        val animatedFallback = ArrayList<Bitmap>(6)
        val scales = listOf(0.92f, 0.96f, 1.0f, 0.96f, 0.92f, 0.94f)
        for (s in scales) {
            val canvasBmp = Bitmap.createBitmap(
                AnimatedWebpMuxer.STICKER_SIZE,
                AnimatedWebpMuxer.STICKER_SIZE,
                Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(canvasBmp)
            val targetW = (AnimatedWebpMuxer.STICKER_SIZE * s).toInt()
            val targetH = (AnimatedWebpMuxer.STICKER_SIZE * s).toInt()
            val left = (AnimatedWebpMuxer.STICKER_SIZE - targetW) / 2f
            val top = (AnimatedWebpMuxer.STICKER_SIZE - targetH) / 2f
            val dest = RectF(left, top, left + targetW, top + targetH)
            canvas.drawBitmap(single, null, dest, Paint(Paint.FILTER_BITMAP_FLAG))
            animatedFallback.add(canvasBmp)
        }
        single.recycle()
        return animatedFallback
    }

    private fun renderStickerFrame(
        source: Bitmap,
        cropShape: StickerCropShape,
        captionText: String,
        captionColor: Int
    ): Bitmap {
        val size = AnimatedWebpMuxer.STICKER_SIZE
        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val pad = 18f
        val drawArea = RectF(pad, pad, size - pad, size - pad)

        canvas.save()
        when (cropShape) {
            StickerCropShape.CIRCLE -> {
                val path = Path().apply {
                    addOval(drawArea, Path.Direction.CW)
                }
                canvas.clipPath(path)
            }
            StickerCropShape.ROUNDED -> {
                val path = Path().apply {
                    addRoundRect(drawArea, 68f, 68f, Path.Direction.CW)
                }
                canvas.clipPath(path)
            }
            StickerCropShape.SQUARE -> {
                canvas.clipRect(drawArea)
            }
            StickerCropShape.FIT -> Unit
        }

        val srcW = source.width.toFloat().coerceAtLeast(1f)
        val srcH = source.height.toFloat().coerceAtLeast(1f)
        val availW = drawArea.width()
        val availH = drawArea.height()

        val scale = when (cropShape) {
            StickerCropShape.FIT -> min(availW / srcW, availH / srcH)
            StickerCropShape.SQUARE, StickerCropShape.ROUNDED, StickerCropShape.CIRCLE ->
                maxOf(availW / srcW, availH / srcH)
        }

        val dstW = srcW * scale
        val dstH = srcH * scale
        val left = drawArea.centerX() - dstW / 2f
        val top = drawArea.centerY() - dstH / 2f
        val dstRect = RectF(left, top, left + dstW, top + dstH)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(source, null, dstRect, paint)
        canvas.restore()

        val trimmedCaption = captionText.trim()
        if (trimmedCaption.isNotEmpty()) {
            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = captionColor
                textSize = 54f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
            }
            val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#111B19")
                textSize = 54f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                textAlign = Paint.Align.CENTER
                style = Paint.Style.STROKE
                strokeWidth = 10f
                strokeJoin = Paint.Join.ROUND
            }
            val x = size / 2f
            val y = size - 44f
            canvas.drawText(trimmedCaption, x, y, strokePaint)
            canvas.drawText(trimmedCaption, x, y, textPaint)
        }

        return output
    }

    private fun checkVideoHasAudio(path: String): Boolean {
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(path)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: ""
                if (mime.startsWith("audio/")) {
                    return true
                }
            }
            false
        } catch (_: Exception) {
            false
        } finally {
            extractor.release()
        }
    }
}
