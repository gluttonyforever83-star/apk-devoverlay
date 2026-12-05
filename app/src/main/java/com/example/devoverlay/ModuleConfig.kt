package com.example.devoverlay

import android.content.Context
import android.content.SharedPreferences

/** Названия модулей настраиваются пользователем и хранятся в SharedPreferences. */
object ModuleConfig {
    private var sp: SharedPreferences? = null
    fun init(ctx: Context) { sp = ctx.getSharedPreferences("module_config", Context.MODE_PRIVATE) }
    fun title(id: String, default: String): String = sp?.getString("title_$id", null) ?: default
    fun setTitle(id: String, title: String) {
        sp?.edit()?.apply { if (title.isBlank()) remove("title_$id") else putString("title_$id", title.trim()) }?.apply()
    }
    /** Пресет названий: mapOf("visual" to "ESP-слой", ...). */
    fun applyPreset(names: Map<String, String>) = names.forEach { (id, t) -> setTitle(id, t) }
}
