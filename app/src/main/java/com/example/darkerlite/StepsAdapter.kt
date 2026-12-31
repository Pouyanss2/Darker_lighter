package com.example.darkerlite

import android.content.Context
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.materialswitch.MaterialSwitch

class StepsAdapter(
    private val onToggle: (Int, Boolean) -> Unit,
    private val onMenu: (Int, View) -> Unit
) : RecyclerView.Adapter<StepsAdapter.VH>() {

    private var items: List<Step> = emptyList()

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val num: TextView = v.findViewById(R.id.tvStepNum)
        val title: TextView = v.findViewById(R.id.tvStepTitle)
        val sub: TextView = v.findViewById(R.id.tvStepSub)
        val sw: MaterialSwitch = v.findViewById(R.id.swStepOn)
        val menu: ImageView = v.findViewById(R.id.btnStepMenu)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_step, parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val s = items[position]
        val ctx = holder.itemView.context
        holder.num.text = (position + 1).toString()
        holder.title.text = titleOf(ctx, s)
        holder.sub.text = subOf(ctx, s)
        holder.sw.setOnCheckedChangeListener(null)
        holder.sw.isChecked = s.enabled
        holder.sw.setOnCheckedChangeListener { _, on ->
            val p = holder.bindingAdapterPosition
            if (p >= 0) onToggle(p, on)
        }
        holder.menu.setOnClickListener {
            val p = holder.bindingAdapterPosition
            if (p >= 0) onMenu(p, it)
        }
        holder.itemView.alpha = if (s.enabled) 1f else 0.55f
    }

    fun submit(list: List<Step>) {
        items = ArrayList(list)
        notifyDataSetChanged()
    }

    companion object {
        fun titleOf(ctx: Context, s: Step): String = ctx.getString(
            when (s.type) {
                Step.TAP -> R.string.cl_t_tap
                Step.HOLD -> R.string.cl_t_hold
                Step.DOUBLE -> R.string.cl_t_double
                Step.SWIPE -> R.string.cl_t_swipe
                Step.WAIT -> R.string.cl_t_wait
                else -> when (s.dir) {
                    0 -> R.string.cl_t_scroll_up
                    1 -> R.string.cl_t_scroll_down
                    2 -> R.string.cl_t_scroll_left
                    else -> R.string.cl_t_scroll_right
                }
            }
        )

        fun subOf(ctx: Context, s: Step): String {
            val parts = ArrayList<String>()
            if (s.type == Step.WAIT) {
                parts.add(ctx.getString(R.string.cl_sub_pause, if (s.wait >= 0) s.wait else 1000))
            } else if (s.wait >= 0) {
                parts.add(ctx.getString(R.string.cl_sub_wait, s.wait))
            } else {
                parts.add(ctx.getString(R.string.cl_sub_global))
            }
            if (s.repeat > 1) parts.add(ctx.getString(R.string.cl_sub_repeat, s.repeat))
            return parts.joinToString(" \u00B7 ")
        }
    }
}
