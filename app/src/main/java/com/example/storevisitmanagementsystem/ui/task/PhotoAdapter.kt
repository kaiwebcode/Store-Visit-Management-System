package com.example.storevisitmanagementsystem.ui.task

import android.graphics.Color
import android.graphics.BitmapFactory
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.storevisitmanagementsystem.R
import com.example.storevisitmanagementsystem.data.local.db.entity.PhotoEvidenceEntity
import com.example.storevisitmanagementsystem.databinding.ItemPhotoBinding
import com.example.storevisitmanagementsystem.util.AnimationUtils.pulseScale
import com.example.storevisitmanagementsystem.util.AnimationUtils.resetAnimationState
import com.example.storevisitmanagementsystem.util.AnimationUtils.setSyncingRotation
import com.example.storevisitmanagementsystem.util.AnimationUtils.setupPressScaleFeedback
import java.io.File

class PhotoAdapter(
    private val onPhotoClick: (PhotoEvidenceEntity) -> Unit
) : ListAdapter<PhotoEvidenceEntity, PhotoAdapter.PhotoViewHolder>(DiffCallback) {

    private val seenPhotoIds = HashSet<String>()
    private val previousPhotoSyncStates = HashMap<String, String>()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PhotoViewHolder {
        val binding = ItemPhotoBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return PhotoViewHolder(binding)
    }

    override fun onBindViewHolder(holder: PhotoViewHolder, position: Int) {
        val item = getItem(position)
        holder.bind(item)
    }

    override fun onViewRecycled(holder: PhotoViewHolder) {
        holder.resetState()
        super.onViewRecycled(holder)
    }

    inner class PhotoViewHolder(private val binding: ItemPhotoBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun resetState() {
            binding.cardPhoto.resetAnimationState()
            binding.ivUploadStatusIcon.setSyncingRotation(false)
            binding.ivUploadStatusIcon.resetAnimationState()
        }

        fun bind(photo: PhotoEvidenceEntity) {
            resetState()
            val file = File(photo.localFilePath)
            if (file.exists()) {
                val bitmap = BitmapFactory.decodeFile(file.absolutePath)
                if (bitmap != null) {
                    binding.ivPhotoThumbnail.setImageBitmap(bitmap)
                } else {
                    binding.ivPhotoThumbnail.setImageResource(R.drawable.ic_photo)
                }
            } else {
                binding.ivPhotoThumbnail.setImageResource(R.drawable.ic_photo)
            }

            val oldState = previousPhotoSyncStates[photo.photoId]
            val newState = photo.uploadStatus.uppercase()
            previousPhotoSyncStates[photo.photoId] = newState

            when (newState) {
                "UPLOADING", "SYNCING" -> {
                    binding.ivUploadStatusIcon.setImageResource(R.drawable.ic_sync)
                    binding.ivUploadStatusIcon.setColorFilter(Color.parseColor("#1685FF"))
                    binding.ivUploadStatusIcon.setSyncingRotation(true)
                    binding.tvUploadStatus.text = "SYNCING"
                    binding.tvUploadStatus.setTextColor(Color.parseColor("#1685FF"))
                }
                "UPLOADED", "SYNCED" -> {
                    binding.ivUploadStatusIcon.setImageResource(R.drawable.ic_check)
                    binding.ivUploadStatusIcon.setColorFilter(Color.parseColor("#34D399"))
                    binding.ivUploadStatusIcon.setSyncingRotation(false)
                    binding.tvUploadStatus.text = "SYNCED"
                    binding.tvUploadStatus.setTextColor(Color.parseColor("#34D399"))

                    if (oldState == "UPLOADING" || oldState == "PENDING_UPLOAD") {
                        binding.ivUploadStatusIcon.pulseScale(1.3f, 200L)
                    }
                }
                "UPLOAD_FAILED", "FAILED" -> {
                    binding.ivUploadStatusIcon.setImageResource(R.drawable.ic_error)
                    binding.ivUploadStatusIcon.setColorFilter(Color.parseColor("#F87171"))
                    binding.ivUploadStatusIcon.setSyncingRotation(false)
                    binding.tvUploadStatus.text = "FAILED"
                    binding.tvUploadStatus.setTextColor(Color.parseColor("#F87171"))
                }
                else -> { // PENDING
                    binding.ivUploadStatusIcon.setImageResource(R.drawable.ic_clock)
                    binding.ivUploadStatusIcon.setColorFilter(Color.parseColor("#FBBF24"))
                    binding.ivUploadStatusIcon.setSyncingRotation(false)
                    binding.tvUploadStatus.text = "PENDING"
                    binding.tvUploadStatus.setTextColor(Color.parseColor("#FBBF24"))
                }
            }

            if (seenPhotoIds.add(photo.photoId)) {
                binding.cardPhoto.pulseScale(1.05f, 180L)
            }

            binding.cardPhoto.setupPressScaleFeedback(onSingleClick = {
                onPhotoClick(photo)
            })
        }
    }

    object DiffCallback : DiffUtil.ItemCallback<PhotoEvidenceEntity>() {
        override fun areItemsTheSame(oldItem: PhotoEvidenceEntity, newItem: PhotoEvidenceEntity): Boolean {
            return oldItem.photoId == newItem.photoId
        }

        override fun areContentsTheSame(oldItem: PhotoEvidenceEntity, newItem: PhotoEvidenceEntity): Boolean {
            return oldItem == newItem
        }
    }
}
