package com.example.attendance.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.attendance.databinding.ItemRowBinding

/** One line in a list: the item it represents plus the two text lines to display. */
data class RowItem<T>(val item: T, val title: String, val subtitle: String)

/** Generic single-section list used by most screens. */
class RowAdapter<T>(private val onClick: (T) -> Unit) : RecyclerView.Adapter<RowAdapter.VH>() {

    private var rows: List<RowItem<T>> = emptyList()

    fun submit(newRows: List<RowItem<T>>) {
        rows = newRows
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(ItemRowBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: VH, position: Int) {
        val row = rows[position]
        holder.binding.titleText.text = row.title
        holder.binding.subtitleText.text = row.subtitle
        holder.itemView.setOnClickListener { onClick(row.item) }
    }

    override fun getItemCount(): Int = rows.size

    class VH(val binding: ItemRowBinding) : RecyclerView.ViewHolder(binding.root)
}
