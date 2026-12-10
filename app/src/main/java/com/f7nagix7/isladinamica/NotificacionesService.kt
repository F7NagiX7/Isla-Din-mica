package com.f7nagix7.isladinamica

import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.f7nagix7.isladinamica.isla.BotonTexto
import com.f7nagix7.isladinamica.isla.ContenidoIsla
import com.f7nagix7.isladinamica.isla.IslaHub

/**
 * Recibe las notificaciones del sistema y las envía a la isla.
 * Solo se muestran las notificaciones que suenan o vibran (no las silenciosas,
 * ni las fijas como descargas o servicios en segundo plano).
 */
class NotificacionesService : NotificationListenerService() {

    /** Último texto mostrado por cada notificación, para no repetir actualizaciones. */
    private val vistas = HashMap<String, String>()
    private val ranking = Ranking()

    /** Lee lo que suena en cualquier reproductor y lo manda a la isla. */
    private var musica: MusicaMonitor? = null

    override fun onListenerConnected() {
        musica = MusicaMonitor(this).also { it.iniciar() }
    }

    override fun onListenerDisconnected() {
        musica?.detener()
        musica = null
        IslaHub.actualizarMusica(null, false, false)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification, mapa: RankingMap?) {
        val prefs = Ajustes.prefs(this)
        if (!Ajustes.notifActivas(prefs)) return

        val n = sbn.notification
        if (sbn.packageName in Ajustes.silenciadas(prefs)) return
        if (n.category == "navigation") { navegacion(sbn, n); return }
        if (progresoDescarga(sbn, n, prefs)) return
        if (!esMostrable(sbn, n, mapa)) return

        val extras = n.extras
        val nombreApp = nombreApp(sbn.packageName)
        val titulo = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
        val texto = (extras.getCharSequence(Notification.EXTRA_TEXT)
            ?: extras.getCharSequence(Notification.EXTRA_BIG_TEXT)
            ?: n.tickerText)?.toString()?.trim()
        if (titulo.isNullOrEmpty() && texto.isNullOrEmpty()) return

        // Evita mostrar otra vez la misma notificación cuando solo se actualiza.
        val firma = "$titulo|$texto"
        val anterior = vistas[sbn.key]
        if (anterior == firma) return
        if (anterior != null && (n.flags and Notification.FLAG_ONLY_ALERT_ONCE) != 0) return
        vistas[sbn.key] = firma

        Historial.agregar(
            this, Historial.Entrada(sbn.packageName, nombreApp, titulo ?: "", texto ?: "", System.currentTimeMillis())
        )

        // Importancia alta = Android también muestra su ventana emergente (aviso doble).
        // Se recuerda la app para ofrecer quitar esa ventana desde la pantalla principal.
        if (mapa != null && ranking.importance >= NotificationManager.IMPORTANCE_HIGH &&
            sbn.packageName != packageName
        ) {
            registrarEmergente(sbn.packageName)
        }

        // Foto del contacto (si hay) o icono de la app.
        val foto = runCatching { n.getLargeIcon()?.loadDrawable(this) }.getOrNull()
        val icono = foto ?: runCatching { packageManager.getApplicationIcon(sbn.packageName) }.getOrNull()

        // Botones: responder (si la notificación tiene respuesta rápida) y marcar como leído
        val acciones = n.actions ?: emptyArray()
        val respuesta = acciones.firstOrNull { !it.remoteInputs.isNullOrEmpty() && it.actionIntent != null }
        val leido = acciones.firstOrNull {
            it !== respuesta && it.actionIntent != null && (
                it.semanticAction == Notification.Action.SEMANTIC_ACTION_MARK_AS_READ ||
                    Regex("(?i)(le[ií]d|mark as read)").containsMatchIn(it.title ?: "")
                )
        }
        val botones = buildList {
            if (respuesta != null) add(BotonTexto("Responder") {
                RespuestaActivity.abrir(this@NotificacionesService, respuesta, titulo ?: nombreApp)
            })
            if (leido != null) add(BotonTexto("Marcar como leído") {
                runCatching { leido.actionIntent.send() }
            })
        }
        val contador = extras.getParcelableArray(Notification.EXTRA_MESSAGES)?.size ?: 0

        val contenido = ContenidoIsla(
            icono = icono,
            iconoRedondo = foto != null,
            titulo = if (titulo.isNullOrEmpty()) nombreApp else titulo,
            texto = texto ?: "",
            alTocar = { abrir(sbn) },
            app = nombreApp,
            appIcono = runCatching { packageManager.getApplicationIcon(sbn.packageName) }.getOrNull(),
            hora = "ahora",
            botones = botones,
            contador = contador,
            duracionMs = if (botones.isNotEmpty()) maxOf(Ajustes.duracionNotifMs(prefs), 6000L) else 0L,
        )
        IslaHub.mostrar(contenido)
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        vistas.remove(sbn.key)
        descargas.remove(sbn.key)
    }

    /** Navegación (Google Maps y similares): distancia, indicación y llegada en una tarjeta. */
    private fun navegacion(sbn: StatusBarNotification, n: Notification) {
        val prefs = Ajustes.prefs(this)
        if (!Ajustes.notifActivas(prefs)) return
        val ex = n.extras
        val t = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val x = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val sub = ex.getCharSequence(Notification.EXTRA_SUB_TEXT)?.toString()?.trim()?.takeIf { it.isNotEmpty() }
        val dist = Regex("""\d+([.,]\d+)?\s?(km|m|mi|ft)\b""").let { r ->
            listOf(t, x).firstNotNullOfOrNull { r.find(it)?.value }
        }
        val indicacion = listOf(t, x).firstOrNull { it.isNotEmpty() && it != dist }
            ?.let { s -> if (dist != null) s.replace(dist, "").trim(' ', '·', '-', ',') else s }
            .orEmpty()
        val firma = "$dist|$indicacion"
        if (vistas[sbn.key] == firma) return
        val primera = vistas[sbn.key] == null
        vistas[sbn.key] = firma
        IslaHub.llamada(
            ContenidoIsla(
                icono = null, iconoRedondo = false, titulo = dist ?: t, texto = indicacion, texto2 = sub,
                nav = true, etiqueta = "nav", duracionMs = 5000L,
                alTocar = { abrir(sbn) },
            ),
            crear = primera || dist == null || true,
        )
    }

    /** Último porcentaje avisado por cada descarga. */
    private val descargas = HashMap<String, Int>()

    /**
     * Notificaciones con barra de progreso (descargas): la isla avisa al empezar, a la mitad y al
     * terminar, y actualiza el porcentaje en su lugar. Devuelve true si la notificación era de progreso.
     */
    private fun progresoDescarga(
        sbn: StatusBarNotification, n: Notification, prefs: android.content.SharedPreferences,
    ): Boolean {
        val ex = n.extras
        val max = ex.getInt(Notification.EXTRA_PROGRESS_MAX, 0)
        if (max <= 0 || ex.getBoolean(Notification.EXTRA_PROGRESS_INDETERMINATE, false)) return false
        if (sbn.packageName == packageName) return false
        if (!Ajustes.descargasActivas(prefs)) return true
        val pct = (ex.getInt(Notification.EXTRA_PROGRESS, 0) * 100L / max).toInt().coerceIn(0, 100)
        val previo = descargas[sbn.key]
        val nuevo = previo == null
        val mitad = previo != null && previo < 50 && pct >= 50 && pct < 100
        val fin = pct >= 100 && (previo ?: 0) < 100
        descargas[sbn.key] = pct
        val titulo = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim()
            .takeUnless { it.isNullOrEmpty() } ?: nombreApp(sbn.packageName)
        val icono = runCatching { packageManager.getApplicationIcon(sbn.packageName) }.getOrNull()
        IslaHub.llamada(
            ContenidoIsla(
                icono = icono, iconoRedondo = false,
                titulo = if (fin) "Descarga completa" else titulo,
                texto = if (fin) titulo else "Descargando · $pct %",
                etiqueta = "descarga",
            ),
            crear = nuevo || mitad || fin,
        )
        return true
    }

    private fun esMostrable(sbn: StatusBarNotification, n: Notification, mapa: RankingMap?): Boolean {
        // Las de esta misma app solo se muestran si son de prueba.
        if (sbn.packageName == packageName && n.channelId != CANAL_PRUEBA) return false
        if (sbn.isOngoing) return false
        if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return false
        // Llamadas y música tendrán su propia vista (fases siguientes).
        when (n.category) {
            Notification.CATEGORY_CALL, Notification.CATEGORY_TRANSPORT,
            Notification.CATEGORY_PROGRESS, Notification.CATEGORY_SERVICE,
            Notification.CATEGORY_SYSTEM -> return false
        }
        // Solo notificaciones que avisan (importancia normal o alta).
        if (mapa != null && mapa.getRanking(sbn.key, ranking)) {
            if (ranking.importance < NotificationManager.IMPORTANCE_DEFAULT) return false
        }
        return true
    }

    private fun registrarEmergente(paquete: String) {
        val prefs = Ajustes.prefs(this)
        val actuales = Ajustes.appsEmergentes(prefs)
        if (paquete in actuales) return
        prefs.edit().putStringSet(Ajustes.APPS_EMERGENTES, actuales + paquete).apply()
    }

    private fun nombreApp(paquete: String): String = runCatching {
        val info = packageManager.getApplicationInfo(paquete, 0)
        packageManager.getApplicationLabel(info).toString()
    }.getOrDefault(paquete)

    private fun abrir(sbn: StatusBarNotification) {
        val n = sbn.notification
        val pi: PendingIntent = n.contentIntent ?: return
        runCatching {
            val opciones = if (Build.VERSION.SDK_INT >= 34) {
                ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(
                        ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                    ).toBundle()
            } else null
            pi.send(this, 0, null, null, null, null, opciones)
        }
        if ((n.flags and Notification.FLAG_AUTO_CANCEL) != 0) {
            runCatching { cancelNotification(sbn.key) }
        }
    }

    companion object {
        const val CANAL_PRUEBA = "prueba"

        fun tieneAcceso(ctx: Context): Boolean {
            val nombre = ComponentName(ctx, NotificacionesService::class.java)
            val activos = Settings.Secure.getString(
                ctx.contentResolver, "enabled_notification_listeners"
            ) ?: return false
            return activos.split(':').any {
                ComponentName.unflattenFromString(it) == nombre
            }
        }
    }
}
