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

    fun mostrar(contenido: ContenidoIsla) {
        controlador?.mostrarContenido(contenido)
    }
}
