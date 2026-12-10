package com.f7nagix7.isladinamica

import android.Manifest
import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioGroup
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var prefs: SharedPreferences
    private lateinit var txtEstado: TextView
    private lateinit var btnAccesibilidad: Button
    private lateinit var txtEstadoNotif: TextView
    private lateinit var btnNotif: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = Ajustes.prefs(this)

        findViewById<TextView>(R.id.txtVersion).text = "Versión ${BuildConfig.VERSION_NAME}"

        // --- Permisos ---
        txtEstado = findViewById(R.id.txtEstado)
        btnAccesibilidad = findViewById(R.id.btnAccesibilidad)
        txtEstadoNotif = findViewById(R.id.txtEstadoNotif)
        btnNotif = findViewById(R.id.btnNotif)

        btnAccesibilidad.setOnClickListener {
            Toast.makeText(this, "Busca «Isla Dinámica» y actívalo", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        btnNotif.setOnClickListener {
            Toast.makeText(this, "Busca «Isla Dinámica» y permite el acceso", Toast.LENGTH_LONG).show()
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        findViewById<Button>(R.id.btnInfoApp).setOnClickListener {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.fromParts("package", packageName, null))
            )
        }

        // --- Isla ---
        configurarFila(
            R.id.filaIsla, "Mostrar la isla",
            "Enciende o apaga la isla sin quitar los permisos",
            Ajustes.ISLA_ACTIVA, Ajustes.islaActiva(prefs)
        )

        val grupo = findViewById<RadioGroup>(R.id.grupoModo)
        grupo.check(if (Ajustes.siempreVisible(prefs)) R.id.rbSiempre else R.id.rbActividad)
        grupo.setOnCheckedChangeListener { _, id ->
            val modo = if (id == R.id.rbSiempre) Ajustes.MODO_SIEMPRE else Ajustes.MODO_ACTIVIDAD
            prefs.edit().putString(Ajustes.MODO, modo).apply()
        }

        // --- Notificaciones ---
        configurarFila(
            R.id.filaNotif, "Mostrar notificaciones",
            "La isla se expande con el icono, el título y el mensaje. Tócala para abrir",
            Ajustes.NOTIF_ACTIVAS, Ajustes.notifActivas(prefs)
        )
        findViewById<Button>(R.id.btnPrueba).setOnClickListener { enviarPrueba() }

        // --- Eventos y reloj ---
        configurarFila(
            R.id.filaCarga, "Aviso al conectar el cargador",
            "Rayo y porcentaje de batería",
            Ajustes.EVENTO_CARGA, Ajustes.eventoCarga(prefs)
        )
        configurarFila(
            R.id.filaBateriaBaja, "Aviso de batería baja",
            "Cuando llega al 15 % y al 5 %",
            Ajustes.EVENTO_BATERIA_BAJA, Ajustes.eventoBateriaBaja(prefs)
        )
        configurarFila(
            R.id.filaReloj, "Mostrar temporizador y cronómetro",
            "El tiempo aparece en la isla mientras corre",
            Ajustes.RELOJ_ACTIVO, Ajustes.relojActivo(prefs)
        )
        // --- Descargas, historial y reglas ---
        configurarFila(
            R.id.filaDescargas, "Mostrar progreso de descargas",
            "Aviso al empezar, a la mitad y al terminar",
            Ajustes.DESCARGAS_ACTIVAS, Ajustes.descargasActivas(prefs)
        )
        findViewById<Button>(R.id.btnProbarIsla).setOnClickListener {
            startActivity(Intent(this, ProbarActivity::class.java))
        }
        findViewById<Button>(R.id.btnHistorial).setOnClickListener {
            startActivity(Intent(this, HistorialActivity::class.java))
        }

        // --- Llamadas ---
        configurarFila(
            R.id.filaLlamadas, "Mostrar llamadas",
            "Nombre y foto, contestar y colgar, duración",
            Ajustes.LLAMADAS_ACTIVAS, Ajustes.llamadasActivas(prefs)
        )
        findViewById<Button>(R.id.btnPermisosLlamadas).setOnClickListener {
            requestPermissions(permisosLlamadas().toTypedArray(), PEDIR_LLAMADAS)
        }

        // --- Eventos del sistema: un interruptor por evento ---
        val cont = findViewById<LinearLayout>(R.id.contenedorEventos)
        for (ev in Ajustes.EVENTOS_SIS) {
            val fila = layoutInflater.inflate(R.layout.fila_interruptor, cont, false)
            cont.addView(fila)
            fila.id = View.generateViewId()
            configurarFila(fila.id, ev.titulo, ev.desc, ev.clave, Ajustes.eventoSis(prefs, ev.clave))
        }

        findViewById<Button>(R.id.btnReloj).setOnClickListener {
            startActivity(Intent(this, RelojActivity::class.java))
        }

        // --- Música ---
        configurarFila(
            R.id.filaMusica, "Mostrar música",
            "Portada, canción y controles de lo que está sonando",
            Ajustes.MUSICA_ACTIVA, Ajustes.musicaActiva(prefs)
        )

        findViewById<Button>(R.id.btnPersonalizar).setOnClickListener {
            startActivity(Intent(this, PersonalizarActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        actualizarEstado()
        mostrarAppsEmergentes()
    }

    // ---- Apps con ventana emergente (notificación doble) ----

    private fun mostrarAppsEmergentes() {
        val lista = findViewById<LinearLayout>(R.id.listaEmergentes)
        lista.removeAllViews()
        val apps = Ajustes.appsEmergentes(prefs)
            .filter { esInstalada(it) }
            .sortedBy { nombreApp(it).lowercase() }
        findViewById<View>(R.id.txtSinEmergentes).visibility =
            if (apps.isEmpty()) View.VISIBLE else View.GONE

        for (paquete in apps) {
            val fila = layoutInflater.inflate(R.layout.fila_app, lista, false)
            fila.findViewById<ImageView>(R.id.appIcono)
                .setImageDrawable(runCatching { packageManager.getApplicationIcon(paquete) }.getOrNull())
            fila.findViewById<TextView>(R.id.appNombre).text = nombreApp(paquete)
            fila.findViewById<Button>(R.id.appAjustar).setOnClickListener {
                abrirAjustesNotificacion(paquete)
            }
            fila.findViewById<View>(R.id.appQuitar).setOnClickListener {
                val nuevas = Ajustes.appsEmergentes(prefs) - paquete
                prefs.edit().putStringSet(Ajustes.APPS_EMERGENTES, nuevas).apply()
                mostrarAppsEmergentes()
            }
            lista.addView(fila)
        }
    }

    private fun abrirAjustesNotificacion(paquete: String) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, paquete)
        val alterno = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
            .setData(Uri.fromParts("package", paquete, null))
        runCatching { startActivity(intent) }.onFailure { runCatching { startActivity(alterno) } }
    }

    private fun esInstalada(paquete: String) =
        runCatching { packageManager.getApplicationInfo(paquete, 0) }.isSuccess

    private fun nombreApp(paquete: String): String = runCatching {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(paquete, 0)).toString()
    }.getOrDefault(paquete)

    private fun configurarFila(idFila: Int, titulo: String, desc: String, clave: String, valor: Boolean) {
        val fila = findViewById<View>(idFila)
        fila.findViewById<TextView>(R.id.filaTitulo).text = titulo
        fila.findViewById<TextView>(R.id.filaDesc).text = desc
        val sw = fila.findViewById<Switch>(R.id.filaSwitch)
        sw.isChecked = valor
        sw.setOnCheckedChangeListener { _, activo -> prefs.edit().putBoolean(clave, activo).apply() }
        fila.setOnClickListener { sw.toggle() }
    }

    private fun permisosLlamadas(): List<String> = buildList {
        add(Manifest.permission.READ_PHONE_STATE)
        add(Manifest.permission.READ_CALL_LOG)
        add(Manifest.permission.READ_CONTACTS)
        add(Manifest.permission.ANSWER_PHONE_CALLS)
        if (Build.VERSION.SDK_INT >= 31) add(Manifest.permission.BLUETOOTH_CONNECT)
    }

    private fun actualizarEstado() {
        val faltan = permisosLlamadas().count { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        findViewById<TextView>(R.id.txtPermisosLlamadas).text =
            if (faltan == 0) "● Permisos concedidos" else "○ Faltan $faltan permisos (teléfono, contactos, registro, contestar llamadas y Bluetooth)"

        val acc = IslaAccessibilityService.estaActivado(this)
        txtEstado.text = if (acc) "● Accesibilidad: activa (la isla funciona)"
                         else "○ Accesibilidad: inactiva (necesaria para ver la isla)"
        btnAccesibilidad.text = if (acc) "Abrir ajustes de Accesibilidad" else "Activar en Accesibilidad"

        val notif = NotificacionesService.tieneAcceso(this)
        txtEstadoNotif.text = if (notif) "● Acceso a notificaciones: permitido"
                              else "○ Acceso a notificaciones: sin permiso"
        btnNotif.text = if (notif) "Abrir acceso a notificaciones" else "Permitir acceso a notificaciones"
    }

    // ---- Notificación de prueba: recorre el camino real (sistema → servicio → isla) ----

    private fun enviarPrueba() {
        if (!IslaAccessibilityService.estaActivado(this)) {
            Toast.makeText(this, "Primero activa la isla en Accesibilidad", Toast.LENGTH_LONG).show()
            return
        }
        if (!NotificacionesService.tieneAcceso(this)) {
            Toast.makeText(this, "Primero permite el acceso a notificaciones", Toast.LENGTH_LONG).show()
            return
        }
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), PEDIR_NOTIF)
            return
        }

        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(
                NotificacionesService.CANAL_PRUEBA, "Pruebas", NotificationManager.IMPORTANCE_DEFAULT
            )
        )
        val n = Notification.Builder(this, NotificacionesService.CANAL_PRUEBA)
            .setSmallIcon(R.drawable.ic_isla_frente)
            .setContentTitle("Isla Dinámica")
            .setContentText("¡Funciona! Esta es una notificación de prueba")
            .setAutoCancel(true)
            .build()
        nm.notify(System.currentTimeMillis().toInt(), n)
        // Se va al inicio para ver la isla sobre otra pantalla.
        moveTaskToBack(true)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PEDIR_LLAMADAS) actualizarEstado()
        if (requestCode == PEDIR_NOTIF && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            enviarPrueba()
        }
    }

    companion object {
        private const val PEDIR_NOTIF = 10
        private const val PEDIR_LLAMADAS = 11
    }
}
