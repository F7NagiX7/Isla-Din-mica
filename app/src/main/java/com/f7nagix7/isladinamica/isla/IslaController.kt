package com.f7nagix7.isladinamica.isla

import android.content.Context
import android.content.SharedPreferences
import android.graphics.PixelFormat
import android.os.Build
import android.util.TypedValue
import android.view.Gravity
import android.view.WindowManager
import com.f7nagix7.isladinamica.Ajustes

/**
 * Crea, coloca y quita la ventana flotante de la isla.
 * La ventana tiene exactamente el tamaño de la isla: los toques fuera de ella
 * llegan normalmente a la app que está debajo.
 */
class IslaController(private val context: Context) {

    private val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val prefs: SharedPreferences = Ajustes.prefs(context)
    private var vista: IslaView? = null
    private val params = crearParams()

    val visible: Boolean get() = vista != null

    private fun dp(v: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), context.resources.displayMetrics
    ).toInt()

    private fun crearParams() = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
        title = "IslaDinamica"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            // Permite dibujar en la zona de la cámara frontal / barra de estado.
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    /** Lee los ajustes guardados y muestra, oculta o reubica la isla. */
    fun aplicarAjustes() {
        if (!Ajustes.islaActiva(prefs)) {
            ocultar()
            return
        }
        params.width = dp(Ajustes.anchoDp(prefs))
        params.height = dp(Ajustes.altoDp(prefs))
        params.x = 0
        params.y = dp(Ajustes.margenSupDp(prefs))

        val v = vista
        if (v == null) {
            val nueva = IslaView(context)
            vista = nueva
            wm.addView(nueva, params)
        } else {
            wm.updateViewLayout(v, params)
        }
    }

    fun ocultar() {
        vista?.let { runCatching { wm.removeView(it) } }
        vista = null
    }
}
