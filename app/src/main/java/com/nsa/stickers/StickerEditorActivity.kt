package com.nsa.stickers

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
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
import java.io.File
import java.io.FileOutputStream

class StickerEditorActivity : AppCompatActivity() {

    private lateinit var canvasView: StickerCanvasView
    private var selectedColor = Color.parseColor("#0D9488")
    private var editingPackId: String? = null
    private var editingFileName: String? = null

    private val pickImageLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                contentResolver.openInputStream(uri)?.use { stream ->
                    val bmp = BitmapFactory.decodeStream(stream)
                    if (bmp != null) {
                        canvasView.baseBitmap = StickerStore.centerSquare512(bmp)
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
            setPadding(22, 32, 22, 20)
        }

        // Top Header
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val title = TextView(this).apply {
            text = "✏️ NSA Sticker Studio"
            setTextColor(Color.WHITE)
            textSize = 19f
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

        root.addView(TextView(this).apply {
            text = "Drag items to move • Select any text/emoji to resize, rotate & recolor"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 11f
            setPadding(0, 0, 0, 10)
        })

        canvasView = StickerCanvasView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        root.addView(canvasView)

        editingPackId = intent.getStringExtra("pack_id")
        editingFileName = intent.getStringExtra("file_name")
        if (!editingPackId.isNullOrEmpty() && !editingFileName.isNullOrEmpty()) {
            canvasView.baseBitmap = StickerStore.loadStickerBitmap(this, editingPackId!!, editingFileName!!)
        }

        val ctrlScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val controls = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 12, 0, 0)
        }
        ctrlScroll.addView(controls)

        // Row 1: Tool actions (Photo, Remove BG, Flip, Outline, Undo, Clear)
        val toolsScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row1.addView(makeChip("📷 Photo") { pickImageLauncher.launch("image/*") })
        row1.addView(makeChip("🧹 Remove BG") {
            val base = canvasView.baseBitmap
            if (base == null) {
                Toast.makeText(this, "Load a photo or sticker first", Toast.LENGTH_SHORT).show()
            } else {
                canvasView.baseBitmap = StickerStore.removeLightBackground(base, 36)
                Toast.makeText(this, "✓ Edge background removed!", Toast.LENGTH_SHORT).show()
            }
        })
        row1.addView(makeChip("⇄ Flip") { canvasView.flipBaseX = !canvasView.flipBaseX })
        row1.addView(makeChip("⬜ Outline") {
            canvasView.whiteOutline = !canvasView.whiteOutline
            Toast.makeText(this, if (canvasView.whiteOutline) "Outline ON" else "Outline OFF", Toast.LENGTH_SHORT).show()
        })
        row1.addView(makeChip("↩ Undo") { canvasView.removeLastOverlay() })
        row1.addView(makeChip("🗑 Clear") { canvasView.clearAll() })
        toolsScroll.addView(row1)
        controls.addView(toolsScroll)

        // Row 2: Player Name + Jersey # Badge + Bold Text
        val badgeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 10, 0, 4)
        }
        val inputName = EditText(this).apply {
            setHint("Name # (e.g. PAN 07)")
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#112236"))
            setPadding(22, 16, 22, 16)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        badgeRow.addView(inputName)
        badgeRow.addView(makePrimaryBtn("🏴 Name #") {
            val txt = inputName.text.toString().trim()
            if (txt.isEmpty()) Toast.makeText(this, "Type Name & # (e.g. PAN 07)", Toast.LENGTH_SHORT).show()
            else {
                canvasView.addJerseyPillOverlay(txt, selectedColor)
                inputName.text.clear()
            }
        })
        badgeRow.addView(makeChip("T Text") {
            val txt = inputName.text.toString().trim()
            if (txt.isEmpty()) promptForText()
            else {
                canvasView.addTextOverlay(txt.uppercase(), Color.parseColor("#FEF08A"))
                inputName.text.clear()
            }
        })
        controls.addView(badgeRow)

        // Row 3: Size & Rotate Sliders for selected overlay
        val sliderRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 4, 0, 4)
        }
        sliderRow.addView(TextView(this).apply {
            text = "Size"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 11f
        })
        sliderRow.addView(SeekBar(this).apply {
            max = 156
            progress = 48
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser) canvasView.updateSelectedSize((24 + p).toFloat())
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        })
        sliderRow.addView(TextView(this).apply {
            text = "Tilt"
            setTextColor(Color.parseColor("#94A3B8"))
            textSize = 11f
        })
        sliderRow.addView(SeekBar(this).apply {
            max = 90
            progress = 45
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    if (fromUser) canvasView.updateSelectedRotation((p - 45).toFloat())
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        })
        controls.addView(sliderRow)

        // Color Swatches (updates selected item live!)
        val colorRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 2, 0, 8)
        }
        val palette = listOf("#0D9488", "#10B981", "#2563EB", "#E11D48", "#D97706", "#7C3AED", "#FEF08A", "#FFFFFF")
        for (hex in palette) {
            colorRow.addView(Button(this).apply {
                text = ""
                val col = Color.parseColor(hex)
                setBackgroundColor(col)
                layoutParams = LinearLayout.LayoutParams(62, 48).apply { setMargins(5, 2, 5, 2) }
                setOnClickListener {
                    selectedColor = col
                    canvasView.updateSelectedColor(col)
                }
            })
        }
        controls.addView(colorRow)

        // Emoji Quick Strip
        val emojiScroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val emojiRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val emojis = listOf("🔥", "🏸", "👑", "💪", "😂", "🏆", "💥", "❤️", "😎", "🙏", "✨", "⚡", "🥳", "😴")
        for (em in emojis) {
            emojiRow.addView(Button(this).apply {
                text = em
                textSize = 19f
                setBackgroundColor(Color.parseColor("#112236"))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { setMargins(4, 0, 4, 0) }
                setOnClickListener { canvasView.addEmojiOverlay(em) }
            })
        }
        emojiScroll.addView(emojiRow)
        controls.addView(emojiScroll)

        // Bottom Save Row (Save New / Replace Existing)
        val saveRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 12, 0, 4)
        }
        val isEditingCustom = editingPackId == StickerStore.CUSTOM_PACK_ID && !editingFileName.isNullOrEmpty()
        if (isEditingCustom) {
            saveRow.addView(Button(this).apply {
                text = "💾 Update"
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor("#0EA5E9"))
                setTypeface(null, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    .apply { setMargins(0, 0, 6, 0) }
                setOnClickListener {
                    StickerStore.saveCustomSticker(this@StickerEditorActivity, canvasView.exportStickerBitmap(), replaceFileName = editingFileName)
                    Toast.makeText(this@StickerEditorActivity, "✓ Updated existing sticker!", Toast.LENGTH_SHORT).show()
                    setResult(Activity.RESULT_OK, Intent().putExtra("open_custom", true))
                    finish()
                }
            })
        }
        saveRow.addView(Button(this).apply {
            text = if (isEditingCustom) "➕ Save Copy" else "💾 Save to My Pack"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#10B981"))
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener {
                StickerStore.saveCustomSticker(this@StickerEditorActivity, canvasView.exportStickerBitmap())
                Toast.makeText(this@StickerEditorActivity, "✓ Saved to My Custom NSA Pack!", Toast.LENGTH_SHORT).show()
                setResult(Activity.RESULT_OK, Intent().putExtra("open_custom", true))
                finish()
            }
        })
        controls.addView(saveRow)

        root.addView(ctrlScroll)
        setContentView(root)
    }

    private fun promptForText() {
        val inp = EditText(this).apply { setHint("e.g. SMASH!, GOOD MORNING!") }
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
            textSize = 10.5f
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
            textSize = 10.5f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#0D9488"))
            setTypeface(null, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { setMargins(6, 2, 4, 2) }
            setOnClickListener { onClick() }
        }
    }
}
