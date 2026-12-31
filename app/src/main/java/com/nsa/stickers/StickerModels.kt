package com.nsa.stickers

data class StickerItem(
    val imageFileName: String,
    val emojis: List<String> = listOf("🏸"),
    val isCustom: Boolean = false
)

data class StickerPack(
    val identifier: String,
    val name: String,
    val publisher: String,
    val trayImageFile: String,
    val imageDataVersion: String,
    val animatedStickerPack: Boolean = false,
    val isCustomPack: Boolean = false,
    val stickers: List<StickerItem> = emptyList()
)
