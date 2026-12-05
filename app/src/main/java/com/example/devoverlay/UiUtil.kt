package com.example.devoverlay

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.*

fun Context.dp(v: Int) = (v * resources.displayMetrics.density).toInt()
fun roundBg(color: Int, radius: Float = 24f) = GradientDrawable().apply { setColor(color); cornerRadius = radius }

fun Context.button(label: String, onClick: () -> Unit) = Button(this).apply {
    text = label; isAllCaps = false; textSize = 12f; minWidth = 0; minimumWidth = 0
    setPadding(dp(6), 0, dp(6), 0); setOnClickListener { onClick() }
}

private fun row(ctx: Context, label: String) = LinearLayout(ctx).apply {
    orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
    addView(TextView(ctx).apply { text = label; setTextColor(0xFFCCCCCC.toInt()); textSize = 12f; minWidth = ctx.dp(90) })
}

/** Карточка модуля: переключатель (если есть) + виджеты настроек. */
fun buildFeatureView(ctx: Context, f: Feature): View {
    val box = LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL; setPadding(ctx.dp(8), ctx.dp(6), ctx.dp(8), ctx.dp(6))
        background = roundBg(0x33FFFFFF); layoutParams = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = ctx.dp(6) }
    }
    if (f.hasSwitch) box.addView(Switch(ctx).apply {
        text = f.title; setTextColor(Color.WHITE); isChecked = f.enabled
        setOnCheckedChangeListener { _, on -> FeatureManager.setEnabled(f.id, on) }
    })
    for (s in f.settings) box.addView(settingView(ctx, f, s))
    return box
}

private fun settingView(ctx: Context, f: Feature, s: Setting): View = when (s) {
    is Setting.Slider -> row(ctx, s.label).also { r ->
        val tv = TextView(ctx).apply { setTextColor(Color.WHITE); textSize = 11f; minWidth = ctx.dp(36) }
        val sb = SeekBar(ctx).apply { max = 1000 }
        val sync = { sb.progress = (((s.value - s.min) / (s.max - s.min)) * 1000).toInt(); tv.text = "%.1f".format(s.value) }
        sync(); s.refresh = sync
        sb.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(b: SeekBar, p: Int, user: Boolean) {
                if (!user) return
                s.value = s.min + (s.max - s.min) * p / 1000f; tv.text = "%.1f".format(s.value)
                FeatureManager.settingChanged(f, s)
            }
            override fun onStartTrackingTouch(b: SeekBar) {}
            override fun onStopTrackingTouch(b: SeekBar) {}
        })
        r.addView(sb, LinearLayout.LayoutParams(0, -2, 1f)); r.addView(tv)
    }
    is Setting.Number -> row(ctx, s.label).also { r ->
        val et = EditText(ctx).apply {
            setTextColor(Color.WHITE); textSize = 14f; setSingleLine()
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL or InputType.TYPE_NUMBER_FLAG_SIGNED
        }
        val sync = { if (et.text.toString().toFloatOrNull() != s.value) et.setText(s.value.toString()) }
        sync(); s.refresh = sync
        et.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(e: Editable?) {
                val v = e.toString().toFloatOrNull() ?: return
                if (v != s.value) { s.value = v; FeatureManager.settingChanged(f, s) }
            }
            override fun beforeTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
            override fun onTextChanged(a: CharSequence?, b: Int, c: Int, d: Int) {}
        })
        r.addView(et, LinearLayout.LayoutParams(0, -2, 1f))
    }
    is Setting.ColorPick -> row(ctx, s.label).also { r ->
        listOf(Color.RED, Color.GREEN, Color.CYAN, Color.YELLOW, Color.MAGENTA, Color.WHITE).forEach { c ->
            r.addView(View(ctx).apply {
                background = roundBg(c, 40f)
                setOnClickListener { s.value = c; FeatureManager.settingChanged(f, s) }
            }, LinearLayout.LayoutParams(ctx.dp(28), ctx.dp(28)).apply { marginEnd = ctx.dp(6) })
        }
    }
    is Setting.Toggle -> CheckBox(ctx).apply {
        text = s.label; setTextColor(Color.WHITE); isChecked = s.value
        s.refresh = { isChecked = s.value }
        setOnCheckedChangeListener { _, v -> if (v != s.value) { s.value = v; FeatureManager.settingChanged(f, s) } }
    }
    is Setting.Choice -> LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        addView(TextView(ctx).apply { text = s.label; setTextColor(0xFFCCCCCC.toInt()); textSize = 12f })
        val g = RadioGroup(ctx).apply { orientation = if (s.options.size > 2) RadioGroup.VERTICAL else RadioGroup.HORIZONTAL }
        val ids = s.options.map { View.generateViewId() }
        s.options.forEachIndexed { i, o -> g.addView(RadioButton(ctx).apply { id = ids[i]; text = o; setTextColor(Color.WHITE); textSize = 13f }) }
        g.check(ids[s.index]); s.refresh = { g.check(ids[s.index]) }
        g.setOnCheckedChangeListener { _, id -> val i = ids.indexOf(id); if (i >= 0 && i != s.index) { s.index = i; FeatureManager.settingChanged(f, s) } }
        addView(g)
    }
    is Setting.Action -> ctx.button(s.label) { s.onClick() }
    is Setting.Custom -> s.build(ctx)
}

/** Экранные кнопки модуля «Перемещение»: удержание = повторная отправка move() каждые 50 мс. */
fun dpadView(ctx: Context): View {
    val handler = Handler(Looper.getMainLooper())
    @Suppress("ClickableViewAccessibility")
    fun key(label: String, dx: Float, dy: Float, dz: Float): Button = ctx.button(label) {}.apply {
        val tick = object : Runnable {
            override fun run() {
                val f = FeatureManager.get("fly")!!
                if (f.enabled) { val sp = f.slider("speed"); FeatureManager.adapter.move(dx * sp, dy * sp, dz * sp) }
                handler.postDelayed(this, 50)
            }
        }
        setOnTouchListener { v, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { v.isPressed = true; handler.post(tick) }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { v.isPressed = false; handler.removeCallbacks(tick) }
            }
            true
        }
    }
    fun line(vararg v: View) = LinearLayout(ctx).apply { v.forEach { addView(it, LinearLayout.LayoutParams(0, -2, 1f)) } }
    return LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        addView(line(key("Z+", 0f, 0f, 1f), key("↑ Y+", 0f, 1f, 0f), key("Z−", 0f, 0f, -1f)))
        addView(line(key("← X−", -1f, 0f, 0f), View(ctx), key("X+ →", 1f, 0f, 0f)))
        addView(line(View(ctx), key("↓ Y−", 0f, -1f, 0f), View(ctx)))
    }
}

/** Модуль «Позиция»: сохранённые точки. Тап по точке — подставить X/Y/Z, ✕ — удалить. */
fun pointsView(ctx: Context): View {
    val list = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    val name = EditText(ctx).apply { hint = "имя точки"; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY); textSize = 13f; setSingleLine() }
    fun refresh() {
        list.removeAllViews()
        PointStore.list().forEach { p ->
            list.addView(LinearLayout(ctx).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(TextView(ctx).apply {
                    text = "${p.name}  (${p.x.toInt()}, ${p.y.toInt()}, ${p.z.toInt()})"; setTextColor(Color.WHITE); textSize = 12f
                    setPadding(0, ctx.dp(8), 0, ctx.dp(8))
                    setOnClickListener {
                        FeatureManager.setValue("position", "x", p.x.toString()); FeatureManager.setValue("position", "y", p.y.toString())
                        FeatureManager.setValue("position", "z", p.z.toString())
                    }
                }, LinearLayout.LayoutParams(0, -2, 1f))
                addView(ctx.button("✕") { PointStore.delete(p.name); refresh() })
            })
        }
    }
    val head = LinearLayout(ctx).apply {
        addView(name, LinearLayout.LayoutParams(0, -2, 1f))
        addView(ctx.button("Сохранить") {
            val n = name.text.toString().trim(); val f = FeatureManager.get("position")!!
            if (n.isNotEmpty()) { PointStore.save(SavedPoint(n, f.number("x"), f.number("y"), f.number("z"))); name.setText(""); refresh() }
        })
    }
    refresh()
    return LinearLayout(ctx).apply {
        orientation = LinearLayout.VERTICAL
        addView(TextView(ctx).apply { text = "Сохранённые точки"; setTextColor(0xFFCCCCCC.toInt()); textSize = 12f })
        addView(head); addView(list)
    }
}
