package com.nsa.stickers

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

object StickerStore {
    const val CUSTOM_PACK_ID = "nsa_custom"
    private const val PREFS = "nsa_stickers_prefs"
    private const val KEY_CUSTOM_VERSION = "custom_pack_version"

    fun customDir(context: Context): File {
        val dir = File(context.filesDir, "custom_stickers")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun getCustomVersion(context: Context): Int {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getInt(KEY_CUSTOM_VERSION, 1)
    }

    fun bumpCustomVersion(context: Context): Int {
        val next = getCustomVersion(context) + 1
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_CUSTOM_VERSION, next)
            .apply()
        return next
    }

    fun loadAllPacks(context: Context): List<StickerPack> {
        val result = mutableListOf<StickerPack>()
        try {
            val raw = context.assets.open("contents.json").bufferedReader().use { it.readText() }
            val json = JSONObject(raw)
            val arr = json.getJSONArray("sticker_packs")
            for (i in 0 until arr.length()) {
                val p = arr.getJSONObject(i)
                val stArr = p.getJSONArray("stickers")
                val items = mutableListOf<StickerItem>()
                for (j in 0 until stArr.length()) {
                    val s = stArr.getJSONObject(j)
                    val emArr = s.optJSONArray("emojis") ?: JSONArray()
                    val emojis = (0 until emArr.length()).map { emArr.getString(it) }.ifEmpty { listOf("🏸") }
                    items.add(StickerItem(s.getString("image_file"), emojis, isCustom = false))
                }
                result.add(
                    StickerPack(
                        identifier = p.getString("identifier"),
                        name = p.getString("name"),
                        publisher = p.optString("publisher", "NSA Badminton Club"),
                        trayImageFile = p.getString("tray_image_file"),
                        imageDataVersion = p.optString("image_data_version", "1"),
                        animatedStickerPack = p.optBoolean("animated_sticker_pack", false),
                        isCustomPack = false,
                        stickers = items
                    )
                )
            }
        } catch (_: Exception) {
        }

        // Append user's dynamic custom pack
        val dir = customDir(context)
        val customFiles = dir.listFiles { f -> f.isFile && f.name.endsWith(".webp") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
        val customItems = customFiles.take(30).map {
            StickerItem(imageFileName = it.name, emojis = listOf("🏸", "🔥"), isCustom = true)
        }
        result.add(
            StickerPack(
                identifier = CUSTOM_PACK_ID,
                name = "My Custom NSA Pack",
                publisher = "NSA Studio",
                trayImageFile = "tray_custom.png",
                imageDataVersion = getCustomVersion(context).toString(),
                animatedStickerPack = false,
                isCustomPack = true,
                stickers = customItems
            )
        )
        return result
    }

    fun getPack(context: Context, id: String): StickerPack? {
        return loadAllPacks(context).firstOrNull { it.identifier == id }
    }

    fun saveCustomSticker(context: Context, bitmap: Bitmap): File {
        val scaled = if (bitmap.width != 512 || bitmap.height != 512) {
            Bitmap.createScaledBitmap(bitmap, 512, 512, true)
        } else bitmap

        val dir = customDir(context)
        val file = File(dir, "custom_${System.currentTimeMillis()}.webp")
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        var quality = 90
        do {
            FileOutputStream(file).use { out ->
                scaled.compress(format, quality, out)
            }
            quality -= 10
        } while (file.length() > 98 * 1024 && quality >= 30)

        // Ensure tray icon exists for custom pack
        val trayFile = File(dir, "tray_custom.png")
        if (!trayFile.exists()) {
            val tray = Bitmap.createScaledBitmap(scaled, 96, 96, true)
            FileOutputStream(trayFile).use { out ->
                tray.compress(Bitmap.CompressFormat.PNG, 95, out)
            }
        }
        bumpCustomVersion(context)
        return file
    }

    fun deleteCustomSticker(context: Context, fileName: String): Boolean {
        val f = File(customDir(context), fileName)
        val ok = f.exists() && f.delete()
        if (ok) bumpCustomVersion(context)
        return ok
    }

    fun loadStickerBitmap(context: Context, packId: String, fileName: String): Bitmap? {
        return try {
            if (packId == CUSTOM_PACK_ID) {
                val f = File(customDir(context), fileName)
                if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
            } else {
                context.assets.open("$packId/$fileName").use { BitmapFactory.decodeStream(it) }
            }
        } catch (_: Exception) {
            null
        }
    }
}
