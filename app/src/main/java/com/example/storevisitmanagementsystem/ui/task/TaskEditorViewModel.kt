package com.example.storevisitmanagementsystem.ui.task

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.storevisitmanagementsystem.util.Resource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class TaskEditorViewModel(private val savedState: SavedStateHandle) : ViewModel() {
    private val _saveState = MutableStateFlow<Resource<Unit>?>(
        if (savedState.get<Boolean>(SAVED) == true) Resource.Success(Unit) else null
    )
    val saveState = _saveState.asStateFlow()

    fun save(persist: suspend (createId: String) -> Resource<Unit>) {
        if (_saveState.value is Resource.Loading || _saveState.value is Resource.Success) return

        val createId = savedState.get<String>(CREATE_ID) ?: "tsk_${UUID.randomUUID()}".also {
            savedState[CREATE_ID] = it
        }
        _saveState.value = Resource.Loading()
        viewModelScope.launch {
            val result = persist(createId)
            if (result is Resource.Success) savedState[SAVED] = true
            _saveState.value = result
        }
    }

    private companion object {
        const val CREATE_ID = "create_task_id"
        const val SAVED = "task_saved"
    }
}
