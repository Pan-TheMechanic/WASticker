package com.nsa.stickers

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class StickerEditorActivity : AppCompatActivity() {

    private lateinit var canvasView: StickerCanvasView
    private var selectedColor = Color.parseColor("#0D9488")

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                contentResolver.openInputStream(uri)?.use { stream ->
                    val bmp = BitmapFactory.decodeStream(stream)
                    if (bmp != null) {
                        val size = minOf(bmp.width, bmp.height)
                        val x = (bmp.width - size) / 2
                        val y = (bmp.height - size) / 2
                        val square = android.graphics.Bitmap.createBitmap(bmp, x, y, size, size)
                        canvasView.baseBitmap = android.graphics.Bitmap.createScaledBitmap(square, 512, 512, true)
                    }
                }
            } catch (_: Exception) {
                Toast.makeText(this, "Could not load photo", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#071322"))
            setPadding(24, 36, 24, 24)
        }

        // Top Header
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "✨ NSA Sticker Studio"
            setTextColor(Color.WHITE)
            textSize = 20f
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnClose = Button(this).apply {
            text = "✕"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener { finish() }
        }
        header.addView(title)
        header.addView(btnClose)
        root.addView(header)

        val hint = TextView(this).apply {
            text = "Drag text, name badge, or emojis anywhere on the sticker"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 12f
            setPadding(0, 0, 0, 14)
        }
        root.addView(hint)

        // Interactive 512x512 Canvas
        canvasView = StickerCanvasView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        root.addView(canvasView)

        // Load starter sticker if passed from MainActivity
        val packId = intent.getStringExtra("pack_id")
        val fileName = intent.getStringExtra("file_name")
        if (!packId.isNullOrEmpty() && !fileName.isNullOrEmpty()) {
            canvasView.baseBitmap = StickerStore.loadStickerBitmap(this, packId, fileName)
        }

        // Controls Scroll Area
        val ctrlScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 16, 0, 0)
        }
        ctrlScroll.addView(controls)

        // Row 1: Photo / Outline / Undo / Clear
        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        row1.addView(makeChip("📷 Photo") { pickImageLauncher.launch("image/*") })
        row1.addView(makeChip("⬜ Outline") {
            canvasView.whiteOutline = !canvasView.whiteOutline
            Toast.makeText(this, if (canvasView.whiteOutline) "Outline ON" else "Outline OFF", Toast.LENGTH_SHORT).show()
        })
        row1.addView(makeChip("↩ Undo") { canvasView.removeLastOverlay() })
        row1.addView(makeChip("🗑 Clear") { canvasView.clearAll() })
        controls.addView(row1)

        // Row 2: Player Name + Jersey # Badge + Color Swatches
        val badgeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 14, 0, 6)
        }
        val inputName = EditText(this).apply {
            setHint("Name (e.g. PAN 07)")
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#112236"))
            setPadding(24, 18, 24, 18)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val btnAddPill = makePrimaryBtn("🏴 Add Name #") {
            val txt = inputName.text.toString().trim()
            if (txt.isEmpty()) {
                Toast.makeText(this, "Enter Name & # (e.g. PAN 07)", Toast.LENGTH_SHORT).show()
            } else {
                canvasView.addJerseyPillOverlay(txt, selectedColor)
                inputName.text.clear()
            }
        }
        val btnAddText = makeChip("T Text") {
            val txt = inputName.text.toString().trim()
            if (txt.isEmpty()) {
                promptForText()
            } else {
                canvasView.addTextOverlay(txt.uppercase(), Color.parseColor("#FEF08A"))
                inputName.text.clear()
            }
        }
        badgeRow.addView(inputName)
        badgeRow.addView(btnAddPill)
        badgeRow.addView(btnAddText)
        controls.addView(badgeRow)

        // Color Swatches
        val colorRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 4, 0, 10)
        }
        val palette = listOf("#0D9488", "#10B981", "#2563EB", "#E11D48", "#D97706", "#7C3AED", "#FFFFFF")
        for (hex in palette) {
            val swatch = Button(this).apply {
                text = ""
                val col = Color.parseColor(hex)
                setBackgroundColor(col)
                layoutParams = LinearLayout.LayoutParams(72, 54).apply { setMargins(6, 4, 6, 4) }
                setOnClickListener {
                    selectedColor = col
                    Toast.makeText(this@StickerEditorActivity, "Color selected", Toast.LENGTH_SHORT).show()
                }
            }
            colorRow.addView(swatch)
        }
        controls.addView(colorRow)

        // Emoji Quick Strip
        val emojiScroll = HorizontalScrollView(this)
        val emojiRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val emojis = listOf("🔥", "🏸", "👑", "💪", "😂", "🏆", "💥", "❤️", "😎", "🙏", "✨", "⚡", "🥳", "😴")
        for (em in emojis) {
            val eb = Button(this).apply {
                text = em
                textSize = 20f
                setBackgroundColor(Color.parseColor("#112236"))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { setMargins(4, 0, 4, 0) }
                setOnClickListener { canvasView.addEmojiOverlay(em) }
            }
            emojiRow.addView(eb)
        }
        emojiScroll.addView(emojiRow)
        controls.addView(emojiScroll)

        // Save button
        val btnSave = Button(this).apply {
            text = "💾 Save to My Custom Pack"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#10B981"))
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { setMargins(0, 18, 0, 4) }
            setOnClickListener {
                val bmp = canvasView.exportStickerBitmap()
                StickerStore.saveCustomSticker(this@StickerEditorActivity, bmp)
                Toast.makeText(this@StickerEditorActivity, "✓ Saved to My Custom NSA Pack!", Toast.LENGTH_SHORT).show()
                setResult(Activity.RESULT_OK, Intent().putExtra("open_custom", true))
                finish()
            }
        }
        controls.addView(btnSave)
        root.addView(ctrlScroll)
        setContentView(root)
    }

    private fun promptForText() {
        val inp = EditText(this).apply { hint = "e.g. SMASH!, GOOD MORNING!" }
        AlertDialog.Builder(this)
            .setTitle("Add Bold Sticker Text")
            .setView(inp)
            .setPositiveButton("Add") { _, _ ->
                val t = inp.text.toString().trim()
                if (t.isNotEmpty()) canvasView.addTextOverlay(t.uppercase(), Color.YELLOW)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun makeChip(label: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 11f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#1E293B"))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { setMargins(4, 2, 4, 2) }
            setOnClickListener { onClick() }
        }
    }

    private fun makePrimaryBtn(label: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            textSize = 11f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#0D9488"))
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { setMargins(6, 2, 4, 2) }
            setOnClickListener { onClick() }
        }
    }
}
