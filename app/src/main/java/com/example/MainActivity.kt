package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.BottomNavBar
import com.example.ui.components.NavTab
import com.example.ui.components.NotificationSheet
import com.example.ui.components.TopNavBar
import com.example.ui.screens.*
import com.example.ui.theme.MeetSyncTheme
import com.example.utils.AppLanguage
import com.example.utils.NotificationHelper
import com.example.viewmodel.MeetSyncViewModel
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Create notification channel
        NotificationHelper.createNotificationChannel(this)

        setContent {
            val viewModel: MeetSyncViewModel = viewModel()
            val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
            val language by viewModel.currentLanguage.collectAsStateWithLifecycle()
            val isRealtimeSyncActive by viewModel.isRealtimeSyncActive.collectAsStateWithLifecycle()

            val meetings by viewModel.allMeetings.collectAsStateWithLifecycle()
            val tasks by viewModel.allTasks.collectAsStateWithLifecycle()
            val members by viewModel.allTeamMembers.collectAsStateWithLifecycle()
            val notifications by viewModel.allNotifications.collectAsStateWithLifecycle()

            var currentTabRoute by remember { mutableStateOf(NavTab.Dashboard.route) }
            var showNotificationSheet by remember { mutableStateOf(false) }

            val context = LocalContext.current
            val unreadCount = notifications.count { !it.isRead }

            LaunchedEffect(Unit) {
                viewModel.toastMessage.collectLatest { msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }

            MeetSyncTheme(darkTheme = isDarkMode) {
                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    topBar = {
                        TopNavBar(
                            language = language,
                            isDarkMode = isDarkMode,
                            unreadNotificationCount = unreadCount,
                            isRealtimeSyncActive = isRealtimeSyncActive,
                            onToggleDarkMode = { viewModel.toggleDarkMode() },
                            onToggleLanguage = {
                                val nextLang = if (language == AppLanguage.INDONESIAN) AppLanguage.ENGLISH else AppLanguage.INDONESIAN
                                viewModel.setLanguage(nextLang)
                            },
                            onOpenNotifications = { showNotificationSheet = true }
                        )
                    },
                    bottomBar = {
                        BottomNavBar(
                            selectedRoute = currentTabRoute,
                            language = language,
                            onTabSelected = { tab ->
                                currentTabRoute = tab.route
                            }
                        )
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (currentTabRoute) {
                            NavTab.Dashboard.route -> {
                                DashboardScreen(
                                    viewModel = viewModel,
                                    meetings = meetings,
                                    tasks = tasks,
                                    members = members,
                                    notifications = notifications,
                                    language = language,
                                    onNavigateToTab = { route -> currentTabRoute = route }
                                )
                            }
                            NavTab.Meetings.route -> {
                                MeetingsScreen(
                                    viewModel = viewModel,
                                    meetings = meetings,
                                    language = language
                                )
                            }
                            NavTab.Tasks.route -> {
                                TasksScreen(
                                    viewModel = viewModel,
                                    tasks = tasks,
                                    members = members,
                                    language = language
                                )
                            }
                            NavTab.Analytics.route -> {
                                AnalyticsScreen(
                                    viewModel = viewModel,
                                    meetings = meetings,
                                    tasks = tasks,
                                    members = members,
                                    language = language
                                )
                            }
                            NavTab.Settings.route -> {
                                SettingsScreen(
                                    viewModel = viewModel,
                                    isDarkMode = isDarkMode,
                                    language = language,
                                    isRealtimeSyncActive = isRealtimeSyncActive
                                )
                            }
                        }

                        if (showNotificationSheet) {
                            NotificationSheet(
                                notifications = notifications,
                                onDismiss = { showNotificationSheet = false },
                                onMarkAllRead = { viewModel.markNotificationsRead() },
                                onSendTestNotif = { viewModel.sendTestPushNotification(context) }
                            )
                        }
                    }
                }
            }
        }
    }
}
