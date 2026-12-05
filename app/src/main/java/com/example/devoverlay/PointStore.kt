package com.example.devoverlay

import android.content.Context
import android.content.SharedPreferences

data class SavedPoint(val name: String, val x: Float, val y: Float, val z: Float)

object PointStore {
    private var sp: SharedPreferences? = null
    fun init(ctx: Context) { sp = ctx.getSharedPreferences("points", Context.MODE_PRIVATE) }

    fun list(): List<SavedPoint> = (sp?.getStringSet("items", emptySet()) ?: emptySet()).mapNotNull {
        val p = it.split("|")
        if (p.size != 4) return@mapNotNull null
        SavedPoint(p[0], p[1].toFloatOrNull() ?: return@mapNotNull null,
            p[2].toFloatOrNull() ?: return@mapNotNull null, p[3].toFloatOrNull() ?: return@mapNotNull null)
    }.sortedBy { it.name }

    fun save(pt: SavedPoint) = write(list().filter { it.name != pt.name } + pt)
    fun delete(name: String) = write(list().filter { it.name != name })

    private fun write(l: List<SavedPoint>) {
        sp?.edit()?.putStringSet("items", l.map { "${it.name.replace("|", "/")}|${it.x}|${it.y}|${it.z}" }.toSet())?.apply()
    }
}
