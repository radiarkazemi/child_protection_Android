package com.guardianfilter.app.block

import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.guardianfilter.app.R
import com.google.android.material.button.MaterialButton

class BlockOverlayActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_block_overlay)

        val reason = intent.getStringExtra(EXTRA_REASON)
            ?: getString(R.string.block_reason_generic)
        val pkg = intent.getStringExtra(EXTRA_PACKAGE).orEmpty()

        findViewById<TextView>(R.id.blockReason).text = reason
        findViewById<TextView>(R.id.blockPackage).text =
            if (pkg.isNotBlank()) getString(R.string.blocked_package_label, pkg) else ""

        findViewById<MaterialButton>(R.id.btnGoHome).setOnClickListener {
            val home = android.content.Intent(android.content.Intent.ACTION_MAIN).apply {
                addCategory(android.content.Intent.CATEGORY_HOME)
                flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(home)
            finish()
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Prevent dismissing by back; send home instead
        val home = android.content.Intent(android.content.Intent.ACTION_MAIN).apply {
            addCategory(android.content.Intent.CATEGORY_HOME)
            flags = android.content.Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(home)
        finish()
    }

    companion object {
        const val EXTRA_PACKAGE = "extra_package"
        const val EXTRA_REASON = "extra_reason"
    }
}
