package com.tejaswi.stickerbatch.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class StickerRepository(private val context: Context) {
    private val root = File(context.filesDir, ROOT_FOLDER).apply { mkdirs() }
    private val indexFile = File(root, INDEX_FILE)

    fun loadPacks(): List<StickerPack> = synchronized(LOCK) {
        if (!indexFile.exists()) return@synchronized emptyList()
        runCatching {
            val json = JSONObject(indexFile.readText())
            val packs = json.optJSONArray("sticker_packs") ?: JSONArray()
            buildList {
                for (index in 0 until packs.length()) {
                    add(packs.getJSONObject(index).toStickerPack())
                }
            }.filter { packDirectory(it.identifier).isDirectory }
        }.getOrDefault(emptyList())
    }

    fun findPackByName(name: String): StickerPack? = synchronized(LOCK) {
        val canonicalName = PackNames.canonical(name)
        if (canonicalName.isEmpty()) return@synchronized null
        loadPacks().firstOrNull { PackNames.canonical(it.name) == canonicalName }
    }

    fun savePackIfNameAvailable(pack: StickerPack): Boolean = synchronized(LOCK) {
        val current = loadPacks()
        val duplicate = current.any {
            it.identifier != pack.identifier && PackNames.match(it.name, pack.name)
        }
        if (duplicate) return@synchronized false

        val withoutSameIdentifier = current.filterNot { it.identifier == pack.identifier }
        writeIndex(listOf(pack) + withoutSameIdentifier)
        runCatching { notifyPackChanged(pack.identifier) }
        true
    }

    fun removePack(identifier: String): Boolean = synchronized(LOCK) {
        val directory = packDirectory(identifier)
        val removed = !directory.exists() || directory.deleteRecursively()
        if (removed) {
            writeIndex(loadPacks().filterNot { it.identifier == identifier })
            notifyPackChanged(identifier)
        }
        removed
    }

    fun packDirectory(identifier: String): File = File(root, identifier)

    fun stickerFile(identifier: String, fileName: String): File? {
        val pack = loadPacks().firstOrNull { it.identifier == identifier } ?: return null
        val allowed = fileName == pack.trayImageFile || pack.stickers.any { it.fileName == fileName }
        if (!allowed || fileName.contains('/') || fileName.contains('\\')) return null
        return File(packDirectory(identifier), fileName).takeIf { it.isFile }
    }

    private fun writeIndex(packs: List<StickerPack>) {
        root.mkdirs()
        val payload = JSONObject().put(
            "sticker_packs",
            JSONArray().apply { packs.forEach { put(it.toJson()) } }
        )
        val temporary = File(root, "$INDEX_FILE.tmp")
        temporary.writeText(payload.toString())
        if (indexFile.exists() && !indexFile.delete()) {
            temporary.delete()
            error("Could not update the sticker pack index")
        }
        if (!temporary.renameTo(indexFile)) error("Could not finish saving the sticker pack index")
    }

    private fun notifyPackChanged(identifier: String) {
        val base = Uri.parse("content://${context.packageName}.stickercontentprovider")
        context.contentResolver.notifyChange(base.buildUpon().appendPath("metadata").build(), null)
        context.contentResolver.notifyChange(
            base.buildUpon().appendPath("metadata").appendPath(identifier).build(),
            null
        )
        context.contentResolver.notifyChange(
            base.buildUpon().appendPath("stickers").appendPath(identifier).build(),
            null
        )
    }

    private fun StickerPack.toJson() = JSONObject()
        .put("identifier", identifier)
        .put("name", name)
        .put("publisher", publisher)
        .put("tray_image_file", trayImageFile)
        .put("image_data_version", imageDataVersion)
        .put("created_at", createdAt)
        .put("source_folder_uri", sourceFolderUri)
        .put("stickers", JSONArray().apply {
            stickers.forEach { sticker ->
                put(
                    JSONObject()
                        .put("file_name", sticker.fileName)
                        .put("emojis", JSONArray(sticker.emojis))
                        .put("accessibility_text", sticker.accessibilityText)
                )
            }
        })

    private fun JSONObject.toStickerPack(): StickerPack {
        val stickerArray = getJSONArray("stickers")
        val stickers = buildList {
            for (index in 0 until stickerArray.length()) {
                val item = stickerArray.getJSONObject(index)
                val emojiArray = item.optJSONArray("emojis") ?: JSONArray()
                val emojis = buildList {
                    for (emojiIndex in 0 until emojiArray.length()) add(emojiArray.getString(emojiIndex))
                }
                add(
                    StickerItem(
                        fileName = item.getString("file_name"),
                        emojis = emojis.ifEmpty { listOf("🙂") },
                        accessibilityText = item.optString("accessibility_text", "Custom sticker")
                    )
                )
            }
        }
        return StickerPack(
            identifier = getString("identifier"),
            name = getString("name"),
            publisher = getString("publisher"),
            trayImageFile = getString("tray_image_file"),
            imageDataVersion = optString("image_data_version", "1"),
            createdAt = optLong("created_at", 0L),
            sourceFolderUri = optString("source_folder_uri").takeIf { it.isNotBlank() && it != "null" },
            stickers = stickers
        )
    }

    companion object {
        private const val ROOT_FOLDER = "sticker_packs"
        private const val INDEX_FILE = "packs.json"
        private val LOCK = Any()
    }
}
