package com.missngoc.mobile.ui.students

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.missngoc.mobile.R
import com.missngoc.mobile.databinding.ItemStudentBinding
import com.missngoc.mobile.util.formatScore

/** Used by the student list (tap to take photos) and the results screen (onClick = null). */
class StudentAdapter(private val onClick: ((StudentItem) -> Unit)?) :
    ListAdapter<StudentItem, StudentAdapter.ViewHolder>(DiffCallback) {

    class ViewHolder(val binding: ItemStudentBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemStudentBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        val context = holder.itemView.context
        val b = holder.binding
        b.name.text = item.fullName
        b.code.text = item.studentCode
        b.score.text = item.score?.let(::formatScore) ?: ""

        // Local photos matter more to the person holding the phone than the server's status
        val (text, color) = when {
            item.failedUploads > 0 -> context.getString(R.string.status_upload_failed) to R.color.status_error
            item.waitingUploads > 0 ->
                context.getString(R.string.status_waiting_upload, item.waitingUploads) to R.color.status_warn
            else -> context.getString(statusLabel(item.serverStatus)) to statusColor(item.serverStatus)
        }
        b.status.text = text
        b.status.setTextColor(ContextCompat.getColor(context, color))

        if (onClick != null) {
            holder.itemView.setOnClickListener { onClick.invoke(item) }
        } else {
            holder.itemView.setOnClickListener(null)
            holder.itemView.isClickable = false
        }
    }

    private object DiffCallback : DiffUtil.ItemCallback<StudentItem>() {
        override fun areItemsTheSame(oldItem: StudentItem, newItem: StudentItem) = oldItem.studentId == newItem.studentId
        override fun areContentsTheSame(oldItem: StudentItem, newItem: StudentItem) = oldItem == newItem
    }
}
