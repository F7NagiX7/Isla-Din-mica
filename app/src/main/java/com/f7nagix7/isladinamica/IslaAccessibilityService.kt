package com.f7nagix7.isladinamica

import android.accessibilityservice.AccessibilityService
import android.content.ComponentName
import android.content.Context
import android.content.SharedPreferences
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import com.f7nagix7.isladinamica.isla.IslaController
import com.f7nagix7.isladinamica.isla.IslaHub

/**
 * Servicio que mantiene la isla en pantalla. Android lo mantiene vivo mientras
 * esté activado en Ajustes > Accesibilidad, sin notificación permanente.
 */
class IslaAccessibilityService : AccessibilityService(),
    SharedPreferences.OnSharedPreferenceChangeListener {

    private var controlador: IslaController? = null
    private var eventos: EventosSistema? = null
    private var llamadas: LlamadasMonitor? = null
    private lateinit var prefs: SharedPreferences

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = Ajustes.prefs(this)
        prefs.registerOnSharedPreferenceChangeListener(this)
        controlador = IslaController(this).also {
            it.aplicarAjustes()
            IslaHub.controlador = it
        }
        eventos = EventosSistema(this).also { it.iniciar() }
        llamadas = LlamadasMonitor(this).also { it.iniciar() }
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
        eventos?.detener()
        eventos = null
        llamadas?.detener()
        llamadas = null
        if (IslaHub.controlador === controlador) IslaHub.controlador = null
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
