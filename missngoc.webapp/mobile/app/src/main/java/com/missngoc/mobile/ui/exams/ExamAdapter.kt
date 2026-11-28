package com.missngoc.mobile.ui.exams

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.missngoc.mobile.R
import com.missngoc.mobile.data.local.entity.ExamEntity
import com.missngoc.mobile.databinding.ItemExamBinding
import com.missngoc.mobile.util.formatDate

class ExamAdapter(private val onClick: (ExamEntity) -> Unit) :
    ListAdapter<ExamEntity, ExamAdapter.ViewHolder>(DiffCallback) {

    class ViewHolder(val binding: ItemExamBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemExamBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        val context = holder.itemView.context
        val manual = item.gradingMode == "MANUAL"
        holder.binding.title.text = item.title
        holder.binding.subtitle.text = if (manual) {
            formatDate(item.examDate)
        } else {
            context.getString(R.string.exam_subtitle, formatDate(item.examDate), item.questionCount)
        }
        holder.binding.manualBadge.isVisible = manual
        holder.itemView.alpha = if (manual) 0.6f else 1f
        holder.itemView.setOnClickListener { onClick(item) }
    }

    private object DiffCallback : DiffUtil.ItemCallback<ExamEntity>() {
        override fun areItemsTheSame(oldItem: ExamEntity, newItem: ExamEntity) = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: ExamEntity, newItem: ExamEntity) = oldItem == newItem
    }
}
