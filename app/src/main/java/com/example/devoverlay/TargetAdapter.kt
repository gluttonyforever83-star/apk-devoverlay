package com.example.devoverlay

import android.content.Context
import android.util.Log
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

data class Vec3(val x: Float, val y: Float, val z: Float)

/** Объект для визуального слоя. x/y/w/h — в пикселях экрана, distance — в любых единицах (подпишется как есть). */
data class TargetEntity(val id: String, val label: String, val x: Float, val y: Float,
                        val w: Float, val h: Float, val distance: Float)

/** Общий лог: сюда пишут адаптер и скрипты, выводится в редакторе сценариев. */
object DevLog {
    var sink: ((String) -> Unit)? = null
    fun d(msg: String) { Log.d("DevOverlay", msg); sink?.invoke(msg) }
}

/**
 * Единственная точка связи UI с "целевым окружением" (вашим приложением / движком / тестовым стендом).
 * Все методы имеют пустые реализации по умолчанию — переопределяйте только нужные.
 * UI, Canvas и пресеты работают и без реального адаптера (см. MockTargetAdapter).
 *
 * Вызываются из главного потока: тяжёлую работу выносите в свой поток/корутину.
 */
interface TargetAdapter {
    /** Подключение к окружению (сокет, Binder, broadcast и т.п.). Вернуть false, если не удалось. */
    fun connect(): Boolean = true
    fun disconnect() {}
    fun isConnected(): Boolean = true

    /** Любой модуль включён/выключен. moduleId: visual, collision, fly, impulse, visibility, position, scripts. */
    fun onModuleToggled(moduleId: String, enabled: Boolean) {}
    /** Любая настройка изменилась (value: Float | Int(цвет) | Boolean | String). */
    fun onSettingChanged(moduleId: String, key: String, value: Any) {}

    /** Модуль 1: опрос ~10 раз/сек, пока слой включён. Верните объекты в экранных координатах. */
    fun queryEntities(): List<TargetEntity> = emptyList()
    /** Модули 2: режим прохода и параметр скорости. */
    fun setCollisions(passThrough: Boolean, speed: Float) {}
    /** Модуль 3: смещение (кнопки в меню шлют повторно, пока зажаты). */
    fun move(dx: Float, dy: Float, dz: Float) {}
    /** Модуль 4: импульс. trigger — выбранный режим срабатывания. */
    fun applyImpulse(force: Float, trigger: String) {}
    /** Модуль 5: режим видимости ("Виден" / "Скрыт" / "Полупрозрачный"). */
    fun setVisibility(mode: String) {}
    /** Модуль 6: позиционирование. */
    fun getPosition(): Vec3 = Vec3(0f, 0f, 0f)
    fun setPosition(p: Vec3) {}
}

/** Автономная заглушка: хранит состояние в памяти и рисует 3 «двигающихся» объекта. */
class MockTargetAdapter : TargetAdapter {
    private var pos = Vec3(0f, 0f, 0f)
    private var t = 0f

    override fun queryEntities(): List<TargetEntity> {
        t += 0.1f
        return (0 until 3).map { i ->
            val x = 150f + i * 260f + 70f * sin(t + i)
            val y = 450f + 60f * cos(t * 0.7f + i)
            TargetEntity("e$i", "Объект ${i + 1}", x, y, 140f, 220f,
                hypot(x / 10f - pos.x, y / 10f - pos.y))
        }
    }
    override fun setCollisions(passThrough: Boolean, speed: Float) = DevLog.d("collisions pass=$passThrough speed=$speed")
    override fun move(dx: Float, dy: Float, dz: Float) {
        pos = Vec3(pos.x + dx, pos.y + dy, pos.z + dz)
        DevLog.d("pos=${pos.x.toInt()},${pos.y.toInt()},${pos.z.toInt()}")
    }
    override fun applyImpulse(force: Float, trigger: String) = DevLog.d("impulse force=$force mode=$trigger")
    override fun setVisibility(mode: String) = DevLog.d("visibility=$mode")
    override fun getPosition() = pos
    override fun setPosition(p: Vec3) { pos = p; DevLog.d("setPosition ${p.x},${p.y},${p.z}") }
}

/** Здесь подставляется ваша реализация. */
object TargetAdapterFactory {
    @Suppress("UNUSED_PARAMETER")
    fun create(ctx: Context): TargetAdapter = MockTargetAdapter()
}
