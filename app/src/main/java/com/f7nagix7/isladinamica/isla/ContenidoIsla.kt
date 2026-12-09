package com.f7nagix7.isladinamica.isla

import android.graphics.drawable.Drawable

/**
 * Lo que la isla muestra al expandirse.
 * @param iconoRedondo true para fotos (contacto) que se recortan en círculo.
 * @param controlesMusica true para dibujar anterior / pausa / siguiente a la derecha.
 */
class ContenidoIsla(
    val icono: Drawable?,
    val iconoRedondo: Boolean,
    val titulo: String,
    val texto: String,
    val alTocar: (() -> Unit)? = null,
    val controlesMusica: Boolean = false,
    val reproduciendo: Boolean = false,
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

    fun vistaPrevia(activa: Boolean) {
        controlador?.vistaPrevia = activa
    }

    /** Quita la isla real mientras el editor visual dibuja la suya. */
    fun pausar(activa: Boolean) {
        controlador?.pausada = activa
    }

    fun actualizarMusica(datos: DatosMusica?, cambioPista: Boolean, empezoAReproducir: Boolean) {
        musica = datos
        controlador?.actualizarMusica(datos, cambioPista, empezoAReproducir)
    }
}
