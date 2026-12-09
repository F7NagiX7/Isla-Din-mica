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
}
