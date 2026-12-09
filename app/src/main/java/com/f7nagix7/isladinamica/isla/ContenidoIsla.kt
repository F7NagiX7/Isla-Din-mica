package com.f7nagix7.isladinamica.isla

import android.graphics.drawable.Drawable

/**
 * Lo que la isla muestra al expandirse.
 * @param iconoRedondo true para fotos (contacto, portada) que se recortan en círculo.
 */
class ContenidoIsla(
    val icono: Drawable?,
    val iconoRedondo: Boolean,
    val titulo: String,
    val texto: String,
    val alTocar: (() -> Unit)? = null,
)

/**
 * Punto de encuentro entre los servicios: el de notificaciones (y luego música,
 * llamadas, etc.) envía contenido aquí, y el controlador de la isla lo muestra.
 * Todo ocurre en el hilo principal.
 */
object IslaHub {
    var controlador: IslaController? = null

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
}
