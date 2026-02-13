package com.android.coreapp.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.coreapp.utils.ToastManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest

@Composable
fun GlobalToast() {
    var visible by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(ToastType.INFO) }

    LaunchedEffect(Unit) {
        ToastManager.toastEvents.collectLatest { data ->
            message = data.message
            type = data.type
            visible = true
            delay(3000)
            visible = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 16.dp, start = 16.dp, end = 16.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        CustomToast(
            visible = visible,
            message = message,
            type = type
        )
    }
}
