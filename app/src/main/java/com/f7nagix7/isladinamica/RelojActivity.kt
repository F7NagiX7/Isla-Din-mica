package com.f7nagix7.isladinamica

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.NumberPicker
import android.widget.TextView
import android.widget.Toast

/** Pantalla para crear el temporizador o el cronómetro y ver cómo va. */
class RelojActivity : Activity() {

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var txtAhora: TextView
    private lateinit var filaAcciones: View
    private lateinit var btnPausa: Button
    private lateinit var npMin: NumberPicker
    private lateinit var npSeg: NumberPicker

    private val refresco = object : Runnable {
        override fun run() {
            actualizar()
            handler.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reloj)
        val ctx = applicationContext

        findViewById<View>(R.id.btnVolver).setOnClickListener { finish() }
        txtAhora = findViewById(R.id.txtAhora)
        filaAcciones = findViewById(R.id.filaAcciones)
        btnPausa = findViewById(R.id.btnPausa)

        npMin = findViewById<NumberPicker>(R.id.npMin).apply { minValue = 0; maxValue = 99; value = 5 }
        npSeg = findViewById<NumberPicker>(R.id.npSeg).apply { minValue = 0; maxValue = 59; value = 0 }
        npMin.setFormatter { "%02d".format(it) }
        npSeg.setFormatter { "%02d".format(it) }

        for ((id, min) in listOf(R.id.p1 to 1, R.id.p5 to 5, R.id.p10 to 10, R.id.p30 to 30)) {
            findViewById<Button>(id).setOnClickListener {
                npMin.value = min
                npSeg.value = 0
            }
        }

        findViewById<Button>(R.id.btnIniciarTemp).setOnClickListener {
            val ms = (npMin.value * 60L + npSeg.value) * 1000L
            if (ms <= 0L) {
                Toast.makeText(this, "Elige un tiempo mayor a cero", Toast.LENGTH_SHORT).show()
            } else {
                Reloj.iniciarTemporizador(ctx, ms)
                actualizar()
            }
        }
        findViewById<Button>(R.id.btnIniciarCrono).setOnClickListener {
            Reloj.iniciarCronometro(ctx)
            actualizar()
        }
        btnPausa.setOnClickListener {
            Reloj.pausaReanudar(ctx)
            actualizar()
        }
        findViewById<Button>(R.id.btnDetener).setOnClickListener {
            Reloj.detener(ctx)
            actualizar()
        }
    }

    override fun onResume() {
        super.onResume()
        handler.post(refresco)
        if (!IslaAccessibilityService.estaActivado(this)) {
            Toast.makeText(this, "Activa la isla en Accesibilidad para verlo en la isla", Toast.LENGTH_LONG).show()
        }
    }

    override fun onPause() {
        handler.removeCallbacks(refresco)
        super.onPause()
    }

    private fun actualizar() {
        if (!Reloj.activo) {
            txtAhora.text = "No hay nada en marcha"
            filaAcciones.visibility = View.GONE
            return
        }
        filaAcciones.visibility = View.VISIBLE
        val nombre = if (Reloj.tipo == Reloj.Tipo.CRONOMETRO) "Cronómetro" else "Temporizador"
        if (Reloj.terminado) {
            txtAhora.text = "$nombre\n¡Tiempo terminado!"
            btnPausa.visibility = View.GONE
        } else {
            txtAhora.text = "$nombre\n${Reloj.texto()}" + if (Reloj.pausado) "  (en pausa)" else ""
            btnPausa.visibility = View.VISIBLE
            btnPausa.text = if (Reloj.pausado) "Reanudar" else "Pausar"
        }
    }
}
