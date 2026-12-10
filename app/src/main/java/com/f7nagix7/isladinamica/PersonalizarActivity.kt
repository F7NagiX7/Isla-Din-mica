package com.f7nagix7.isladinamica

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.f7nagix7.isladinamica.isla.ContenidoIsla
import com.f7nagix7.isladinamica.isla.IslaHub
import com.f7nagix7.isladinamica.isla.IslaView

/**
 * Pantalla de personalización. Cada cambio se guarda al instante y se ve
 * en la vista previa y en la isla real a la vez.
 */
class PersonalizarActivity : Activity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var marco: FrameLayout
    private lateinit var previa: IslaView
    private lateinit var filaColores: LinearLayout
    private lateinit var txtColor: TextView
    private lateinit var swRebote: Switch
    private lateinit var swCamara: Switch

    /** 0 = isla en reposo, 1 = expandida (en la vista previa). */
    private var progresoPrevia = 0f
    private var animPrevia: ValueAnimator? = null

    /** Deslizadores por clave, para poder restablecerlos. */
    private val barras = HashMap<String, Pair<SeekBar, Int>>()

    private fun dp(v: Int) = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
    ).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_personalizar)
        prefs = Ajustes.prefs(this)

        findViewById<View>(R.id.btnVolver).setOnClickListener { finish() }

        // --- Vista previa ---
        marco = findViewById(R.id.marcoPrevia)
        previa = IslaView(this)
        previa.contenido = contenidoEjemplo()
        marco.addView(previa, FrameLayout.LayoutParams(1, 1))
        marco.setOnClickListener { alternarPrevia() }
        marco.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> actualizarPrevia() }

        // --- Posición ---
        val grupo = findViewById<RadioGroup>(R.id.grupoPosicion)
        marcarPosicion(grupo)
        grupo.setOnCheckedChangeListener { _, id ->
            val pos = when (id) {
                R.id.posIzq -> Ajustes.POS_IZQUIERDA
                R.id.posDer -> Ajustes.POS_DERECHA
                R.id.posManual -> Ajustes.POS_MANUAL
                else -> Ajustes.POS_CENTRO
            }
            prefs.edit().putString(Ajustes.POSICION, pos).apply()
            actualizarPrevia()
        }

        // --- Deslizadores ---
        deslizador(R.id.deslMargen, "Distancia desde arriba", Ajustes.MARGEN_SUP_DP,
            Ajustes.MARGEN_MIN, Ajustes.MARGEN_MAX, Ajustes.DEF_MARGEN_SUP_DP) { "$it" }
        deslizador(R.id.deslAncho, "Ancho", Ajustes.ANCHO_DP,
            Ajustes.ANCHO_MIN, Ajustes.ANCHO_MAX, Ajustes.DEF_ANCHO_DP) { "$it" }
        deslizador(R.id.deslAlto, "Altura", Ajustes.ALTO_DP,
            Ajustes.ALTO_MIN, Ajustes.ALTO_MAX, Ajustes.DEF_ALTO_DP) { "$it" }
        deslizador(R.id.deslEsquinas, "Redondez de esquinas", Ajustes.ESQUINAS_PCT,
            0, 100, Ajustes.DEF_ESQUINAS_PCT) { "$it %" }
        deslizador(R.id.deslOpacidad, "Opacidad", Ajustes.OPACIDAD_PCT,
            Ajustes.OPACIDAD_MIN, 100, Ajustes.DEF_OPACIDAD_PCT) { "$it %" }
        deslizador(R.id.deslDuracion, "Tiempo en pantalla", Ajustes.DURACION_NOTIF_S,
            Ajustes.DURACION_MIN, Ajustes.DURACION_MAX, Ajustes.DEF_DURACION_NOTIF_S) { "$it s" }

        deslizador(R.id.deslVelocidad, "Velocidad", Ajustes.ANIM_VELOCIDAD_PCT,
            Ajustes.VEL_MIN, Ajustes.VEL_MAX, Ajustes.DEF_ANIM_VELOCIDAD_PCT) { "$it %" }

        // --- Rebote de la animación ---
        val filaRebote = findViewById<View>(R.id.filaRebote)
        filaRebote.findViewById<TextView>(R.id.filaTitulo).text = "Rebote al expandir"
        filaRebote.findViewById<TextView>(R.id.filaDesc).text = "La isla se pasa un poco y vuelve, como un resorte"
        swRebote = filaRebote.findViewById(R.id.filaSwitch)
        swRebote.isChecked = Ajustes.rebote(prefs)
        swRebote.setOnCheckedChangeListener { _, activo ->
            prefs.edit().putBoolean(Ajustes.ANIM_REBOTE, activo).apply()
        }
        filaRebote.setOnClickListener { swRebote.toggle() }

        // --- Sobre la cámara ---
        val filaCamara = findViewById<View>(R.id.filaCamara)
        filaCamara.findViewById<TextView>(R.id.filaTitulo).text = "Isla sobre la cámara"
        filaCamara.findViewById<TextView>(R.id.filaDesc).text =
            "Se centra en la cámara frontal y la música se reparte a sus lados. Ajusta con los deslizadores"
        swCamara = filaCamara.findViewById(R.id.filaSwitch)
        swCamara.isChecked = Ajustes.camaraActiva(prefs)
        swCamara.setOnCheckedChangeListener { _, activo ->
            prefs.edit().putBoolean(Ajustes.CAMARA_ACTIVA, activo).apply()
            actualizarPrevia()
        }
        filaCamara.setOnClickListener { swCamara.toggle() }
        deslizador(R.id.deslCamSep, "Separación de la cámara", Ajustes.CAMARA_SEP_DP,
            Ajustes.SEP_MIN, Ajustes.SEP_MAX, Ajustes.DEF_CAMARA_SEP_DP) { "$it" }
        deslizador(R.id.deslCamDx, "Ajuste horizontal", Ajustes.CAMARA_DX_DP,
            Ajustes.AJUSTE_MIN, Ajustes.AJUSTE_MAX, 0) { "$it" }
        deslizador(R.id.deslCamDy, "Ajuste vertical", Ajustes.CAMARA_DY_DP,
            Ajustes.AJUSTE_MIN, Ajustes.AJUSTE_MAX, 0) { "$it" }

        findViewById<Button>(R.id.btnEditor).setOnClickListener {
            startActivity(Intent(this, EditorActivity::class.java))
        }

        // --- Colores ---
        filaColores = findViewById(R.id.filaColores)
        txtColor = findViewById(R.id.txtColor)
        crearMuestrasColor()

        // --- Botones ---
        findViewById<Button>(R.id.btnProbar).setOnClickListener {
            if (!IslaHub.conectada) {
                Toast.makeText(this, "Primero activa la isla en Accesibilidad", Toast.LENGTH_LONG).show()
            } else if (!Ajustes.islaActiva(prefs)) {
                Toast.makeText(this, "La isla está apagada en la pantalla principal", Toast.LENGTH_LONG).show()
            } else {
                IslaHub.mostrar(contenidoEjemplo())
            }
        }
        findViewById<Button>(R.id.btnRestablecer).setOnClickListener { restablecer() }
    }

    override fun onResume() {
        super.onResume()
        IslaHub.vistaPrevia(true)
        refrescarDesdeAjustes() // por si el editor visual cambió algo
    }

    private fun refrescarDesdeAjustes() {
        for ((clave, par) in barras) par.first.progress = prefs.getInt(clave, par.second)
        marcarPosicion(findViewById(R.id.grupoPosicion))
        swRebote.isChecked = Ajustes.rebote(prefs)
        swCamara.isChecked = Ajustes.camaraActiva(prefs)
        actualizarPrevia()
    }

    override fun onPause() {
        IslaHub.vistaPrevia(false)
        super.onPause()
    }

    // ---- Controles ----

    private fun deslizador(
        idFila: Int, titulo: String, clave: String, min: Int, max: Int, def: Int,
        formato: (Int) -> String,
    ) {
        val fila = findViewById<View>(idFila)
        fila.findViewById<TextView>(R.id.deslTitulo).text = titulo
        val valor = fila.findViewById<TextView>(R.id.deslValor)
        val barra = fila.findViewById<SeekBar>(R.id.deslBarra)
        barra.max = max
        barra.min = min
        barra.progress = prefs.getInt(clave, def).coerceIn(min, max)
        valor.text = formato(barra.progress)
        barra.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar, p: Int, delUsuario: Boolean) {
                valor.text = formato(p)
                if (delUsuario) {
                    prefs.edit().putInt(clave, p).apply()
                    actualizarPrevia()
                }
            }
            override fun onStartTrackingTouch(sb: SeekBar) {}
            override fun onStopTrackingTouch(sb: SeekBar) {}
        })
        barras[clave] = barra to def
    }

    private fun marcarPosicion(grupo: RadioGroup) {
        grupo.check(
            when (Ajustes.posicion(prefs)) {
                Ajustes.POS_IZQUIERDA -> R.id.posIzq
                Ajustes.POS_DERECHA -> R.id.posDer
                Ajustes.POS_MANUAL -> R.id.posManual
                else -> R.id.posCentro
            }
        )
    }

    private fun crearMuestrasColor() {
        filaColores.removeAllViews()
        val actual = Ajustes.color(prefs)
        Ajustes.COLORES.forEachIndexed { i, color ->
            val elegido = color == actual
            val muestra = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                    setStroke(
                        if (elegido) dp(3) else dp(1),
                        if (elegido) 0xFFE6E6E6.toInt() else 0xFF444444.toInt()
                    )
                }
                contentDescription = Ajustes.NOMBRES_COLORES[i]
                setOnClickListener {
                    prefs.edit().putInt(Ajustes.COLOR, color).apply()
                    crearMuestrasColor()
                    actualizarPrevia()
                }
            }
            val lp = LinearLayout.LayoutParams(dp(40), dp(40))
            if (i > 0) lp.marginStart = dp(12)
            filaColores.addView(muestra, lp)
            if (elegido) txtColor.text = Ajustes.NOMBRES_COLORES[i]
        }
    }

    private fun restablecer() {
        val e = prefs.edit()
        Ajustes.CLAVES_APARIENCIA.forEach { e.remove(it) }
        e.apply()
        for ((clave, par) in barras) {
            par.first.progress = prefs.getInt(clave, par.second)
        }
        marcarPosicion(findViewById(R.id.grupoPosicion))
        swRebote.isChecked = Ajustes.rebote(prefs)
        swCamara.isChecked = Ajustes.camaraActiva(prefs)
        crearMuestrasColor()
        actualizarPrevia()
        Toast.makeText(this, "Valores restablecidos", Toast.LENGTH_SHORT).show()
    }

    // ---- Vista previa ----

    private fun contenidoEjemplo() = ContenidoIsla(
        icono = applicationInfo.loadIcon(packageManager),
        iconoRedondo = false,
        titulo = "Mensaje de ejemplo",
        texto = "Así se verá una notificación en la isla",
    )

    private fun alternarPrevia() {
        animPrevia?.cancel()
        val expandir = progresoPrevia < 0.5f
        animPrevia = ValueAnimator.ofFloat(progresoPrevia, if (expandir) 1f else 0f).apply {
            duration = Ajustes.duracion(prefs, if (expandir) 420L else 320L)
            interpolator = if (expandir && Ajustes.rebote(prefs)) OvershootInterpolator(0.9f)
                           else DecelerateInterpolator(2f)
            addUpdateListener {
                progresoPrevia = it.animatedValue as Float
                actualizarPrevia()
            }
            start()
        }
    }

    /** Coloca la isla de la vista previa igual que la real, usando el ancho del marco. */
    private fun actualizarPrevia() {
        val anchoMarco = marco.width
        val altoMarco = marco.height
        if (anchoMarco == 0) return

        val t = progresoPrevia
        val anchoReposo = dp(Ajustes.anchoDp(prefs)).coerceAtMost(anchoMarco - dp(20))
        val altoReposo = dp(Ajustes.altoDp(prefs))
        val anchoExp = minOf(anchoMarco - dp(20), dp(380))
        val altoExp = dp(68)
        val w = (anchoReposo + (anchoExp - anchoReposo) * t).toInt().coerceAtLeast(1)
        val h = (altoReposo + (altoExp - altoReposo) * t).toInt().coerceAtLeast(1)

        val borde = dp(10)
        val lateral = dp(16)
        val x = when (Ajustes.posicion(prefs)) {
            Ajustes.POS_IZQUIERDA -> lateral
            Ajustes.POS_DERECHA -> anchoMarco - w - lateral
            Ajustes.POS_MANUAL -> {
                // Misma proporción que en la pantalla real.
                val pantallaDp = resources.displayMetrics.widthPixels / resources.displayMetrics.density
                val centroPx = Ajustes.centroXDp(prefs, pantallaDp.toInt()) / pantallaDp * anchoMarco
                centroPx.toInt() - w / 2
            }
            else -> (anchoMarco - w) / 2
        }.coerceIn(borde, (anchoMarco - w - borde).coerceAtLeast(borde))
        // La vista previa es más baja que la pantalla real: la distancia se reduce a la mitad.
        val y = (dp(Ajustes.margenSupDp(prefs)) / 2).coerceAtMost((altoMarco - h - dp(30)).coerceAtLeast(0))

        val lp = previa.layoutParams as FrameLayout.LayoutParams
        if (lp.width != w || lp.height != h || lp.leftMargin != x || lp.topMargin != y) {
            lp.width = w
            lp.height = h
            lp.leftMargin = x
            lp.topMargin = y
            lp.gravity = Gravity.TOP or Gravity.START
            previa.layoutParams = lp
        }
        previa.colorFondo = Ajustes.colorConOpacidad(prefs)
        previa.redondez = Ajustes.redondez(prefs)
        previa.progresoContenido = t.coerceIn(0f, 1f)
    }
}
