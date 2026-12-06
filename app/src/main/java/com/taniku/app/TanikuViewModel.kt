package com.taniku.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.taniku.app.data.TanikuRepository
import kotlinx.coroutines.flow.StateFlow

class TanikuViewModel(app: Application) : AndroidViewModel(app) {
    val repo = TanikuRepository(app, viewModelScope)
    val uiState: StateFlow<com.taniku.app.data.UiState> = repo.uiState

    init {
        repo.start()
    }

    override fun onCleared() {
        repo.dispose()
    }
}
