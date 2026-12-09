package com.f7nagix7.isladinamica

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import com.f7nagix7.isladinamica.isla.IslaHub

/**
 * Temporizador y cronómetro. Solo hay uno activo a la vez.
 * El temporizador usa una alarma exacta del sistema (AlarmManager) para sonar a tiempo
 * aunque el teléfono esté en reposo. Todo ocurre en el hilo principal.
 */
object Reloj {
    enum class Tipo { NINGUNO, TEMPORIZADOR, CRONOMETRO }

    var tipo = Tipo.NINGUNO
        private set
    var pausado = false
        private set

    /** El temporizador llegó a cero y está sonando, esperando que lo silencien. */
    var terminado = false
        private set

    private var finMs = 0L          // temporizador corriendo: hora (elapsedRealtime) en que termina
    private var restanteMs = 0L     // temporizador en pausa
    private var inicioMs = 0L       // cronómetro corriendo: referencia (elapsedRealtime)
    private var acumuladoMs = 0L    // cronómetro: tiempo acumulado antes de la referencia

    private val handler = Handler(Looper.getMainLooper())
    private var sonido: Ringtone? = null
    private val pararAlarma = Runnable {
        silenciar(null)
        if (terminado) {
            // Nadie la silenció: se da por terminada.
            tipo = Tipo.NINGUNO
            terminado = false
            IslaHub.relojCambio(false)
        }
    }

    val activo: Boolean get() = tipo != Tipo.NINGUNO

    // ---- Estado ----

    fun restanteMs(): Long = when {
        tipo != Tipo.TEMPORIZADOR -> 0L
        terminado -> 0L
        pausado -> restanteMs
        else -> (finMs - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
    }

    fun transcurridoMs(): Long = when {
        tipo != Tipo.CRONOMETRO -> 0L
        pausado -> acumuladoMs
        else -> acumuladoMs + (SystemClock.elapsedRealtime() - inicioMs)
    }

    /** Tiempo para mostrar: «04:32» o «1:02:03». El temporizador redondea hacia arriba. */
    fun texto(): String {
        val ms = if (tipo == Tipo.TEMPORIZADOR) (restanteMs() + 999) / 1000 * 1000 else transcurridoMs()
        val total = ms / 1000
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
    }

    // ---- Acciones ----

    fun iniciarTemporizador(ctx: Context, ms: Long) {
        silenciar(ctx)
        cancelarAlarma(ctx)
        tipo = Tipo.TEMPORIZADOR
        pausado = false
        terminado = false
        finMs = SystemClock.elapsedRealtime() + ms
        programarAlarma(ctx, finMs)
        IslaHub.relojCambio(false)
    }

    fun iniciarCronometro(ctx: Context) {
        silenciar(ctx)
        cancelarAlarma(ctx)
        tipo = Tipo.CRONOMETRO
        pausado = false
        terminado = false
        acumuladoMs = 0L
        inicioMs = SystemClock.elapsedRealtime()
        IslaHub.relojCambio(false)
    }

    fun pausaReanudar(ctx: Context) {
        if (!activo || terminado) return
        val ahora = SystemClock.elapsedRealtime()
        if (tipo == Tipo.TEMPORIZADOR) {
            if (pausado) {
                finMs = ahora + restanteMs
                programarAlarma(ctx, finMs)
            } else {
                restanteMs = (finMs - ahora).coerceAtLeast(0L)
                cancelarAlarma(ctx)
            }
        } else {
            if (pausado) inicioMs = ahora else acumuladoMs += ahora - inicioMs
        }
        pausado = !pausado
        IslaHub.relojCambio(false)
    }

    /** Cancela el temporizador o el cronómetro (y silencia la alarma si suena). */
    fun detener(ctx: Context) {
        cancelarAlarma(ctx)
        silenciar(ctx)
        tipo = Tipo.NINGUNO
        pausado = false
        terminado = false
        IslaHub.relojCambio(false)
    }

    /** La alarma del sistema avisa que se acabó el tiempo. */
    fun alTerminar(ctx: Context) {
        // Si el proceso se reinició, el estado se perdió: igual se avisa.
        tipo = Tipo.TEMPORIZADOR
        pausado = false
        terminado = true
        sonar(ctx)
        IslaHub.relojCambio(true)
    }

    // ---- Alarma exacta ----

    private fun intentAlarma(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx, 7, Intent(ctx, RelojReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private fun programarAlarma(ctx: Context, finElapsed: Long) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pi = intentAlarma(ctx)
        runCatching {
            am.setExactAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, finElapsed, pi)
        }.onFailure {
            // Sin permiso de alarma exacta: se usa una alarma normal (puede retrasarse un poco).
            runCatching { am.setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, finElapsed, pi) }
        }
    }

    private fun cancelarAlarma(ctx: Context) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        runCatching { am.cancel(intentAlarma(ctx)) }
    }

    // ---- Sonido y vibración al terminar ----

    private fun sonar(ctx: Context) {
        runCatching {
            val v = ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 500, 300, 500, 300, 500), -1))
        }
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            sonido = RingtoneManager.getRingtone(ctx, uri)?.also { it.play() }
        }
        handler.removeCallbacks(pararAlarma)
        handler.postDelayed(pararAlarma, 20_000L)
    }

    private fun silenciar(ctx: Context?) {
        handler.removeCallbacks(pararAlarma)
        runCatching { sonido?.stop() }
        sonido = null
        if (ctx != null) runCatching { (ctx.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator).cancel() }
    }
}

/** Recibe la alarma del sistema cuando termina el temporizador. */
class RelojReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Reloj.alTerminar(context.applicationContext)
    }
}
