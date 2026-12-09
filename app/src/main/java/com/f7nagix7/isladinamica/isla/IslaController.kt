package com.f7nagix7.isladinamica.isla

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.GestureDetector
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import com.f7nagix7.isladinamica.Ajustes
import com.f7nagix7.isladinamica.MainActivity
import kotlin.math.abs

/**
 * Crea, coloca, anima y quita la ventana flotante de la isla.
 * La ventana tiene exactamente el tamaño de la isla: los toques fuera de ella
 * llegan normalmente a la app que está debajo.
 *
 * Estados:
 *  - OCULTA:    no hay ventana (modo «solo con notificaciones» sin actividad, o isla apagada)
 *  - REPOSO:    píldora pequeña (modo «siempre visible»)
 *  - EXPANDIDA: mostrando un contenido (notificación, etc.)
 */
class IslaController(private val context: Context) {

    private enum class Estado { OCULTA, REPOSO, EXPANDIDA }

    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val prefs: SharedPreferences = Ajustes.prefs(context)
    private val handler = Handler(Looper.getMainLooper())
    private var vista: IslaView? = null
    private val params = crearParams()
    private var estado = Estado.OCULTA
    private var animador: ValueAnimator? = null

    private val colapsarTarea = Runnable { colapsar() }
    private var contenidoActual: ContenidoIsla? = null

    /**
     * Gestos sobre la isla:
     *  - tocar (expandida): abre el contenido y cierra la isla
     *  - deslizar hacia arriba (expandida): cierra la isla
     *  - mantener presionada (en reposo): abre la app Isla Dinámica
     */
    private val detector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent?): Boolean = true

        override fun onSingleTapUp(e: MotionEvent?): Boolean {
            if (estado == Estado.EXPANDIDA) {
                contenidoActual?.alTocar?.invoke()
                colapsar()
            }
            return true
        }

        override fun onLongPress(e: MotionEvent?) {
            if (estado == Estado.REPOSO) abrirApp()
        }

        override fun onFling(e1: MotionEvent?, e2: MotionEvent?, vx: Float, vy: Float): Boolean {
            if (estado == Estado.EXPANDIDA && vy < -400f && abs(vy) > abs(vx)) {
                colapsar()
                return true
            }
            return false
        }
    })

    private fun abrirApp() {
        vista?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
        runCatching {
            context.startActivity(
                Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    private fun dp(v: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), context.resources.displayMetrics
    ).toInt()

    private fun crearParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        title = "IslaDinamica"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Permite dibujar en la zona de la cámara frontal / barra de estado.
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    // ---- Tamaños ----

    private fun anchoReposo() = dp(Ajustes.anchoDp(prefs))
    private fun altoReposo() = dp(Ajustes.altoDp(prefs))

    private fun anchoExpandida(): Int {
        val pantalla = context.resources.displayMetrics.widthPixels
        return minOf(pantalla - dp(20), dp(380))
    }

    private fun altoExpandida() = dp(68)

    /**
     * Posición horizontal para un ancho dado. Al expandirse, la isla crece
     * desde su posición pero nunca se sale de la pantalla.
     */
    private fun xPara(ancho: Int): Int {
        val pantalla = context.resources.displayMetrics.widthPixels
        val borde = dp(10)
        val lateral = dp(16)
        val x = when (Ajustes.posicion(prefs)) {
            Ajustes.POS_IZQUIERDA -> lateral
            Ajustes.POS_DERECHA -> pantalla - ancho - lateral
            Ajustes.POS_MANUAL -> {
                val pantallaDp = (pantalla / context.resources.displayMetrics.density).toInt()
                dp(Ajustes.centroXDp(prefs, pantallaDp)) - ancho / 2
            }
            else -> (pantalla - ancho) / 2
        }
        val maxX = (pantalla - ancho - borde).coerceAtLeast(borde)
        return x.coerceIn(minOf(borde, maxX), maxX)
    }

    /** Aplica color, transparencia y esquinas a la vista. */
    private fun aplicarApariencia(v: IslaView) {
        v.colorFondo = Ajustes.colorConOpacidad(prefs)
        v.redondez = Ajustes.redondez(prefs)
    }

    /**
     * true mientras la pantalla «Personalizar» está abierta: la isla se queda visible
     * en reposo aunque el modo sea «solo con notificaciones», para ver los cambios en vivo.
     */
    var vistaPrevia: Boolean = false
        set(v) {
            if (field == v) return
            field = v
            aplicarAjustes()
        }

    /** true mientras el editor visual está abierto: la isla real se quita para no duplicarla. */
    var pausada: Boolean = false
        set(v) {
            if (field == v) return
            field = v
            aplicarAjustes()
        }

    private fun visibleEnReposo() = Ajustes.siempreVisible(prefs) || vistaPrevia

    // ---- API pública ----

    /** Lee los ajustes guardados y aplica el estado correcto. */
    fun aplicarAjustes() {
        params.y = dp(Ajustes.margenSupDp(prefs))
        vista?.let { aplicarApariencia(it) }
        if (!Ajustes.islaActiva(prefs) || pausada) {
            cancelarTodo()
            quitarVentana()
            return
        }
        // Si está mostrando algo, los cambios se aplican al colapsar.
        if (estado == Estado.EXPANDIDA) return

        if (visibleEnReposo()) {
            ponerEnReposoDirecto()
        } else {
            cancelarTodo()
            quitarVentana()
        }
    }

    /** Expande la isla mostrando un contenido durante unos segundos. */
    fun mostrarContenido(c: ContenidoIsla) {
        if (!Ajustes.islaActiva(prefs) || pausada) return
        handler.removeCallbacks(colapsarTarea)

        val v = vista ?: agregarVentana(anchoReposo(), altoReposo(), alfaInicial = 0f)
        v.contenido = c
        contenidoActual = c
        estado = Estado.EXPANDIDA
        animarA(
            anchoExpandida(), altoExpandida(), contenidoFinal = 1f, alfaFinal = 1f,
            duracion = Ajustes.duracion(prefs, 420), rebote = Ajustes.rebote(prefs)
        )
        handler.postDelayed(colapsarTarea, Ajustes.duracionNotifMs(prefs))
    }

    /** Vuelve a la píldora pequeña (o desaparece en modo «solo con notificaciones»). */
    fun colapsar() {
        handler.removeCallbacks(colapsarTarea)
        val v = vista ?: return

        val ocultarAlFinal = !Ajustes.islaActiva(prefs) || !visibleEnReposo()
        animarA(
            anchoReposo(), altoReposo(), contenidoFinal = 0f,
            alfaFinal = if (ocultarAlFinal) 0f else 1f,
            duracion = Ajustes.duracion(prefs, 320), rebote = false
        ) {
            vista?.contenido = null
            contenidoActual = null
            if (ocultarAlFinal) {
                quitarVentana()
            } else {
                estado = Estado.REPOSO
            }
        }
    }

    fun ocultar() {
        cancelarTodo()
        quitarVentana()
    }

    // ---- Ventana ----

    private fun agregarVentana(ancho: Int, alto: Int, alfaInicial: Float): IslaView {
        params.width = ancho
        params.height = alto
        params.x = xPara(ancho)
        val nueva = IslaView(context)
        aplicarApariencia(nueva)
        nueva.setOnTouchListener { _, ev -> detector.onTouchEvent(ev) }
        nueva.alpha = alfaInicial
        vista = nueva
        wm.addView(nueva, params)
        return nueva
    }

    private fun quitarVentana() {
        vista?.let { runCatching { wm.removeView(it) } }
        vista = null
        estado = Estado.OCULTA
    }

    private fun ponerEnReposoDirecto() {
        cancelarTodo()
        val v = vista
        if (v == null) {
            agregarVentana(anchoReposo(), altoReposo(), alfaInicial = 1f)
        } else {
            params.width = anchoReposo()
            params.height = altoReposo()
            params.x = xPara(params.width)
            v.alpha = 1f
            v.contenido = null
            v.progresoContenido = 0f
            wm.updateViewLayout(v, params)
        }
        estado = Estado.REPOSO
    }

    private fun cancelarTodo() {
        handler.removeCallbacks(colapsarTarea)
        animador?.cancel()
        animador = null
    }

    // ---- Animación ----

    private fun animarA(
        anchoFinal: Int, altoFinal: Int, contenidoFinal: Float, alfaFinal: Float,
        duracion: Long, rebote: Boolean, alTerminar: (() -> Unit)? = null,
    ) {
        val v = vista ?: return
        animador?.cancel()

        val w0 = params.width
        val h0 = params.height
        val c0 = v.progresoContenido
        val a0 = v.alpha

        animador = ValueAnimator.ofFloat(0f, 1f).apply {
            this.duration = duracion
            interpolator = if (rebote) OvershootInterpolator(0.9f) else DecelerateInterpolator(2f)
            addUpdateListener {
                val t = it.animatedValue as Float
                val tl = t.coerceIn(0f, 1f)
                params.width = (w0 + (anchoFinal - w0) * t).toInt().coerceAtLeast(1)
                params.height = (h0 + (altoFinal - h0) * t).toInt().coerceAtLeast(1)
                params.x = xPara(params.width)
                v.progresoContenido = c0 + (contenidoFinal - c0) * tl
                v.alpha = a0 + (alfaFinal - a0) * tl
                if (vista === v) runCatching { wm.updateViewLayout(v, params) }
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelada = false
                override fun onAnimationCancel(animation: Animator) { cancelada = true }
                override fun onAnimationEnd(animation: Animator) {
                    if (!cancelada) alTerminar?.invoke()
                }
            })
            start()
        }
    }
}
