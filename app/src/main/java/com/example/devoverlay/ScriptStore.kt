package com.example.devoverlay

import android.content.Context

class ScriptStore(ctx: Context) {
    companion object {
        /** Готовые примеры (только чтение). */
        val SAMPLES: Map<String, String> = linkedMapOf(
            "Пример: сдвиг по координатам" to """
                # 10 шагов по 20 вправо, затем возврат
                log Старт сдвига
                repeat 10
                  move 20 0 0
                  wait 100
                end
                wait 500
                move -200 0 0
                log Готово
            """.trimIndent(),
            "Пример: повтор действия" to """
                # 5 импульсов с паузой
                set impulse force 40
                repeat 5
                  impulse
                  log импульс
                  wait 400
                end
            """.trimIndent(),
            "Пример: смена параметров" to """
                # Меняем настройки по ходу сценария
                on visual
                set visual color #FFFF00
                set fly speed 5
                wait 1000
                set fly speed 15
                set visual color #00FFFF
                on visibility
                set visibility mode Полупрозрачный
                wait 1000
                off visibility
            """.trimIndent(),
            "Пример: точки и метки" to """
                clear
                box 100 300 200 120 #00FF00
                label 100 290 Точка A
                tp 100 0 0
                wait 800
                line 0 0 100 300 #FF0000
                tp 0 0 0
            """.trimIndent(),
        )
    }

    private val sp = ctx.getSharedPreferences("script_presets", Context.MODE_PRIVATE)

    fun userNames(): List<String> = sp.getStringSet("names", emptySet())!!.sorted()
    fun allNames(): List<String> = SAMPLES.keys.toList() + userNames()
    fun isSample(name: String) = name in SAMPLES
    fun load(name: String): String = SAMPLES[name] ?: sp.getString("p_$name", "") ?: ""

    /** Возвращает фактическое имя (для имени примера добавляется «(моя копия)»). */
    fun save(name: String, text: String): String {
        val n = if (isSample(name)) "$name (моя копия)" else name
        sp.edit().putString("p_$n", text).putStringSet("names", userNames().toSet() + n).apply()
        return n
    }

    fun delete(name: String) {
        if (isSample(name)) return
        sp.edit().remove("p_$name").putStringSet("names", userNames().toSet() - name).apply()
    }
}
