package com.f7nagix7.isladinamica.isla

import android.graphics.drawable.Drawable

/** Qué botones dibuja la isla expandida a la derecha. */
const val CONTROLES_NINGUNO = 0
const val CONTROLES_MUSICA = 1   // anterior, pausa/play, siguiente
const val CONTROLES_RELOJ = 2    // pausa/reanudar, detener
const val CONTROLES_LLAMADA = 3  // sonando: colgar (1) y contestar (2); en curso: colgar (2)

/**
 * Lo que la isla muestra al expandirse.
 * @param iconoRedondo true para fotos (contacto) que se recortan en círculo.
 * @param controles uno de CONTROLES_*: los botones que se dibujan a la derecha.
 */
class ContenidoIsla(
    val icono: Drawable?,
    val iconoRedondo: Boolean,
    val titulo: String,
    val texto: String,
    val alTocar: (() -> Unit)? = null,
    val controles: Int = CONTROLES_NINGUNO,
    /** Para música y reloj: true = el botón del centro muestra «pausa». */
    val reproduciendo: Boolean = false,
    /** true = no se cierra sola (llamadas). */
    val persistente: Boolean = false,
    /** Identifica el tipo de contenido para actualizarlo en su lugar. */
    val etiqueta: String? = null,
    /** Si existe, un toque sobre la isla llama aquí con el botón tocado (-1 = ninguno). */
    val alBoton: ((Int) -> Unit)? = null,
    /** Notificaciones: nombre de la app, su icono y la hora, para la fila superior. */
    val app: String? = null,
    val appIcono: Drawable? = null,
    val hora: String? = null,
    /** Música: datos para dibujar la barra de progreso. */
    val musica: DatosMusica? = null,
)

/** Estado actual de la música y las acciones para controlarla. */
class DatosMusica(
    val titulo: String,
    val artista: String,
    val portada: Drawable?,
    val reproduciendo: Boolean,
    val anterior: () -> Unit,
    val pausaPlay: () -> Unit,
    val siguiente: () -> Unit,
    val abrir: () -> Unit,
    val posicionMs: Long = 0L,
    val duracionMs: Long = 0L,
    val velocidad: Float = 1f,
    /** SystemClock.elapsedRealtime() del momento en que se leyó la posición. */
    val marca: Long = 0L,
)

/**
 * Punto de encuentro entre los servicios: el de notificaciones (y la música,
 * llamadas, etc.) envía contenido aquí, y el controlador de la isla lo muestra.
 * Todo ocurre en el hilo principal.
 */
object IslaHub {
    var controlador: IslaController? = null

    /** Última música conocida; el controlador la lee al conectarse. */
    var musica: DatosMusica? = null
        private set

    /** ¿Está la isla conectada (servicio de accesibilidad funcionando)? */
    val conectada: Boolean get() = controlador != null

    fun mostrar(contenido: ContenidoIsla) {
        controlador?.mostrarContenido(contenido)
    }

    /** Llamada: actualiza en su lugar, o la muestra si [crear]. */
    fun llamada(c: ContenidoIsla, crear: Boolean) {
        controlador?.actualizarLlamada(c, crear)
    }

    fun finLlamada() {
        controlador?.finLlamada()
    }

    fun vistaPrevia(activa: Boolean) {
        controlador?.vistaPrevia = activa
    }

    /** Quita la isla real mientras el editor visual dibuja la suya. */
    fun pausar(activa: Boolean) {
        controlador?.pausada = activa
    }

    /** El temporizador o cronómetro cambió (inició, pausó, se detuvo) o terminó. */
    fun relojCambio(termino: Boolean) {
        controlador?.relojCambio(termino)
    }

    fun actualizarMusica(datos: DatosMusica?, cambioPista: Boolean, empezoAReproducir: Boolean) {
        musica = datos
        controlador?.actualizarMusica(datos, cambioPista, empezoAReproducir)
    }
}
