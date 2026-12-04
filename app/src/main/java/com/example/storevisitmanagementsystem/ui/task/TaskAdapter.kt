package com.example.storevisitmanagementsystem.ui.task

import android.graphics.Color
import android.graphics.Paint
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.storevisitmanagementsystem.R
import com.example.storevisitmanagementsystem.data.local.db.entity.TaskEntity
import com.example.storevisitmanagementsystem.databinding.ItemTaskBinding
import com.example.storevisitmanagementsystem.util.AnimationUtils.animateItemEntrance
import com.example.storevisitmanagementsystem.util.AnimationUtils.pulseScale
import com.example.storevisitmanagementsystem.util.AnimationUtils.resetAnimationState
import com.example.storevisitmanagementsystem.util.AnimationUtils.setSyncingRotation
import com.example.storevisitmanagementsystem.util.AnimationUtils.setupPressScaleFeedback

class TaskAdapter(
    private val onTaskClick: (TaskEntity) -> Unit,
    private val onCompleteToggle: (TaskEntity) -> Unit,
    private val photoCountProvider: ((taskId: String, callback: (Int) -> Unit) -> Unit)? = null
) : ListAdapter<TaskEntity, TaskAdapter.TaskViewHolder>(DiffCallback) {

    private val seenTaskIds = HashSet<String>()
    private val previousSyncStates = HashMap<String, String>()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TaskViewHolder {
        val binding = ItemTaskBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return TaskViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TaskViewHolder, position: Int) {
        val item = getItem(position)
        holder.bind(item, position)
    }

    override fun onViewRecycled(holder: TaskViewHolder) {
        holder.resetState()
        super.onViewRecycled(holder)
    }

    inner class TaskViewHolder(private val binding: ItemTaskBinding) :
        RecyclerView.ViewHolder(binding.root) {

        private var boundTaskId: String? = null

        fun resetState() {
            boundTaskId = null
            binding.cardTask.resetAnimationState()
            binding.ivSyncStatusIcon.setSyncingRotation(false)
            binding.ivSyncStatusIcon.resetAnimationState()
            binding.btnCompleteToggle.resetAnimationState()
        }

        fun bind(task: TaskEntity, position: Int) {
            binding.cardTask.resetAnimationState()
            binding.btnCompleteToggle.resetAnimationState()
            binding.ivSyncStatusIcon.setSyncingRotation(false)
            binding.ivSyncStatusIcon.resetAnimationState()
            binding.tvTaskTitle.text = task.title
            binding.tvTaskDescription.text = task.description.ifBlank { "No description provided." }
            binding.tvCategoryBadge.text = task.category
            binding.tvPriorityBadge.text = task.priority

            // Sync State Indicator & Animation Logic
            val oldSyncState = previousSyncStates[task.taskId]
            val newSyncState = task.syncDisplayStatus()
            previousSyncStates[task.taskId] = newSyncState

            when (newSyncState) {
                "SYNCING" -> {
                    binding.ivSyncStatusIcon.setImageResource(R.drawable.ic_sync)
                    binding.ivSyncStatusIcon.setColorFilter(Color.parseColor("#1685FF"))
                    binding.ivSyncStatusIcon.setSyncingRotation(true)
                    binding.tvStatusText.text = "${task.status} | SYNCING"
                    binding.tvStatusText.setTextColor(Color.parseColor("#1685FF"))
                }
                "SYNCED" -> {
                    binding.ivSyncStatusIcon.setImageResource(R.drawable.ic_check)
                    binding.ivSyncStatusIcon.setColorFilter(Color.parseColor("#34D399"))
                    binding.ivSyncStatusIcon.setSyncingRotation(false)
                    binding.tvStatusText.text = "${task.status} | SYNCED"
                    binding.tvStatusText.setTextColor(Color.parseColor("#34D399"))

                    if (oldSyncState == "SYNCING" || oldSyncState == "PENDING") {
                        binding.ivSyncStatusIcon.pulseScale(1.3f, 200L)
                    }
                }
                "FAILED" -> {
                    binding.ivSyncStatusIcon.setImageResource(R.drawable.ic_error)
                    binding.ivSyncStatusIcon.setColorFilter(Color.parseColor("#F87171"))
                    binding.ivSyncStatusIcon.setSyncingRotation(false)
                    binding.tvStatusText.text = "${task.status} | FAILED"
                    binding.tvStatusText.setTextColor(Color.parseColor("#F87171"))
                }
                else -> { // PENDING
                    binding.ivSyncStatusIcon.setImageResource(R.drawable.ic_clock)
                    binding.ivSyncStatusIcon.setColorFilter(Color.parseColor("#FBBF24"))
                    binding.ivSyncStatusIcon.setSyncingRotation(false)
                    binding.tvStatusText.text = "${task.status} | PENDING"
                    binding.tvStatusText.setTextColor(Color.parseColor("#FBBF24"))
                }
            }

            // Priority Badge Colors
            val priorityColor = when (task.priority.uppercase()) {
                "HIGH" -> Color.parseColor("#F87171")
                "MEDIUM" -> Color.parseColor("#FBBF24")
                "LOW" -> Color.parseColor("#60A5FA")
                else -> Color.parseColor("#A8B5C8")
            }
            binding.tvPriorityBadge.setTextColor(priorityColor)

            // Completion Toggle State & Strike-through Title
            val isCompleted = task.status.uppercase() == "COMPLETED"
            if (isCompleted) {
                binding.btnCompleteToggle.setImageResource(R.drawable.ic_check_circle)
                binding.btnCompleteToggle.setColorFilter(Color.parseColor("#34D399")) // sv_success
                binding.tvTaskTitle.paintFlags = binding.tvTaskTitle.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG
            } else {
                binding.btnCompleteToggle.setImageResource(R.drawable.ic_clock)
                binding.btnCompleteToggle.setColorFilter(Color.parseColor("#A8B5C8")) // sv_muted
                binding.tvTaskTitle.paintFlags = binding.tvTaskTitle.paintFlags and Paint.STRIKE_THRU_TEXT_FLAG.inv()
            }

            if (boundTaskId != task.taskId) binding.tvPhotoCount.text = "0"
            boundTaskId = task.taskId
            photoCountProvider?.invoke(task.taskId) { count ->
                if (boundTaskId == task.taskId) binding.tvPhotoCount.text = count.toString()
            }

            // Entrance animation (played only once per task ID)
            if (seenTaskIds.add(task.taskId)) {
                binding.cardTask.animateItemEntrance(position)
            }

            // Press & Release feedback
            binding.btnCompleteToggle.setupPressScaleFeedback(onSingleClick = {
                binding.btnCompleteToggle.pulseScale(1.25f, 180L)
                onCompleteToggle(task)
            })

            binding.cardTask.setupPressScaleFeedback(onSingleClick = {
                onTaskClick(task)
            })
        }
    }

    object DiffCallback : DiffUtil.ItemCallback<TaskEntity>() {
        override fun areItemsTheSame(oldItem: TaskEntity, newItem: TaskEntity): Boolean {
            return oldItem.taskId == newItem.taskId
        }

        override fun areContentsTheSame(oldItem: TaskEntity, newItem: TaskEntity): Boolean {
            return oldItem == newItem
        }
    }
}

internal fun TaskEntity.syncDisplayStatus(): String = when (syncStatus.uppercase()) {
    "SYNCED" -> "SYNCED"
    "SYNCING" -> "SYNCING"
    "SYNC_FAILED" -> "FAILED"
    else -> "PENDING"
}
