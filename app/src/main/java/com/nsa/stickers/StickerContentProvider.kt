package com.nsa.stickers

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import java.io.File

class StickerContentProvider : ContentProvider() {

    companion object {
        val AUTHORITY: String = BuildConfig.CONTENT_PROVIDER_AUTHORITY
        val AUTHORITY_URI: Uri = Uri.parse("content://$AUTHORITY")

        const val STICKER_PACK_IDENTIFIER_IN_QUERY = "sticker_pack_identifier"
        const val STICKER_PACK_NAME_IN_QUERY = "sticker_pack_name"
        const val STICKER_PACK_PUBLISHER_IN_QUERY = "sticker_pack_publisher"
        const val STICKER_PACK_ICON_IN_QUERY = "sticker_pack_icon"
        const val ANDROID_APP_DOWNLOAD_LINK_IN_QUERY = "android_play_store_link"
        const val IOS_APP_DOWNLOAD_LINK_IN_QUERY = "ios_app_download_link"
        const val PUBLISHER_EMAIL = "sticker_pack_publisher_email"
        const val PUBLISHER_WEBSITE = "sticker_pack_publisher_website"
        const val PRIVACY_POLICY_WEBSITE = "sticker_pack_privacy_policy_website"
        const val LICENSE_AGREEMENT_WEBSITE = "sticker_pack_license_agreement_website"
        const val IMAGE_DATA_VERSION = "image_data_version"
        const val AVOID_CACHE = "whatsapp_will_not_cache_stickers"
        const val ANIMATED_STICKER_PACK = "animated_sticker_pack"

        const val STICKER_FILE_NAME_IN_QUERY = "sticker_file_name"
        const val STICKER_FILE_EMOJI_IN_QUERY = "sticker_emoji"

        private const val CODE_METADATA = 1
        private const val CODE_METADATA_ONE = 2
        private const val CODE_STICKERS = 3
        private const val CODE_ASSET = 4
    }

    private val matcher = UriMatcher(UriMatcher.NO_MATCH).apply {
        addURI(AUTHORITY, "metadata", CODE_METADATA)
        addURI(AUTHORITY, "metadata/*", CODE_METADATA_ONE)
        addURI(AUTHORITY, "stickers/*", CODE_STICKERS)
        addURI(AUTHORITY, "stickers_asset/*/*", CODE_ASSET)
    }

    override fun onCreate(): Boolean = true

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? {
        val ctx = context ?: return null
        return when (matcher.match(uri)) {
            CODE_METADATA -> buildPackCursor(uri, StickerStore.loadAllPacks(ctx))
            CODE_METADATA_ONE -> {
                val id = uri.lastPathSegment ?: return null
                val pack = StickerStore.getPack(ctx, id) ?: return null
                buildPackCursor(uri, listOf(pack))
            }
            CODE_STICKERS -> {
                val id = uri.lastPathSegment ?: return null
                val pack = StickerStore.getPack(ctx, id) ?: return null
                val c = MatrixCursor(arrayOf(STICKER_FILE_NAME_IN_QUERY, STICKER_FILE_EMOJI_IN_QUERY))
                for (s in pack.stickers) {
                    c.addRow(arrayOf(s.imageFileName, s.emojis.joinToString(",")))
                }
                c.setNotificationUri(ctx.contentResolver, uri)
                c
            }
            else -> null
        }
    }

    private fun buildPackCursor(uri: Uri, packs: List<StickerPack>): Cursor {
        val cols = arrayOf(
            STICKER_PACK_IDENTIFIER_IN_QUERY,
            STICKER_PACK_NAME_IN_QUERY,
            STICKER_PACK_PUBLISHER_IN_QUERY,
            STICKER_PACK_ICON_IN_QUERY,
            ANDROID_APP_DOWNLOAD_LINK_IN_QUERY,
            IOS_APP_DOWNLOAD_LINK_IN_QUERY,
            PUBLISHER_EMAIL,
            PUBLISHER_WEBSITE,
            PRIVACY_POLICY_WEBSITE,
            LICENSE_AGREEMENT_WEBSITE,
            IMAGE_DATA_VERSION,
            AVOID_CACHE,
            ANIMATED_STICKER_PACK
        )
        val c = MatrixCursor(cols)
        for (p in packs) {
            if (p.stickers.size < 3 && !p.isCustomPack) continue
            c.addRow(
                arrayOf(
                    p.identifier,
                    p.name,
                    p.publisher,
                    p.trayImageFile,
                    "",
                    "",
                    "",
                    "",
                    "",
                    "",
                    p.imageDataVersion,
                    if (p.isCustomPack) 1 else 0,
                    if (p.animatedStickerPack) 1 else 0
                )
            )
        }
        context?.contentResolver?.let { c.setNotificationUri(it, uri) }
        return c
    }

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
        val ctx = context ?: return null
        val segs = uri.pathSegments
        if (segs.size < 3) return null
        val packId = segs[segs.size - 2]
        val fileName = segs[segs.size - 1]
        return try {
            if (packId == StickerStore.CUSTOM_PACK_ID) {
                val f = File(StickerStore.customDir(ctx), fileName)
                if (!f.exists()) return null
                val pfd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
                AssetFileDescriptor(pfd, 0, AssetFileDescriptor.UNKNOWN_LENGTH)
            } else {
                ctx.assets.openFd("$packId/$fileName")
            }
        } catch (_: Exception) {
            null
        }
    }

    override fun getType(uri: Uri): String? = when (matcher.match(uri)) {
        CODE_METADATA -> "vnd.android.cursor.dir/vnd.$AUTHORITY.metadata"
        CODE_METADATA_ONE -> "vnd.android.cursor.item/vnd.$AUTHORITY.metadata"
        CODE_STICKERS -> "vnd.android.cursor.dir/vnd.$AUTHORITY.stickers"
        CODE_ASSET -> if (uri.lastPathSegment?.endsWith(".png") == true) "image/png" else "image/webp"
        else -> null
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = 0
}
