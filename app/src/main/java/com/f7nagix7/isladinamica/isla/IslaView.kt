package com.f7nagix7.isladinamica.isla

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.text.TextPaint
import android.text.TextUtils
import android.util.TypedValue
import android.view.View
import kotlin.math.abs
import kotlin.math.sin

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
    private val pincelIcono = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF2F2F2.toInt()
        style = Paint.Style.FILL
    }
    private val pincelOnda = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF2F2F2.toInt()
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = dp(3f)
    }
    private val rect = RectF()
    private val circulo = Path()
    private val ruta = Path()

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
            pincelIcono.color = pincelTitulo.color
            pincelOnda.color = pincelTitulo.color
            invalidate()
        }

    var contenido: ContenidoIsla? = null
        set(v) { field = v; anchoCache = -1; invalidate() }

    /** 0 = isla en reposo, 1 = totalmente expandida (el contenido aparece al final). */
    var progresoContenido: Float = 0f
        set(v) { field = v; invalidate() }

    // ---- Música en modo compacto: portada a la izquierda, onda a la derecha ----

    var compacto: Boolean = false
        set(v) { field = v; invalidate() }
    var portadaCompacta: Drawable? = null
        set(v) { field = v; invalidate() }
    var onda: Boolean = false
        set(v) { field = v; invalidate() }

    /** Si no es null, en vez de la onda se dibuja este texto (tiempo del reloj). */
    var textoCompacto: String? = null
        set(v) { field = v; invalidate() }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        rect.set(0f, 0f, w, h)
        val radio = (minOf(w, h) / 2f) * redondez
        canvas.drawRoundRect(rect, radio, radio, pincelFondo)

        // La vista compacta se desvanece mientras la isla se expande.
        if (compacto) {
            val alfaCompacto = (1f - progresoContenido / 0.4f).coerceIn(0f, 1f)
            if (alfaCompacto > 0.01f) dibujarCompacto(canvas, (alfaCompacto * 255).toInt())
        }

        val c = contenido ?: return
        // El contenido aparece en la segunda mitad de la expansión.
        val alfa = ((progresoContenido - 0.55f) / 0.45f).coerceIn(0f, 1f)
        if (alfa <= 0.01f) return
        dibujarContenido(canvas, c, (alfa * 255).toInt())
    }

    private fun dibujarCompacto(canvas: Canvas, alfa: Int) {
        val w = width.toFloat()
        val h = height.toFloat()
        val capa = if (alfa < 255) canvas.saveLayerAlpha(0f, 0f, w, h, alfa) else -1

        // Portada con esquinas redondeadas
        portadaCompacta?.let { p ->
            val lado = h - dp(8f)
            val x = dp(6f)
            val y = (h - lado) / 2f
            p.setBounds(x.toInt(), y.toInt(), (x + lado).toInt(), (y + lado).toInt())
            rect.set(x, y, x + lado, y + lado)
            canvas.save()
            circulo.reset()
            circulo.addRoundRect(rect, dp(6f), dp(6f), Path.Direction.CW)
            canvas.clipPath(circulo)
            p.draw(canvas)
            canvas.restore()
        }

        val tiempo = textoCompacto
        if (tiempo != null) {
            val y = h / 2f - (pincelTitulo.descent() + pincelTitulo.ascent()) / 2f
            canvas.drawText(tiempo, w - dp(12f) - pincelTitulo.measureText(tiempo), y, pincelTitulo)
            if (capa >= 0) canvas.restoreToCount(capa)
            return
        }

        // Onda: 4 barras que suben y bajan (se redibuja ~20 veces por segundo, solo si suena)
        val barras = 4
        val ancho = dp(3f)
        val hueco = dp(3.5f)
        val total = barras * ancho + (barras - 1) * hueco
        val x0 = w - dp(12f) - total
        val cy = h / 2f
        val maxAlto = h * 0.5f
        val t = SystemClock.uptimeMillis() / 1000f
        for (i in 0 until barras) {
            val fuerza = if (onda) 0.3f + 0.7f * abs(sin(t * (2.2f + i * 0.9f) + i * 1.7f)) else 0.25f
            val mitad = maxAlto * fuerza / 2f
            val x = x0 + i * (ancho + hueco) + ancho / 2f
            canvas.drawLine(x, cy - mitad, x, cy + mitad, pincelOnda)
        }
        if (capa >= 0) canvas.restoreToCount(capa)
        if (onda) postInvalidateDelayed(50)
    }

    private fun anchoCelda() = dp(38f)

    /** Qué botón de música hay en esa posición x: 0 anterior, 1 pausa/play, 2 siguiente, -1 ninguno. */
    fun botonEn(x: Float): Int {
        val tipo = contenido?.controles ?: CONTROLES_NINGUNO
        if (tipo == CONTROLES_NINGUNO) return -1
        val celda = anchoCelda()
        val der = width - dp(10f)
        for (i in 0..2) {
            if ((tipo == CONTROLES_RELOJ || tipo == CONTROLES_LLAMADA) && i == 0) continue
            val ini = der - celda * (3 - i)
            if (x >= ini && x < ini + celda) return i
        }
        return -1
    }

    private fun dibujarContenido(canvas: Canvas, c: ContenidoIsla, alfa: Int) {
        val w = width
        val h = height
        val pad = dp(12f)
        val tamIcono = minOf(h - pad * 2, dp(44f))
        val xTexto = pad + tamIcono + dp(12f)
        val celdas = when (c.controles) { CONTROLES_MUSICA -> 3; CONTROLES_RELOJ, CONTROLES_LLAMADA -> 2; else -> 0 }
        val reservaControles = if (celdas > 0) anchoCelda() * celdas + dp(4f) else 0f
        val anchoTexto = w - xTexto - pad * 1.5f - reservaControles
        if (anchoTexto <= 0) return

        val capa = if (alfa < 255) canvas.saveLayerAlpha(0f, 0f, w.toFloat(), h.toFloat(), alfa) else -1

        // Icono / portada
        c.icono?.let { ic ->
            val top = (h - tamIcono) / 2f
            val l = pad.toInt()
            val t = top.toInt()
            val s = tamIcono.toInt()
            ic.setBounds(l, t, l + s, t + s)
            canvas.save()
            circulo.reset()
            if (c.iconoRedondo) {
                circulo.addCircle(l + s / 2f, t + s / 2f, s / 2f, Path.Direction.CW)
            } else if (c.controles == CONTROLES_MUSICA) {
                rect.set(l.toFloat(), t.toFloat(), (l + s).toFloat(), (t + s).toFloat())
                circulo.addRoundRect(rect, dp(8f), dp(8f), Path.Direction.CW)
            }
            if (!circulo.isEmpty) canvas.clipPath(circulo)
            ic.draw(canvas)
            canvas.restore()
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

        if (c.controles != CONTROLES_NINGUNO) dibujarControles(canvas, c.controles, c.reproduciendo)

        if (capa >= 0) canvas.restoreToCount(capa)
    }

    /** Botones dibujados con formas simples: música (3) o reloj (pausa y detener). */
    private fun dibujarControles(canvas: Canvas, tipo: Int, reproduciendo: Boolean) {
        val celda = anchoCelda()
        val der = width - dp(10f)
        val cy = height / 2f
        val s = dp(8.5f)

        if (tipo == CONTROLES_LLAMADA) {
            val k = s * 0.7f
            val c2 = der - celda * 0.5f
            if (reproduciendo) {
                // Sonando: X = colgar (celda 1), visto = contestar (celda 2)
                val c1 = der - celda * 1.5f
                canvas.drawLine(c1 - k, cy - k, c1 + k, cy + k, pincelOnda)
                canvas.drawLine(c1 - k, cy + k, c1 + k, cy - k, pincelOnda)
                canvas.drawLine(c2 - k, cy, c2 - k * 0.2f, cy + k * 0.8f, pincelOnda)
                canvas.drawLine(c2 - k * 0.2f, cy + k * 0.8f, c2 + k, cy - k * 0.8f, pincelOnda)
            } else {
                canvas.drawLine(c2 - k, cy - k, c2 + k, cy + k, pincelOnda)
                canvas.drawLine(c2 - k, cy + k, c2 + k, cy - k, pincelOnda)
            }
            return
        }

        var cx: Float
        if (tipo == CONTROLES_MUSICA) {
            // Anterior
            cx = der - celda * 2.5f
            ruta.reset()
            ruta.moveTo(cx + s * 0.7f, cy - s)
            ruta.lineTo(cx - s * 0.5f, cy)
            ruta.lineTo(cx + s * 0.7f, cy + s)
            ruta.close()
            canvas.drawPath(ruta, pincelIcono)
            canvas.drawRect(cx - s * 0.95f, cy - s, cx - s * 0.6f, cy + s, pincelIcono)
        }

        // Pausa / play
        cx = der - celda * 1.5f
        if (reproduciendo) {
            canvas.drawRoundRect(cx - s * 0.75f, cy - s, cx - s * 0.2f, cy + s, dp(1.5f), dp(1.5f), pincelIcono)
            canvas.drawRoundRect(cx + s * 0.2f, cy - s, cx + s * 0.75f, cy + s, dp(1.5f), dp(1.5f), pincelIcono)
        } else {
            ruta.reset()
            ruta.moveTo(cx - s * 0.6f, cy - s)
            ruta.lineTo(cx + s * 0.85f, cy)
            ruta.lineTo(cx - s * 0.6f, cy + s)
            ruta.close()
            canvas.drawPath(ruta, pincelIcono)
        }

        cx = der - celda * 0.5f
        if (tipo == CONTROLES_MUSICA) {
            // Siguiente
            ruta.reset()
            ruta.moveTo(cx - s * 0.7f, cy - s)
            ruta.lineTo(cx + s * 0.5f, cy)
            ruta.lineTo(cx - s * 0.7f, cy + s)
            ruta.close()
            canvas.drawPath(ruta, pincelIcono)
            canvas.drawRect(cx + s * 0.6f, cy - s, cx + s * 0.95f, cy + s, pincelIcono)
        } else {
            // Detener (una X)
            val k = s * 0.7f
            canvas.drawLine(cx - k, cy - k, cx + k, cy + k, pincelOnda)
            canvas.drawLine(cx - k, cy + k, cx + k, cy - k, pincelOnda)
        }
    }
}
