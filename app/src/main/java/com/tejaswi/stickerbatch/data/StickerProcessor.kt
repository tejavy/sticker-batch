package com.tejaswi.stickerbatch.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

class StickerProcessor(
    private val context: Context,
    private val repository: StickerRepository
) {
    suspend fun createPack(
        sourceUris: List<Uri>,
        name: String,
        publisher: String,
        onProgress: (completed: Int, total: Int) -> Unit
    ): StickerPack = withContext(Dispatchers.IO) {
        require(sourceUris.size in MIN_STICKERS..MAX_STICKERS) {
            "Choose between $MIN_STICKERS and $MAX_STICKERS images"
        }
        val safeName = name.trim().take(128)
        val safePublisher = publisher.trim().take(128)
        require(safeName.isNotBlank()) { "Enter a pack name" }
        require(safePublisher.isNotBlank()) { "Enter a creator name" }
        if (repository.findPackByName(safeName) != null) throw DuplicatePackNameException(safeName)

        val identifier = "pack_${System.currentTimeMillis().toString(36)}_${UUID.randomUUID().toString().take(8)}"
        val directory = repository.packDirectory(identifier)
        check(directory.mkdirs()) { "Could not create storage for this pack" }

        try {
            val items = convertSources(sourceUris, directory, onProgress)

            val pack = StickerPack(
                identifier = identifier,
                name = safeName,
                publisher = safePublisher,
                trayImageFile = TRAY_FILE,
                imageDataVersion = System.currentTimeMillis().toString(),
                createdAt = System.currentTimeMillis(),
                stickers = items
            )
            if (!repository.savePackIfNameAvailable(pack)) throw DuplicatePackNameException(safeName)
            pack
        } catch (error: Throwable) {
            directory.deleteRecursively()
            throw error
        }
    }

    suspend fun syncPackFromFolder(
        pack: StickerPack,
        folderUri: Uri,
        onProgress: (completed: Int, total: Int) -> Unit
    ): StickerPack = withContext(Dispatchers.IO) {
        val current = repository.loadPacks().firstOrNull { it.identifier == pack.identifier }
            ?: error("This sticker pack no longer exists")
        val folderImages = FolderImageSource(context).read(folderUri)
        require(folderImages.size >= MIN_STICKERS) {
            "The folder needs at least $MIN_STICKERS images"
        }
        require(folderImages.size <= MAX_STICKERS) {
            "The folder contains ${folderImages.size} images; WhatsApp allows at most $MAX_STICKERS"
        }

        val currentDirectory = repository.packDirectory(current.identifier)
        val suffix = UUID.randomUUID().toString().take(8)
        val stagedDirectory = repository.packDirectory("${current.identifier}_sync_$suffix")
        val backupDirectory = repository.packDirectory("${current.identifier}_backup_$suffix")
        check(stagedDirectory.mkdirs()) { "Could not prepare the folder sync" }

        var oldPackMoved = false
        var newPackMoved = false
        try {
            val items = convertSources(folderImages.map { it.uri }, stagedDirectory, onProgress)
            val previousVersion = current.imageDataVersion.toLongOrNull() ?: 0L
            val updated = current.copy(
                imageDataVersion = max(System.currentTimeMillis(), previousVersion + 1).toString(),
                sourceFolderUri = folderUri.toString(),
                stickers = items
            )

            check(currentDirectory.renameTo(backupDirectory)) { "Could not stage the existing pack" }
            oldPackMoved = true
            check(stagedDirectory.renameTo(currentDirectory)) { "Could not activate the synced pack" }
            newPackMoved = true
            check(repository.savePackIfNameAvailable(updated)) { "Another pack now uses this name" }
            backupDirectory.deleteRecursively()
            updated
        } catch (error: Throwable) {
            if (newPackMoved && currentDirectory.exists()) currentDirectory.deleteRecursively()
            if (oldPackMoved && backupDirectory.exists()) backupDirectory.renameTo(currentDirectory)
            if (stagedDirectory.exists()) stagedDirectory.deleteRecursively()
            throw error
        }
    }

    suspend fun appendStickerToPack(pack: StickerPack, sourceUri: Uri): StickerPack =
        withContext(Dispatchers.IO) {
            val current = repository.loadPacks().firstOrNull { it.identifier == pack.identifier }
                ?: error("This sticker pack no longer exists")
            require(current.stickers.size < MAX_STICKERS) {
                "${current.name} already has WhatsApp's maximum of $MAX_STICKERS stickers"
            }

            val decoded = decodeBitmap(sourceUri) ?: error("This image could not be opened")
            val sticker = renderSticker(decoded)
            if (sticker !== decoded) decoded.recycle()
            val fileName = "sticker_add_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}.webp"
            val destination = File(repository.packDirectory(current.identifier), fileName)
            try {
                destination.writeBytes(compressSticker(sticker))
                val previousVersion = current.imageDataVersion.toLongOrNull() ?: 0L
                val updated = current.copy(
                    imageDataVersion = max(System.currentTimeMillis(), previousVersion + 1).toString(),
                    stickers = current.stickers + StickerItem(
                        fileName = fileName,
                        accessibilityText = "Custom sticker ${current.stickers.size + 1}"
                    )
                )
                check(repository.savePackIfNameAvailable(updated)) {
                    "Another pack now uses this name"
                }
                updated
            } catch (error: Throwable) {
                destination.delete()
                throw error
            } finally {
                sticker.recycle()
            }
        }

    private fun convertSources(
        sourceUris: List<Uri>,
        directory: File,
        onProgress: (completed: Int, total: Int) -> Unit
    ): List<StickerItem> = sourceUris.mapIndexed { index, uri ->
        val decoded = decodeBitmap(uri)
            ?: error("Image ${index + 1} could not be opened")
        val sticker = renderSticker(decoded)
        if (sticker !== decoded) decoded.recycle()

        try {
            val fileName = "sticker_${(index + 1).toString().padStart(2, '0')}.webp"
            val bytes = compressSticker(sticker)
            File(directory, fileName).writeBytes(bytes)

            if (index == 0) writeTrayIcon(sticker, File(directory, TRAY_FILE))
            onProgress(index + 1, sourceUris.size)

            StickerItem(
                fileName = fileName,
                accessibilityText = "Custom sticker ${index + 1}"
            )
        } finally {
            sticker.recycle()
        }
    }

    private fun decodeBitmap(uri: Uri): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val width = info.size.width
                val height = info.size.height
                val longest = max(width, height)
                if (longest > MAX_DECODE_EDGE) {
                    val ratio = MAX_DECODE_EDGE.toFloat() / longest
                    decoder.setTargetSize(
                        (width * ratio).roundToInt().coerceAtLeast(1),
                        (height * ratio).roundToInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            decodeLegacy(uri)
        }
    }

    private fun decodeLegacy(uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / sample > MAX_DECODE_EDGE) sample *= 2
        val options = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, options)
        } ?: return null

        val rotation = context.contentResolver.openInputStream(uri)?.use { input ->
            when (ExifInterface(input).rotationDegrees) {
                90 -> 90f
                180 -> 180f
                270 -> 270f
                else -> 0f
            }
        } ?: 0f
        if (rotation == 0f) return bitmap
        return Bitmap.createBitmap(
            bitmap,
            0,
            0,
            bitmap.width,
            bitmap.height,
            Matrix().apply { postRotate(rotation) },
            true
        ).also { bitmap.recycle() }
    }

    private fun renderSticker(source: Bitmap): Bitmap {
        val output = Bitmap.createBitmap(STICKER_EDGE, STICKER_EDGE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        canvas.drawColor(Color.TRANSPARENT)
        val scale = minOf(
            STICKER_EDGE.toFloat() / source.width,
            STICKER_EDGE.toFloat() / source.height
        )
        val width = source.width * scale
        val height = source.height * scale
        val left = (STICKER_EDGE - width) / 2f
        val top = (STICKER_EDGE - height) / 2f
        canvas.drawBitmap(
            source,
            null,
            android.graphics.RectF(left, top, left + width, top + height),
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        )
        return output
    }

    @Suppress("DEPRECATION")
    private fun compressSticker(bitmap: Bitmap): ByteArray {
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            Bitmap.CompressFormat.WEBP
        }
        var last = ByteArray(0)
        for (quality in 92 downTo 8 step 6) {
            val encoded = ByteArrayOutputStream().use { stream ->
                check(bitmap.compress(format, quality, stream)) { "WebP conversion failed" }
                stream.toByteArray()
            }
            last = ImageMetadataStripper.stripWebp(encoded)
            if (last.size <= MAX_STICKER_BYTES) return last
        }
        error("This image is too detailed to fit WhatsApp's 100 KB sticker limit")
    }

    private fun writeTrayIcon(sticker: Bitmap, output: File) {
        val tray = Bitmap.createScaledBitmap(sticker, TRAY_EDGE, TRAY_EDGE, true)
        val encoded = ByteArrayOutputStream().use { stream ->
            check(tray.compress(Bitmap.CompressFormat.PNG, 100, stream)) { "Tray icon conversion failed" }
            stream.toByteArray()
        }
        tray.recycle()
        val bytes = ImageMetadataStripper.stripPng(encoded)
        check(bytes.size <= MAX_TRAY_BYTES) { "Tray icon exceeds WhatsApp's 50 KB limit" }
        output.writeBytes(bytes)
    }

    companion object {
        const val MIN_STICKERS = 3
        const val MAX_STICKERS = 30
        private const val STICKER_EDGE = 512
        private const val TRAY_EDGE = 96
        private const val MAX_DECODE_EDGE = 2048
        private const val MAX_STICKER_BYTES = 100 * 1024
        private const val MAX_TRAY_BYTES = 50 * 1024
        private const val TRAY_FILE = "tray.png"
    }
}
