package com.android.feature.roombooking.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavType
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.android.feature.roombooking.ui.create.RoomBookingCreateScreen
import com.android.feature.roombooking.ui.list.RoomBookingListScreen

/** Transitions are inherited from the outer NavHost (see :app NavigationGraph). */
fun NavGraphBuilder.roomBookingNavGraph(navController: NavController) {
    composable(route = RoomBookingRoutes.LIST) {
        RoomBookingListScreen(navController = navController)
    }
    composable(
        route = RoomBookingRoutes.CREATE,
        arguments = listOf(navArgument(RoomBookingRoutes.ARG_ROOM_ID) { type = NavType.StringType }),
    ) { backStackEntry ->
        val roomId = backStackEntry.arguments?.getString(RoomBookingRoutes.ARG_ROOM_ID).orEmpty()
        RoomBookingCreateScreen(navController = navController, roomId = roomId)
    }
}
