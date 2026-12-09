package com.f7nagix7.isladinamica

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import com.f7nagix7.isladinamica.isla.ContenidoIsla
import com.f7nagix7.isladinamica.isla.IslaHub

/**
 * Avisos cortos del sistema: cargador conectado y batería baja.
 * Son avisos normales de Android, no piden ningún permiso.
 */
class EventosSistema(private val ctx: Context) {

    private val prefs = Ajustes.prefs(ctx)

    // Cada aviso de batería baja se da una sola vez por descarga.
    private var avisoBajo = false
    private var avisoCritico = false

    private val receptor = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_POWER_CONNECTED -> {
                    avisoBajo = false
                    avisoCritico = false
                    alConectar()
                }
                Intent.ACTION_BATTERY_CHANGED -> alCambiarBateria(intent)
            }
        }
    }

    fun iniciar() {
        val filtro = IntentFilter().apply {
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_BATTERY_CHANGED)
        }
        // El aviso de batería es «pegajoso»: devuelve el estado actual al registrarse.
        val actual = if (Build.VERSION.SDK_INT >= 33) {
            ctx.registerReceiver(receptor, filtro, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            ctx.registerReceiver(receptor, filtro)
        }
        if (actual != null && !estaCargando(actual)) {
            // Si ya estaba baja al iniciar, no se avisa de golpe.
            val n = nivel(actual)
            avisoBajo = n <= UMBRAL_BAJO
            avisoCritico = n <= UMBRAL_CRITICO
        }
    }

    fun detener() {
        runCatching { ctx.unregisterReceiver(receptor) }
    }

    private fun nivel(i: Intent): Int {
        val n = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val max = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
        return if (n < 0 || max <= 0) -1 else n * 100 / max
    }

    private fun estaCargando(i: Intent): Boolean {
        val estado = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        return estado == BatteryManager.BATTERY_STATUS_CHARGING ||
            estado == BatteryManager.BATTERY_STATUS_FULL
    }

    private fun alConectar() {
        if (!Ajustes.eventoCarga(prefs)) return
        val actual = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val n = actual?.let { nivel(it) } ?: -1
        IslaHub.mostrar(
            ContenidoIsla(
                icono = ctx.getDrawable(R.drawable.ic_rayo),
                iconoRedondo = false,
                titulo = "Cargando",
                texto = if (n >= 0) "$n %" else "Cargador conectado",
            )
        )
    }

    private fun alCambiarBateria(i: Intent) {
        val n = nivel(i)
        if (n < 0) return
        if (estaCargando(i)) {
            avisoBajo = false
            avisoCritico = false
            return
        }
        if (n > UMBRAL_BAJO + 5) {
            avisoBajo = false
            avisoCritico = false
            return
        }
        if (!Ajustes.eventoBateriaBaja(prefs)) return

        val aviso = when {
            n <= UMBRAL_CRITICO && !avisoCritico -> {
                avisoCritico = true
                avisoBajo = true
                "Batería crítica"
            }
            n <= UMBRAL_BAJO && !avisoBajo -> {
                avisoBajo = true
                "Batería baja"
            }
            else -> return
        }
        IslaHub.mostrar(
            ContenidoIsla(
                icono = ctx.getDrawable(R.drawable.ic_bateria_baja),
                iconoRedondo = false,
                titulo = aviso,
                texto = "$n % restante",
            )
        )
    }

    companion object {
        private const val UMBRAL_BAJO = 15
        private const val UMBRAL_CRITICO = 5
    }
}
