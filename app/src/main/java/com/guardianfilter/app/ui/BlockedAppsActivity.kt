package com.guardianfilter.app.ui

import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.guardianfilter.app.GuardianApp
import com.guardianfilter.app.R
import com.guardianfilter.app.admin.GuardianDeviceAdminReceiver
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton

class BlockedAppsActivity : AppCompatActivity() {
    private lateinit var adapter: AppAdapter
    private val selected = linkedSetOf<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_blocked_apps)

        findViewById<MaterialToolbar>(R.id.toolbar).apply {
            setNavigationOnClickListener { finish() }
            title = getString(R.string.blocked_apps_title)
        }

        val prefs = GuardianApp.instance.prefs
        selected.addAll(prefs.getBlockedPackages())

        val apps = packageManager.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
            .filter { it.packageName != packageName }
            .sortedBy { it.loadLabel(packageManager).toString().lowercase() }

        val appAdapter = AppAdapter(apps, packageManager, selected)
        adapter = appAdapter
        val list = findViewById<RecyclerView>(R.id.appList)
        list.layoutManager = LinearLayoutManager(this)
        list.adapter = appAdapter

        findViewById<MaterialButton>(R.id.btnSave).setOnClickListener {
            prefs.setBlockedPackages(selected.toSet())
            GuardianDeviceAdminReceiver.applyPackageSuspensions(
                this,
                selected.toSet(),
                prefs.appBlockEnabled
            )
            finish()
        }
    }

    private class AppAdapter(
        private val apps: List<ApplicationInfo>,
        private val pm: PackageManager,
        private val selected: MutableSet<String>
    ) : RecyclerView.Adapter<AppAdapter.Holder>() {

        class Holder(view: View) : RecyclerView.ViewHolder(view) {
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
            holder.icon.setImageDrawable(app.loadIcon(pm))
            holder.name.text = app.loadLabel(pm)
            holder.pkg.text = app.packageName
            holder.check.setOnCheckedChangeListener(null)
            holder.check.isChecked = selected.contains(app.packageName)
            val toggle = {
                if (holder.check.isChecked) selected.add(app.packageName)
                else selected.remove(app.packageName)
            }
            holder.check.setOnCheckedChangeListener { _, _ -> toggle() }
            holder.itemView.setOnClickListener {
                holder.check.isChecked = !holder.check.isChecked
            }
        }
    }
}
