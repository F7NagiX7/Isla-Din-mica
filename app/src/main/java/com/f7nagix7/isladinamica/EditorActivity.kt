package com.f7nagix7.isladinamica

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import android.widget.Button
import android.widget.Toast
import com.f7nagix7.isladinamica.isla.IslaHub

/**
 * Editor visual a pantalla completa. Mientras está abierto se quita la isla real
 * (el editor dibuja la suya en el mismo lugar). Solo «Guardar» cambia los ajustes.
 */
class EditorActivity : Activity() {

    private lateinit var editor: EditorView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Pantalla completa: así la vista empieza en el borde de arriba, igual que la isla real.
        @Suppress("DEPRECATION")
        window.addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val a = window.attributes
            a.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            window.attributes = a
        }
        setContentView(R.layout.activity_editor)

        val prefs = Ajustes.prefs(this)
        editor = findViewById(R.id.editor)
        editor.cargar(prefs)

        findViewById<Button>(R.id.btnCancelar).setOnClickListener { finish() }
        findViewById<Button>(R.id.btnCentrar).setOnClickListener { editor.centrar() }
        findViewById<Button>(R.id.btnGuardar).setOnClickListener {
            prefs.edit()
                .putString(Ajustes.POSICION, Ajustes.POS_MANUAL)
                .putInt(Ajustes.CENTRO_X_DP, editor.centroDp())
                .putInt(Ajustes.MARGEN_SUP_DP, editor.margenDp())
                .putInt(Ajustes.ANCHO_DP, editor.anchoDp())
                .putInt(Ajustes.ALTO_DP, editor.altoDp())
                .apply()
            Toast.makeText(this, "Isla guardada", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
        IslaHub.pausar(true)
    }

    override fun onPause() {
        IslaHub.pausar(false)
        super.onPause()
    }
}
