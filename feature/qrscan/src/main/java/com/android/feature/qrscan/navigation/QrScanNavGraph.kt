package com.android.feature.qrscan.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.android.feature.qrscan.ui.scanner.QrScannerScreen

fun NavGraphBuilder.qrScanNavGraph(navController: NavController) {
    composable(route = QrScanRoutes.SCANNER) {
        QrScannerScreen(navController = navController)
    }
}
