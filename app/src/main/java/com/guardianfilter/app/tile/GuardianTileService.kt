package com.guardianfilter.app.tile

import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.guardianfilter.app.GuardianApp
import com.guardianfilter.app.R
import com.guardianfilter.app.ui.PinGateActivity

/**
 * Clearly identified Quick Settings tile — primary parent access path
 * (no reliance on app-drawer shortcut after setup).
 */
class GuardianTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        val intent = Intent(this, PinGateActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val pending = android.app.PendingIntent.getActivity(
            this,
            0,
            intent,
            android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startActivityAndCollapse(pending)
        } else {
            @Suppress("DEPRECATION")
            unlockAndRun {
                startActivityAndCollapse(intent)
            }
        }
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        val prefs = try {
            GuardianApp.instance.prefs
        } catch (_: Exception) {
            null
        }
        tile.label = getString(R.string.tile_label)
        tile.contentDescription = getString(R.string.tile_content_description)
        tile.state = if (prefs?.setupComplete == true) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                prefs == null -> getString(R.string.tile_subtitle_setup)
                !prefs.setupComplete -> getString(R.string.tile_subtitle_setup)
                prefs.webFilterEnabled -> getString(R.string.tile_subtitle_on)
                else -> getString(R.string.tile_subtitle_paused)
            }
        }
        tile.updateTile()
    }
}
