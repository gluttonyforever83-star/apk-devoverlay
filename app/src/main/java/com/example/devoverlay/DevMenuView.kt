package com.example.devoverlay

import android.content.Context
import android.graphics.Color
import android.view.View
import android.widget.*

/** Панель: горизонтальные вкладки по числу модулей (7), страница модуля, переименование модуля. */
class DevMenuView(ctx: Context, private val scriptEditor: ScriptEditorView, private val onClose: () -> Unit) : LinearLayout(ctx) {
    private val content = FrameLayout(ctx)
    private val pages = linkedMapOf<String, View>()
    private val tabButtons = linkedMapOf<String, Button>()

    init {
        orientation = VERTICAL; background = roundBg(0xEE1E1E24.toInt(), 32f)
        setPadding(ctx.dp(8), ctx.dp(8), ctx.dp(8), ctx.dp(8))

        val header = LinearLayout(ctx).apply { gravity = android.view.Gravity.CENTER_VERTICAL }
        header.addView(TextView(ctx).apply { text = "Dev Menu"; setTextColor(Color.WHITE); textSize = 16f }, LayoutParams(0, -2, 1f))
        header.addView(ctx.button("—") { onClose() })
        addView(header)

        val tabBar = LinearLayout(ctx)
        FeatureManager.all().forEach { f ->
            pages[f.id] = buildPage(f)
            tabButtons[f.id] = ctx.button(f.title) { show(f.id) }.also { tabBar.addView(it) }
        }
        addView(HorizontalScrollView(ctx).apply { isHorizontalScrollBarEnabled = false; addView(tabBar) })
        addView(content, LayoutParams(-1, ctx.dp(400)))
        show(FeatureManager.all().first().id)
    }

    private fun show(id: String) { content.removeAllViews(); content.addView(pages[id]) }

    private fun buildPage(f: Feature): View {
        if (f.id == "scripts") return scriptEditor
        val c = context
        val col = LinearLayout(c).apply { orientation = VERTICAL }
        val name = EditText(c).apply { setText(f.title); setTextColor(Color.WHITE); textSize = 13f; setSingleLine() }
        col.addView(LinearLayout(c).apply {
            addView(name, LinearLayout.LayoutParams(0, -2, 1f))
            addView(c.button("Название") {
                ModuleConfig.setTitle(f.id, name.text.toString())
                tabButtons[f.id]?.text = f.title
                pages[f.id] = buildPage(f); show(f.id)
            })
        })
        col.addView(buildFeatureView(c, f))
        return ScrollView(c).apply { addView(col) }
    }
}
