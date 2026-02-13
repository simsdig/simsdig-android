package com.android.coreapp.utils

import com.android.coreapp.ui.components.ToastType
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

data class ToastData(
    val message: String,
    val type: ToastType
)

object ToastManager {
    private val _toastEvents = MutableSharedFlow<ToastData>()
    val toastEvents = _toastEvents.asSharedFlow()

    suspend fun showToast(message: String, type: ToastType = ToastType.INFO) {
        _toastEvents.emit(ToastData(message, type))
    }

    fun showToastGlobal(message: String, type: ToastType = ToastType.INFO) {
        kotlinx.coroutines.GlobalScope.launch(kotlinx.coroutines.Dispatchers.Main) {
            _toastEvents.emit(ToastData(message, type))
        }
    }
}
