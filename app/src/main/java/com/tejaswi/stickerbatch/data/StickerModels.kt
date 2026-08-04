package com.tejaswi.stickerbatch.data

data class StickerItem(
    val fileName: String,
    val emojis: List<String> = listOf("🙂"),
    val accessibilityText: String = "Custom sticker"
)

data class StickerPack(
    val identifier: String,
    val name: String,
    val publisher: String,
    val trayImageFile: String,
    val imageDataVersion: String,
    val createdAt: Long,
    val sourceFolderUri: String? = null,
    val stickers: List<StickerItem>
)
