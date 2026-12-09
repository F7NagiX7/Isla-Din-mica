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

    fun prefs(ctx: Context): SharedPreferences =
        ctx.applicationContext.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)

    fun islaActiva(p: SharedPreferences) = p.getBoolean(ISLA_ACTIVA, true)
    fun anchoDp(p: SharedPreferences) = p.getInt(ANCHO_DP, DEF_ANCHO_DP)
    fun altoDp(p: SharedPreferences) = p.getInt(ALTO_DP, DEF_ALTO_DP)
    fun margenSupDp(p: SharedPreferences) = p.getInt(MARGEN_SUP_DP, DEF_MARGEN_SUP_DP)
}
