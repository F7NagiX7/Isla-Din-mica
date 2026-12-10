package com.f7nagix7.isladinamica

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.f7nagix7.isladinamica.isla.BotonTexto
import com.f7nagix7.isladinamica.isla.COLOR_NARANJA
import com.f7nagix7.isladinamica.isla.COLOR_ROJO
import com.f7nagix7.isladinamica.isla.COLOR_VERDE
import com.f7nagix7.isladinamica.isla.CONTROLES_LLAMADA
import com.f7nagix7.isladinamica.isla.ContenidoIsla
import com.f7nagix7.isladinamica.isla.IslaHub

/** Ejemplos para ver cómo luce la isla con cada tipo de aviso, sin esperar a que pase algo real. */
class ProbarActivity : Activity() {

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private class Ejemplo(val titulo: String, val desc: String, val accion: () -> Unit)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sv = ScrollView(this).apply { setBackgroundColor(getColor(R.color.fondo)) }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(24))
        }
        sv.addView(col)
        setContentView(sv)

        col.addView(TextView(this).apply {
            text = "Probar"; textSize = 26f; setTextColor(getColor(R.color.texto))
        })
        col.addView(TextView(this).apply {
            text = "Toca: el ejemplo aparece en la isla, arriba"
            textSize = 14f; setTextColor(getColor(R.color.texto_sec))
            setPadding(0, dp(4), 0, dp(12))
        })

        val ejemplos = listOf(
            Ejemplo("Carga", "Cápsula verde con el porcentaje") {
                capsula(R.drawable.ic_rayo, "75 %", COLOR_VERDE)
            },
            Ejemplo("Modo de sonido", "Campana tachada en rojo") {
                capsula(R.drawable.ic_silencio, "Silencio", COLOR_ROJO)
            },
            Ejemplo("Mensaje", "Con botones Responder y Marcar como leído") { mensaje() },
            Ejemplo("Llamada entrante", "Botones rojo y verde") { llamada() },
            Ejemplo("Temporizador", "Una cuenta atrás de un minuto") {
                if (!Ajustes.relojActivo(Ajustes.prefs(this))) {
                    Toast.makeText(this, "Activa «Mostrar temporizador y cronómetro»", Toast.LENGTH_SHORT).show()
                }
                Reloj.iniciarTemporizador(applicationContext, 60_000L)
            },
            Ejemplo("Alarma", "Hora de despertar") {
                capsula(R.drawable.ic_alarma, "07:00", 0xFF64A8FF.toInt())
            },
            Ejemplo("Navegación", "Flecha de giro, distancia y llegada") { navegacion() },
            Ejemplo("Linterna", "Cápsula naranja") {
                capsula(R.drawable.ic_linterna, "Linterna", COLOR_NARANJA)
            },
        )
        for (par in ejemplos.chunked(2)) {
            val fila = LinearLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) }
            }
            for (e in par) fila.addView(tarjeta(e))
            if (par.size == 1) fila.addView(View(this), LinearLayout.LayoutParams(0, 1, 1f))
            col.addView(fila)
        }
        col.addView(Button(this).apply {
            text = "Volver"; isAllCaps = false
            setTextColor(getColor(R.color.fondo))
            setBackgroundResource(R.drawable.fondo_boton)
            layoutParams = LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(20) }
            setOnClickListener { finish() }
        })
    }

    private fun tarjeta(e: Ejemplo): View {
        val t = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.fondo_tarjeta)
            setPadding(dp(16), dp(16), dp(16), dp(16))
            layoutParams = LinearLayout.LayoutParams(0, -1, 1f).apply { marginEnd = dp(6); marginStart = dp(6) }
            setOnClickListener { if (listo()) e.accion() }
        }
        t.addView(TextView(this).apply { text = e.titulo; textSize = 16f; setTextColor(getColor(R.color.texto)) })
        t.addView(TextView(this).apply {
            text = e.desc; textSize = 13f; setTextColor(getColor(R.color.texto_sec)); setPadding(0, dp(4), 0, 0)
        })
        return t
    }

    private fun listo(): Boolean {
        if (!IslaHub.conectada) {
            Toast.makeText(this, "Primero activa la isla en Accesibilidad", Toast.LENGTH_LONG).show()
            return false
        }
        return true
    }

    private fun capsula(icono: Int, texto: String, color: Int) {
        IslaHub.mostrar(
            ContenidoIsla(
                icono = getDrawable(icono)?.mutate(), iconoRedondo = false, titulo = texto, texto = "",
                capsula = true, acento = color, duracionMs = 3000L,
            )
        )
    }

    private fun mensaje() {
        val icono = runCatching { packageManager.getApplicationIcon(packageName) }.getOrNull()
        IslaHub.mostrar(
            ContenidoIsla(
                icono = icono, iconoRedondo = true,
                titulo = "Ana", texto = "¡Hola! Así se ve una notificación en la isla",
                app = "Isla", appIcono = icono, hora = "ahora", contador = 3,
                botones = listOf(
                    BotonTexto("Responder") { aviso("Aquí se abre la respuesta rápida") },
                    BotonTexto("Marcar como leído") { aviso("Marcada como leída") },
                ),
                duracionMs = 6000L,
            )
        )
    }

    private fun aviso(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    private fun llamada() {
        IslaHub.mostrar(
            ContenidoIsla(
                icono = null, iconoRedondo = false, titulo = "Ana", texto = "Llamada entrante",
                controles = CONTROLES_LLAMADA, reproduciendo = true, persistente = true, etiqueta = "llamada",
                alBoton = { IslaHub.finLlamada() },
            )
        )
    }

    private fun navegacion() {
        IslaHub.mostrar(
            ContenidoIsla(
                icono = null, iconoRedondo = false, titulo = "300 m",
                texto = "Gira a la derecha en la calle Mayor", texto2 = "18:42 · 12 min",
                nav = true, duracionMs = 5000L,
            )
        )
    }
}
