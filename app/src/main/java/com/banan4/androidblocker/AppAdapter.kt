package com.banan4.androidblocker

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.appcompat.widget.TooltipCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.banan4.androidblocker.databinding.ItemAppBinding

class AppAdapter(
    private val isBlocked: (String) -> Boolean,
    private val onToggle: (AppInfo, Boolean) -> Unit,
    private val onOpen: (AppInfo) -> Unit,
) : RecyclerView.Adapter<AppAdapter.Holder>() {

    private var items: List<AppInfo> = emptyList()

    fun submit(list: List<AppInfo>) {
        items = list
        notifyDataSetChanged()
    }

    override fun getItemCount() = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Holder(ItemAppBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Holder, position: Int) {
        val app = items[position]
        with(holder.b) {
            icon.setImageDrawable(app.icon)
            label.text = app.label
            pkg.text = if (app.usesInternet) app.packageName
            else root.context.getString(R.string.no_internet_permission, app.packageName)
            openApp.isVisible = app.canOpen
            val openLabel = root.context.getString(R.string.open_app, app.label)
            openApp.contentDescription = openLabel
            TooltipCompat.setTooltipText(openApp, openLabel)
            openApp.setOnClickListener { onOpen(app) }
            check.contentDescription = root.context.getString(R.string.block_switch, app.label)
            check.setOnCheckedChangeListener(null)
            check.isChecked = isBlocked(app.packageName)
            check.setOnCheckedChangeListener { _, checked -> onToggle(app, checked) }
            root.setOnClickListener { check.toggle() }
        }
    }

    class Holder(val b: ItemAppBinding) : RecyclerView.ViewHolder(b.root)
}
