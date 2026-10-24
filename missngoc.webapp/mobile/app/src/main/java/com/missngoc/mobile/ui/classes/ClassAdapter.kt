package com.missngoc.mobile.ui.classes

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.missngoc.mobile.R
import com.missngoc.mobile.data.local.entity.ClassEntity
import com.missngoc.mobile.databinding.ItemClassBinding

class ClassAdapter(private val onClick: (ClassEntity) -> Unit) :
    ListAdapter<ClassEntity, ClassAdapter.ViewHolder>(DiffCallback) {

    class ViewHolder(val binding: ItemClassBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemClassBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        val context = holder.itemView.context
        holder.binding.name.text = item.name
        val count = context.getString(R.string.student_count, item.studentCount)
        holder.binding.subtitle.text = listOfNotNull(item.level, count).joinToString(" · ")
        holder.itemView.setOnClickListener { onClick(item) }
    }

    private object DiffCallback : DiffUtil.ItemCallback<ClassEntity>() {
        override fun areItemsTheSame(oldItem: ClassEntity, newItem: ClassEntity) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: ClassEntity, newItem: ClassEntity) = oldItem == newItem
    }
}
