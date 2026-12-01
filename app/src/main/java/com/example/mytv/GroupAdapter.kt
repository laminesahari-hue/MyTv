package com.example.mytv

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

data class ChannelGroup(
    val name: String,
    val count: Int
)

class GroupAdapter(
    private var groups: MutableList<ChannelGroup>,
    private val onGroupSelected: (String) -> Unit
) : RecyclerView.Adapter<GroupAdapter.GroupViewHolder>() {

    var selectedPosition = 0
    var accentColor: String = "#0059B3"
    var focusColor: String = "#1E62D0"

    inner class GroupViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val root: LinearLayout = view.findViewById(R.id.groupRoot)
        val tvName: TextView = view.findViewById(R.id.tvGroupName)
        val tvCount: TextView = view.findViewById(R.id.tvGroupCount)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GroupViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_group, parent, false)
        return GroupViewHolder(view)
    }

    override fun onBindViewHolder(holder: GroupViewHolder, position: Int) {
        val group = groups[position]
        val isSelected = position == selectedPosition

        holder.tvName.text = group.name
        holder.tvCount.text = group.count.toString()

        if (isSelected) {
            holder.root.setBackgroundColor(Color.parseColor(accentColor))
            holder.tvName.setTextColor(Color.WHITE)
            holder.tvCount.setTextColor(Color.WHITE)
        } else {
            holder.root.setBackgroundColor(Color.TRANSPARENT)
            holder.tvName.setTextColor(Color.parseColor("#F1F5F9"))
            holder.tvCount.setTextColor(Color.parseColor("#93C5FD"))
        }

        holder.itemView.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) holder.root.setBackgroundColor(Color.parseColor(focusColor))
            else if (isSelected) holder.root.setBackgroundColor(Color.parseColor(accentColor))
            else holder.root.setBackgroundColor(Color.TRANSPARENT)
        }

        holder.itemView.setOnClickListener {
            val old = selectedPosition
            selectedPosition = position
            notifyItemChanged(old)
            notifyItemChanged(selectedPosition)
            onGroupSelected(group.name)
        }
    }

    fun updateGroups(newGroups: List<ChannelGroup>) {
        groups.clear()
        groups.addAll(newGroups)
        selectedPosition = 0
        notifyDataSetChanged()
    }

    override fun getItemCount(): Int = groups.size
}
