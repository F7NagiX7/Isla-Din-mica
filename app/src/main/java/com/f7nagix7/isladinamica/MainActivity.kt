package com.f7nagix7.isladinamica

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var txtEstado: TextView
    private lateinit var btnAccesibilidad: Button
    private lateinit var swIsla: Switch

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val prefs = Ajustes.prefs(this)

        findViewById<TextView>(R.id.txtVersion).text = "Versión ${BuildConfig.VERSION_NAME}"
        txtEstado = findViewById(R.id.txtEstado)
        btnAccesibilidad = findViewById(R.id.btnAccesibilidad)
        swIsla = findViewById(R.id.swIsla)

        btnAccesibilidad.setOnClickListener {
            Toast.makeText(this, "Busca «Isla Dinámica» y actívalo", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }

        findViewById<Button>(R.id.btnInfoApp).setOnClickListener {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.fromParts("package", packageName, null))
            )
        }

        swIsla.isChecked = Ajustes.islaActiva(prefs)
        swIsla.setOnCheckedChangeListener { _, activo ->
            prefs.edit().putBoolean(Ajustes.ISLA_ACTIVA, activo).apply()
        }
    }

    override fun onResume() {
        super.onResume()
        actualizarEstado()
    }

    private fun actualizarEstado() {
        val activo = IslaAccessibilityService.estaActivado(this)
        txtEstado.text = if (activo) "● Activo — la isla está funcionando"
                         else "○ Inactivo — actívalo para ver la isla"
        btnAccesibilidad.text = if (activo) "Abrir ajustes de Accesibilidad"
                                else "Activar en Accesibilidad"
    }
}
