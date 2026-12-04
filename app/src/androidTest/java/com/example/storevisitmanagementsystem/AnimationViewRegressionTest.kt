package com.example.storevisitmanagementsystem

import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import androidx.core.view.descendants
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.storevisitmanagementsystem.data.local.db.entity.PhotoEvidenceEntity
import com.example.storevisitmanagementsystem.data.local.db.entity.TaskEntity
import com.example.storevisitmanagementsystem.databinding.ActivityTaskDetailBinding
import com.example.storevisitmanagementsystem.ui.task.PhotoAdapter
import com.example.storevisitmanagementsystem.ui.task.TaskAdapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AnimationViewRegressionTest {
    @Test
    fun rebindingAndRecyclingRemoveTaskAndPhotoAnimationProperties() {
        onMain { context ->
            val parent = RecyclerView(context).apply {
                layoutManager = LinearLayoutManager(context)
            }
            val taskAdapter = TaskAdapter(onTaskClick = {}, onCompleteToggle = {})
            val taskHolder = taskAdapter.onCreateViewHolder(parent, 0)
            val task = TaskEntity("first-task", "store", "user", "Audit", "", createdAt = "", updatedAt = "")
            taskHolder.bind(task.copy(syncStatus = "SYNCED"), 0)
            val taskIcon = taskHolder.itemView.findViewById<View>(R.id.ivSyncStatusIcon)
            distort(taskIcon)
            taskHolder.bind(task.copy(taskId = "second-task", syncStatus = "SYNC_FAILED"), 0)
            assertReset(taskIcon)
            distort(taskHolder.itemView)
            taskAdapter.onViewRecycled(taskHolder)
            assertReset(taskHolder.itemView)

            val photoAdapter = PhotoAdapter {}
            val photoHolder = photoAdapter.onCreateViewHolder(parent, 0)
            val photo = PhotoEvidenceEntity("first-photo", task.taskId, "user", "", createdAt = "")
            photoHolder.bind(photo.copy(uploadStatus = "UPLOADED"))
            val photoIcon = photoHolder.itemView.findViewById<View>(R.id.ivUploadStatusIcon)
            distort(photoIcon)
            photoHolder.bind(photo.copy(photoId = "second-photo", uploadStatus = "UPLOAD_FAILED"))
            assertReset(photoIcon)
            distort(photoHolder.itemView)
            photoAdapter.onViewRecycled(photoHolder)
            assertReset(photoHolder.itemView)
        }
    }

    @Test
    fun taskDetailHasNoUnsupportedManualRetryControl() {
        onMain { context ->
            val root = ActivityTaskDetailBinding.inflate(LayoutInflater.from(context)).root
            val buttons = root.descendants.filterIsInstance<Button>().map { it.text.toString() }.toList()
            assertFalse(buttons.any { it.contains("retry", ignoreCase = true) })
        }
    }

    private fun onMain(block: (ContextThemeWrapper) -> Unit) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            block(ContextThemeWrapper(instrumentation.targetContext, R.style.Theme_StoreVisitManagementSystem))
        }
    }

    private fun distort(view: View) {
        view.scaleX = 1.3f
        view.scaleY = 1.3f
        view.alpha = 0.3f
        view.translationY = 12f
        view.rotation = 45f
    }

    private fun assertReset(view: View) {
        assertEquals(1f, view.scaleX, 0f)
        assertEquals(1f, view.scaleY, 0f)
        assertEquals(1f, view.alpha, 0f)
        assertEquals(0f, view.translationY, 0f)
        assertEquals(0f, view.rotation, 0f)
    }
}
