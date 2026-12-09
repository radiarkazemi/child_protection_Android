package com.guardianfilter.app.ui

import android.os.Bundle
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.guardianfilter.app.GuardianApp
import com.guardianfilter.app.R
import com.guardianfilter.app.data.AdultDomainList
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton

class WebFilterActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_web_filter)

        findViewById<MaterialToolbar>(R.id.toolbar).apply {
            setNavigationOnClickListener { finish() }
            title = getString(R.string.web_filter_title)
        }

        val prefs = GuardianApp.instance.prefs
        val customInput = findViewById<EditText>(R.id.customDomains)
        val allowInput = findViewById<EditText>(R.id.allowDomains)
        customInput.setText(prefs.getCustomBlockedDomains().sorted().joinToString("\n"))
        allowInput.setText(prefs.getAllowlistDomains().sorted().joinToString("\n"))

        AdultDomainList.ensureLoaded(this)
        findViewById<TextView>(R.id.builtinCount).text =
            getString(R.string.builtin_domain_count, AdultDomainList.domains(this).size)

        findViewById<MaterialButton>(R.id.btnSave).setOnClickListener {
            prefs.setCustomBlockedDomains(parseDomains(customInput.text.toString()))
            prefs.setAllowlistDomains(parseDomains(allowInput.text.toString()))
            Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show()
            finish()
        }

        findViewById<MaterialButton>(R.id.btnTest).setOnClickListener {
            val sample = findViewById<EditText>(R.id.testUrl).text?.toString().orEmpty()
            val blocked = AdultDomainList.isBlockedUrl(
                sample,
                prefs.getCustomBlockedDomains(),
                prefs.getAllowlistDomains()
            )
            Toast.makeText(
                this,
                if (blocked) R.string.test_blocked else R.string.test_allowed,
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun parseDomains(raw: String): Set<String> =
        raw.lineSequence()
            .map { it.trim().lowercase().removePrefix("http://").removePrefix("https://") }
            .map { it.substringBefore("/").removePrefix("www.") }
            .filter { it.isNotBlank() && it.contains('.') }
            .toSet()
}
