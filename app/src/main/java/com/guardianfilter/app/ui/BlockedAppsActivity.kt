package com.guardianfilter.app.ui

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.guardianfilter.app.GuardianApp
import com.guardianfilter.app.R
import com.guardianfilter.app.admin.GuardianDeviceAdminReceiver
import com.guardianfilter.app.data.SuggestedApps
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton

class BlockedAppsActivity : AppCompatActivity() {
    private lateinit var adapter: AppAdapter
    private val selected = linkedSetOf<String>()
    private var allApps: List<AppRow> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_blocked_apps)

        findViewById<MaterialToolbar>(R.id.toolbar).apply {
            setNavigationOnClickListener { finish() }
            title = getString(R.string.blocked_apps_title)
        }

        val prefs = GuardianApp.instance.prefs
        selected.addAll(prefs.getBlockedPackages())

        allApps = loadInstalledLauncherApps()
        adapter = AppAdapter(allApps, selected)
        val list = findViewById<RecyclerView>(R.id.appList)
        list.layoutManager = LinearLayoutManager(this)
        list.adapter = adapter

        findViewById<TextView>(R.id.appCountHint).text =
            getString(R.string.installed_apps_count, allApps.size, selected.size)

        findViewById<EditText>(R.id.searchApps).addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                filterList(s?.toString().orEmpty())
            }
        })

        findViewById<MaterialButton>(R.id.btnSuggest).setOnClickListener {
            var added = 0
            allApps.forEach { row ->
                if (row.packageName in SuggestedApps.ALL_SUGGESTED && selected.add(row.packageName)) {
                    added++
                }
            }
            adapter.notifyDataSetChanged()
            refreshCount()
            Toast.makeText(
                this,
                getString(R.string.suggested_added, added),
                Toast.LENGTH_SHORT
            ).show()
        }

        findViewById<MaterialButton>(R.id.btnClearSelection).setOnClickListener {
            selected.clear()
            adapter.notifyDataSetChanged()
            refreshCount()
        }

        findViewById<MaterialButton>(R.id.btnSave).setOnClickListener {
            prefs.setBlockedPackages(selected.toSet())
            GuardianDeviceAdminReceiver.applyPackageSuspensions(
                this,
                selected.toSet(),
                prefs.appBlockEnabled && !prefs.isTemporarilyPaused()
            )
            Toast.makeText(this, R.string.saved, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun refreshCount() {
        findViewById<TextView>(R.id.appCountHint).text =
            getString(R.string.installed_apps_count, allApps.size, selected.size)
    }

    private fun filterList(query: String) {
        val q = query.trim().lowercase()
        val filtered = if (q.isBlank()) {
            allApps
        } else {
            allApps.filter {
                it.label.lowercase().contains(q) ||
                    it.packageName.lowercase().contains(q) ||
                    (it.category?.lowercase()?.contains(q) == true)
            }
        }
        adapter.submit(filtered)
    }

    /**
     * Show apps that actually appear on this phone (launcher entries),
     * including updated system apps like Chrome / Samsung Internet.
     */
    private fun loadInstalledLauncherApps(): List<AppRow> {
        val pm = packageManager
        val launch = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(launch, PackageManager.MATCH_ALL)
        val byPackage = linkedMapOf<String, AppRow>()
        for (ri in resolved) {
            val pkg = ri.activityInfo.packageName
            if (pkg == packageName) continue
            if (byPackage.containsKey(pkg)) continue
            val appInfo = try {
                pm.getApplicationInfo(pkg, 0)
            } catch (_: Exception) {
                continue
            }
            val label = ri.loadLabel(pm)?.toString()
                ?: appInfo.loadLabel(pm).toString()
            byPackage[pkg] = AppRow(
                packageName = pkg,
                label = label,
                icon = ri.loadIcon(pm) ?: appInfo.loadIcon(pm),
                category = SuggestedApps.categoryOf(pkg),
                suggested = pkg in SuggestedApps.ALL_SUGGESTED,
                system = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            )
        }
        return byPackage.values
            .sortedWith(
                compareByDescending<AppRow> { it.suggested }
                    .thenBy { it.label.lowercase() }
            )
    }

    data class AppRow(
        val packageName: String,
        val label: String,
        val icon: android.graphics.drawable.Drawable?,
        val category: String?,
        val suggested: Boolean,
        val system: Boolean
    )

    private inner class AppAdapter(
        private var apps: List<AppRow>,
        private val selected: MutableSet<String>
    ) : RecyclerView.Adapter<AppAdapter.Holder>() {

        fun submit(rows: List<AppRow>) {
            apps = rows
            notifyDataSetChanged()
        }

        inner class Holder(view: View) : RecyclerView.ViewHolder(view) {
            val icon: ImageView = view.findViewById(R.id.appIcon)
            val name: TextView = view.findViewById(R.id.appName)
            val pkg: TextView = view.findViewById(R.id.appPackage)
            val check: CheckBox = view.findViewById(R.id.appCheck)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_app, parent, false)
            return Holder(view)
        }

        override fun getItemCount(): Int = apps.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val app = apps[position]
            holder.icon.setImageDrawable(app.icon)
            holder.name.text = buildString {
                append(app.label)
                if (app.suggested) append("  ·  ")
                if (app.suggested) append(app.category ?: getString(R.string.suggested_tag))
            }
            holder.pkg.text = app.packageName
            holder.check.setOnCheckedChangeListener(null)
            holder.check.isChecked = selected.contains(app.packageName)
            holder.check.setOnCheckedChangeListener { _, isChecked ->
                if (isChecked) selected.add(app.packageName) else selected.remove(app.packageName)
                refreshCount()
            }
            holder.itemView.setOnClickListener {
                holder.check.isChecked = !holder.check.isChecked
            }
        }
    }
}
