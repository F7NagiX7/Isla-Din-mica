package com.f7nagix7.isladinamica

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Editor visual: la isla se dibuja exactamente donde estará en la pantalla real.
 *  - Arrastrar el cuerpo la mueve.
 *  - Arrastrar un punto lateral cambia el ancho (desde el centro).
 *  - Arrastrar el punto de abajo cambia la altura.
 * Todo el estado está en coordenadas de pantalla, igual que la ventana real de la isla.
 */
class EditorView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {

    private enum class Modo { NINGUNO, MOVER, ANCHO_IZQ, ANCHO_DER, ALTO }

    private val dens = resources.displayMetrics.density
    private fun dp(v: Int) = v * dens
    private fun dp(v: Float) = v * dens

    // Estado (píxeles, coordenadas de pantalla)
    private var cx = 0f
    private var arriba = 0f
    private var ancho = 0f
    private var alto = 0f

    private var colorIsla = Color.BLACK
    private var redondez = 1f

    private var modo = Modo.NINGUNO
    private var ultimoX = 0f
    private var ultimoY = 0f
    private val loc = IntArray(2)
    private val rect = RectF()
    private val rectGuia = RectF()

    private val pincelFondo = Paint()
    private val pincelIsla = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pincelGuia = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xCCFFFFFF.toInt()
        strokeWidth = dp(1.5f)
        pathEffect = DashPathEffect(floatArrayOf(dp(8f), dp(6f)), 0f)
    }
    private val pincelPunto = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFF2F2F2.toInt() }
    private val pincelBordePunto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFF000000.toInt()
        strokeWidth = dp(1.5f)
    }
    private val pincelTexto = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFF2F2F2.toInt()
        textSize = dp(14f)
        textAlign = Paint.Align.CENTER
    }
    private val pincelReloj = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xB3FFFFFF.toInt()
        textSize = dp(13f)
    }

    /** Lee los ajustes guardados: tamaño, color y posición actual de la isla. */
    fun cargar(prefs: SharedPreferences) {
        val pantalla = resources.displayMetrics.widthPixels.toFloat()
        ancho = dp(Ajustes.anchoDp(prefs))
        alto = dp(Ajustes.altoDp(prefs))
        arriba = dp(Ajustes.margenSupDp(prefs))
        val lateral = dp(16)
        cx = when (Ajustes.posicion(prefs)) {
            Ajustes.POS_IZQUIERDA -> lateral + ancho / 2
            Ajustes.POS_DERECHA -> pantalla - lateral - ancho / 2
            Ajustes.POS_MANUAL -> dp(Ajustes.centroXDp(prefs, (pantalla / dens).toInt()))
            else -> pantalla / 2
        }
        colorIsla = Ajustes.colorConOpacidad(prefs)
        redondez = Ajustes.redondez(prefs)
        pincelIsla.color = colorIsla
        ajustarLimites()
        invalidate()
    }

    fun centrar() {
        cx = resources.displayMetrics.widthPixels / 2f
        ajustarLimites()
        invalidate()
    }

    // Valores para guardar (en dp)
    fun anchoDp() = (ancho / dens).roundToInt()
    fun altoDp() = (alto / dens).roundToInt()
    fun margenDp() = (arriba / dens).roundToInt()
    fun centroDp() = (cx / dens).roundToInt()

    private fun ajustarLimites() {
        val pantalla = resources.displayMetrics.widthPixels.toFloat()
        ancho = ancho.coerceIn(dp(Ajustes.ANCHO_MIN), dp(Ajustes.ANCHO_MAX))
        alto = alto.coerceIn(dp(Ajustes.ALTO_MIN), dp(Ajustes.ALTO_MAX))
        val medio = ancho / 2 + dp(4)
        cx = cx.coerceIn(medio, max(medio, pantalla - medio))
        arriba = arriba.coerceIn(0f, dp(Ajustes.MARGEN_MAX))
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        pincelFondo.shader = LinearGradient(
            0f, 0f, 0f, h.toFloat(), 0xFF5A5A5A.toInt(), 0xFF1E1E1E.toInt(), Shader.TileMode.CLAMP
        )
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), pincelFondo)

        // Pasa a coordenadas de pantalla (la vista puede no empezar en y = 0).
        getLocationOnScreen(loc)
        canvas.save()
        canvas.translate(-loc[0].toFloat(), -loc[1].toFloat())

        canvas.drawText("12:30", dp(24), dp(20) + pincelReloj.textSize, pincelReloj)

        rect.set(cx - ancho / 2, arriba, cx + ancho / 2, arriba + alto)
        val radio = min(ancho, alto) / 2f * redondez
        canvas.drawRoundRect(rect, radio, radio, pincelIsla)

        val margen = dp(5)
        rectGuia.set(rect.left - margen, rect.top - margen, rect.right + margen, rect.bottom + margen)
        val radioGuia = radio + margen
        canvas.drawRoundRect(rectGuia, radioGuia, radioGuia, pincelGuia)

        for ((px, py) in puntos()) {
            canvas.drawCircle(px, py, dp(9), pincelPunto)
            canvas.drawCircle(px, py, dp(9), pincelBordePunto)
        }

        canvas.drawText(
            "${anchoDp()} × ${altoDp()} dp", cx, rect.bottom + dp(44), pincelTexto
        )
        canvas.restore()
    }

    /** Puntos de agarre: izquierdo, derecho y de abajo. */
    private fun puntos(): List<Pair<Float, Float>> = listOf(
        (cx - ancho / 2) to (arriba + alto / 2),
        (cx + ancho / 2) to (arriba + alto / 2),
        cx to (arriba + alto),
    )

    private fun elegir(x: Float, y: Float): Modo {
        val radio = dp(28)
        val (izq, der, abajo) = puntos()
        return when {
            hypot(x - izq.first, y - izq.second) < radio -> Modo.ANCHO_IZQ
            hypot(x - der.first, y - der.second) < radio -> Modo.ANCHO_DER
            hypot(x - abajo.first, y - abajo.second) < radio -> Modo.ALTO
            x in (cx - ancho / 2 - dp(14))..(cx + ancho / 2 + dp(14)) &&
                y in (arriba - dp(14))..(arriba + alto + dp(14)) -> Modo.MOVER
            else -> Modo.NINGUNO
        }
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        getLocationOnScreen(loc)
        val x = ev.x + loc[0]
        val y = ev.y + loc[1]
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                modo = elegir(x, y)
                ultimoX = x
                ultimoY = y
                if (modo != Modo.NINGUNO) parent?.requestDisallowInterceptTouchEvent(true)
                return modo != Modo.NINGUNO
            }
            MotionEvent.ACTION_MOVE -> {
                when (modo) {
                    Modo.MOVER -> {
                        cx += x - ultimoX
                        arriba += y - ultimoY
                    }
                    Modo.ANCHO_IZQ, Modo.ANCHO_DER -> ancho = 2 * abs(x - cx)
                    Modo.ALTO -> alto = y - arriba
                    Modo.NINGUNO -> return false
                }
                ultimoX = x
                ultimoY = y
                ajustarLimites()
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> modo = Modo.NINGUNO
        }
        return true
    }
}
