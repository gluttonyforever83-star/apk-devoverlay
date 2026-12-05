package com.example.devoverlay

import android.graphics.Color
import kotlinx.coroutines.*

/**
 * Команды (одна на строку, # — комментарий):
 *   box X Y W H [#color]     line X1 Y1 X2 Y2 [#color]   circle X Y R [#color]   label X Y текст
 *   clear                    wait МС                      log текст
 *   on <модуль>              off <модуль>                 set <модуль> <ключ> <значение>
 *   move DX DY DZ            tp X Y Z                     impulse [сила]
 *   repeat N ... end         (вложенность поддерживается)
 * Модули: visual, collision, fly, impulse, visibility, position.
 */
class ScriptEngine(private val scope: CoroutineScope, private val log: (String) -> Unit) {
    private var job: Job? = null
    val running get() = job?.isActive == true

    fun run(source: String) {
        stop()
        job = scope.launch(Dispatchers.Main) {
            try {
                val lines = source.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
                exec(lines, 0, lines.size)
                log("✔ готово")
            } catch (e: CancellationException) { log("■ остановлено") }
            catch (e: Exception) { log("✖ ${e.message}") }
        }
    }

    fun stop() { job?.cancel(); job = null }

    private suspend fun exec(l: List<String>, from: Int, to: Int) {
        var i = from
        while (i < to) {
            val p = l[i].split(Regex("\\s+"))
            if (p[0].lowercase() == "repeat") {
                val end = findEnd(l, i, to)
                repeat(p.getOrNull(1)?.toIntOrNull() ?: err(i, "repeat N")) { exec(l, i + 1, end) }
                i = end
            } else single(p, l[i], i)
            i++
        }
    }

    private fun findEnd(l: List<String>, start: Int, to: Int): Int {
        var depth = 0
        for (j in start until to) {
            if (l[j].startsWith("repeat")) depth++
            if (l[j] == "end" && --depth == 0) return j
        }
        err(start, "нет end для repeat")
    }

    private suspend fun single(p: List<String>, raw: String, ln: Int) {
        fun f(n: Int) = p.getOrNull(n)?.toFloatOrNull() ?: err(ln, "ожидалось число в '$raw'")
        fun col(n: Int) = p.getOrNull(n)?.let { runCatching { Color.parseColor(it) }.getOrNull() }
        fun arg(n: Int) = p.getOrNull(n) ?: err(ln, "не хватает аргумента в '$raw'")
        val ad = FeatureManager.adapter
        when (p[0].lowercase()) {
            "box" -> OverlayBus.submit(DrawCmd.Box(f(1), f(2), f(3), f(4), col(5)))
            "line" -> OverlayBus.submit(DrawCmd.Line(f(1), f(2), f(3), f(4), col(5)))
            "circle" -> OverlayBus.submit(DrawCmd.Circle(f(1), f(2), f(3), col(4)))
            "label" -> OverlayBus.submit(DrawCmd.Label(f(1), f(2), p.drop(3).joinToString(" "), null))
            "clear" -> OverlayBus.clear()
            "wait" -> delay(f(1).toLong())
            "on", "off" -> { if (FeatureManager.get(arg(1)) == null) err(ln, "нет модуля '${p[1]}'"); FeatureManager.setEnabled(p[1], p[0] == "on") }
            "set" -> if (!FeatureManager.setValue(arg(1), arg(2), p.drop(3).joinToString(" "))) err(ln, "не удалось: $raw")
            "move" -> ad.move(f(1), f(2), f(3))
            "tp" -> ad.setPosition(Vec3(f(1), f(2), f(3)))
            "impulse" -> {
                val ft = FeatureManager.get("impulse")!!
                ad.applyImpulse(p.getOrNull(1)?.toFloatOrNull() ?: ft.slider("force"), ft.choice("trigger"))
            }
            "log" -> log(p.drop(1).joinToString(" "))
            "end" -> {}
            else -> err(ln, "неизвестная команда '${p[0]}'")
        }
    }

    private fun err(line: Int, msg: String): Nothing = throw IllegalArgumentException("строка ${line + 1}: $msg")
}
