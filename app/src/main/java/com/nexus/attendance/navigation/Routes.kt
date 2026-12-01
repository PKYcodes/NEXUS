package com.nexus.attendance.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Person
import androidx.compose.ui.graphics.vector.ImageVector

object Routes {
    const val SPLASH = "splash"
    const val LOGIN = "login"
    const val DASHBOARD = "dashboard"
    const val ATTENDANCE = "attendance"
    const val CALENDAR = "calendar"
    const val HISTORY = "history"
    const val REPORTS = "reports"
    const val LEAVE = "leave"
    const val PROFILE = "profile"
    const val SETTINGS = "settings"
}

data class BottomNavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

val PrimaryBottomNavItems = listOf(
    BottomNavDestination(Routes.DASHBOARD, "Home", Icons.Rounded.Dashboard),
    BottomNavDestination(Routes.ATTENDANCE, "Punch", Icons.Rounded.Fingerprint),
    BottomNavDestination(Routes.CALENDAR, "Calendar", Icons.Rounded.CalendarMonth),
    BottomNavDestination(Routes.REPORTS, "Reports", Icons.Rounded.Assessment),
    BottomNavDestination(Routes.PROFILE, "Profile", Icons.Rounded.Person)
)
