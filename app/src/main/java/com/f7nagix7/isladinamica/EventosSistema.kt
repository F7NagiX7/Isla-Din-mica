package com.f7nagix7.isladinamica

import android.app.AlarmManager
import android.app.NotificationManager
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import com.f7nagix7.isladinamica.isla.COLOR_NARANJA
import com.f7nagix7.isladinamica.isla.COLOR_ROJO
import com.f7nagix7.isladinamica.isla.COLOR_VERDE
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

    // ---- Eventos del sistema (Fase 9) ----

    private val handler = Handler(Looper.getMainLooper())
    private var linterna = false
    private var camaraId: String? = null

    private val torch = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (enabled == linterna) return
            linterna = enabled
            camaraId = cameraId
            if (!enabled || !Ajustes.eventoSis(prefs, "ev_linterna")) return
            IslaHub.mostrar(
                ContenidoIsla(
                    icono = ctx.getDrawable(R.drawable.ic_linterna)?.mutate(), iconoRedondo = false,
                    titulo = "Linterna", texto = "", capsula = true, acento = COLOR_NARANJA, duracionMs = 3000L,
                    alTocar = {
                        runCatching {
                            ctx.getSystemService(CameraManager::class.java).setTorchMode(cameraId, false)
                        }
                    },
                )
            )
        }
    }

    /** Cápsula de aviso: icono y texto del mismo color, como la isla del iPhone. */
    private fun capsula(clave: String, icono: Int, texto: String, color: Int) {
        if (!Ajustes.eventoSis(prefs, clave)) return
        IslaHub.mostrar(
            ContenidoIsla(
                icono = ctx.getDrawable(icono)?.mutate(), iconoRedondo = false,
                titulo = texto, texto = "", capsula = true, acento = color, duracionMs = 3000L,
            )
        )
    }

    private val receptorSistema = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            // Algunos avisos son «pegajosos» y llegan al registrarse: no se muestran.
            if (isInitialStickyBroadcast) return
            when (i.action) {
                Intent.ACTION_HEADSET_PLUG -> {
                    val on = i.getIntExtra("state", 0) == 1
                    capsula("ev_auriculares", R.drawable.ic_auriculares, if (on) "Conectados" else "Desconectados", if (on) COLOR_VERDE else COLOR_GRIS)
                }
                BluetoothDevice.ACTION_ACL_CONNECTED, BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    val on = i.action == BluetoothDevice.ACTION_ACL_CONNECTED
                    @Suppress("DEPRECATION")
                    val d = i.getParcelableExtra<BluetoothDevice>(BluetoothDevice.EXTRA_DEVICE)
                    val nombre = try { d?.name } catch (e: SecurityException) { null }
                    capsula("ev_auriculares", R.drawable.ic_auriculares, (nombre ?: "Bluetooth"), if (on) COLOR_VERDE else COLOR_GRIS)
                }
                AudioManager.RINGER_MODE_CHANGED_ACTION -> {
                    val t = when (i.getIntExtra(AudioManager.EXTRA_RINGER_MODE, 2)) {
                        AudioManager.RINGER_MODE_SILENT -> "Silencio"
                        AudioManager.RINGER_MODE_VIBRATE -> "Vibración"
                        else -> "Sonido"
                    }
                    val modo = i.getIntExtra(AudioManager.EXTRA_RINGER_MODE, 2)
                    capsula("ev_sonido", if (modo == AudioManager.RINGER_MODE_NORMAL) R.drawable.ic_campana else R.drawable.ic_silencio, t,
                        when (modo) { AudioManager.RINGER_MODE_SILENT -> COLOR_ROJO; AudioManager.RINGER_MODE_VIBRATE -> COLOR_NARANJA; else -> COLOR_VERDE })
                }
                Intent.ACTION_AIRPLANE_MODE_CHANGED -> {
                    val on = i.getBooleanExtra("state", false)
                    capsula("ev_avion", R.drawable.ic_info, if (on) "Modo avión" else "Avión apagado", if (on) COLOR_NARANJA else COLOR_GRIS)
                }
                WifiManager.WIFI_STATE_CHANGED_ACTION -> {
                    when (i.getIntExtra(WifiManager.EXTRA_WIFI_STATE, -1)) {
                        WifiManager.WIFI_STATE_ENABLED -> capsula("ev_wifi", R.drawable.ic_info, "Wi-Fi", COLOR_AZUL)
                        WifiManager.WIFI_STATE_DISABLED -> capsula("ev_wifi", R.drawable.ic_info, "Wi-Fi apagado", COLOR_GRIS)
                    }
                }
                "android.hardware.usb.action.USB_STATE" -> {
                    val on = i.getBooleanExtra("connected", false)
                    capsula("ev_usb", R.drawable.ic_info, if (on) "USB conectado" else "USB desconectado", if (on) COLOR_VERDE else COLOR_GRIS)
                }
                PowerManager.ACTION_POWER_SAVE_MODE_CHANGED -> {
                    val on = ctx.getSystemService(PowerManager::class.java).isPowerSaveMode
                    capsula("ev_ahorro", R.drawable.ic_bateria_baja, if (on) "Ahorro" else "Ahorro apagado", if (on) COLOR_NARANJA else COLOR_GRIS)
                }
                NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED -> {
                    val f = ctx.getSystemService(NotificationManager::class.java).currentInterruptionFilter
                    capsula("ev_nomolestar", R.drawable.ic_silencio, if (f == NotificationManager.INTERRUPTION_FILTER_ALL) "Avisos activos" else "No molestar", if (f == NotificationManager.INTERRUPTION_FILTER_ALL) COLOR_GRIS else COLOR_AZUL)
                }
                AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED -> {
                    val a = ctx.getSystemService(AlarmManager::class.java).nextAlarmClock ?: return
                    val hora = SimpleDateFormat("EEE HH:mm", Locale("es")).format(Date(a.triggerTime))
                    capsula("ev_alarma", R.drawable.ic_alarma, hora, COLOR_AZUL)
                }
            }
        }
    }

    private fun registrarSistema() {
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_HEADSET_PLUG)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
            addAction(Intent.ACTION_AIRPLANE_MODE_CHANGED)
            addAction(WifiManager.WIFI_STATE_CHANGED_ACTION)
            addAction("android.hardware.usb.action.USB_STATE")
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
            addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
            addAction(AlarmManager.ACTION_NEXT_ALARM_CLOCK_CHANGED)
        }
        if (Build.VERSION.SDK_INT >= 33) {
            ctx.registerReceiver(receptorSistema, f, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            ctx.registerReceiver(receptorSistema, f)
        }
        runCatching { ctx.getSystemService(CameraManager::class.java).registerTorchCallback(torch, handler) }
    }

    fun iniciar() {
        registrarSistema()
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
        runCatching { ctx.unregisterReceiver(receptorSistema) }
        runCatching { ctx.getSystemService(CameraManager::class.java).unregisterTorchCallback(torch) }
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
                icono = ctx.getDrawable(R.drawable.ic_rayo)?.mutate(),
                iconoRedondo = false,
                titulo = if (n >= 0) "$n %" else "Cargando",
                texto = "", capsula = true, acento = COLOR_VERDE, duracionMs = 3000L,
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
                icono = ctx.getDrawable(R.drawable.ic_bateria_baja)?.mutate(),
                iconoRedondo = false,
                titulo = "$n %",
                texto = "", capsula = true, acento = COLOR_ROJO, duracionMs = 3500L,
            )
        )
    }

    companion object {
        private const val COLOR_GRIS = 0xFFAAAAAA.toInt()
        private const val COLOR_AZUL = 0xFF64A8FF.toInt()
        private const val UMBRAL_BAJO = 15
        private const val UMBRAL_CRITICO = 5
    }
}
