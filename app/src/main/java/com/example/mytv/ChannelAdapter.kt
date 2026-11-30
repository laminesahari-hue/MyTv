package com.example.mytv

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

data class Channel(
    val number: Int,
    val name: String,
    val badgeText: String,
    val badgeColor: String,
    val watermarkBrand: String,
    val watermarkCat: String,
    val nowTitle: String,
    val nowTime: String,
    val nextTitle: String,
    val nextTime: String,
    val duration: String,
    val techInfo: String,
    val streamUrl: String
)

class ChannelAdapter(
    private val channels: List<Channel>,
    private val onChannelSelected: (Int) -> Unit
) : RecyclerView.Adapter<ChannelAdapter.ChannelViewHolder>() {

    var selectedPosition = 7

    inner class ChannelViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val root: LinearLayout = view.findViewById(R.id.itemRoot)
        val tvNum: TextView = view.findViewById(R.id.tvChannelNum)
        val vDivider: View = view.findViewById(R.id.vDivider)
        val tvBadge: TextView = view.findViewById(R.id.tvChannelBadge)
        val tvName: TextView = view.findViewById(R.id.tvChannelName)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChannelViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_channel, parent, false)
        return ChannelViewHolder(view)
    }

    override fun onBindViewHolder(holder: ChannelViewHolder, position: Int) {
        val channel = channels[position]
        val isSelected = position == selectedPosition

        holder.tvNum.text = channel.number.toString()
        holder.tvBadge.text = channel.badgeText
        holder.tvBadge.setBackgroundColor(Color.parseColor(channel.badgeColor))
        holder.tvName.text = channel.name

        if (isSelected) {
            holder.root.setBackgroundColor(Color.parseColor("#0059B3"))
            holder.root.setPadding(24, 24, 24, 24)
            holder.vDivider.visibility = View.GONE
            holder.tvName.visibility = View.GONE
            holder.tvNum.textSize = 24f
            holder.tvNum.setTextColor(Color.WHITE)
        } else {
            holder.root.setBackgroundColor(Color.TRANSPARENT)
            holder.root.setPadding(24, 14, 24, 14)
            holder.vDivider.visibility = View.VISIBLE
            holder.tvName.visibility = View.VISIBLE
            holder.tvNum.textSize = 16f
            holder.tvNum.setTextColor(Color.parseColor("#CFD8E3"))
        }

        holder.itemView.setOnClickListener {
            selectIndex(position)
        }
    }

    fun selectIndex(newIndex: Int) {
        val validIndex = when {
            newIndex < 0 -> channels.size - 1
            newIndex >= channels.size -> 0
            else -> newIndex
        }
        val oldIndex = selectedPosition
        selectedPosition = validIndex
        notifyItemChanged(oldIndex)
        notifyItemChanged(selectedPosition)
        onChannelSelected(selectedPosition)
    }

    override fun getItemCount(): Int = channels.size
}
