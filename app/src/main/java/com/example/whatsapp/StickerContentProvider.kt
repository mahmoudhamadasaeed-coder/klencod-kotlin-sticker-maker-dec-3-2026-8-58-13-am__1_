package com.example.whatsapp

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.example.BuildConfig
import com.example.data.PackWithStickers
import com.example.data.StickerDatabase
import com.example.data.StickerType
import com.example.sticker.StickerProcessor
import java.io.File

/**
 * Official WhatsApp Sticker ContentProvider exposing local 512x512 WebP packs
 * directly to the installed WhatsApp / WhatsApp Business app on the user's phone.
 */
class StickerContentProvider : ContentProvider() {

    companion object {
        val AUTHORITY: String
            get() = "${BuildConfig.APPLICATION_ID}.stickercontentprovider"

        private const val METADATA = "metadata"
        private const val STICKERS = "stickers"
        private const val STICKERS_ASSET = "stickers_asset"

        private const val CODE_METADATA = 1
        private const val CODE_METADATA_SINGLE = 2
        private const val CODE_STICKERS = 3
        private const val CODE_STICKER_ASSET = 4
        private const val CODE_TRAY_ICON = 5

        private val METADATA_COLUMNS = arrayOf(
            "sticker_pack_identifier",
            "sticker_pack_name",
            "sticker_pack_publisher",
            "sticker_pack_icon",
            "android_play_store_link",
            "ios_app_download_link",
            "sticker_pack_publisher_email",
            "sticker_pack_publisher_website",
            "sticker_pack_privacy_policy_website",
            "sticker_pack_license_agreement_website",
            "image_data_version",
            "avoid_cache",
            "animated_sticker_pack"
        )

        private val STICKER_COLUMNS = arrayOf(
            "sticker_file_name",
            "sticker_emoji"
        )
    }

    private lateinit var uriMatcher: UriMatcher

    override fun onCreate(): Boolean {
        val auth = AUTHORITY
        uriMatcher = UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI(auth, METADATA, CODE_METADATA)
            addURI(auth, "$METADATA/*", CODE_METADATA_SINGLE)
            addURI(auth, "$STICKERS/*", CODE_STICKERS)
            addURI(auth, "$STICKERS_ASSET/*/tray_icon.png", CODE_TRAY_ICON)
            addURI(auth, "$STICKERS_ASSET/*/*", CODE_STICKER_ASSET)
        }
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        val ctx = context ?: return null
        val dao = StickerDatabase.getInstance(ctx).stickerDao()
        return when (uriMatcher.match(uri)) {
            CODE_METADATA -> {
                val packs = dao.getPacksWithStickersSync()
                buildPackCursor(uri, packs)
            }
            CODE_METADATA_SINGLE -> {
                val packId = uri.lastPathSegment ?: return null
                val pack = dao.getPackWithStickersSync(packId)
                buildPackCursor(uri, listOfNotNull(pack))
            }
            CODE_STICKERS -> {
                val packId = uri.lastPathSegment ?: return null
                val pack = dao.getPackWithStickersSync(packId)
                buildStickersCursor(uri, pack)
            }
            else -> null
        }
    }

    private fun buildPackCursor(uri: Uri, packs: List<PackWithStickers>): Cursor {
        val cursor = MatrixCursor(METADATA_COLUMNS)
        for (entry in packs) {
            val isAnimatedPack = entry.stickers.any { it.type != StickerType.STATIC }
            cursor.addRow(
                arrayOf<Any?>(
                    entry.pack.id,
                    entry.pack.name,
                    entry.pack.publisher,
                    "tray_icon.png",
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    entry.pack.imageDataVersion.toString(),
                    0,
                    if (isAnimatedPack) 1 else 0
                )
            )
        }
        cursor.setNotificationUri(context?.contentResolver, uri)
        return cursor
    }

    private fun buildStickersCursor(uri: Uri, pack: PackWithStickers?): Cursor {
        val cursor = MatrixCursor(STICKER_COLUMNS)
        pack?.stickers?.take(30)?.forEach { sticker ->
            cursor.addRow(arrayOf<Any?>(sticker.stickerFileName, sticker.emojis))
        }
        cursor.setNotificationUri(context?.contentResolver, uri)
        return cursor
    }

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
        val ctx = context ?: return null
        val segments = uri.pathSegments
        if (segments.size < 3) return null
        val packId = segments[1]
        val fileName = segments[2]

        val dao = StickerDatabase.getInstance(ctx).stickerDao()
        val pack = dao.getPackWithStickersSync(packId) ?: return null
        val processor = StickerProcessor(ctx)

        val targetFile: File = if (fileName == "tray_icon.png") {
            val f = File(pack.pack.trayIconPath)
            if (f.exists()) f else processor.ensureDefaultTrayIcon(packId)
        } else {
            val sticker = pack.stickers.firstOrNull { it.stickerFileName == fileName } ?: return null
            val isAnimatedPack = pack.stickers.any { it.type != StickerType.STATIC }
            val rawFile = File(sticker.webpPath)
            if (isAnimatedPack && sticker.type == StickerType.STATIC) {
                val animCopy = File(processor.packDirectory(packId), "anim_${sticker.stickerFileName}")
                processor.ensureAnimatedWebpCopy(rawFile, animCopy)
            } else {
                rawFile
            }
        }

        if (!targetFile.exists()) return null
        val pfd = ParcelFileDescriptor.open(targetFile, ParcelFileDescriptor.MODE_READ_ONLY)
        return AssetFileDescriptor(pfd, 0, AssetFileDescriptor.UNKNOWN_LENGTH)
    }

    override fun getType(uri: Uri): String? {
        return when (uriMatcher.match(uri)) {
            CODE_METADATA -> "vnd.android.cursor.dir/vnd.$AUTHORITY.$METADATA"
            CODE_METADATA_SINGLE -> "vnd.android.cursor.item/vnd.$AUTHORITY.$METADATA"
            CODE_STICKERS -> "vnd.android.cursor.dir/vnd.$AUTHORITY.$STICKERS"
            CODE_TRAY_ICON -> "image/png"
            CODE_STICKER_ASSET -> "image/webp"
            else -> null
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0
}
