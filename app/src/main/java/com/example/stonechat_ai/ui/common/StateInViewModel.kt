package com.example.stonechat_ai.ui.common

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

internal fun <T> Flow<T>.stateInViewModel(initialValue: T, viewModel: ViewModel): StateFlow<T> = stateIn(
    viewModel.viewModelScope,
    SharingStarted.WhileSubscribed(5000),
    initialValue,
)
