package com.f7nagix7.isladinamica

import android.app.Activity
import android.app.Notification
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/** Ventana pequeña para escribir la respuesta rápida de una notificación y enviarla. */
class RespuestaActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val accion = pendiente
        if (accion == null) { finish(); return }
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE)
        val d = resources.displayMetrics.density
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((20 * d).toInt(), (16 * d).toInt(), (20 * d).toInt(), (12 * d).toInt())
        }
        col.addView(TextView(this).apply { text = "Responder a $para"; textSize = 16f })
        val campo = EditText(this).apply { hint = "Escribe tu respuesta"; maxLines = 4 }
        col.addView(campo)
        col.addView(Button(this).apply {
            text = "Enviar"
            setOnClickListener {
                val texto = campo.text.toString().trim()
                if (texto.isNotEmpty()) enviar(accion, texto)
                finish()
            }
        })
        setContentView(col)
    }

    private fun enviar(accion: Notification.Action, texto: String) {
        val entradas = accion.remoteInputs ?: return
        val intent = Intent()
        val datos = Bundle()
        datos.putCharSequence(entradas[0].resultKey, texto)
        RemoteInput.addResultsToIntent(entradas, intent, datos)
        runCatching { accion.actionIntent.send(this, 0, intent) }
    }

    companion object {
        private var pendiente: Notification.Action? = null
        private var para: String = ""

        fun abrir(ctx: Context, accion: Notification.Action, destinatario: String) {
            pendiente = accion
            para = destinatario
            ctx.startActivity(Intent(ctx, RespuestaActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
