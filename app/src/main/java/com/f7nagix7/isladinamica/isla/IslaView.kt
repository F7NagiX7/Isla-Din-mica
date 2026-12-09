package com.f7nagix7.isladinamica.isla

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.view.View

/**
 * La isla en sí. Se dibuja directamente en el Canvas (sin layouts anidados)
 * para gastar lo mínimo de memoria y CPU en teléfonos de gama baja.
 */
class IslaView(context: Context) : View(context) {

    private val pincelFondo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.FILL
    }
    private val rect = RectF()

    /** 0..1 — 1 = forma de píldora completa. */
    var redondez: Float = 1f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }

    var colorFondo: Int
        get() = pincelFondo.color
        set(v) { pincelFondo.color = v; invalidate() }

    override fun onDraw(canvas: Canvas) {
        rect.set(0f, 0f, width.toFloat(), height.toFloat())
        val radio = (minOf(width, height) / 2f) * redondez
        canvas.drawRoundRect(rect, radio, radio, pincelFondo)
    }
}
