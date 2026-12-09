package com.f7nagix7.isladinamica

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import com.f7nagix7.isladinamica.isla.IslaController

/**
 * Servicio que mantiene la isla en pantalla. Android lo mantiene vivo mientras
 * esté activado en Ajustes > Accesibilidad, sin notificación permanente.
 */
class IslaAccessibilityService : AccessibilityService(),
    SharedPreferences.OnSharedPreferenceChangeListener {

    private var controlador: IslaController? = null
    private lateinit var prefs: SharedPreferences

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = Ajustes.prefs(this)
        prefs.registerOnSharedPreferenceChangeListener(this)
        controlador = IslaController(this).also { it.aplicarAjustes() }
    }

    // Cualquier cambio en los ajustes se refleja al instante en la isla.
    override fun onSharedPreferenceChanged(p: SharedPreferences?, clave: String?) {
        controlador?.aplicarAjustes()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Fase 1: no se usa. Más adelante servirá para ocultar la isla en pantalla completa.
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        if (::prefs.isInitialized) prefs.unregisterOnSharedPreferenceChangeListener(this)
        controlador?.ocultar()
        controlador = null
        super.onDestroy()
    }

    companion object {
        /** ¿Está el servicio activado en los ajustes de accesibilidad del sistema? */
        fun estaActivado(ctx: Context): Boolean {
            val nombre = ComponentName(ctx, IslaAccessibilityService::class.java)
            val activos = Settings.Secure.getString(
                ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ) ?: return false
            return activos.split(':').any {
                ComponentName.unflattenFromString(it) == nombre
            }
        }
    }
}
