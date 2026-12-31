package com.nsa.stickers

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView

class MainActivity : AppCompatActivity() {

    private var packs: List<StickerPack> = emptyList()
    private var activePackIndex = 0
    private lateinit var tabsRow: LinearLayout
    private lateinit var packTitleTv: TextView
    private lateinit var gridRv: RecyclerView
    private lateinit var addWaBtn: Button

    private val editorLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            packs = StickerStore.loadAllPacks(this)
            if (res.data?.getBooleanExtra("open_custom", false) == true) {
                activePackIndex = packs.indexOfFirst { it.isCustomPack }.coerceAtLeast(0)
            }
            renderTabs()
            renderActivePack()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        packs = StickerStore.loadAllPacks(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#071322"))
            setPadding(24, 36, 24, 24)
        }

        // App Header
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 14)
        }
        val titleCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        titleCol.addView(TextView(this).apply {
            text = "🏸 NSA Stickers"
            setTextColor(Color.WHITE)
            textSize = 22f
            setTypeface(null, Typeface.BOLD)
        })
        titleCol.addView(TextView(this).apply {
            text = "100% Free • Zero Ads • Tap any sticker to customize"
            setTextColor(Color.parseColor("#34D399"))
            textSize = 11f
        })
        header.addView(titleCol)
        header.addView(Button(this).apply {
            text = "+ Create"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#0D9488"))
            setTypeface(null, Typeface.BOLD)
            setOnClickListener {
                editorLauncher.launch(Intent(this@MainActivity, StickerEditorActivity::class.java))
            }
        })
        root.addView(header)

        // Pack Tabs
        val tabsScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
        }
        tabsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, 0, 0, 12)
        }
        tabsScroll.addView(tabsRow)
        root.addView(tabsScroll)

        // Active Pack Subtitle
        packTitleTv = TextView(this).apply {
            setTextColor(Color.parseColor("#CBD5E1"))
            textSize = 13f
            setTypeface(null, Typeface.BOLD)
            setPadding(0, 4, 0, 10)
        }
        root.addView(packTitleTv)

        // 3-Column Sticker Grid
        gridRv = RecyclerView(this).apply {
            layoutManager = GridLayoutManager(this@MainActivity, 3)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        root.addView(gridRv)

        // Add Pack to WhatsApp Button
        addWaBtn = Button(this).apply {
            text = "📲 Add This Pack to WhatsApp"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.parseColor("#16A34A"))
            setTypeface(null, Typeface.BOLD)
            textSize = 15f
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { setMargins(0, 16, 0, 4) }
            setOnClickListener { addActivePackToWhatsApp() }
        }
        root.addView(addWaBtn)

        setContentView(root)
        renderTabs()
        renderActivePack()
    }

    private fun renderTabs() {
        tabsRow.removeAllViews()
        packs.forEachIndexed { idx, p ->
            val btn = Button(this).apply {
                text = "${p.name} (${p.stickers.size})"
                textSize = 11f
                setTextColor(Color.WHITE)
                setBackgroundColor(if (idx == activePackIndex) Color.parseColor("#10B981") else Color.parseColor("#1E293B"))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { setMargins(0, 0, 10, 0) }
                setOnClickListener {
                    activePackIndex = idx
                    renderTabs()
                    renderActivePack()
                }
            }
            tabsRow.addView(btn)
        }
    }

    private fun renderActivePack() {
        val pack = packs.getOrNull(activePackIndex) ?: return
        val animNote = if (pack.animatedStickerPack) " • Animated" else ""
        packTitleTv.text = "${pack.name} • ${pack.stickers.size} stickers$animNote"
        addWaBtn.isEnabled = pack.stickers.size >= 3
        addWaBtn.text = if (pack.stickers.size < 3) {
            "Add at least ${3 - pack.stickers.size} more sticker(s) to export"
        } else {
            "📲 Add \"${pack.name}\" to WhatsApp"
        }
        gridRv.adapter = StickerGridAdapter(pack)
    }

    private fun addActivePackToWhatsApp() {
        val pack = packs.getOrNull(activePackIndex) ?: return
        if (pack.stickers.size < 3) {
            Toast.makeText(this, "WhatsApp requires at least 3 stickers per pack.", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent("com.whatsapp.intent.action.ENABLE_STICKER_PACK").apply {
            putExtra("sticker_pack_id", pack.identifier)
            putExtra("sticker_pack_authority", StickerContentProvider.AUTHORITY)
            putExtra("sticker_pack_name", pack.name)
        }
        try {
            startActivityForResult(intent, 200)
        } catch (_: ActivityNotFoundException) {
            Toast.makeText(this, "WhatsApp is not installed on this device.", Toast.LENGTH_LONG).show()
        }
    }

    inner class StickerGridAdapter(private val pack: StickerPack) :
        RecyclerView.Adapter<StickerGridAdapter.VH>() {

        inner class VH(val frame: FrameLayout, val img: ImageView) : RecyclerView.ViewHolder(frame)

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val frame = FrameLayout(parent.context).apply {
                setBackgroundColor(Color.parseColor("#112236"))
                layoutParams = ViewGroup.MarginLayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 310).apply {
                    setMargins(8, 8, 8, 8)
                }
                setPadding(16, 16, 16, 16)
            }
            val img = ImageView(parent.context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    Gravity.CENTER
                )
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            frame.addView(img)
            return VH(frame, img)
        }

        override fun getItemCount(): Int = pack.stickers.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val item = pack.stickers[position]
            holder.img.setImageBitmap(StickerStore.loadStickerBitmap(this@MainActivity, pack.identifier, item.imageFileName))
            holder.frame.setOnClickListener {
                val options = if (item.isCustom) {
                    arrayOf("✨ Customize in Studio", "🗑 Delete Sticker")
                } else {
                    arrayOf("✨ Customize this Sticker")
                }
                AlertDialog.Builder(this@MainActivity)
                    .setTitle(item.imageFileName.removeSuffix(".webp").replace('_', ' '))
                    .setItems(options) { _, which ->
                        if (which == 0) {
                            val ed = Intent(this@MainActivity, StickerEditorActivity::class.java).apply {
                                putExtra("pack_id", pack.identifier)
                                putExtra("file_name", item.imageFileName)
                            }
                            editorLauncher.launch(ed)
                        } else if (item.isCustom) {
                            StickerStore.deleteCustomSticker(this@MainActivity, item.imageFileName)
                            packs = StickerStore.loadAllPacks(this@MainActivity)
                            renderTabs()
                            renderActivePack()
                        }
                    }
                    .show()
            }
        }
    }
}
