package com.missngoc.mobile.ui.capture

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import coil.load
import com.missngoc.mobile.R
import com.missngoc.mobile.data.local.entity.PendingUpload
import com.missngoc.mobile.data.local.entity.UploadStatus
import com.missngoc.mobile.databinding.ItemPendingUploadBinding
import java.io.File

class PendingUploadAdapter(
    private val onRetry: (PendingUpload) -> Unit,
    private val onDelete: (PendingUpload) -> Unit,
) : ListAdapter<PendingUpload, PendingUploadAdapter.ViewHolder>(DiffCallback) {

    class ViewHolder(val binding: ItemPendingUploadBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(ItemPendingUploadBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        val context = holder.itemView.context
        val b = holder.binding
        val failed = item.status == UploadStatus.FAILED

        b.thumbnail.load(File(item.filePath))
        b.status.text = if (failed) {
            item.error ?: context.getString(R.string.status_upload_failed)
        } else {
            context.getString(R.string.upload_waiting)
        }
        b.status.setTextColor(ContextCompat.getColor(context, if (failed) R.color.status_error else R.color.status_warn))
        b.retry.isVisible = failed
        b.retry.setOnClickListener { onRetry(item) }
        b.delete.setOnClickListener { onDelete(item) }
    }

    private object DiffCallback : DiffUtil.ItemCallback<PendingUpload>() {
        override fun areItemsTheSame(oldItem: PendingUpload, newItem: PendingUpload) = oldItem._id == newItem._id
        override fun areContentsTheSame(oldItem: PendingUpload, newItem: PendingUpload) = oldItem == newItem
    }
}
