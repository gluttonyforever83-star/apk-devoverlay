package com.example.devoverlay

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.widget.*

/** Модуль 7: редактор сценариев. Run / Stop / Save / Clear + примеры и пользовательские пресеты. */
class ScriptEditorView(ctx: Context, private val engine: () -> ScriptEngine, private val store: ScriptStore) : LinearLayout(ctx) {
    private val editor = EditText(ctx).apply {
        typeface = Typeface.MONOSPACE; textSize = 12f; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
        hint = "move 20 0 0\nrepeat 3\n  impulse\n  wait 500\nend"
        gravity = android.view.Gravity.TOP; background = roundBg(0x55000000, 12f)
        setPadding(ctx.dp(8), ctx.dp(8), ctx.dp(8), ctx.dp(8))
    }
    private val logView = TextView(ctx).apply { setTextColor(Color.YELLOW); textSize = 11f }
    private val nameField = EditText(ctx).apply { hint = "имя пресета"; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); textSize = 13f; setSingleLine() }
    private val current = TextView(ctx).apply { setTextColor(Color.WHITE); textSize = 12f; gravity = android.view.Gravity.CENTER; setSingleLine(); ellipsize = android.text.TextUtils.TruncateAt.END }
    private var names = store.allNames()
    private var idx = 0

    init {
        orientation = VERTICAL
        addView(editor, LayoutParams(-1, ctx.dp(170)))

        val bar = LinearLayout(ctx)
        fun add(b: Button) = bar.addView(b, LayoutParams(0, -2, 1f))
        add(ctx.button("▶ Run") { logView.text = ""; engine().run(editor.text.toString()) })
        add(ctx.button("■ Stop") { engine().stop() })
        add(ctx.button("💾 Save") { save() })
        add(ctx.button("✖ Clear") { editor.setText(""); nameField.setText("") })
        addView(bar)

        val pick = LinearLayout(ctx).apply { gravity = android.view.Gravity.CENTER_VERTICAL }
        pick.addView(ctx.button("◀") { step(-1) })
        pick.addView(current, LayoutParams(0, -2, 1f))
        pick.addView(ctx.button("▶") { step(1) })
        pick.addView(ctx.button("Открыть") { open() })
        pick.addView(ctx.button("🗑") { delete() })
        addView(pick)

        val row = LinearLayout(ctx)
        row.addView(nameField, LayoutParams(0, -2, 1f))
        row.addView(ctx.button("Слой ⌫") { OverlayBus.clear() })
        addView(row)
        addView(logView)
        refreshList()
    }

    fun log(s: String) { post { logView.append(s + "\n") } }

    private fun save() {
        val n = nameField.text.toString().trim().ifEmpty { names.getOrNull(idx) ?: return }
        val saved = store.save(n, editor.text.toString())
        refreshList(saved); log("сохранено: $saved")
    }
    private fun open() { names.getOrNull(idx)?.let { editor.setText(store.load(it)); nameField.setText(if (store.isSample(it)) "" else it) } }
    private fun delete() {
        val n = names.getOrNull(idx) ?: return
        if (store.isSample(n)) { log("примеры удалять нельзя"); return }
        store.delete(n); refreshList()
    }
    private fun step(d: Int) { if (names.isEmpty()) return; idx = (idx + d + names.size) % names.size; showCurrent() }
    private fun refreshList(select: String? = null) {
        names = store.allNames(); idx = select?.let { names.indexOf(it) }?.takeIf { it >= 0 } ?: idx.coerceIn(0, (names.size - 1).coerceAtLeast(0)); showCurrent()
    }
    private fun showCurrent() { current.text = names.getOrNull(idx) ?: "—" }
}
