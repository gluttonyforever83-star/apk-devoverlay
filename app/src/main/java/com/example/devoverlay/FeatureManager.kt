package com.example.devoverlay

import android.graphics.Color

object FeatureManager {
    /** Подменяется в OverlayService через TargetAdapterFactory. */
    var adapter: TargetAdapter = MockTargetAdapter()
    private val features = LinkedHashMap<String, Feature>()
    private val listeners = mutableListOf<() -> Unit>()

    init {
        // 1. Визуальный слой
        register(Feature("visual", "Визуальный слой", settings = listOf(
            Setting.Toggle("boxes", "Рамки", true),
            Setting.Toggle("labels", "Подписи", true),
            Setting.Toggle("distance", "Дистанция", true),
            Setting.Toggle("lines", "Линии", false),
            Setting.Toggle("grid", "Координатная сетка", false),
            Setting.Slider("step", "Шаг сетки", 20f, 400f, 100f),
            Setting.Slider("stroke", "Толщина линий", 1f, 12f, 3f),
            Setting.ColorPick("color", "Цвет", Color.GREEN),
        )))
        // 2. Коллизии / проход
        register(Feature("collision", "Коллизии", settings = listOf(
            Setting.Choice("mode", "Режим", listOf("Обычный", "Проход")),
            Setting.Slider("speed", "Скорость", 1f, 30f, 10f),
        )))
        // 3. Свободное перемещение
        register(Feature("fly", "Перемещение", settings = listOf(
            Setting.Slider("speed", "Скорость", 1f, 50f, 10f),
            Setting.Custom("pad", "Управление") { dpadView(it) },
        )))
        // 4. Импульс
        register(Feature("impulse", "Импульс", settings = listOf(
            Setting.Slider("force", "Сила", 1f, 100f, 30f),
            Setting.Choice("trigger", "Срабатывание", listOf("По кнопке", "Один раз", "Повтор")),
            Setting.Action("fire", "Сработать") {
                val f = get("impulse")!!; adapter.applyImpulse(f.slider("force"), f.choice("trigger"))
            },
        )))
        // 5. Видимость
        register(Feature("visibility", "Видимость", settings = listOf(
            Setting.Choice("mode", "Режим", listOf("Виден", "Скрыт", "Полупрозрачный")),
        )))
        // 6. Позиционирование
        register(Feature("position", "Позиция", hasSwitch = false, settings = listOf(
            Setting.Number("x", "X", 0f), Setting.Number("y", "Y", 0f), Setting.Number("z", "Z", 0f),
            Setting.Action("take", "Взять текущую") {
                val p = adapter.getPosition()
                setValue("position", "x", p.x.toString()); setValue("position", "y", p.y.toString()); setValue("position", "z", p.z.toString())
            },
            Setting.Action("apply", "Применить") {
                val f = get("position")!!; adapter.setPosition(Vec3(f.number("x"), f.number("y"), f.number("z")))
            },
            Setting.Custom("points", "Сохранённые точки") { pointsView(it) },
        )))
        // 7. Сценарии (страница рисуется ScriptEditorView в DevMenuView)
        register(Feature("scripts", "Сценарии", hasSwitch = false))
    }

    fun register(f: Feature) { features[f.id] = f }
    fun all(): List<Feature> = features.values.toList()
    fun get(id: String): Feature? = features[id]

    fun setEnabled(id: String, on: Boolean) {
        val f = get(id) ?: return
        f.enabled = on
        adapter.onModuleToggled(id, on); route(f); notifyChanged()
    }

    /** Вызывается виджетами и скриптами после изменения значения настройки. */
    fun settingChanged(f: Feature, s: Setting) {
        adapter.onSettingChanged(f.id, s.key, valueOf(s)); route(f); notifyChanged()
    }

    /** Для скриптов: raw — число, #цвет, on/off или имя варианта. */
    fun setValue(id: String, key: String, raw: String): Boolean {
        val f = get(id) ?: return false
        val s = f.settings.firstOrNull { it.key == key } ?: return false
        when (s) {
            is Setting.Slider -> s.value = raw.toFloatOrNull()?.coerceIn(s.min, s.max) ?: return false
            is Setting.Number -> s.value = raw.toFloatOrNull() ?: return false
            is Setting.ColorPick -> s.value = runCatching { Color.parseColor(raw) }.getOrNull() ?: return false
            is Setting.Toggle -> s.value = raw == "1" || raw.equals("true", true) || raw == "on"
            is Setting.Choice -> s.index = s.options.indexOfFirst { it.equals(raw, true) }.takeIf { it >= 0 }
                ?: raw.toIntOrNull()?.takeIf { it in s.options.indices } ?: return false
            is Setting.Action, is Setting.Custom -> return false
        }
        s.refresh?.invoke(); settingChanged(f, s); return true
    }

    private fun valueOf(s: Setting): Any = when (s) {
        is Setting.Slider -> s.value; is Setting.Number -> s.value; is Setting.ColorPick -> s.value
        is Setting.Toggle -> s.value; is Setting.Choice -> s.value; else -> Unit
    }

    /** Типизированные вызовы адаптера для модулей, которым они нужны. */
    private fun route(f: Feature) {
        when (f.id) {
            "collision" -> adapter.setCollisions(f.enabled && f.choice("mode") == "Проход", f.slider("speed"))
            "visibility" -> adapter.setVisibility(if (f.enabled) f.choice("mode") else "Виден")
        }
    }

    fun addListener(l: () -> Unit) { listeners += l }
    fun notifyChanged() = listeners.toList().forEach { it() }
}
