package com.example.venturetravels

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.RecyclerView
import com.example.venturetravels.R
import com.example.venturetravels.models.ChecklistItem

class ChecklistAdapter(
    private val onToggle: (ChecklistItem, Boolean) -> Unit,
    private val onEdit: (ChecklistItem) -> Unit,
    private val onDelete: (ChecklistItem) -> Unit
) : RecyclerView.Adapter<ChecklistAdapter.VH>() {

    private var items: List<ChecklistItem> = emptyList()

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val cb: CheckBox = v.findViewById(R.id.checklistCheckBox)
        val name: TextView = v.findViewById(R.id.checklistItemName)
        val btnEdit: ImageView = v.findViewById(R.id.btnEdit)
        val btnDelete: ImageView = v.findViewById(R.id.btnDelete)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_checklist_entry, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        holder.name.text = item.name
        holder.cb.setOnCheckedChangeListener(null)
        holder.cb.isChecked = item.checked

        holder.cb.setOnCheckedChangeListener { _, isChecked ->
            onToggle(item, isChecked)
        }
        holder.btnEdit.setOnClickListener { onEdit(item) }
        holder.btnDelete.setOnClickListener { onDelete(item) }
    }

    override fun getItemCount() = items.size

    fun submit(newItems: List<ChecklistItem>) {
        val diff = DiffUtil.calculateDiff(object : DiffUtil.Callback() {
            override fun getOldListSize() = items.size
            override fun getNewListSize() = newItems.size
            override fun areItemsTheSame(oldPos: Int, newPos: Int) =
                items[oldPos].id == newItems[newPos].id
            override fun areContentsTheSame(oldPos: Int, newPos: Int) =
                items[oldPos] == newItems[newPos]
        })
        items = newItems
        diff.dispatchUpdatesTo(this)
    }
}