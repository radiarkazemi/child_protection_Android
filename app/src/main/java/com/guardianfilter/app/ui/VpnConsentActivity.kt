package com.guardianfilter.app.ui

import android.os.Bundle
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.guardianfilter.app.ProtectionController
import com.guardianfilter.app.R
import com.guardianfilter.app.vpn.FilterVpnService

/**
 * Shown when turning protection on from the Quick Settings tile if Android
 * still needs the one-time VPN consent dialog.
 */
class VpnConsentActivity : AppCompatActivity() {
    private val vpnPermission = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            FilterVpnService.start(this)
            ProtectionController.refreshTile(this)
            Toast.makeText(this, R.string.protection_on_toast, Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, R.string.vpn_permission_denied, Toast.LENGTH_LONG).show()
        }
        finish()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prepare = FilterVpnService.prepareIntent(this)
        if (prepare != null) {
            vpnPermission.launch(prepare)
        } else {
            FilterVpnService.start(this)
            ProtectionController.refreshTile(this)
            finish()
        }
    }
}
