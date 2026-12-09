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
 *  - COMPACTA:  música sonando: portada a la izquierda y onda a la derecha
 *  - EXPANDIDA: mostrando un contenido (notificación, música con controles)
 */
class IslaController(private val context: Context) {

    private enum class Estado { OCULTA, REPOSO, COMPACTA, EXPANDIDA }

    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val prefs: SharedPreferences = Ajustes.prefs(context)
    private val handler = Handler(Looper.getMainLooper())
    private var vista: IslaView? = null
    private val params = crearParams()
    private var estado = Estado.OCULTA
    private var animador: ValueAnimator? = null

    private val colapsarTarea = Runnable { colapsar() }
    private var contenidoActual: ContenidoIsla? = null

    /** Música actual (la última que informó el monitor). */
    private var musica: DatosMusica? = IslaHub.musica
    private var mostrandoMusica = false

    /**
     * Gestos sobre la isla:
     *  - tocar la isla compacta: expande la música
     *  - tocar la isla expandida: botones de música, o abre el contenido y cierra
     *  - deslizar hacia arriba (expandida): cierra
     *  - deslizar a los lados (música): canción siguiente / anterior
     *  - mantener presionada: abre el reproductor (música) o la app Isla Dinámica (reposo)
     *  - tocar fuera de la isla expandida: cierra
     */
    private val detector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean = true

        override fun onSingleTapUp(e: MotionEvent): Boolean {
            when {
                estado == Estado.EXPANDIDA && mostrandoMusica -> tocarMusica(e.x)
                estado == Estado.EXPANDIDA -> {
                    contenidoActual?.alTocar?.invoke()
                    colapsar()
                }
                estado == Estado.COMPACTA -> mostrarMusica()
            }
            return true
        }

        override fun onLongPress(e: MotionEvent) {
            when (estado) {
                Estado.REPOSO -> abrirApp()
                Estado.COMPACTA -> musica?.abrir?.invoke()
                else -> {}
            }
        }

        override fun onFling(e1: MotionEvent?, e2: MotionEvent, vx: Float, vy: Float): Boolean {
            if (estado == Estado.EXPANDIDA && vy < -400f && abs(vy) > abs(vx)) {
                colapsar()
                return true
            }
            val conMusica = estado == Estado.COMPACTA || (estado == Estado.EXPANDIDA && mostrandoMusica)
            if (conMusica && abs(vx) > 900f && abs(vx) > abs(vy)) {
                val d = musica ?: return false
                vista?.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                if (vx < 0) d.siguiente() else d.anterior()
                if (estado == Estado.EXPANDIDA) reiniciarTemporizador()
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
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH or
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

    private fun anchoCompacta(): Int {
        val pantalla = context.resources.displayMetrics.widthPixels
        return minOf(anchoReposo() + dp(90), pantalla - dp(20))
    }

    private fun anchoBase(base: Estado) = if (base == Estado.COMPACTA) anchoCompacta() else anchoReposo()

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

    private fun hayMusicaSonando() = Ajustes.musicaActiva(prefs) && musica?.reproduciendo == true

    /** Estado en el que la isla descansa cuando no está mostrando nada. */
    private fun baseDeseada(): Estado = when {
        !Ajustes.islaActiva(prefs) || pausada -> Estado.OCULTA
        visibleEnReposo() -> if (hayMusicaSonando()) Estado.COMPACTA else Estado.REPOSO
        else -> Estado.OCULTA
    }

    // ---- API pública ----

    /** Lee los ajustes guardados y aplica el estado correcto (sin animar). */
    fun aplicarAjustes() {
        params.y = dp(Ajustes.margenSupDp(prefs))
        vista?.let { aplicarApariencia(it) }
        val base = baseDeseada()
        if (base == Estado.OCULTA) {
            cancelarTodo()
            quitarVentana()
            return
        }
        // Si está mostrando algo, los cambios se aplican al colapsar.
        if (estado == Estado.EXPANDIDA) return
        ponerBaseDirecto(base)
    }

    /** Expande la isla mostrando un contenido durante unos segundos. */
    fun mostrarContenido(c: ContenidoIsla, esMusica: Boolean = false) {
        if (!Ajustes.islaActiva(prefs) || pausada) return
        handler.removeCallbacks(colapsarTarea)

        val v = vista ?: agregarVentana(anchoReposo(), altoReposo(), alfaInicial = 0f, compacta = false)
        mostrandoMusica = esMusica
        v.contenido = c
        contenidoActual = c
        estado = Estado.EXPANDIDA
        animarA(
            anchoExpandida(), altoExpandida(), contenidoFinal = 1f, alfaFinal = 1f,
            duracion = Ajustes.duracion(prefs, 420), rebote = Ajustes.rebote(prefs)
        )
        handler.postDelayed(colapsarTarea, tiempoExpandida())
    }

    /** Vuelve a la base (reposo, compacta) o desaparece en modo «solo con notificaciones». */
    fun colapsar() {
        handler.removeCallbacks(colapsarTarea)
        val v = vista ?: return
        mostrandoMusica = false

        val base = baseDeseada()
        val ocultarAlFinal = base == Estado.OCULTA
        if (!ocultarAlFinal) actualizarCompacto(v, base == Estado.COMPACTA)
        animarA(
            if (ocultarAlFinal) anchoReposo() else anchoBase(base), altoReposo(),
            contenidoFinal = 0f,
            alfaFinal = if (ocultarAlFinal) 0f else 1f,
            duracion = Ajustes.duracion(prefs, 320), rebote = false
        ) {
            vista?.contenido = null
            contenidoActual = null
            if (ocultarAlFinal) {
                quitarVentana()
            } else {
                estado = base
            }
        }
    }

    fun ocultar() {
        cancelarTodo()
        quitarVentana()
    }

    // ---- Música ----

    /**
     * Llega desde el monitor de música cada vez que algo cambia.
     * @param cambioPista cambió la canción
     * @param empezoAReproducir pasó de pausa a sonando
     */
    fun actualizarMusica(datos: DatosMusica?, cambioPista: Boolean, empezoAReproducir: Boolean) {
        musica = datos
        if (!Ajustes.islaActiva(prefs) || pausada || !Ajustes.musicaActiva(prefs)) return

        if (estado == Estado.EXPANDIDA) {
            // Si estaba mostrando la música, se actualiza en el lugar; si era una notificación,
            // la música se refleja al colapsar.
            if (mostrandoMusica) {
                if (datos == null) {
                    colapsar()
                } else {
                    val c = contenidoMusica(datos)
                    contenidoActual = c
                    vista?.contenido = c
                    if (cambioPista) reiniciarTemporizador()
                }
            }
            return
        }

        val soloConActividad = !visibleEnReposo()
        val expandir = datos != null && datos.reproduciendo &&
            (cambioPista || (empezoAReproducir && soloConActividad))
        if (expandir) mostrarMusica() else irABase()
    }

    private fun contenidoMusica(d: DatosMusica) = ContenidoIsla(
        icono = d.portada,
        iconoRedondo = false,
        titulo = d.titulo,
        texto = d.artista,
        alTocar = { d.abrir() },
        controlesMusica = true,
        reproduciendo = d.reproduciendo,
    )

    private fun mostrarMusica() {
        val d = musica ?: return
        mostrarContenido(contenidoMusica(d), esMusica = true)
    }

    /** Toque dentro de la isla con música expandida: un botón, o abrir el reproductor. */
    private fun tocarMusica(x: Float) {
        val d = musica ?: return
        when (vista?.botonEn(x) ?: -1) {
            0 -> { d.anterior(); reiniciarTemporizador() }
            1 -> { d.pausaPlay(); reiniciarTemporizador() }
            2 -> { d.siguiente(); reiniciarTemporizador() }
            else -> {
                d.abrir()
                colapsar()
            }
        }
    }

    /** Pasa con animación a la base actual (reposo, compacta u oculta). */
    private fun irABase() {
        val base = baseDeseada()
        val v = vista
        if (base == Estado.OCULTA) {
            if (v != null) {
                animarA(
                    params.width, params.height, contenidoFinal = 0f, alfaFinal = 0f,
                    duracion = Ajustes.duracion(prefs, 320), rebote = false
                ) { quitarVentana() }
            }
            return
        }
        if (v == null) {
            ponerBaseDirecto(base)
            return
        }
        actualizarCompacto(v, base == Estado.COMPACTA)
        estado = base
        animarA(
            anchoBase(base), altoReposo(), contenidoFinal = 0f, alfaFinal = 1f,
            duracion = Ajustes.duracion(prefs, 320), rebote = false
        )
    }

    private fun tiempoExpandida(): Long =
        if (mostrandoMusica) maxOf(Ajustes.duracionNotifMs(prefs), 6000L)
        else Ajustes.duracionNotifMs(prefs)

    private fun reiniciarTemporizador() {
        handler.removeCallbacks(colapsarTarea)
        handler.postDelayed(colapsarTarea, tiempoExpandida())
    }

    private fun actualizarCompacto(v: IslaView, compacta: Boolean) {
        v.compacto = compacta
        v.portadaCompacta = if (compacta) musica?.portada else null
        v.onda = compacta && musica?.reproduciendo == true
    }

    // ---- Ventana ----

    private fun agregarVentana(ancho: Int, alto: Int, alfaInicial: Float, compacta: Boolean): IslaView {
        params.width = ancho
        params.height = alto
        params.x = xPara(ancho)
        val nueva = IslaView(context)
        aplicarApariencia(nueva)
        actualizarCompacto(nueva, compacta)
        nueva.setOnTouchListener { _, ev ->
            if (ev.actionMasked == MotionEvent.ACTION_OUTSIDE) {
                if (estado == Estado.EXPANDIDA) colapsar()
                true
            } else {
                detector.onTouchEvent(ev)
            }
        }
        nueva.alpha = alfaInicial
        vista = nueva
        wm.addView(nueva, params)
        return nueva
    }

    private fun quitarVentana() {
        vista?.let { runCatching { wm.removeView(it) } }
        vista = null
        estado = Estado.OCULTA
        mostrandoMusica = false
    }

    private fun ponerBaseDirecto(base: Estado) {
        cancelarTodo()
        val ancho = anchoBase(base)
        val v = vista
        if (v == null) {
            agregarVentana(ancho, altoReposo(), alfaInicial = 1f, compacta = base == Estado.COMPACTA)
        } else {
            params.width = ancho
            params.height = altoReposo()
            params.x = xPara(ancho)
            v.alpha = 1f
            v.contenido = null
            v.progresoContenido = 0f
            actualizarCompacto(v, base == Estado.COMPACTA)
            wm.updateViewLayout(v, params)
        }
        estado = base
    }

    private fun cancelarTodo() {
        handler.removeCallbacks(colapsarTarea)
        animador?.cancel()
        animador = null
        mostrandoMusica = false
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
