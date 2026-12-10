package com.f7nagix7.isladinamica

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.ContactsContract
import android.telecom.TelecomManager
import android.telephony.TelephonyManager
import com.f7nagix7.isladinamica.isla.CONTROLES_LLAMADA
import com.f7nagix7.isladinamica.isla.ContenidoIsla
import com.f7nagix7.isladinamica.isla.IslaHub

/**
 * Llamadas: entrante (nombre y foto del contacto, contestar y colgar) y en curso (duración).
 * Usa el aviso del sistema de cambios de estado del teléfono, sin servicios extra.
 */
class LlamadasMonitor(private val ctx: Context) {

    private val prefs = Ajustes.prefs(ctx)
    private val handler = Handler(Looper.getMainLooper())

    private var estado = TelephonyManager.EXTRA_STATE_IDLE
    private var numero: String? = null
    private var nombre: String? = null
    private var foto: Drawable? = null
    private var inicio = 0L
    private var rechazada = false

    private val receptor = object : BroadcastReceiver() {
        override fun onReceive(c: Context, intent: Intent) {
            if (!Ajustes.llamadasActivas(prefs)) return
            val nuevo = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
            @Suppress("DEPRECATION")
            val num = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
            if (!num.isNullOrBlank() && num != numero) {
                numero = num
                buscarContacto(num)
            }
            cambiar(nuevo)
        }
    }

    private val tick = object : Runnable {
        override fun run() {
            if (estado != TelephonyManager.EXTRA_STATE_OFFHOOK) return
            IslaHub.llamada(contenido(), crear = false)
            handler.postDelayed(this, 1000)
        }
    }

    fun iniciar() {
        val filtro = IntentFilter(TelephonyManager.ACTION_PHONE_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= 33) {
            ctx.registerReceiver(receptor, filtro, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            ctx.registerReceiver(receptor, filtro)
        }
    }

    fun detener() {
        handler.removeCallbacks(tick)
        runCatching { ctx.unregisterReceiver(receptor) }
    }

    private fun cambiar(nuevo: String) {
        if (nuevo == estado) {
            // El sistema repite el aviso al conocer el número: se refresca lo mostrado.
            if (nuevo == TelephonyManager.EXTRA_STATE_RINGING) IslaHub.llamada(contenido(), crear = true)
            return
        }
        val antes = estado
        estado = nuevo
        when (nuevo) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                rechazada = false
                IslaHub.llamada(contenido(), crear = true)
            }
            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                inicio = SystemClock.elapsedRealtime()
                IslaHub.llamada(contenido(), crear = true)
                handler.removeCallbacks(tick)
                handler.postDelayed(tick, 1000)
            }
            else -> { // IDLE
                handler.removeCallbacks(tick)
                val perdida = antes == TelephonyManager.EXTRA_STATE_RINGING && !rechazada
                val quien = nombre ?: numero
                IslaHub.finLlamada()
                if (perdida) {
                    IslaHub.mostrar(
                        ContenidoIsla(
                            icono = foto ?: ctx.getDrawable(R.drawable.ic_llamada),
                            iconoRedondo = foto != null,
                            titulo = "Llamada perdida",
                            texto = quien ?: "Número desconocido",
                            etiqueta = "llamada",
                        )
                    )
                }
                numero = null; nombre = null; foto = null; inicio = 0L
            }
        }
    }

    private fun contenido(): ContenidoIsla {
        val sonando = estado == TelephonyManager.EXTRA_STATE_RINGING
        return ContenidoIsla(
            icono = foto ?: ctx.getDrawable(R.drawable.ic_llamada),
            iconoRedondo = foto != null,
            titulo = nombre ?: numero ?: if (sonando) "Llamada entrante" else "Llamada",
            texto = if (sonando) "Llamada entrante" else duracion(),
            controles = CONTROLES_LLAMADA,
            reproduciendo = sonando,
            persistente = true,
            etiqueta = "llamada",
            alBoton = { b -> boton(b, sonando) },
        )
    }

    private fun duracion(): String {
        val s = ((SystemClock.elapsedRealtime() - inicio) / 1000).coerceAtLeast(0)
        return "%d:%02d".format(s / 60, s % 60)
    }

    private fun boton(b: Int, sonando: Boolean) {
        when {
            sonando && b == 1 -> { rechazada = true; colgar() }
            sonando && b == 2 -> contestar()
            !sonando && b == 2 -> colgar()
        }
    }

    private fun tienePermiso() = ctx.checkSelfPermission(Manifest.permission.ANSWER_PHONE_CALLS) ==
        PackageManager.PERMISSION_GRANTED

    @Suppress("MissingPermission")
    private fun contestar() {
        if (!tienePermiso()) return
        runCatching { ctx.getSystemService(TelecomManager::class.java).acceptRingingCall() }
    }

    @Suppress("MissingPermission")
    private fun colgar() {
        if (!tienePermiso() || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        runCatching { ctx.getSystemService(TelecomManager::class.java).endCall() }
    }

    /** Busca nombre y foto del contacto sin bloquear la pantalla. */
    private fun buscarContacto(num: String) {
        if (ctx.checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return
        Thread {
            var n: String? = null
            var f: Drawable? = null
            runCatching {
                val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(num))
                ctx.contentResolver.query(
                    uri,
                    arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME, ContactsContract.PhoneLookup.PHOTO_THUMBNAIL_URI),
                    null, null, null
                )?.use { c ->
                    if (c.moveToFirst()) {
                        n = c.getString(0)
                        c.getString(1)?.let { u ->
                            ctx.contentResolver.openInputStream(Uri.parse(u))?.use { st ->
                                BitmapFactory.decodeStream(st)?.let { bmp ->
                                    f = BitmapDrawable(ctx.resources, bmp)
                                }
                            }
                        }
                    }
                }
            }
            handler.post {
                if (numero == num && estado != TelephonyManager.EXTRA_STATE_IDLE) {
                    nombre = n; foto = f
                    IslaHub.llamada(contenido(), crear = false)
                }
            }
        }.start()
    }
}
