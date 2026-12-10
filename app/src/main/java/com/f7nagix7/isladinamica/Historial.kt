package com.f7nagix7.isladinamica

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Últimas notificaciones mostradas por la isla (se guardan en los ajustes, máximo 40). */
object Historial {
    private const val CLAVE = "historial_json"
    private const val MAX = 40

    class Entrada(val paquete: String, val app: String, val titulo: String, val texto: String, val hora: Long)

    fun agregar(ctx: Context, e: Entrada) {
        val p = Ajustes.prefs(ctx)
        val lista = JSONArray()
        lista.put(JSONObject().put("p", e.paquete).put("a", e.app).put("t", e.titulo).put("x", e.texto).put("h", e.hora))
        val viejo = JSONArray(p.getString(CLAVE, "[]"))
        for (i in 0 until minOf(viejo.length(), MAX - 1)) lista.put(viejo.getJSONObject(i))
        p.edit().putString(CLAVE, lista.toString()).apply()
    }

    fun leer(ctx: Context): List<Entrada> {
        val a = runCatching { JSONArray(Ajustes.prefs(ctx).getString(CLAVE, "[]")) }.getOrNull() ?: return emptyList()
        return (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Entrada(o.optString("p"), o.optString("a"), o.optString("t"), o.optString("x"), o.optLong("h"))
        }
    }

    fun borrar(ctx: Context) {
        Ajustes.prefs(ctx).edit().remove(CLAVE).apply()
    }
}
