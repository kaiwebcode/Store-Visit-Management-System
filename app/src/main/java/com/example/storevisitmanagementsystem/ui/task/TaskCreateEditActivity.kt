package com.example.storevisitmanagementsystem.ui.task

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.storevisitmanagementsystem.data.local.db.AppDatabase
import com.example.storevisitmanagementsystem.data.local.preferences.TokenManagerImpl
import com.example.storevisitmanagementsystem.data.remote.api.ApiClient
import com.example.storevisitmanagementsystem.data.repository.AuthRepositoryImpl
import com.example.storevisitmanagementsystem.data.repository.PhotoRepositoryImpl
import com.example.storevisitmanagementsystem.data.repository.TaskRepositoryImpl
import com.example.storevisitmanagementsystem.data.repository.StoreRepositoryImpl
import com.example.storevisitmanagementsystem.data.repository.PreferencesAssignedStoreCache
import com.example.storevisitmanagementsystem.databinding.ActivityTaskCreateEditBinding
import com.example.storevisitmanagementsystem.ui.auth.LoginActivity
import com.example.storevisitmanagementsystem.util.Constants
import com.example.storevisitmanagementsystem.util.ImageStorageManager
import com.example.storevisitmanagementsystem.util.Resource
import com.example.storevisitmanagementsystem.ui.AnimatedActivity
import com.example.storevisitmanagementsystem.sync.SyncManager
import com.example.storevisitmanagementsystem.util.AnimationUtils.animateAlpha
import com.example.storevisitmanagementsystem.util.AnimationUtils.animateEntrance
import com.example.storevisitmanagementsystem.util.AnimationUtils.isAnimationEnabled
import com.example.storevisitmanagementsystem.util.AnimationUtils.waitForFeedback
import com.example.storevisitmanagementsystem.util.AnimationUtils.pulseScale
import com.example.storevisitmanagementsystem.util.AnimationUtils.setupPressScaleFeedback
import com.example.storevisitmanagementsystem.util.AnimationUtils.shake
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.launch

class TaskCreateEditActivity : AnimatedActivity() {

    private lateinit var binding: ActivityTaskCreateEditBinding

    private var storeId: String = ""
    private var taskId: String? = null
    private var taskLoaded = false
    private val editor: TaskEditorViewModel by viewModels()

    private val storeRepository by lazy {
        StoreRepositoryImpl(
            ApiClient.getApiService(applicationContext),
            TokenManagerImpl(applicationContext),
            PreferencesAssignedStoreCache(applicationContext)
        )
    }

    private val taskRepository by lazy {
        val appDb = AppDatabase.getInstance(applicationContext)
        TaskRepositoryImpl(appDb.taskDao(), appDb)
    }

    private val viewModel: TaskViewModel by viewModels {
        val appDb = AppDatabase.getInstance(applicationContext)
        val tokenManager = TokenManagerImpl(applicationContext)
        val apiService = ApiClient.getApiService(applicationContext)
        val authRepo = AuthRepositoryImpl(apiService, tokenManager)
        val imageStorageManager = ImageStorageManager(applicationContext)
        val photoRepo = PhotoRepositoryImpl(appDb.photoEvidenceDao(), appDb, imageStorageManager)
        TaskViewModel.Factory(taskRepository, photoRepo, authRepo)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTaskCreateEditBinding.inflate(layoutInflater)
        setContentView(binding.root)
        binding.root.applyTaskWindowInsets()

        storeId = intent.getStringExtra(Constants.EXTRA_STORE_ID) ?: ""
        taskId = intent.getStringExtra(Constants.EXTRA_TASK_ID)?.takeIf { it.isNotBlank() }

        setupListeners()
        observeSave()
        taskId?.let { id ->
            binding.tvScreenTitle.text = "Edit Task"
            loadTaskDetails(id, restoreDraft = savedInstanceState?.getBoolean(STATE_TASK_LOADED) == true)
        }

        if (savedInstanceState == null && taskId == null) {
            playFormEntranceAnimation()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_TASK_LOADED, taskLoaded)
    }

    private fun playFormEntranceAnimation() {
        val views = listOf(
            binding.etTitle,
            binding.etDescription,
            binding.chipGroupCategory,
            binding.chipGroupPriority,
            binding.btnSaveTask
        )

        views.forEachIndexed { index, view ->
            view.animateEntrance(offsetY = 25f, startDelay = 120L + index * 45L, duration = 260L)
        }
    }

    private fun loadTaskDetails(taskId: String, restoreDraft: Boolean) {
        binding.scrollForm.visibility = View.INVISIBLE
        lifecycleScope.launch {
            val taskFlow = viewModel.observeTask(taskId, storeId)
            if (taskFlow == null) {
                LoginActivity.requireSignIn(this@TaskCreateEditActivity)
                return@launch
            }
            val task = taskFlow.firstOrNull()
            if (task == null) {
                Toast.makeText(this@TaskCreateEditActivity, "Task not found", Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }

            if (!restoreDraft) {
                binding.etTitle.setText(task.title)
                binding.etDescription.setText(task.description)
                binding.chipGroupCategory.check(
                    when (task.category.uppercase()) {
                        "SIGNAGE" -> binding.chipCatSignage.id
                        "STOCK" -> binding.chipCatStock.id
                        "DISPLAY" -> binding.chipCatDisplay.id
                        else -> binding.chipCatGeneral.id
                    }
                )
                binding.chipGroupPriority.check(
                    when (task.priority.uppercase()) {
                        "HIGH" -> binding.chipPriHigh.id
                        "LOW" -> binding.chipPriLow.id
                        else -> binding.chipPriMedium.id
                    }
                )
            }
            taskLoaded = true
            binding.scrollForm.visibility = View.VISIBLE
        }
    }

    private fun getSelectedCategory(): String {
        return when (binding.chipGroupCategory.checkedChipId) {
            binding.chipCatSignage.id -> "SIGNAGE"
            binding.chipCatStock.id -> "STOCK"
            binding.chipCatDisplay.id -> "DISPLAY"
            else -> "GENERAL"
        }
    }

    private fun getSelectedPriority(): String {
        return when (binding.chipGroupPriority.checkedChipId) {
            binding.chipPriHigh.id -> "HIGH"
            binding.chipPriLow.id -> "LOW"
            else -> "MEDIUM"
        }
    }

    private fun setupListeners() {
        binding.btnBack.setupPressScaleFeedback(onSingleClick = { finish() })

        binding.btnSaveTask.setupPressScaleFeedback(onSingleClick = {
            val editingTaskId = taskId
            val activeStoreId = storeId
            val title = binding.etTitle.text.toString().trim()
            val description = binding.etDescription.text.toString().trim()
            val category = getSelectedCategory()
            val priority = getSelectedPriority()

            if (title.isBlank()) {
                binding.tvError.text = "Please enter a valid task title."
                binding.tvError.visibility = View.VISIBLE
                binding.tvError.shake()
                return@setupPressScaleFeedback
            }

            if (storeId.isBlank()) {
                binding.tvError.text = "Invalid store reference."
                binding.tvError.visibility = View.VISIBLE
                binding.tvError.shake()
                return@setupPressScaleFeedback
            }

            val userId = viewModel.getActiveUserId()
            val tasks = taskRepository
            val stores = storeRepository
            val appContext = applicationContext
            editor.save { createId ->
                val result = when {
                    userId == null -> Resource.Error("No active user.")
                    editingTaskId != null -> tasks.updateTask(
                        userId = userId,
                        taskId = editingTaskId,
                        storeId = activeStoreId,
                        title = title,
                        description = description,
                        category = category,
                        priority = priority
                    )
                    else -> {
                        val authorization = stores.validateSelectedStoreLocally(userId, activeStoreId)
                        val token = authorization.data
                        if (token == null) {
                            Resource.Error(authorization.message ?: "Could not verify the selected store.")
                        } else {
                            tasks.createTaskOnce(
                                taskId = createId,
                                userId = userId,
                                storeId = activeStoreId,
                                title = title,
                                description = description,
                                category = category,
                                priority = priority,
                                isSessionCurrent = { stores.isSelectedStoreSession(userId, activeStoreId, token) }
                            )
                        }
                    }
                }

                when (result) {
                    is Resource.Success -> {
                        if (userId != null) SyncManager.triggerImmediateSync(appContext, userId)
                        Resource.Success(Unit)
                    }
                    is Resource.Error -> Resource.Error(result.message ?: "Could not save the task.")
                    else -> Resource.Error("Could not save the task.")
                }
            }
        })
    }

    private fun observeSave() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                editor.saveState.collect { result ->
                    binding.pbSaving.visibility = if (result is Resource.Loading) View.VISIBLE else View.GONE
                    binding.btnSaveTask.isEnabled = result !is Resource.Loading && result !is Resource.Success
                    when (result) {
                        is Resource.Loading -> {
                            binding.tvError.visibility = View.GONE
                            binding.btnSaveTask.animateAlpha(0.7f)
                        }
                        is Resource.Success -> {
                            binding.tvError.visibility = View.GONE
                            binding.btnSaveTask.text = "✓ SAVED LOCALLY"
                            binding.btnSaveTask.animateAlpha(1f)
                            binding.btnSaveTask.pulseScale(1.08f, 200L)
                            waitForFeedback(isAnimationEnabled)
                            Toast.makeText(
                                this@TaskCreateEditActivity,
                                if (taskId != null) "Task updated locally and queued for sync"
                                else "Task created locally and queued for sync",
                                Toast.LENGTH_SHORT
                            ).show()
                            finish()
                        }
                        is Resource.Error -> {
                            binding.btnSaveTask.animateAlpha(1f)
                            binding.tvError.text = result.message
                            binding.tvError.visibility = View.VISIBLE
                            binding.tvError.shake()
                        }
                        null -> Unit
                    }
                }
            }
        }
    }

    private companion object {
        const val STATE_TASK_LOADED = "state_task_loaded"
    }
}
