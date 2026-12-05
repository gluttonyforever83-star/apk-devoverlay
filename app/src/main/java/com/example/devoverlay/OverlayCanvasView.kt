package com.example.devoverlay

import android.content.Context
import android.graphics.*
import android.view.View

sealed class DrawCmd {
    data class Box(val x: Float, val y: Float, val w: Float, val h: Float, val color: Int?) : DrawCmd()
    data class Line(val x1: Float, val y1: Float, val x2: Float, val y2: Float, val color: Int?) : DrawCmd()
    data class Label(val x: Float, val y: Float, val text: String, val color: Int?) : DrawCmd()
    data class Circle(val x: Float, val y: Float, val r: Float, val color: Int?) : DrawCmd()
}

/** Данные для слоя: команды рисования (из скриптов) + объекты от TargetAdapter. */
object OverlayBus {
    private val cmds = mutableListOf<DrawCmd>()
    private var entities: List<TargetEntity> = emptyList()
    var onChange: (() -> Unit)? = null

    @Synchronized fun submit(c: DrawCmd) { cmds += c; onChange?.invoke() }
    @Synchronized fun submitAll(list: List<DrawCmd>) { cmds += list; onChange?.invoke() }
    @Synchronized fun clear() { cmds.clear(); onChange?.invoke() }
    @Synchronized fun snapshot(): List<DrawCmd> = cmds.toList()
    @Synchronized fun entities(): List<TargetEntity> = entities
    @Synchronized fun setEntities(l: List<TargetEntity>) {
        if (l.isEmpty() && entities.isEmpty()) return
        entities = l; onChange?.invoke()
    }
}

/** Прозрачный слой; касания пропускает (FLAG_NOT_TOUCHABLE ставится в сервисе). */
class OverlayCanvasView(ctx: Context) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 28f }

    init { OverlayBus.onChange = { postInvalidate() }; FeatureManager.addListener { postInvalidate() } }

    override fun onDraw(c: Canvas) {
        val v = FeatureManager.get("visual") ?: return
        if (v.toggle("grid")) drawGrid(c, v)
        val stroke = v.slider("stroke"); val def = v.color("color")
        paint.strokeWidth = stroke

        for (cmd in OverlayBus.snapshot()) when (cmd) {
            is DrawCmd.Box -> { paint.color = cmd.color ?: def; c.drawRect(cmd.x, cmd.y, cmd.x + cmd.w, cmd.y + cmd.h, paint) }
            is DrawCmd.Line -> { paint.color = cmd.color ?: def; c.drawLine(cmd.x1, cmd.y1, cmd.x2, cmd.y2, paint) }
            is DrawCmd.Circle -> { paint.color = cmd.color ?: def; c.drawCircle(cmd.x, cmd.y, cmd.r, paint) }
            is DrawCmd.Label -> { text.color = cmd.color ?: def; c.drawText(cmd.text, cmd.x, cmd.y, text) }
        }
        if (!v.enabled) return
        paint.color = def; text.color = def
        for (e in OverlayBus.entities()) {
            if (v.toggle("boxes")) c.drawRect(e.x, e.y, e.x + e.w, e.y + e.h, paint)
            if (v.toggle("lines")) c.drawLine(width / 2f, height.toFloat(), e.x + e.w / 2, e.y + e.h, paint)
            val caption = buildString {
                if (v.toggle("labels")) append(e.label)
                if (v.toggle("distance")) append(" ${e.distance.toInt()}м")
            }.trim()
            if (caption.isNotEmpty()) c.drawText(caption, e.x, e.y - 8f, text)
        }
    }

    private fun drawGrid(c: Canvas, v: Feature) {
        val step = v.slider("step"); paint.color = v.color("color"); paint.alpha = 110
        paint.strokeWidth = 1f; text.color = paint.color
        var x = 0f; while (x <= width) { c.drawLine(x, 0f, x, height.toFloat(), paint); c.drawText(x.toInt().toString(), x + 4, 24f, text); x += step }
        var y = 0f; while (y <= height) { c.drawLine(0f, y, width.toFloat(), y, paint); c.drawText(y.toInt().toString(), 4f, y - 4, text); y += step }
    }
}
