package com.nsa.stickers

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.ArrayDeque
import java.util.zip.ZipInputStream
import kotlin.math.abs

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

    fun saveCustomSticker(context: Context, bitmap: Bitmap, replaceFileName: String? = null): File {
        val scaled = if (bitmap.width != 512 || bitmap.height != 512) {
            Bitmap.createScaledBitmap(bitmap, 512, 512, true)
        } else bitmap

        val dir = customDir(context)
        val targetName = if (!replaceFileName.isNullOrBlank() && replaceFileName.endsWith(".webp")) {
            replaceFileName
        } else {
            "custom_${System.currentTimeMillis()}.webp"
        }
        val file = File(dir, targetName)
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

    fun importZipToCustomPack(context: Context, zipUri: Uri): Int {
        var count = 0
        try {
            val currentCount = customDir(context).listFiles { f -> f.isFile && f.name.endsWith(".webp") }?.size ?: 0
            val maxAdd = (30 - currentCount).coerceAtLeast(0)
            if (maxAdd == 0) return -1

            context.contentResolver.openInputStream(zipUri)?.use { raw ->
                ZipInputStream(raw).use { zis ->
                    var entry = zis.nextEntry
                    while (entry != null && count < maxAdd) {
                        val low = entry.name.lowercase()
                        if (!entry.isDirectory && (low.endsWith(".png") || low.endsWith(".webp") || low.endsWith(".jpg") || low.endsWith(".jpeg"))) {
                            val bytes = zis.readBytes()
                            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            if (bmp != null) {
                                saveCustomSticker(context, centerSquare512(bmp))
                                count++
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }
        } catch (_: Exception) {
        }
        return count
    }

    fun centerSquare512(bmp: Bitmap): Bitmap {
        val size = minOf(bmp.width, bmp.height)
        val x = (bmp.width - size) / 2
        val y = (bmp.height - size) / 2
        val sq = Bitmap.createBitmap(bmp, x, y, size, size)
        return Bitmap.createScaledBitmap(sq, 512, 512, true)
    }

    fun removeLightBackground(src: Bitmap, tolerance: Int = 34): Bitmap {
        val w = src.width
        val h = src.height
        val out = src.copy(Bitmap.Config.ARGB_8888, true)
        val pixels = IntArray(w * h)
        out.getPixels(pixels, 0, w, 0, 0, w, h)
        val ref = pixels[0]
        val r0 = Color.red(ref)
        val g0 = Color.green(ref)
        val b0 = Color.blue(ref)
        val visited = BooleanArray(w * h)
        val q = ArrayDeque<Int>()

        fun similar(c: Int): Boolean {
            if (Color.alpha(c) < 15) return true
            return abs(Color.red(c) - r0) <= tolerance &&
                abs(Color.green(c) - g0) <= tolerance &&
                abs(Color.blue(c) - b0) <= tolerance
        }

        for (x in 0 until w) {
            q.add(x); q.add((h - 1) * w + x)
        }
        for (y in 0 until h) {
            q.add(y * w); q.add(y * w + (w - 1))
        }
        while (q.isNotEmpty()) {
            val idx = q.poll() ?: continue
            if (visited[idx]) continue
            visited[idx] = true
            if (!similar(pixels[idx])) continue
            pixels[idx] = Color.TRANSPARENT
            val x = idx % w
            val y = idx / w
            if (x > 0 && !visited[idx - 1]) q.add(idx - 1)
            if (x < w - 1 && !visited[idx + 1]) q.add(idx + 1)
            if (y > 0 && !visited[idx - w]) q.add(idx - w)
            if (y < h - 1 && !visited[idx + w]) q.add(idx + w)
        }
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }

    fun deleteCustomSticker(context: Context, fileName: String): Boolean {
        val f = File(customDir(context), fileName)
        val ok = f.exists() && f.delete()
        if (ok) bumpCustomVersion(context)
        return ok
    }

    fun clearCustomPack(context: Context): Int {
        val files = customDir(context).listFiles { f -> f.isFile && f.name.endsWith(".webp") } ?: return 0
        var deleted = 0
        for (f in files) if (f.delete()) deleted++
        if (deleted > 0) bumpCustomVersion(context)
        return deleted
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
