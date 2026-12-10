package com.f7nagix7.isladinamica

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Reglas por app (qué apps pueden usar la isla) e historial de notificaciones. */
class HistorialActivity : Activity() {

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val sv = ScrollView(this).apply { setBackgroundColor(getColor(R.color.fondo)) }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(24))
        }
        sv.addView(col)
        setContentView(sv)
        construir(col)
    }

    private fun texto(t: String, sp: Float, color: Int, negrita: Boolean = false) = TextView(this).apply {
        text = t; textSize = sp; setTextColor(color)
        if (negrita) setTypeface(typeface, Typeface.BOLD)
    }

    private fun tarjeta(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setBackgroundResource(R.drawable.fondo_tarjeta)
        setPadding(dp(18), dp(18), dp(18), dp(18))
        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(14) }
    }

    private fun construir(col: LinearLayout) {
        col.removeAllViews()
        val prefs = Ajustes.prefs(this)
        val blanco = getColor(R.color.texto)
        val gris = getColor(R.color.texto_sec)
        val historial = Historial.leer(this)

        col.addView(texto("Historial y reglas por app", 22f, blanco, true))

        // --- Reglas por app ---
        val reglas = tarjeta()
        reglas.addView(texto("Apps que pueden usar la isla", 17f, blanco, true))
        val apps = (historial.map { it.paquete to it.app } +
            Ajustes.silenciadas(prefs).map { it to nombreApp(it) }).distinctBy { it.first }
        if (apps.isEmpty()) {
            reglas.addView(texto("Aquí aparecerán las apps cuando te lleguen notificaciones.", 13f, gris).apply {
                setPadding(0, dp(8), 0, 0)
            })
        }
        for ((paquete, nombre) in apps) {
            val fila = LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                minimumHeight = dp(52)
            }
            fila.addView(texto(nombre, 15f, blanco).apply {
                layoutParams = LinearLayout.LayoutParams(0, -2, 1f)
            })
            val sw = Switch(this).apply {
                isChecked = paquete !in Ajustes.silenciadas(prefs)
                setOnCheckedChangeListener { _, on ->
                    val s = Ajustes.silenciadas(prefs).toMutableSet()
                    if (on) s.remove(paquete) else s.add(paquete)
                    prefs.edit().putStringSet(Ajustes.APPS_SILENCIADAS, s).apply()
                }
            }
            fila.addView(sw)
            fila.setOnClickListener { sw.toggle() }
            reglas.addView(fila)
        }
        col.addView(reglas)

        // --- Historial ---
        val hist = tarjeta()
        hist.addView(texto("Notificaciones recientes", 17f, blanco, true))
        if (historial.isEmpty()) {
            hist.addView(texto("Todavía no hay notificaciones.", 13f, gris).apply { setPadding(0, dp(8), 0, 0) })
        }
        val formato = SimpleDateFormat("d MMM HH:mm", Locale("es"))
        for (e in historial) {
            val bloque = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, dp(10), 0, dp(2))
            }
            bloque.addView(texto("${e.app} · ${formato.format(Date(e.hora))}", 12f, gris))
            bloque.addView(texto(if (e.titulo.isEmpty()) e.texto else e.titulo, 15f, blanco))
            if (e.titulo.isNotEmpty() && e.texto.isNotEmpty()) bloque.addView(texto(e.texto, 13f, gris))
            hist.addView(bloque)
        }
        col.addView(hist)

        if (historial.isNotEmpty()) {
            col.addView(Button(this).apply {
                text = "Borrar historial"
                isAllCaps = false
                setTextColor(blanco)
                setBackgroundResource(R.drawable.fondo_boton_sec)
                layoutParams = LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(14) }
                setOnClickListener { Historial.borrar(this@HistorialActivity); construir(col) }
            })
        }
        col.addView(Button(this).apply {
            text = "Volver"
            isAllCaps = false
            setTextColor(getColor(R.color.fondo))
            setBackgroundResource(R.drawable.fondo_boton)
            layoutParams = LinearLayout.LayoutParams(-1, dp(48)).apply { topMargin = dp(14) }
            setOnClickListener { finish() }
        })
    }

    private fun nombreApp(p: String): String = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(p, 0)).toString()
    }.getOrDefault(p)
}
