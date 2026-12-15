package com.example.ss2toolbox

import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.materialswitch.MaterialSwitch

class AppItem(val pkg: String, val label: String, val icon: Drawable, var enabled: Boolean)

class AppsAdapter(private val onToggle: (AppItem, Boolean) -> Unit) :
    RecyclerView.Adapter<AppsAdapter.VH>() {

    private var items: List<AppItem> = emptyList()

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val icon: ImageView = v.findViewById(R.id.appIcon)
        val name: TextView = v.findViewById(R.id.appName)
        val sw: MaterialSwitch = v.findViewById(R.id.appSwitch)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        holder.icon.setImageDrawable(item.icon)
        holder.name.text = item.label
        holder.sw.setOnCheckedChangeListener(null)
        holder.sw.isChecked = item.enabled
        holder.sw.setOnCheckedChangeListener { _, on ->
            item.enabled = on
            onToggle(item, on)
        }
        holder.itemView.setOnClickListener { holder.sw.toggle() }
    }

    fun submit(list: List<AppItem>) {
        items = list
        notifyDataSetChanged()
    }
}
