package com.nexus.attendance.navigation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.nexus.attendance.app.AppContainer
import com.nexus.attendance.domain.model.AppPreferences
import com.nexus.attendance.feature.attendance.AttendanceScreen
import com.nexus.attendance.feature.attendance.AttendanceViewModel
import com.nexus.attendance.feature.auth.AuthViewModel
import com.nexus.attendance.feature.auth.LoginScreen
import com.nexus.attendance.feature.auth.SplashScreen
import com.nexus.attendance.feature.calendar.CalendarScreen
import com.nexus.attendance.feature.calendar.CalendarViewModel
import com.nexus.attendance.feature.dashboard.DashboardScreen
import com.nexus.attendance.feature.dashboard.DashboardViewModel
import com.nexus.attendance.feature.history.HistoryScreen
import com.nexus.attendance.feature.history.HistoryViewModel
import com.nexus.attendance.feature.leave.LeaveScreen
import com.nexus.attendance.feature.leave.LeaveViewModel
import com.nexus.attendance.feature.profile.ProfileScreen
import com.nexus.attendance.feature.profile.ProfileViewModel
import com.nexus.attendance.feature.reports.ReportsScreen
import com.nexus.attendance.feature.reports.ReportsViewModel
import com.nexus.attendance.feature.settings.SettingsScreen
import com.nexus.attendance.feature.settings.SettingsViewModel
import com.nexus.attendance.ui.components.AuroraBackground
import com.nexus.attendance.ui.components.BottomBarMicroFooter
import com.nexus.attendance.ui.theme.NexusTheme
import kotlinx.coroutines.launch

@Composable
fun NexusAppRoot(
    container: AppContainer,
    navController: NavHostController = rememberNavController()
) {
    val prefs by container.repository.preferencesFlow.collectAsStateWithLifecycle(
        initialValue = AppPreferences()
    )
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val isPrimaryRoute = currentRoute in PrimaryBottomNavItems.map { it.route }
    var isBottomBarVisible by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(currentRoute) {
        isBottomBarVisible = true
    }

    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (available.y < -10f) {
                    isBottomBarVisible = false
                } else if (available.y > 10f) {
                    isBottomBarVisible = true
                }
                return Offset.Zero
            }
        }
    }

    AuroraBackground(animated = currentRoute == Routes.SPLASH || currentRoute == Routes.LOGIN) {
        Box(modifier = Modifier.fillMaxSize().nestedScroll(nestedScrollConnection)) {
            NavHost(
                navController = navController,
                startDestination = Routes.SPLASH,
                enterTransition = { fadeIn(animationSpec = tween(140)) },
                exitTransition = { fadeOut(animationSpec = tween(110)) },
                popEnterTransition = { fadeIn(animationSpec = tween(140)) },
                popExitTransition = { fadeOut(animationSpec = tween(110)) },
                modifier = Modifier.fillMaxSize()
            ) {
                composable(Routes.SPLASH) {
                    val hasActiveSession = prefs.isLoggedIn || container.repository.isFirebaseSignedIn()
                    SplashScreen(
                        isLoggedIn = hasActiveSession,
                        onFinished = { loggedIn ->
                            val target = if (loggedIn && !prefs.biometricLockEnabled) {
                                Routes.DASHBOARD
                            } else {
                                Routes.LOGIN
                            }
                            navController.navigate(target) {
                                popUpTo(Routes.SPLASH) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Routes.LOGIN) {
                    val vm: AuthViewModel = viewModel(
                        factory = AuthViewModel.factory(container.repository)
                    )
                    LoginScreen(
                        viewModel = vm,
                        onLoginSuccess = {
                            navController.navigate(Routes.DASHBOARD) {
                                popUpTo(Routes.LOGIN) { inclusive = true }
                            }
                        }
                    )
                }

                composable(Routes.DASHBOARD) {
                    val vm: DashboardViewModel = viewModel(
                        factory = DashboardViewModel.factory(container.repository)
                    )
                    DashboardScreen(
                        viewModel = vm,
                        onNavigateToPunch = { navigateTab(navController, Routes.ATTENDANCE) },
                        onNavigateToCalendar = { navigateTab(navController, Routes.CALENDAR) },
                        onNavigateToHistory = { navController.navigate(Routes.HISTORY) },
                        onNavigateToLeave = { navController.navigate(Routes.LEAVE) },
                        onNavigateToReports = { navigateTab(navController, Routes.REPORTS) },
                        onNavigateToSettings = { navController.navigate(Routes.SETTINGS) }
                    )
                }

                composable(Routes.ATTENDANCE) {
                    val vm: AttendanceViewModel = viewModel(
                        factory = AttendanceViewModel.factory(
                            repository = container.repository,
                            locationHelper = container.locationHelper,
                            notificationHelper = container.notificationHelper
                        )
                    )
                    AttendanceScreen(viewModel = vm)
                }

                composable(Routes.CALENDAR) {
                    val vm: CalendarViewModel = viewModel(
                        factory = CalendarViewModel.factory(container.repository)
                    )
                    CalendarScreen(viewModel = vm)
                }

                composable(Routes.HISTORY) {
                    val vm: HistoryViewModel = viewModel(
                        factory = HistoryViewModel.factory(container.repository)
                    )
                    HistoryScreen(
                        viewModel = vm,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.REPORTS) {
                    val vm: ReportsViewModel = viewModel(
                        factory = ReportsViewModel.factory(
                            repository = container.repository,
                            reportExporter = container.reportExporter
                        )
                    )
                    ReportsScreen(viewModel = vm)
                }

                composable(Routes.LEAVE) {
                    val vm: LeaveViewModel = viewModel(
                        factory = LeaveViewModel.factory(
                            repository = container.repository,
                            notificationHelper = container.notificationHelper
                        )
                    )
                    LeaveScreen(
                        viewModel = vm,
                        onBack = { navController.popBackStack() }
                    )
                }

                composable(Routes.PROFILE) {
                    val vm: ProfileViewModel = viewModel(
                        factory = ProfileViewModel.factory(container.repository)
                    )
                    ProfileScreen(
                        viewModel = vm,
                        onNavigateToSettings = { navController.navigate(Routes.SETTINGS) }
                    )
                }

                composable(Routes.SETTINGS) {
                    val vm: SettingsViewModel = viewModel(
                        factory = SettingsViewModel.factory(
                            repository = container.repository,
                            locationHelper = container.locationHelper,
                            notificationHelper = container.notificationHelper,
                            appUpdateManager = container.appUpdateManager,
                            backupManager = container.backupManager
                        )
                    )
                    SettingsScreen(
                        viewModel = vm,
                        onBack = { navController.popBackStack() },
                        onLoggedOut = {
                            navController.navigate(Routes.LOGIN) {
                                popUpTo(0) { inclusive = true }
                            }
                        }
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 18.dp, vertical = 4.dp)
            ) {
                AnimatedVisibility(
                    visible = isPrimaryRoute && isBottomBarVisible,
                    enter = fadeIn() + slideInVertically { it },
                    exit = fadeOut() + slideOutVertically { it }
                ) {
                    FloatingGlassBottomBar(
                        currentRoute = currentRoute,
                        onSelect = { route ->
                            if (currentRoute == route) {
                                // Already on this tab: silently refresh cloud/data without blinking the screen
                                if (container.repository.isFirebaseSignedIn()) {
                                    scope.launch { container.repository.syncBidirectional() }
                                }
                            } else {
                                navigateTab(navController, route)
                            }
                        }
                    )
                }
                if (isPrimaryRoute) {
                    Spacer(modifier = Modifier.height(4.dp))
                    BottomBarMicroFooter()
                }
            }
        }
    }
}

private fun navigateTab(navController: NavHostController, route: String) {
    navController.navigate(route) {
        popUpTo(navController.graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun FloatingGlassBottomBar(
    currentRoute: String?,
    onSelect: (String) -> Unit
) {
    val glass = NexusTheme.glass
    val shape = RoundedCornerShape(28.dp)
    val borderBrush = Brush.linearGradient(
        colors = listOf(glass.glassBorderTop, glass.glassBorderBottom)
    )

    Row(
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = if (glass.isDark) 16.dp else 10.dp,
                shape = shape,
                ambientColor = Color.Black.copy(alpha = 0.45f),
                spotColor = Color.Black.copy(alpha = 0.50f)
            )
            .clip(shape)
            .background(glass.navBarFill, shape)
            .border(BorderStroke(1.dp, borderBrush), shape)
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        PrimaryBottomNavItems.forEach { item ->
            val selected = currentRoute == item.route
            val tint = if (selected) glass.accentCyan else glass.textMuted

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (selected) glass.accentCyan.copy(alpha = 0.16f) else Color.Transparent
                    )
                    .clickable { onSelect(item.route) }
                    .padding(vertical = 8.dp)
            ) {
                Icon(
                    imageVector = item.icon,
                    contentDescription = item.label,
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = item.label,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    color = tint
                )
            }
        }
    }
}
