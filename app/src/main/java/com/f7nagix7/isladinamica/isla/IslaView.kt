package com.f7nagix7.isladinamica.isla

import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Shader
import com.f7nagix7.isladinamica.R
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.text.TextPaint
import android.text.Layout
import android.text.StaticLayout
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

    /** Alto de la zona de la cámara (la isla en reposo), en px: el contenido empieza debajo. */
    var altoCamara: Float = 0f
        get() = if (field > 0f) field else dp(34f)

    private val pt = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val pistaP = Paint(Paint.ANTI_ALIAS_FLAG)
    private val ptNotif = TextPaint(Paint.ANTI_ALIAS_FLAG)
    private var layoutNotif: StaticLayout? = null
    private var nombreCorto: CharSequence = ""
    private var regionesBotones: List<Pair<Float, Float>> = emptyList()
    private val icLlamada = context.getDrawable(R.drawable.ic_llamada)?.mutate()?.also { it.setTint(Color.WHITE) }
    private val icCampana = context.getDrawable(R.drawable.ic_campana)?.mutate()
    private val icFlecha = context.getDrawable(R.drawable.ic_flecha_giro)?.mutate()
    private val pincelAvatar = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, 0f, dp(38f), dp(38f), 0xFFFF9F7A.toInt(), 0xFFE0529C.toInt(), Shader.TileMode.CLAMP)
    }
    private val pincelColor = Paint(Paint.ANTI_ALIAS_FLAG)

    private fun usar(tam: Float, negrita: Boolean, gris: Boolean): TextPaint {
        pt.textSize = sp(tam)
        pt.typeface = if (negrita) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        pt.color = if (gris) pincelTexto.color else pincelTitulo.color
        pt.textAlign = Paint.Align.LEFT
        return pt
    }

    private fun fmt(ms: Long): String {
        val s = (ms / 1000).coerceAtLeast(0)
        return "%d:%02d".format(s / 60, s % 60)
    }

    private fun lineaBase(cy: Float, p: Paint) = cy - (p.ascent() + p.descent()) / 2f

    private fun portada(canvas: Canvas, ic: Drawable?, x: Float, y: Float, lado: Float, radio: Float) {
        ic ?: return
        ic.setBounds(x.toInt(), y.toInt(), (x + lado).toInt(), (y + lado).toInt())
        rect.set(x, y, x + lado, y + lado)
        canvas.save()
        circulo.reset()
        circulo.addRoundRect(rect, radio, radio, Path.Direction.CW)
        canvas.clipPath(circulo)
        ic.draw(canvas)
        canvas.restore()
    }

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
            anchoCache = -1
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

    /** Color del tiempo en la isla compacta del reloj (0 = normal). */
    var acentoCompacto: Int = 0
        set(v) { field = v; invalidate() }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        rect.set(0f, 0f, w, h)
        val radio = minOf(minOf(w, h) / 2f, dp(40f)) * redondez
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
            val pc = if (acentoCompacto != 0) TextPaint(pincelTitulo).apply { color = acentoCompacto } else pincelTitulo
            canvas.drawText(tiempo, w - dp(12f) - pc.measureText(tiempo), y, pc)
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
    fun botonEn(x: Float, y: Float = -1f): Int {
        if (contenido?.botones?.isNotEmpty() == true) {
            if (y < height - dp(30f)) return -1
            for (i in regionesBotones.indices) {
                if (x >= regionesBotones[i].first - dp(8f) && x <= regionesBotones[i].second + dp(8f)) return i
            }
            return -1
        }
        val tipo = contenido?.controles ?: CONTROLES_NINGUNO
        if (tipo == CONTROLES_NINGUNO) return -1
        if (tipo == CONTROLES_MUSICA && contenido?.musica != null) {
            if (y < yBarra() + dp(14f)) return -1
            val m = width / 2f
            val sep = dp(70f)
            val r = dp(35f)
            return when {
                abs(x - (m - sep)) < r -> 0
                abs(x - m) < r -> 1
                abs(x - (m + sep)) < r -> 2
                else -> -1
            }
        }
        if (tipo == CONTROLES_LLAMADA) {
            val r = dp(24f)
            val c2 = width - dp(32f)
            val c1 = c2 - dp(46f)
            return when {
                abs(x - c2) < r -> 2
                contenido?.reproduciendo == true && abs(x - c1) < r -> 1
                else -> -1
            }
        }
        val celda = anchoCelda()
        val der = width - dp(10f)
        for (i in 0..2) {
            if ((tipo == CONTROLES_RELOJ || tipo == CONTROLES_LLAMADA) && i == 0) continue
            val ini = der - celda * (3 - i)
            if (x >= ini && x < ini + celda) return i
        }
        return -1
    }

    private fun yBarra() = altoCamara / 2f + dp(11.5f) + dp(56f) + dp(22f)

    private fun dibujarContenido(canvas: Canvas, c: ContenidoIsla, alfa: Int) {
        val d = c.musica
        val nuevo = (c.controles == CONTROLES_MUSICA && d != null) ||
            c.controles == CONTROLES_LLAMADA || c.capsula || c.nav ||
            (c.app != null && c.controles == CONTROLES_NINGUNO)
        if (nuevo) {
            val capa = if (alfa < 255) canvas.saveLayerAlpha(0f, 0f, width.toFloat(), height.toFloat(), alfa) else -1
            when {
                c.controles == CONTROLES_MUSICA && d != null -> dibujarMusica(canvas, c, d)
                c.controles == CONTROLES_LLAMADA -> dibujarLlamada(canvas, c)
                c.capsula -> dibujarCapsula(canvas, c)
                c.nav -> dibujarNavegacion(canvas, c)
                else -> dibujarNotificacion(canvas, c)
            }
            if (capa >= 0) canvas.restoreToCount(capa)
            return
        }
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

    // ---- Música expandida: portada, título, barra de progreso y controles ----

    private fun dibujarMusica(canvas: Canvas, c: ContenidoIsla, d: DatosMusica) {
        val w = width.toFloat()
        val pad = dp(22f)
        val top = altoCamara / 2f + dp(11.5f)
        val lado = dp(56f)
        portada(canvas, c.icono, pad, top, lado, dp(14f))

        val xT = pad + lado + dp(14f)
        val anchoT = w - xT - pad - dp(30f)
        if (anchoCache != width) {
            anchoCache = width
            tituloCorto = TextUtils.ellipsize(c.titulo, usar(18f, true, false), anchoT, TextUtils.TruncateAt.END)
            textoCorto = TextUtils.ellipsize(c.texto, usar(14f, false, true), anchoT, TextUtils.TruncateAt.END)
        }
        var p = usar(18f, true, false)
        canvas.drawText(tituloCorto, 0, tituloCorto.length, xT, top + dp(23f), p)
        p = usar(14f, false, true)
        canvas.drawText(textoCorto, 0, textoCorto.length, xT, top + dp(45f), p)

        // Onda a la derecha
        val barras = 4
        val ancho = dp(3f)
        val hueco = dp(3.5f)
        val total = barras * ancho + (barras - 1) * hueco
        val x0 = w - pad - total
        val cyOnda = top + dp(16f)
        val t = SystemClock.uptimeMillis() / 1000f
        for (i in 0 until barras) {
            val fuerza = if (d.reproduciendo) 0.3f + 0.7f * abs(sin(t * (2.2f + i * 0.9f) + i * 1.7f)) else 0.25f
            val mitad = dp(20f) * fuerza / 2f
            val x = x0 + i * (ancho + hueco) + ancho / 2f
            canvas.drawLine(x, cyOnda - mitad, x, cyOnda + mitad, pincelOnda)
        }

        // Barra de progreso con los tiempos a los lados
        val yB = yBarra()
        val dur = d.duracionMs
        var pos = d.posicionMs
        if (d.reproduciendo) pos += ((SystemClock.elapsedRealtime() - d.marca) * d.velocidad).toLong()
        if (dur > 0) pos = pos.coerceIn(0L, dur)
        val bx0 = pad + dp(40f)
        val bx1 = w - pad - dp(44f)
        pistaP.color = (pincelTexto.color and 0x00FFFFFF) or 0x55000000
        rect.set(bx0, yB - dp(2f), bx1, yB + dp(2f))
        canvas.drawRoundRect(rect, dp(2f), dp(2f), pistaP)
        if (dur > 0) {
            val f = pos.toFloat() / dur
            rect.set(bx0, yB - dp(2f), bx0 + (bx1 - bx0) * f, yB + dp(2f))
            canvas.drawRoundRect(rect, dp(2f), dp(2f), pincelIcono)
            p = usar(11f, false, true)
            canvas.drawText(fmt(pos), pad, lineaBase(yB, p), p)
            val resto = "\u2212" + fmt(dur - pos)
            canvas.drawText(resto, w - pad - p.measureText(resto), lineaBase(yB, p), p)
        }

        // Controles centrados: anterior, pausa/play, siguiente
        val cy = yB + dp(40f)
        val m = w / 2f
        val sep = dp(70f)
        val s = dp(10f)
        ruta.reset()
        ruta.moveTo(m - sep + s * 0.7f, cy - s)
        ruta.lineTo(m - sep - s * 0.5f, cy)
        ruta.lineTo(m - sep + s * 0.7f, cy + s)
        ruta.close()
        canvas.drawPath(ruta, pincelIcono)
        canvas.drawRect(m - sep - s * 0.95f, cy - s, m - sep - s * 0.6f, cy + s, pincelIcono)
        ruta.reset()
        ruta.moveTo(m + sep - s * 0.7f, cy - s)
        ruta.lineTo(m + sep + s * 0.5f, cy)
        ruta.lineTo(m + sep - s * 0.7f, cy + s)
        ruta.close()
        canvas.drawPath(ruta, pincelIcono)
        canvas.drawRect(m + sep + s * 0.6f, cy - s, m + sep + s * 0.95f, cy + s, pincelIcono)
        val g = dp(12.5f)
        if (d.reproduciendo) {
            canvas.drawRoundRect(m - g * 0.75f, cy - g, m - g * 0.2f, cy + g, dp(1.5f), dp(1.5f), pincelIcono)
            canvas.drawRoundRect(m + g * 0.2f, cy - g, m + g * 0.75f, cy + g, dp(1.5f), dp(1.5f), pincelIcono)
        } else {
            ruta.reset()
            ruta.moveTo(m - g * 0.6f, cy - g)
            ruta.lineTo(m + g * 0.9f, cy)
            ruta.lineTo(m - g * 0.6f, cy + g)
            ruta.close()
            canvas.drawPath(ruta, pincelIcono)
        }
        if (d.reproduciendo) postInvalidateDelayed(100)
    }

    private fun icono(canvas: Canvas, d: Drawable?, cx: Float, cy: Float, lado: Float, tinte: Int = 0) {
        d ?: return
        if (tinte != 0) d.setTint(tinte)
        d.setBounds((cx - lado / 2f).toInt(), (cy - lado / 2f).toInt(), (cx + lado / 2f).toInt(), (cy + lado / 2f).toInt())
        d.draw(canvas)
    }

    // ---- Cápsula de aviso: icono a la izquierda, texto a la derecha, del mismo color ----

    private fun dibujarCapsula(canvas: Canvas, c: ContenidoIsla) {
        val w = width.toFloat()
        val h = height.toFloat()
        val ac = if (c.acento != 0) c.acento else pincelTitulo.color
        c.icono?.let { icono(canvas, it, dp(14f) + h * 0.25f, h / 2f, h * 0.5f, ac) }
        val p = usar(15f, true, false)
        p.color = ac
        val t = TextUtils.ellipsize(c.titulo, p, w / 2f - dp(20f), TextUtils.TruncateAt.END)
        canvas.drawText(t, 0, t.length, w - dp(18f) - p.measureText(t.toString()), lineaBase(h / 2f, p), p)
    }

    // ---- Navegación: flecha y distancia a la izquierda, indicación y llegada a la derecha ----

    private fun dibujarNavegacion(canvas: Canvas, c: ContenidoIsla) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cy = h / 2f
        val verde = COLOR_VERDE
        icono(canvas, icFlecha, dp(16f) + dp(11f), cy, dp(24f), verde)
        var p = usar(18f, true, false)
        val xD = dp(16f) + dp(24f) + dp(8f)
        canvas.drawText(c.titulo, xD, lineaBase(cy, p), p)
        val anchoD = p.measureText(c.titulo)
        val maxR = w - xD - anchoD - dp(16f) - dp(16f)
        p = usar(12f, false, false)
        val ind = TextUtils.ellipsize(c.texto, p, maxR, TextUtils.TruncateAt.END)
        val sub = c.texto2
        val y1 = if (sub != null) cy - dp(8f) else cy
        canvas.drawText(ind, 0, ind.length, w - dp(16f) - p.measureText(ind.toString()), lineaBase(y1, p), p)
        if (sub != null) {
            p = usar(12f, true, false)
            p.color = verde
            canvas.drawText(sub, w - dp(16f) - p.measureText(sub), lineaBase(cy + dp(8f), p), p)
        }
    }

    // ---- Notificación: fila superior (app, hora y campana), mensaje y botones de texto ----

    private fun dibujarNotificacion(canvas: Canvas, c: ContenidoIsla) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cam = altoCamara
        val padH = dp(18f)
        val cyH = cam / 2f
        var xN = padH
        c.appIcono?.let {
            portada(canvas, it, padH, cyH - dp(7.5f), dp(15f), dp(4f))
            xN = padH + dp(21f)
        }
        val x0 = dp(12f)
        val lado = dp(32f)
        val xT = x0 + lado + dp(10f)
        val conBotones = c.botones.isNotEmpty()
        val reserva = if (c.contador > 1) dp(52f) else 0f
        val anchoT = w - xT - dp(16f) - reserva
        if (anchoCache != width) {
            anchoCache = width
            nombreCorto = TextUtils.ellipsize(c.app ?: "", usar(12f, false, true), w / 2f - xN - dp(26f), TextUtils.TruncateAt.END)
            tituloCorto = TextUtils.ellipsize(c.titulo, usar(15f, true, false), anchoT, TextUtils.TruncateAt.END)
            ptNotif.textSize = sp(14f)
            ptNotif.color = pincelTitulo.color
            layoutNotif = if (c.texto.isEmpty() || anchoT < dp(20f)) null else
                StaticLayout.Builder.obtain(c.texto, 0, c.texto.length, ptNotif, anchoT.toInt())
                    .setMaxLines(if (conBotones) 1 else 2).setEllipsize(TextUtils.TruncateAt.END)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL).build()
        }
        // Fila superior
        var p = usar(12f, false, true)
        canvas.drawText(nombreCorto, 0, nombreCorto.length, xN, lineaBase(cyH, p), p)
        val hora = c.hora ?: ""
        val xCampana = w - padH - dp(12f)
        icono(canvas, icCampana, xCampana + dp(6f), cyH, dp(12f), pincelTexto.color)
        canvas.drawText(hora, w - padH - dp(16f) - p.measureText(hora), lineaBase(cyH, p), p)

        // Cuerpo: avatar, nombre y mensaje
        val y0 = dp(29f)
        c.icono?.let { portada(canvas, it, x0, y0, lado, if (c.iconoRedondo) lado / 2f else dp(9f)) }
        p = usar(15f, true, false)
        canvas.drawText(tituloCorto, 0, tituloCorto.length, xT, lineaBase(y0 + dp(8f), p), p)
        layoutNotif?.let {
            canvas.save()
            canvas.translate(xT, y0 + dp(17f))
            it.draw(canvas)
            canvas.restore()
        }
        // Contador de mensajes agrupados
        if (c.contador > 1) {
            val bw = dp(44f)
            val bh = dp(24f)
            val bx = w - dp(14f) - bw
            val by = y0 + dp(8f) - bh / 2f
            pistaP.color = (pincelTexto.color and 0x00FFFFFF) or 0x40000000
            rect.set(bx, by, bx + bw, by + bh)
            canvas.drawRoundRect(rect, bh / 2f, bh / 2f, pistaP)
            p = usar(13f, true, false)
            val n = c.contador.toString()
            canvas.drawText(n, bx + dp(11f), lineaBase(by + bh / 2f, p), p)
            val cx = bx + bw - dp(14f)
            val cy = by + bh / 2f
            canvas.drawLine(cx - dp(3.5f), cy - dp(1.5f), cx, cy + dp(2f), pincelOnda.also { it.strokeWidth = dp(1.8f) })
            canvas.drawLine(cx, cy + dp(2f), cx + dp(3.5f), cy - dp(1.5f), pincelOnda)
            pincelOnda.strokeWidth = dp(3f)
        }
        // Botones de texto
        if (conBotones) {
            p = usar(14f, true, false)
            val cyB = h - dp(14f)
            var x = dp(24f)
            val regiones = ArrayList<Pair<Float, Float>>()
            for (b in c.botones) {
                val ancho = p.measureText(b.texto)
                canvas.drawText(b.texto, x, lineaBase(cyB, p), p)
                regiones.add(x to x + ancho)
                x += ancho + dp(22f)
            }
            regionesBotones = regiones
        }
    }

    // ---- Llamada: avatar, estado y nombre, botones redondos rojo (colgar) y verde (contestar) ----

    private fun dibujarLlamada(canvas: Canvas, c: ContenidoIsla) {
        val w = width.toFloat()
        val h = height.toFloat()
        val cy = h / 2f
        val pad = dp(14f)
        val av = dp(38f)
        val ax = pad
        val ay = cy - av / 2f
        val fotoC = c.icono
        if (fotoC != null && c.iconoRedondo) {
            val it = fotoC
            it.setBounds(ax.toInt(), ay.toInt(), (ax + av).toInt(), (ay + av).toInt())
            canvas.save()
            circulo.reset()
            circulo.addCircle(ax + av / 2f, cy, av / 2f, Path.Direction.CW)
            canvas.clipPath(circulo)
            it.draw(canvas)
            canvas.restore()
        } else {
            canvas.save()
            canvas.translate(ax, ay)
            canvas.drawCircle(av / 2f, av / 2f, av / 2f, pincelAvatar)
            canvas.restore()
            val inicial = c.titulo.firstOrNull { it.isLetterOrDigit() }?.uppercase() ?: "?"
            val p0 = usar(18f, true, false)
            p0.color = Color.WHITE
            canvas.drawText(inicial, ax + av / 2f - p0.measureText(inicial) / 2f, lineaBase(cy, p0), p0)
        }
        val sonando = c.reproduciendo
        val xT = ax + av + dp(12f)
        val ancho = w - xT - dp(14f) - (if (sonando) dp(46f * 2f) else dp(46f)) - dp(6f)
        var p = usar(12f, false, true)
        canvas.drawText(c.texto, xT, lineaBase(cy - dp(9f), p), p)
        p = usar(17f, true, false)
        val nombre = TextUtils.ellipsize(c.titulo, p, ancho, TextUtils.TruncateAt.END)
        canvas.drawText(nombre, 0, nombre.length, xT, lineaBase(cy + dp(9f), p), p)

        val r = dp(18f)
        val c2 = w - dp(32f)
        val c1 = c2 - dp(46f)
        pincelColor.color = COLOR_ROJO
        canvas.drawCircle(if (sonando) c1 else c2, cy, r, pincelColor)
        canvas.save()
        canvas.rotate(135f, if (sonando) c1 else c2, cy)
        icono(canvas, icLlamada, if (sonando) c1 else c2, cy, dp(18f))
        canvas.restore()
        if (sonando) {
            pincelColor.color = COLOR_VERDE
            canvas.drawCircle(c2, cy, r, pincelColor)
            icono(canvas, icLlamada, c2, cy, dp(18f))
        }
    }
}
