package com.android.coreapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import com.android.coreapp.ui.components.GlobalToast
import com.android.coreapp.ui.navigation.NavigationGraph
import com.android.coreapp.ui.navigation.Screen
import com.android.coreapp.ui.theme.CoreAppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CoreAppTheme {
                Box(modifier = androidx.compose.ui.Modifier.fillMaxSize()) {
                    NavigationGraph(
                        startDestination = Screen.Splash.route
                    )
                    GlobalToast()
                }
            }
        }
    }
}
