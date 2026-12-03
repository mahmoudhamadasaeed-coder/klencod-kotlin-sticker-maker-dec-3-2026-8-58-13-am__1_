package com.example.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.sticker.StickerCropShape
import com.example.sticker.StickerProcessor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class StickerRepository(
    private val context: Context,
    private val dao: StickerDao,
    private val processor: StickerProcessor = StickerProcessor(context)
) {
    companion object {
        const val MAX_STICKERS_PER_PACK = 30
        const val MIN_STICKERS_FOR_WHATSAPP = 3
        const val DEVELOPER_PHONE_DISPLAY = "+201070803460"
        const val DEVELOPER_PHONE_DIGITS = "201070803460"
    }

    val packsWithStickers: Flow<List<PackWithStickers>> = dao.observePacksWithStickers()
    val developerMessages: Flow<List<DeveloperMessageEntity>> = dao.observeDeveloperMessages()

    suspend fun ensureInitialData() = withContext(Dispatchers.IO) {
        if (dao.getPackCount() == 0) {
            val packId = "pack_starter_01"
            val trayFile = processor.ensureDefaultTrayIcon(packId)
            dao.insertPack(
                StickerPackEntity(
                    id = packId,
                    name = "حزمتي الأولى",
                    publisher = "Sticker Maker",
                    trayIconPath = trayFile.absolutePath
                )
            )
        }
        if (dao.getDeveloperMessageCount() == 0) {
            dao.insertDeveloperMessage(
                DeveloperMessageEntity(
                    messageText = "أهلاً بك في Sticker Maker! يمكنك مراسلتي مباشرة من هنا داخل التطبيق أو إرسال رسالتك فوراً عبر واتساب على الهاتف ($DEVELOPER_PHONE_DISPLAY).",
                    isFromUser = false,
                    sentViaWhatsApp = false
                )
            )
        }
    }

    suspend fun createPack(name: String, publisher: String = "Sticker Maker"): String =
        withContext(Dispatchers.IO) {
            val cleanId = "pack_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            val trayFile = processor.ensureDefaultTrayIcon(cleanId)
            dao.insertPack(
                StickerPackEntity(
                    id = cleanId,
                    name = name.trim().ifEmpty { "حزمة جديدة" },
                    publisher = publisher.trim().ifEmpty { "Sticker Maker" },
                    trayIconPath = trayFile.absolutePath
                )
            )
            cleanId
        }

    suspend fun renamePack(packId: String, newName: String) = withContext(Dispatchers.IO) {
        val existing = dao.getPackById(packId) ?: return@withContext
        dao.updatePack(
            existing.copy(
                name = newName.trim().ifEmpty { existing.name },
                imageDataVersion = existing.imageDataVersion + 1
            )
        )
    }

    suspend fun deletePack(packId: String) = withContext(Dispatchers.IO) {
        dao.deletePackById(packId)
        processor.packDirectory(packId).deleteRecursively()
    }

    suspend fun addStickerToPack(
        packId: String,
        type: StickerType,
        sourceUri: Uri,
        cropShape: StickerCropShape,
        captionText: String,
        captionColor: Int,
        emojis: String,
        clipStartMs: Long = 0L
    ): Result<StickerEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val currentCount = dao.getStickerCountForPack(packId)
            if (currentCount >= MAX_STICKERS_PER_PACK) {
                throw IllegalStateException("اكتمل الحد الأقصى للحزمة (30 استيكر). أنشئ حزمة جديدة لإضافة المزيد.")
            }

            val stickerId = "stk_${UUID.randomUUID().toString().replace("-", "").take(10)}"
            val processed = when (type) {
                StickerType.STATIC -> processor.createStaticSticker(
                    packId, stickerId, sourceUri, cropShape, captionText, captionColor
                )
                StickerType.ANIMATED -> processor.createAnimatedSticker(
                    packId, stickerId, sourceUri, cropShape, captionText, captionColor
                )
                StickerType.VIDEO_AUDIO -> processor.createVideoSticker(
                    packId, stickerId, sourceUri, cropShape, captionText, captionColor, clipStartMs
                )
            }

            // If this is the first sticker in the pack, update the pack's tray icon automatically
            if (currentCount == 0) {
                BitmapFactory.decodeFile(processed.previewFile.absolutePath)?.let { previewBmp ->
                    processor.updateTrayIconFromBitmap(packId, previewBmp)
                    previewBmp.recycle()
                }
            }

            val entity = StickerEntity(
                id = stickerId,
                packId = packId,
                type = type,
                stickerFileName = processed.webpFile.name,
                webpPath = processed.webpFile.absolutePath,
                previewPath = processed.previewFile.absolutePath,
                sourceVideoPath = processed.sourceVideoFile?.absolutePath,
                hasAudio = processed.hasAudio,
                durationMs = processed.durationMs,
                emojis = emojis.ifBlank { "😊,✨" },
                captionText = captionText.trim()
            )
            dao.insertSticker(entity)
            dao.bumpPackVersion(packId)
            entity
        }
    }

    suspend fun deleteSticker(sticker: StickerEntity) = withContext(Dispatchers.IO) {
        dao.deleteStickerById(sticker.id)
        File(sticker.webpPath).delete()
        File(sticker.previewPath).delete()
        sticker.sourceVideoPath?.let { File(it).delete() }
        dao.bumpPackVersion(sticker.packId)
    }

    suspend fun sendDeveloperMessageInApp(
        text: String,
        sentViaWhatsApp: Boolean
    ) = withContext(Dispatchers.IO) {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return@withContext
        dao.insertDeveloperMessage(
            DeveloperMessageEntity(
                messageText = trimmed,
                isFromUser = true,
                sentViaWhatsApp = sentViaWhatsApp
            )
        )
        val ackText = if (sentViaWhatsApp) {
            "تم حفظ رسالتك في سجل التطبيق وفتح تطبيق واتساب على هاتفك لمراسلة المطور ($DEVELOPER_PHONE_DISPLAY)."
        } else {
            "تم استلام رسالتك داخل التطبيق بنجاح! يمكنك أيضاً الضغط على «مراسلة المطور» لفتح المحادثة مباشرة على تطبيق واتساب بهاتفك ($DEVELOPER_PHONE_DISPLAY)."
        }
        dao.insertDeveloperMessage(
            DeveloperMessageEntity(
                messageText = ackText,
                isFromUser = false,
                sentViaWhatsApp = sentViaWhatsApp
            )
        )
    }
}
