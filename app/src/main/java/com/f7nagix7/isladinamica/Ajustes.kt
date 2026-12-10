package com.f7nagix7.isladinamica

import android.content.Context
import android.content.SharedPreferences

/**
 * Todas las configuraciones se guardan aquí (SharedPreferences).
 * Cada fase agrega sus claves, siempre con un valor por defecto.
 */
object Ajustes {
    private const val ARCHIVO = "ajustes_isla"

    // Fase 1
    const val ISLA_ACTIVA = "isla_activa"
    const val ANCHO_DP = "ancho_dp"
    const val ALTO_DP = "alto_dp"
    const val MARGEN_SUP_DP = "margen_sup_dp"

    const val DEF_ANCHO_DP = 120
    const val DEF_ALTO_DP = 34
    const val DEF_MARGEN_SUP_DP = 8

    // Fase 2
    const val MODO = "modo"
    const val MODO_SIEMPRE = "siempre"
    const val MODO_ACTIVIDAD = "actividad"
    const val NOTIF_ACTIVAS = "notif_activas"
    const val DURACION_NOTIF_S = "duracion_notif_s"
    const val DEF_DURACION_NOTIF_S = 4

    /** Apps que mandan notificaciones con ventana emergente (causan el aviso doble). */
    const val APPS_EMERGENTES = "apps_emergentes"

    // Fase 3: personalización
    const val POSICION = "posicion"
    const val POS_IZQUIERDA = "izquierda"
    const val POS_CENTRO = "centro"
    const val POS_DERECHA = "derecha"
    const val ESQUINAS_PCT = "esquinas_pct"
    const val COLOR = "color"
    const val OPACIDAD_PCT = "opacidad_pct"

    const val DEF_ESQUINAS_PCT = 100
    const val DEF_COLOR = 0xFF000000.toInt()
    const val DEF_OPACIDAD_PCT = 100

    /** Colores disponibles: solo negro, grises y blanco. */
    val COLORES = intArrayOf(
        0xFF000000.toInt(), 0xFF1C1C1E.toInt(), 0xFF3A3A3C.toInt(),
        0xFF8E8E93.toInt(), 0xFFF2F2F2.toInt(),
    )
    val NOMBRES_COLORES = arrayOf("Negro", "Grafito", "Gris oscuro", "Gris", "Blanco")

    // Límites de los deslizadores
    const val ANCHO_MIN = 60; const val ANCHO_MAX = 300
    const val ALTO_MIN = 20; const val ALTO_MAX = 60
    const val MARGEN_MIN = 0; const val MARGEN_MAX = 200
    const val OPACIDAD_MIN = 30
    const val DURACION_MIN = 2; const val DURACION_MAX = 10

    // Fase 4: posición manual y animaciones
    const val POS_MANUAL = "manual"
    const val CENTRO_X_DP = "centro_x_dp"
    const val ANIM_VELOCIDAD_PCT = "anim_velocidad_pct"
    const val ANIM_REBOTE = "anim_rebote"
    const val DEF_ANIM_VELOCIDAD_PCT = 100
    const val VEL_MIN = 50; const val VEL_MAX = 200

    // Fase 5: música
    const val MUSICA_ACTIVA = "musica_activa"

    // Fase 6: eventos y reloj
    const val EVENTO_CARGA = "evento_carga"
    const val EVENTO_BATERIA_BAJA = "evento_bateria_baja"
    const val RELOJ_ACTIVO = "reloj_activo"

    // Fase 7: isla sobre la cámara
    const val CAMARA_ACTIVA = "camara_activa"
    const val CAMARA_SEP_DP = "camara_sep_dp"
    const val CAMARA_DX_DP = "camara_dx_dp"
    const val CAMARA_DY_DP = "camara_dy_dp"
    const val DEF_CAMARA_SEP_DP = 34
    const val SEP_MIN = 16; const val SEP_MAX = 100
    const val AJUSTE_MIN = -60; const val AJUSTE_MAX = 60

    // Fase 10: reglas por app y descargas
    const val APPS_SILENCIADAS = "apps_silenciadas"
    const val DESCARGAS_ACTIVAS = "descargas_activas"

    // Fases 8 y 9: llamadas y eventos del sistema
    const val LLAMADAS_ACTIVAS = "llamadas_activas"

    class EventoSis(val clave: String, val titulo: String, val desc: String, val porDefecto: Boolean)

    val EVENTOS_SIS = listOf(
        EventoSis("ev_auriculares", "Auriculares y Bluetooth", "Al conectar o desconectar", true),
        EventoSis("ev_sonido", "Modo de sonido", "Sonido, vibración o silencio", true),
        EventoSis("ev_avion", "Modo avión", "Al activarlo o desactivarlo", true),
        EventoSis("ev_wifi", "Wi-Fi", "Al encenderlo o apagarlo", false),
        EventoSis("ev_usb", "USB", "Al conectar o desconectar un cable USB", false),
        EventoSis("ev_ahorro", "Ahorro de batería", "Al activarlo o desactivarlo", true),
        EventoSis("ev_nomolestar", "No molestar", "Al activarlo o desactivarlo", true),
        EventoSis("ev_alarma", "Próxima alarma", "Cuando cambia la alarma programada", true),
        EventoSis("ev_linterna", "Linterna", "Aviso con toque para apagar", true),
    )

    /** Claves que «Restablecer» devuelve a su valor por defecto. */
    val CLAVES_APARIENCIA = arrayOf(
        ANCHO_DP, ALTO_DP, MARGEN_SUP_DP, POSICION, ESQUINAS_PCT, COLOR, OPACIDAD_PCT, DURACION_NOTIF_S,
        CENTRO_X_DP, ANIM_VELOCIDAD_PCT, ANIM_REBOTE, CAMARA_ACTIVA, CAMARA_SEP_DP, CAMARA_DX_DP, CAMARA_DY_DP,
    )

    fun prefs(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    fun islaActiva(p: SharedPreferences) = p.getBoolean(ISLA_ACTIVA, true)
    fun anchoDp(p: SharedPreferences) = p.getInt(ANCHO_DP, DEF_ANCHO_DP)
    fun altoDp(p: SharedPreferences) = p.getInt(ALTO_DP, DEF_ALTO_DP)
    fun margenSupDp(p: SharedPreferences) = p.getInt(MARGEN_SUP_DP, DEF_MARGEN_SUP_DP)

    /** true = siempre en pantalla; false = solo aparece cuando hay actividad. */
    fun siempreVisible(p: SharedPreferences) = p.getString(MODO, MODO_SIEMPRE) == MODO_SIEMPRE
    fun notifActivas(p: SharedPreferences) = p.getBoolean(NOTIF_ACTIVAS, true)
    fun duracionNotifMs(p: SharedPreferences) =
        p.getInt(DURACION_NOTIF_S, DEF_DURACION_NOTIF_S) * 1000L

    fun appsEmergentes(p: SharedPreferences): Set<String> =
        p.getStringSet(APPS_EMERGENTES, emptySet()) ?: emptySet()

    fun posicion(p: SharedPreferences) = p.getString(POSICION, POS_CENTRO) ?: POS_CENTRO
    fun redondez(p: SharedPreferences) = p.getInt(ESQUINAS_PCT, DEF_ESQUINAS_PCT) / 100f
    fun color(p: SharedPreferences) = p.getInt(COLOR, DEF_COLOR)
    fun opacidadPct(p: SharedPreferences) = p.getInt(OPACIDAD_PCT, DEF_OPACIDAD_PCT)

    /** Color de fondo con la transparencia ya aplicada. */
    fun colorConOpacidad(p: SharedPreferences): Int {
        val alfa = (opacidadPct(p).coerceIn(OPACIDAD_MIN, 100) * 255 / 100)
        return (color(p) and 0x00FFFFFF) or (alfa shl 24)
    }

    /** Centro horizontal de la isla en modo manual (dp). Por defecto, el centro de la pantalla. */
    fun centroXDp(p: SharedPreferences, pantallaDp: Int) = p.getInt(CENTRO_X_DP, pantallaDp / 2)
    fun velocidadPct(p: SharedPreferences) =
        p.getInt(ANIM_VELOCIDAD_PCT, DEF_ANIM_VELOCIDAD_PCT).coerceIn(VEL_MIN, VEL_MAX)
    fun rebote(p: SharedPreferences) = p.getBoolean(ANIM_REBOTE, true)

    /** Duración ajustada a la velocidad elegida (200 % = el doble de rápido). */
    fun duracion(p: SharedPreferences, baseMs: Long): Long = baseMs * 100 / velocidadPct(p)

    fun musicaActiva(p: SharedPreferences) = p.getBoolean(MUSICA_ACTIVA, true)
    fun eventoCarga(p: SharedPreferences) = p.getBoolean(EVENTO_CARGA, true)
    fun eventoBateriaBaja(p: SharedPreferences) = p.getBoolean(EVENTO_BATERIA_BAJA, true)
    fun relojActivo(p: SharedPreferences) = p.getBoolean(RELOJ_ACTIVO, true)

    fun camaraActiva(p: SharedPreferences) = p.getBoolean(CAMARA_ACTIVA, false)
    fun camaraSepDp(p: SharedPreferences) = p.getInt(CAMARA_SEP_DP, DEF_CAMARA_SEP_DP)
    fun camaraDxDp(p: SharedPreferences) = p.getInt(CAMARA_DX_DP, 0)
    fun camaraDyDp(p: SharedPreferences) = p.getInt(CAMARA_DY_DP, 0)

    fun llamadasActivas(p: SharedPreferences) = p.getBoolean(LLAMADAS_ACTIVAS, true)
    fun eventoSis(p: SharedPreferences, clave: String) =
        p.getBoolean(clave, EVENTOS_SIS.firstOrNull { it.clave == clave }?.porDefecto ?: true)
    fun silenciadas(p: SharedPreferences): Set<String> =
        p.getStringSet(APPS_SILENCIADAS, emptySet()) ?: emptySet()
    fun descargasActivas(p: SharedPreferences) = p.getBoolean(DESCARGAS_ACTIVAS, true)
}
