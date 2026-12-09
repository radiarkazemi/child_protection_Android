package com.guardianfilter.app.tile

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.Toast
import com.guardianfilter.app.GuardianApp
import com.guardianfilter.app.ProtectionController
import com.guardianfilter.app.R
import com.guardianfilter.app.ui.PinGateActivity
import com.guardianfilter.app.ui.SetupActivity

/**
 * Quick Settings tile (same section as Wi‑Fi / v2rayNG on One UI).
 *
 * - Protection ON  → tile looks active; tap asks for parent PIN, then turns OFF
 * - Protection OFF → tile looks inactive; tap turns ON without PIN
 */
class GuardianTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        ProtectionController.resumeIfNeeded(this)
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        val prefs = try {
            GuardianApp.instance.prefs
        } catch (_: Exception) {
            null
        }

        if (prefs == null || !prefs.setupComplete || !prefs.isPinSet()) {
            launchActivity(
                Intent(this, SetupActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                requestCode = 10
            )
            return
        }

        if (ProtectionController.isProtectionOn(this)) {
            ProtectionController.pendingTileAction = ProtectionController.ACTION_TURN_OFF
            launchActivity(
                Intent(this, PinGateActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    putExtra(PinGateActivity.EXTRA_MODE, PinGateActivity.MODE_TURN_OFF)
                },
                requestCode = 21
            )
        } else {
            unlockAndRun {
                ProtectionController.turnOn(this)
                updateTile()
                Toast.makeText(this, R.string.protection_on_toast, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun launchActivity(intent: Intent, requestCode: Int) {
        val pending = PendingIntent.getActivity(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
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

        val on = prefs?.setupComplete == true && ProtectionController.isProtectionOn(this)
        tile.state = when {
            prefs?.setupComplete != true -> Tile.STATE_INACTIVE
            on -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = when {
                prefs == null || !prefs.setupComplete -> getString(R.string.tile_subtitle_setup)
                prefs.isTemporarilyPaused() -> getString(R.string.tile_subtitle_paused_timer)
                on -> getString(R.string.tile_subtitle_on)
                else -> getString(R.string.tile_subtitle_off)
            }
        }
        tile.updateTile()
    }
}
