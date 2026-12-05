package com.example.devoverlay

import android.content.Context
import android.view.View

/** Настройка модуля. `refresh` выставляет виджет, чтобы UI обновлялся при изменении значения из кода/скрипта. */
sealed class Setting(val key: String, val label: String) {
    var refresh: (() -> Unit)? = null
    class Slider(key: String, label: String, val min: Float, val max: Float, var value: Float) : Setting(key, label)
    class ColorPick(key: String, label: String, var value: Int) : Setting(key, label)
    class Number(key: String, label: String, var value: Float) : Setting(key, label)
    class Toggle(key: String, label: String, var value: Boolean) : Setting(key, label)
    class Choice(key: String, label: String, val options: List<String>, var index: Int = 0) : Setting(key, label) {
        val value get() = options[index]
    }
    class Action(key: String, label: String, val onClick: () -> Unit) : Setting(key, label)
    class Custom(key: String, label: String, val build: (Context) -> View) : Setting(key, label)
}

class Feature(
    val id: String,
    private val defaultName: String,
    var enabled: Boolean = false,
    val settings: List<Setting> = emptyList(),
    val hasSwitch: Boolean = true,
) {
    val title: String get() = ModuleConfig.title(id, defaultName)
    fun slider(key: String) = (settings.first { it.key == key } as Setting.Slider).value
    fun color(key: String) = (settings.first { it.key == key } as Setting.ColorPick).value
    fun number(key: String) = (settings.first { it.key == key } as Setting.Number).value
    fun toggle(key: String) = (settings.first { it.key == key } as Setting.Toggle).value
    fun choice(key: String) = (settings.first { it.key == key } as Setting.Choice).value
}
