package com.irfan.sokha.service

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.irfan.sokha.MainActivity
import com.irfan.sokha.assistant.SokhaEngine

/** Quick Settings tile: tap to start a session, tap again while active to stop it. */
class SokhaTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        val engine = SokhaEngine.get(this)
        if (engine.state.value.sessionActive) {
            engine.stopSession(engine.tr("কুইক সেটিংস টাইল থেকে সেশন বন্ধ করা হয়েছে।", "Session stopped from the Quick Settings tile."))
            refreshTile()
            return
        }
        val intent = Intent(this, MainActivity::class.java)
            .setAction(MainActivity.ACTION_START_SESSION)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                val pi = PendingIntent.getActivity(this, 21, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                startActivityAndCollapse(pi)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        } catch (e: Exception) {
            // If the activity cannot be opened, try starting the service session directly.
            engine.startSession(null)
        }
        refreshTile()
    }

    private fun refreshTile() {
        val tile: Tile = qsTile ?: return
        val active = SokhaEngine.get(this).state.value.sessionActive
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (active) "সখা বন্ধ" else "সখা"
        tile.updateTile()
    }
}
