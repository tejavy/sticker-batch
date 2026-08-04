package com.tejaswi.stickerbatch.data

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor

class StickerContentProvider : ContentProvider() {
    private lateinit var repository: StickerRepository
    private lateinit var authority: String
    private lateinit var matcher: UriMatcher

    override fun onCreate(): Boolean {
        val appContext = requireNotNull(context).applicationContext
        authority = "${appContext.packageName}.stickercontentprovider"
        repository = StickerRepository(appContext)
        matcher = UriMatcher(UriMatcher.NO_MATCH).apply {
            addURI(authority, METADATA, METADATA_ALL)
            addURI(authority, "$METADATA/*", METADATA_ONE)
            addURI(authority, "$STICKERS/*", STICKER_LIST)
            addURI(authority, "$STICKER_ASSETS/*/*", STICKER_FILE)
        }
        return true
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor = when (matcher.match(uri)) {
        METADATA_ALL -> metadataCursor(uri, repository.loadPacks())
        METADATA_ONE -> metadataCursor(
            uri,
            repository.loadPacks().filter { it.identifier == uri.lastPathSegment }
        )
        STICKER_LIST -> stickerCursor(uri, uri.lastPathSegment.orEmpty())
        else -> throw IllegalArgumentException("Unknown sticker URI: $uri")
    }

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
        if (mode != "r" || matcher.match(uri) != STICKER_FILE) return null
        val segments = uri.pathSegments
        if (segments.size != 3) return null
        val file = repository.stickerFile(segments[1], segments[2]) ?: return null
        val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
        return AssetFileDescriptor(descriptor, 0, file.length())
    }

    override fun getType(uri: Uri): String = when (matcher.match(uri)) {
        METADATA_ALL -> "vnd.android.cursor.dir/vnd.$authority.$METADATA"
        METADATA_ONE -> "vnd.android.cursor.item/vnd.$authority.$METADATA"
        STICKER_LIST -> "vnd.android.cursor.dir/vnd.$authority.$STICKERS"
        STICKER_FILE -> if (uri.lastPathSegment?.endsWith(".png", true) == true) {
            "image/png"
        } else {
            "image/webp"
        }
        else -> throw IllegalArgumentException("Unknown sticker URI: $uri")
    }

    private fun metadataCursor(uri: Uri, packs: List<StickerPack>): MatrixCursor {
        return MatrixCursor(METADATA_COLUMNS).apply {
            packs.forEach { pack ->
                addRow(
                    arrayOf<Any?>(
                        pack.identifier,
                        pack.name,
                        pack.publisher,
                        pack.trayImageFile,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        pack.imageDataVersion,
                        0,
                        0
                    )
                )
            }
            setNotificationUri(requireNotNull(context).contentResolver, uri)
        }
    }

    private fun stickerCursor(uri: Uri, identifier: String): MatrixCursor {
        return MatrixCursor(STICKER_COLUMNS).apply {
            repository.loadPacks().firstOrNull { it.identifier == identifier }?.stickers?.forEach { sticker ->
                addRow(
                    arrayOf(
                        sticker.fileName,
                        sticker.emojis.joinToString(","),
                        sticker.accessibilityText
                    )
                )
            }
            setNotificationUri(requireNotNull(context).contentResolver, uri)
        }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri =
        throw UnsupportedOperationException("Sticker packs are read-only")

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = throw UnsupportedOperationException("Sticker packs are read-only")

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException("Sticker packs are read-only")

    companion object {
        private const val METADATA = "metadata"
        private const val STICKERS = "stickers"
        private const val STICKER_ASSETS = "stickers_asset"
        private const val METADATA_ALL = 1
        private const val METADATA_ONE = 2
        private const val STICKER_LIST = 3
        private const val STICKER_FILE = 4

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
            "whatsapp_will_not_cache_stickers",
            "animated_sticker_pack"
        )

        private val STICKER_COLUMNS = arrayOf(
            "sticker_file_name",
            "sticker_emoji",
            "sticker_accessibility_text"
        )
    }
}
