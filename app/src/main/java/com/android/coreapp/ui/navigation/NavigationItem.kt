package com.android.coreapp.ui.navigation

import com.android.coreapp.ui.navigation.Screen

data class NavigationItem(
    val title: String,
    val icon: Int,
    val screen: Screen,
    val requiredPermissions: List<String>? = null
)
