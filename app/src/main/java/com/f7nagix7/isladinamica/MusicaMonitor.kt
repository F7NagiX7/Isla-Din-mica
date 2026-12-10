package com.f7nagix7.isladinamica

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import com.f7nagix7.isladinamica.isla.DatosMusica
import com.f7nagix7.isladinamica.isla.IslaHub
import kotlin.math.min

/**
 * Observa las sesiones multimedia de cualquier reproductor (Spotify, YouTube Music,
 * el reproductor del teléfono, etc.) y le avisa a la isla qué suena.
 * Funciona porque la app tiene acceso a notificaciones.
 */
class MusicaMonitor(private val ctx: Context) {

    private val gestor = ctx.getSystemService(Context.MEDIA_SESSION_SERVICE) as MediaSessionManager
    private val componente = ComponentName(ctx, NotificacionesService::class.java)

    private var controladores: List<MediaController> = emptyList()
    private var elegido: MediaController? = null

    // Para detectar cambios de canción y de reproducción
    private var ultimaClave: String? = null
    private var estabaSonando = false

    // La portada se reduce una sola vez por canción
    private var claveCover: String? = null
    private var portada: Drawable? = null
    private var tieneArte = false

    private val cb = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) { reevaluar() }
        override fun onMetadataChanged(metadata: MediaMetadata?) { reevaluar() }
        override fun onSessionDestroyed() { reevaluar() }
    }

    private val escucha = MediaSessionManager.OnActiveSessionsChangedListener { lista ->
        sincronizar(lista.orEmpty())
    }

    fun iniciar() {
        runCatching {
            gestor.addOnActiveSessionsChangedListener(escucha, componente)
            sincronizar(gestor.getActiveSessions(componente))
        }
    }

    fun detener() {
        runCatching { gestor.removeOnActiveSessionsChangedListener(escucha) }
        controladores.forEach { runCatching { it.unregisterCallback(cb) } }
        controladores = emptyList()
        elegido = null
        ultimaClave = null
        estabaSonando = false
        portada = null
        claveCover = null
    }

    private fun sincronizar(lista: List<MediaController>) {
        val nuevos = lista.filter { it.packageName != ctx.packageName }
        // Quita el aviso de los que ya no están y se lo pone a los nuevos.
        controladores.filter { viejo -> nuevos.none { it.sessionToken == viejo.sessionToken } }
            .forEach { runCatching { it.unregisterCallback(cb) } }
        nuevos.filter { nuevo -> controladores.none { it.sessionToken == nuevo.sessionToken } }
            .forEach { runCatching { it.registerCallback(cb) } }
        controladores = nuevos
        reevaluar()
    }

    private fun sonando(c: MediaController): Boolean = when (c.playbackState?.state) {
        PlaybackState.STATE_PLAYING, PlaybackState.STATE_BUFFERING,
        PlaybackState.STATE_FAST_FORWARDING, PlaybackState.STATE_REWINDING -> true
        else -> false
    }

    /** Elige qué sesión mostrar y le manda el estado a la isla. */
    private fun reevaluar() {
        val activo = controladores.firstOrNull { sonando(it) }
        val anterior = elegido?.takeIf { c -> controladores.any { it.sessionToken == c.sessionToken } }
        val c = activo ?: anterior ?: controladores.firstOrNull()
        elegido = c

        if (c == null) {
            val habia = ultimaClave != null
            ultimaClave = null
            estabaSonando = false
            if (habia) IslaHub.actualizarMusica(null, false, false)
            return
        }

        val meta = c.metadata
        val app = nombreApp(c.packageName)
        val titulo = (meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_TITLE))?.trim().orEmpty().ifEmpty { app }
        val artista = (meta?.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: meta?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE))?.trim().orEmpty()

        val clave = "${c.packageName}|$titulo|$artista"
        val reproduciendo = sonando(c)
        val cambioPista = ultimaClave != null && clave != ultimaClave
        val empezo = reproduciendo && !estabaSonando
        ultimaClave = clave
        estabaSonando = reproduciendo

        actualizarPortada(c, meta, clave)

        val tc = c.transportControls
        val datos = DatosMusica(
            titulo = titulo,
            artista = artista,
            portada = portada,
            reproduciendo = reproduciendo,
            anterior = { runCatching { tc.skipToPrevious() } },
            pausaPlay = { runCatching { if (sonando(c)) tc.pause() else tc.play() } },
            siguiente = { runCatching { tc.skipToNext() } },
            abrir = { abrir(c) },
            posicionMs = c.playbackState?.position?.coerceAtLeast(0L) ?: 0L,
            duracionMs = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0L) ?: 0L,
            velocidad = c.playbackState?.playbackSpeed?.takeIf { it > 0f } ?: 1f,
            marca = c.playbackState?.lastPositionUpdateTime?.takeIf { it > 0L }
                ?: android.os.SystemClock.elapsedRealtime(),
        )
        IslaHub.actualizarMusica(datos, cambioPista, empezo)
    }

    // ---- Portada ----

    private fun actualizarPortada(c: MediaController, meta: MediaMetadata?, clave: String) {
        val arte: Bitmap? = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        // La portada puede llegar un instante después del título: se vuelve a intentar.
        if (clave == claveCover && (tieneArte || arte == null)) return
        claveCover = clave
        tieneArte = arte != null
        portada = (arte?.let { reducir(it) })?.let { BitmapDrawable(ctx.resources, it) }
            ?: runCatching { ctx.packageManager.getApplicationIcon(c.packageName) }.getOrNull()
    }

    /** Recorta al centro y reduce a 128 px: así la portada pesa unos 64 KB en memoria. */
    private fun reducir(src: Bitmap): Bitmap? = runCatching {
        val lado = min(src.width, src.height)
        val x = (src.width - lado) / 2
        val y = (src.height - lado) / 2
        val cuadrada = Bitmap.createBitmap(src, x, y, lado, lado)
        Bitmap.createScaledBitmap(cuadrada, 128, 128, true)
    }.getOrNull()

    // ---- Abrir el reproductor ----

    private fun abrir(c: MediaController) {
        val pi: PendingIntent? = c.sessionActivity
        if (pi != null) {
            runCatching { enviar(pi) }
            return
        }
        ctx.packageManager.getLaunchIntentForPackage(c.packageName)?.let { intent ->
            runCatching {
                ctx.startActivity(intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
    }

    private fun enviar(pi: PendingIntent) {
        val opciones = if (Build.VERSION.SDK_INT >= 34) {
            ActivityOptions.makeBasic()
                .setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                ).toBundle()
        } else null
        pi.send(ctx, 0, null, null, null, null, opciones)
    }

    private fun nombreApp(paquete: String): String = runCatching {
        val info = ctx.packageManager.getApplicationInfo(paquete, 0)
        ctx.packageManager.getApplicationLabel(info).toString()
    }.getOrDefault(paquete)
}
