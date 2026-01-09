package com.android.coreapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.android.coreapp.ui.navigation.NavigationGraph
import com.android.coreapp.ui.navigation.Screen
import com.android.coreapp.ui.theme.CoreAppTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CoreAppTheme {
                NavigationGraph(
                    startDestination = Screen.Splash.route
                )
            }
        }
    }
}