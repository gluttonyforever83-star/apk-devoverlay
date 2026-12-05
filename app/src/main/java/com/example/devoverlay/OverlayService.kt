package com.example.devoverlay

import android.annotation.SuppressLint
import android.app.*
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.IBinder
import android.view.*
import android.widget.TextView
import kotlinx.coroutines.*

class OverlayService : Service() {
    private lateinit var wm: WindowManager
    private lateinit var canvasView: OverlayCanvasView
    private lateinit var icon: TextView
    private lateinit var menu: DevMenuView
    private lateinit var editor: ScriptEditorView
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private lateinit var engine: ScriptEngine
    private lateinit var iconLp: WindowManager.LayoutParams

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForeground(1, buildNotification())
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        ModuleConfig.init(this); PointStore.init(this)
        FeatureManager.adapter = TargetAdapterFactory.create(this)   // <- ваш адаптер
        FeatureManager.adapter.connect()
        engine = ScriptEngine(scope) { editor.log(it) }

        // 1. Прозрачный слой — не принимает касания
        canvasView = OverlayCanvasView(this)
        wm.addView(canvasView, baseParams(
            WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS))

        // 2. Окно меню (скрыто, пока не нажата иконка)
        editor = ScriptEditorView(this, { engine }, ScriptStore(this))
        DevLog.sink = { editor.log(it) }
        menu = DevMenuView(this, editor) { toggleMenu(false) }
        menu.visibility = View.GONE
        wm.addView(menu, baseParams(dp(340), WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL).apply {
            gravity = Gravity.TOP or Gravity.START; x = dp(8); y = dp(80)
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        })

        // 3. Плавающая иконка
        icon = TextView(this).apply {
            text = "⚙"; textSize = 24f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            background = roundBg(0xCC3F51B5.toInt(), 200f)
        }
        iconLp = baseParams(dp(52), dp(52), WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE).apply {
            gravity = Gravity.TOP or Gravity.START; x = dp(8); y = dp(200)
        }
        wm.addView(icon, iconLp)
        attachDrag()

        // Опрос объектов для визуального слоя (~10 Гц, только когда слой включён)
        scope.launch {
            while (isActive) {
                val on = FeatureManager.get("visual")?.enabled == true
                OverlayBus.setEntities(if (on) FeatureManager.adapter.queryEntities() else emptyList())
                delay(100)
            }
        }
    }

    private fun toggleMenu(show: Boolean) {
        menu.visibility = if (show) View.VISIBLE else View.GONE
        icon.visibility = if (show) View.GONE else View.VISIBLE
    }

    /** Перетаскивание иконки; короткий тап — открыть меню. */
    @SuppressLint("ClickableViewAccessibility")
    private fun attachDrag() {
        var sx = 0; var sy = 0; var tx = 0f; var ty = 0f; var moved = false
        icon.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { sx = iconLp.x; sy = iconLp.y; tx = e.rawX; ty = e.rawY; moved = false }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (e.rawX - tx).toInt(); val dy = (e.rawY - ty).toInt()
                    if (kotlin.math.abs(dx) > 10 || kotlin.math.abs(dy) > 10) moved = true
                    iconLp.x = sx + dx; iconLp.y = sy + dy; wm.updateViewLayout(icon, iconLp)
                }
                MotionEvent.ACTION_UP -> if (!moved) toggleMenu(true)
            }
            true
        }
    }

    private fun baseParams(w: Int, h: Int, flags: Int) = WindowManager.LayoutParams(
        w, h, WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, flags, PixelFormat.TRANSLUCENT)

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun buildNotification(): Notification {
        val ch = "overlay"
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel(ch, "Overlay", NotificationManager.IMPORTANCE_LOW))
        return Notification.Builder(this, ch).setContentTitle("Dev Overlay работает")
            .setSmallIcon(android.R.drawable.ic_menu_edit).setOngoing(true).build()
    }

    override fun onDestroy() {
        engine.stop(); scope.cancel(); FeatureManager.adapter.disconnect(); DevLog.sink = null
        listOf(canvasView, menu, icon).forEach { runCatching { wm.removeView(it) } }
        super.onDestroy()
    }
}
