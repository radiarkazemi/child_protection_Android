package com.guardianfilter.app.ui

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.guardianfilter.app.GuardianApp
import com.guardianfilter.app.R
import com.guardianfilter.app.data.AdultDomainList
import com.google.android.material.appbar.MaterialToolbar

class SiteListActivity : AppCompatActivity() {
    private lateinit var adapter: DomainAdapter
    private var allRows: List<DomainRow> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_site_list)

        findViewById<MaterialToolbar>(R.id.toolbar).apply {
            setNavigationOnClickListener { finish() }
            title = getString(R.string.site_list_title)
        }

        AdultDomainList.ensureLoaded(this)
        val prefs = GuardianApp.instance.prefs
        val builtin = AdultDomainList.domains(this).sorted()
        val custom = prefs.getCustomBlockedDomains().sorted()
        val allow = prefs.getAllowlistDomains()

        allRows = buildList {
            custom.forEach { add(DomainRow(it, getString(R.string.domain_custom), false)) }
            builtin.forEach {
                add(
                    DomainRow(
                        it,
                        getString(R.string.domain_builtin),
                        allow.any { a -> it == a || it.endsWith(".$a") }
                    )
                )
            }
        }

        findViewById<TextView>(R.id.siteListSummary).text =
            getString(R.string.site_list_summary, builtin.size, custom.size)

        val domainAdapter = DomainAdapter(allRows)
        adapter = domainAdapter
        val list = findViewById<RecyclerView>(R.id.siteList)
        list.layoutManager = LinearLayoutManager(this)
        list.adapter = domainAdapter

        findViewById<EditText>(R.id.searchSites).addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val q = s?.toString()?.trim()?.lowercase().orEmpty()
                val filtered = if (q.isBlank()) allRows else allRows.filter {
                    it.host.contains(q) || it.tag.lowercase().contains(q)
                }
                adapter.submit(filtered)
            }
        })
    }

    data class DomainRow(val host: String, val tag: String, val allowedOverride: Boolean)

    private class DomainAdapter(private var rows: List<DomainRow>) :
        RecyclerView.Adapter<DomainAdapter.Holder>() {

        fun submit(list: List<DomainRow>) {
            rows = list
            notifyDataSetChanged()
        }

        class Holder(view: View) : RecyclerView.ViewHolder(view) {
            val host: TextView = view.findViewById(R.id.domainHost)
            val tag: TextView = view.findViewById(R.id.domainTag)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_domain, parent, false)
            return Holder(v)
        }

        override fun getItemCount(): Int = rows.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            val row = rows[position]
            holder.host.text = row.host
            holder.tag.text = if (row.allowedOverride) {
                holder.itemView.context.getString(R.string.domain_allowlisted)
            } else {
                row.tag
            }
        }
    }
}
