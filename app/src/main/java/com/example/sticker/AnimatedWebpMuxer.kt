package com.example.sticker

import android.graphics.Bitmap
import android.os.Build
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Pure-Kotlin WebP muxer that produces WhatsApp-compliant 512x512 static WebP (<= 100 KB)
 * and animated WebP (<= 500 KB) files using Android's native WebP frame encoder.
 */
object AnimatedWebpMuxer {

    const val STICKER_SIZE = 512
    const val MAX_STATIC_BYTES = 96 * 1024
    const val MAX_ANIMATED_BYTES = 480 * 1024

    fun encodeStaticWebp(bitmap: Bitmap, maxBytes: Int = MAX_STATIC_BYTES): ByteArray {
        val scaled = ensureSize(bitmap, STICKER_SIZE)
        val qualities = listOf(88, 76, 64, 50, 38, 25, 15)
        var bestBytes = ByteArray(0)
        for (q in qualities) {
            val bytes = compressSingleFrameWebp(scaled, q)
            bestBytes = bytes
            if (bytes.size <= maxBytes) {
                return bytes
            }
        }
        return bestBytes
    }

    fun encodeAnimatedWebp(
        frames: List<Bitmap>,
        frameDurationMs: Int = 120,
        maxBytes: Int = MAX_ANIMATED_BYTES
    ): ByteArray {
        require(frames.isNotEmpty()) { "Animated WebP requires at least one frame" }
        val normalizedFrames = if (frames.size == 1) {
            listOf(frames.first(), frames.first())
        } else {
            frames
        }

        val frameCandidates = buildList {
            add(normalizedFrames)
            if (normalizedFrames.size > 12) add(downsampleFrames(normalizedFrames, 12))
            if (normalizedFrames.size > 8) add(downsampleFrames(normalizedFrames, 8))
            if (normalizedFrames.size > 5) add(downsampleFrames(normalizedFrames, 5))
        }

        val qualities = listOf(72, 58, 44, 30, 20)
        var lastResult = ByteArray(0)

        for (candidate in frameCandidates) {
            val scaleFactor = normalizedFrames.size.toFloat() / candidate.size.toFloat()
            val adjustedDuration = (frameDurationMs * scaleFactor).toInt().coerceIn(50, 500)
            for (q in qualities) {
                val muxed = muxFrames(candidate, adjustedDuration, q)
                lastResult = muxed
                if (muxed.size <= maxBytes) {
                    return muxed
                }
            }
        }
        return lastResult
    }

    private fun downsampleFrames(frames: List<Bitmap>, targetCount: Int): List<Bitmap> {
        if (frames.size <= targetCount) return frames
        val result = ArrayList<Bitmap>(targetCount)
        val step = frames.size.toFloat() / targetCount.toFloat()
        for (i in 0 until targetCount) {
            val idx = (i * step).toInt().coerceIn(0, frames.lastIndex)
            result.add(frames[idx])
        }
        return result
    }

    private fun muxFrames(
        frames: List<Bitmap>,
        frameDurationMs: Int,
        quality: Int
    ): ByteArray {
        val anmfChunks = ArrayList<ByteArray>(frames.size)
        for (frame in frames) {
            val sized = ensureSize(frame, STICKER_SIZE)
            val singleWebp = compressSingleFrameWebp(sized, quality)
            val bitstreamChunks = extractBitstreamChunks(singleWebp)
            anmfChunks.add(buildAnmfChunk(STICKER_SIZE, STICKER_SIZE, frameDurationMs, bitstreamChunks))
        }

        val vp8xChunk = buildVp8xChunk(STICKER_SIZE, STICKER_SIZE, hasAlpha = true, hasAnimation = true)
        val animChunk = buildAnimChunk(bgraColor = 0, loopCount = 0)

        val payloadSize = 4 + vp8xChunk.size + animChunk.size + anmfChunks.sumOf { it.size }
        val out = ByteArrayOutputStream(8 + payloadSize)
        out.write("RIFF".toByteArray(Charsets.US_ASCII))
        out.write(int32LE(payloadSize))
        out.write("WEBP".toByteArray(Charsets.US_ASCII))
        out.write(vp8xChunk)
        out.write(animChunk)
        for (anmf in anmfChunks) {
            out.write(anmf)
        }
        return out.toByteArray()
    }

    internal fun extractBitstreamChunks(singleWebp: ByteArray): ByteArray {
        if (singleWebp.size < 12) return ByteArray(0)
        val out = ByteArrayOutputStream()
        var offset = 12
        while (offset + 8 <= singleWebp.size) {
            val tag = String(singleWebp, offset, 4, Charsets.US_ASCII)
            val chunkSize = readInt32LE(singleWebp, offset + 4)
            if (chunkSize < 0 || offset + 8 + chunkSize > singleWebp.size) break
            val paddedSize = chunkSize + (chunkSize and 1)
            if (tag == "ALPH" || tag == "VP8 " || tag == "VP8L") {
                out.write(tag.toByteArray(Charsets.US_ASCII))
                out.write(int32LE(chunkSize))
                out.write(singleWebp, offset + 8, chunkSize)
                if ((chunkSize and 1) != 0) {
                    out.write(0)
                }
            }
            offset += 8 + paddedSize
        }
        return out.toByteArray()
    }

    private fun buildVp8xChunk(width: Int, height: Int, hasAlpha: Boolean, hasAnimation: Boolean): ByteArray {
        val flags = (if (hasAnimation) 0x02 else 0) or (if (hasAlpha) 0x10 else 0)
        val out = ByteArrayOutputStream(18)
        out.write("VP8X".toByteArray(Charsets.US_ASCII))
        out.write(int32LE(10))
        out.write(flags)
        out.write(0)
        out.write(0)
        out.write(0)
        out.write(int24LE(width - 1))
        out.write(int24LE(height - 1))
        return out.toByteArray()
    }

    private fun buildAnimChunk(bgraColor: Int, loopCount: Int): ByteArray {
        val out = ByteArrayOutputStream(14)
        out.write("ANIM".toByteArray(Charsets.US_ASCII))
        out.write(int32LE(6))
        out.write(int32LE(bgraColor))
        out.write(loopCount and 0xFF)
        out.write((loopCount shr 8) and 0xFF)
        return out.toByteArray()
    }

    private fun buildAnmfChunk(
        width: Int,
        height: Int,
        durationMs: Int,
        bitstreamChunks: ByteArray
    ): ByteArray {
        val chunkPayloadSize = 16 + bitstreamChunks.size
        val out = ByteArrayOutputStream(8 + chunkPayloadSize + (chunkPayloadSize and 1))
        out.write("ANMF".toByteArray(Charsets.US_ASCII))
        out.write(int32LE(chunkPayloadSize))
        out.write(int24LE(0)) // Frame X / 2
        out.write(int24LE(0)) // Frame Y / 2
        out.write(int24LE(width - 1))
        out.write(int24LE(height - 1))
        out.write(int24LE(durationMs.coerceIn(10, 10_000)))
        out.write(0x02) // No alpha blending over previous frame, do not dispose
        out.write(bitstreamChunks)
        if ((chunkPayloadSize and 1) != 0) {
            out.write(0)
        }
        return out.toByteArray()
    }

    private fun compressSingleFrameWebp(bitmap: Bitmap, quality: Int): ByteArray {
        val baos = ByteArrayOutputStream()
        @Suppress("DEPRECATION")
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
        bitmap.compress(format, quality.coerceIn(0, 100), baos)
        return baos.toByteArray()
    }

    private fun ensureSize(bitmap: Bitmap, size: Int): Bitmap {
        if (bitmap.width == size && bitmap.height == size) return bitmap
        return Bitmap.createScaledBitmap(bitmap, size, size, true)
    }

    private fun int32LE(value: Int): ByteArray =
        ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array()

    private fun int24LE(value: Int): ByteArray = byteArrayOf(
        (value and 0xFF).toByte(),
        ((value shr 8) and 0xFF).toByte(),
        ((value shr 16) and 0xFF).toByte()
    )

    private fun readInt32LE(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)
}
