package com.f7nagix7.isladinamica.isla

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import android.view.View

/**
 * La isla en sí. Se dibuja directamente en el Canvas (sin layouts anidados)
 * para gastar lo mínimo de memoria y CPU en teléfonos de gama baja.
 */
class IslaView(context: Context) : View(context) {

    private val dm = context.resources.displayMetrics
    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, dm)
    private fun sp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, dm)

    private val pincelFondo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        style = Paint.Style.FILL
    }
    private val pincelTitulo = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF2F2F2.toInt()
        textSize = sp(14f)
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val pincelTexto = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFA0A0A0.toInt()
        textSize = sp(13f)
    }
    private val rect = RectF()
    private val circulo = Path()

    // Textos recortados con «…» se recalculan solo si cambia el ancho o el contenido.
    private var anchoCache = -1
    private var tituloCorto: CharSequence = ""
    private var textoCorto: CharSequence = ""

    /** 0..1 — 1 = forma de píldora completa. */
    var redondez: Float = 1f
        set(v) { field = v.coerceIn(0f, 1f); invalidate() }

    /** Color de fondo (con transparencia). El texto cambia a oscuro si el fondo es claro. */
    var colorFondo: Int
        get() = pincelFondo.color
        set(v) {
            pincelFondo.color = v
            val r = Color.red(v); val g = Color.green(v); val b = Color.blue(v)
            val claro = (0.299 * r + 0.587 * g + 0.114 * b) > 150
            pincelTitulo.color = if (claro) 0xFF111111.toInt() else 0xFFF2F2F2.toInt()
            pincelTexto.color = if (claro) 0xFF4A4A4A.toInt() else 0xFFA0A0A0.toInt()
            invalidate()
        }

    var contenido: ContenidoIsla? = null
        set(v) { field = v; anchoCache = -1; invalidate() }

    /** 0 = isla en reposo, 1 = totalmente expandida (el contenido aparece al final). */
    var progresoContenido: Float = 0f
        set(v) { field = v; invalidate() }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        rect.set(0f, 0f, w, h)
        val radio = (minOf(w, h) / 2f) * redondez
        canvas.drawRoundRect(rect, radio, radio, pincelFondo)

        val c = contenido ?: return
        // El contenido aparece en la segunda mitad de la expansión.
        val alfa = ((progresoContenido - 0.55f) / 0.45f).coerceIn(0f, 1f)
        if (alfa <= 0.01f) return
        dibujarContenido(canvas, c, (alfa * 255).toInt())
    }

    private fun dibujarContenido(canvas: Canvas, c: ContenidoIsla, alfa: Int) {
        val w = width
        val h = height
        val pad = dp(12f)
        val tamIcono = minOf(h - pad * 2, dp(44f))
        val xTexto = pad + tamIcono + dp(12f)
        val anchoTexto = w - xTexto - pad * 1.5f
        if (anchoTexto <= 0) return

        val capa = if (alfa < 255) canvas.saveLayerAlpha(0f, 0f, w.toFloat(), h.toFloat(), alfa) else -1

        // Icono
        c.icono?.let { ic ->
            val top = (h - tamIcono) / 2f
            val l = pad.toInt()
            val t = top.toInt()
            val s = tamIcono.toInt()
            ic.setBounds(l, t, l + s, t + s)
            if (c.iconoRedondo) {
                canvas.save()
                circulo.reset()
                circulo.addCircle(l + s / 2f, t + s / 2f, s / 2f, Path.Direction.CW)
                canvas.clipPath(circulo)
                ic.draw(canvas)
                canvas.restore()
            } else {
                ic.draw(canvas)
            }
        }

        // Textos
        if (anchoCache != w) {
            anchoCache = w
            tituloCorto = TextUtils.ellipsize(c.titulo, pincelTitulo, anchoTexto, TextUtils.TruncateAt.END)
            textoCorto = TextUtils.ellipsize(c.texto, pincelTexto, anchoTexto, TextUtils.TruncateAt.END)
        }
        if (textoCorto.isEmpty()) {
            val y = h / 2f - (pincelTitulo.descent() + pincelTitulo.ascent()) / 2f
            canvas.drawText(tituloCorto, 0, tituloCorto.length, xTexto, y, pincelTitulo)
        } else {
            val separacion = dp(3f)
            val altoTitulo = pincelTitulo.descent() - pincelTitulo.ascent()
            val altoTexto = pincelTexto.descent() - pincelTexto.ascent()
            val inicio = (h - altoTitulo - separacion - altoTexto) / 2f
            canvas.drawText(tituloCorto, 0, tituloCorto.length, xTexto, inicio - pincelTitulo.ascent(), pincelTitulo)
            canvas.drawText(
                textoCorto, 0, textoCorto.length, xTexto,
                inicio + altoTitulo + separacion - pincelTexto.ascent(), pincelTexto
            )
        }

        if (capa >= 0) canvas.restoreToCount(capa)
    }
}
