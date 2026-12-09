package com.f7nagix7.isladinamica

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Botón de la isla en los ajustes rápidos: la enciende o la apaga. */
class IslaTile : TileService() {

    override fun onStartListening() {
        actualizar()
    }

    override fun onClick() {
        val p = Ajustes.prefs(this)
        p.edit().putBoolean(Ajustes.ISLA_ACTIVA, !Ajustes.islaActiva(p)).apply()
        actualizar()
    }

    private fun actualizar() {
        val t = qsTile ?: return
        t.state = if (Ajustes.islaActiva(Ajustes.prefs(this))) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.updateTile()
    }
}
