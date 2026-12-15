package br.com.clipboardlivre

import android.app.Activity
import android.os.Bundle
import android.content.ClipboardManager
import android.content.ClipData
import android.content.Context
import android.graphics.Typeface
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var clipboard: ClipboardManager
    private lateinit var list: LinearLayout
    private lateinit var search: EditText
    private lateinit var count: TextView
    private val prefs by lazy { getSharedPreferences("history", Context.MODE_PRIVATE) }
    private var entries = mutableListOf<JSONObject>()
    private var showFavorites = false

    private val listener = ClipboardManager.OnPrimaryClipChangedListener { captureClipboard() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
        load()
        buildUi()
        clipboard.addPrimaryClipChangedListener(listener)
        render()
    }

    override fun onResume() {
        super.onResume()
        captureClipboard()
    }

    override fun onDestroy() {
        clipboard.removePrimaryClipChangedListener(listener)
        super.onDestroy()
    }

    private fun captureClipboard() {
        if (!clipboard.hasPrimaryClip()) return
        val clip = clipboard.primaryClip ?: return
        if (clip.itemCount == 0) return
        val value = clip.getItemAt(0).coerceToText(this)?.toString()?.trim() ?: return
        if (value.isEmpty()) return
        if (entries.firstOrNull()?.optString("text") == value) return
        entries.add(0, JSONObject().put("text", value).put("favorite", false).put("time", System.currentTimeMillis()))
        save()
        if (::list.isInitialized) render()
    }

    private fun load() {
        entries.clear()
        val raw = prefs.getString("items", "[]") ?: "[]"
        val arr = JSONArray(raw)
        for (i in 0 until arr.length()) entries.add(arr.getJSONObject(i))
    }

    private fun save() {
        val arr = JSONArray()
        entries.forEach { arr.put(it) }
        prefs.edit().putString("items", arr.toString()).apply()
    }

    private fun buildUi() {
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 24, 20, 12)
            setBackgroundColor(0xFFF5F6FA.toInt())
        }
        val title = TextView(this).apply {
            text = "Clipboard Livre"
            textSize = 26f
            setTextColor(0xFF172033.toInt())
            typeface = Typeface.DEFAULT_BOLD
        }
        outer.addView(title)
        count = TextView(this).apply { textSize = 13f; setTextColor(0xFF667085.toInt()) }
        outer.addView(count)
        search = EditText(this).apply {
            hint = "Pesquisar no histórico..."
            setSingleLine(true)
        }
        outer.addView(search)
        val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val all = Button(this).apply { text = "Tudo"; setOnClickListener { showFavorites = false; render() } }
        val fav = Button(this).apply { text = "Favoritos"; setOnClickListener { showFavorites = true; render() } }
        val clear = Button(this).apply { text = "Limpar"; setOnClickListener { entries.clear(); save(); render() } }
        actions.addView(all, LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(fav, LinearLayout.LayoutParams(0, -2, 1f))
        actions.addView(clear, LinearLayout.LayoutParams(0, -2, 1f))
        outer.addView(actions)
        val scroll = ScrollView(this)
        list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(list)
        outer.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(outer)
        search.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) { render() }
            override fun afterTextChanged(s: android.text.Editable?) {}
        })
    }

    private fun render() {
        if (!::list.isInitialized) return
        list.removeAllViews()
        val query = if (::search.isInitialized) search.text.toString().trim().lowercase() else ""
        val filtered = entries.filter {
            (!showFavorites || it.optBoolean("favorite")) &&
            it.optString("text").lowercase().contains(query)
        }
        count.text = "${entries.size} itens salvos • armazenamento local"
        if (filtered.isEmpty()) {
            list.addView(TextView(this).apply {
                text = "Nada por aqui ainda. Copie um texto e abra o app para salvá-lo."
                textSize = 15f
                setPadding(8, 28, 8, 28)
                setTextColor(0xFF667085.toInt())
            })
        }
        filtered.forEach { item ->
            val text = item.optString("text")
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(14, 12, 14, 10)
                setBackgroundColor(0xFFFFFFFF.toInt())
                val lp = LinearLayout.LayoutParams(-1, -2)
                lp.setMargins(0, 6, 0, 6)
                layoutParams = lp
            }
            card.addView(TextView(this).apply {
                this.text = text
                textSize = 15f
                setTextColor(0xFF172033.toInt())
                maxLines = 5
            })
            val buttons = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            buttons.addView(Button(this).apply {
                this.text = "Copiar"
                setOnClickListener {
                    clipboard.setPrimaryClip(ClipData.newPlainText("texto", text))
                    Toast.makeText(this@MainActivity, "Copiado", Toast.LENGTH_SHORT).show()
                }
            })
            buttons.addView(Button(this).apply {
                this.text = if (item.optBoolean("favorite")) "★" else "☆"
                setOnClickListener {
                    item.put("favorite", !item.optBoolean("favorite"))
                    save(); render()
                }
            })
            buttons.addView(Button(this).apply {
                this.text = "Excluir"
                setOnClickListener { entries.remove(item); save(); render() }
            })
            card.addView(buttons)
            list.addView(card)
        }
    }
}
