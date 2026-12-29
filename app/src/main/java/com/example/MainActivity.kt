package com.example

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutFromGoogle
import com.example.data.repository.MeetSyncRepository
import com.example.ui.components.BottomNavBar
import com.example.ui.components.NavTab
import com.example.ui.components.NotificationSheet
import com.example.ui.components.TopNavBar
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.MeetingsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.screens.TeamOnboardingScreen
import com.example.ui.theme.MeetSyncTheme
import com.example.utils.AppLanguage
import com.example.utils.NotificationHelper
import com.example.viewmodel.MeetSyncViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        NotificationHelper.createNotificationChannel(this)

        setContent {
            MeetSyncTheme(darkTheme = true) {
                MeetSyncRoot()
            }
        }
    }
}

@Composable
private fun MeetSyncRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedMeetSyncApp(user = user)
        }
    }
}

@Composable
private fun AuthenticatedMeetSyncApp(user: FirebaseUser) {
    val uid = user.uid
    val displayName = user.displayName?.takeIf { it.isNotBlank() }
        ?: user.email?.substringBefore("@")
        ?: "Anggota Tim"

    val viewModel: MeetSyncViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MeetSyncViewModel(
                    repository = MeetSyncRepository(db),
                    currentUserId = uid,
                    currentUserName = displayName,
                    currentUserEmail = user.email
                )
            }
        }
    )

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val isDarkMode by viewModel.isDarkMode.collectAsStateWithLifecycle()
    val language by viewModel.currentLanguage.collectAsStateWithLifecycle()
    val isRealtimeSyncActive by viewModel.isRealtimeSyncActive.collectAsStateWithLifecycle()
    val isProfileReady by viewModel.isProfileReady.collectAsStateWithLifecycle()
    val isTeamActionLoading by viewModel.isTeamActionLoading.collectAsStateWithLifecycle()
    val forceTeamPicker by viewModel.forceTeamPicker.collectAsStateWithLifecycle()
    val syncError by viewModel.syncError.collectAsStateWithLifecycle()

    val myTeams by viewModel.myTeams.collectAsStateWithLifecycle()
    val activeTeam by viewModel.activeTeam.collectAsStateWithLifecycle()
    val meetings by viewModel.allMeetings.collectAsStateWithLifecycle()
    val tasks by viewModel.allTasks.collectAsStateWithLifecycle()
    val members by viewModel.allTeamMembers.collectAsStateWithLifecycle()
    val notifications by viewModel.allNotifications.collectAsStateWithLifecycle()

    var currentTabRoute by remember { mutableStateOf(NavTab.Dashboard.route) }
    var showNotificationSheet by remember { mutableStateOf(false) }

    val unreadCount = notifications.count { !it.read }

    LaunchedEffect(viewModel) {
        viewModel.toastMessage.collectLatest { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        }
    }

    val performSignOut: () -> Unit = {
        signOutFromGoogle(credentialManager, scope)
    }

    MeetSyncTheme(darkTheme = isDarkMode) {
        when {
            !isProfileReady -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator()
                }
            }

            activeTeam == null || forceTeamPicker -> {
                TeamOnboardingScreen(
                    userName = displayName,
                    userEmail = user.email,
                    myTeams = myTeams,
                    isLoading = isTeamActionLoading,
                    errorMessage = syncError,
                    canDismiss = myTeams.isNotEmpty(),
                    onCreateTeam = { name, role -> viewModel.createTeam(name, role) },
                    onJoinTeam = { code, role -> viewModel.joinTeamByCode(code, role) },
                    onSelectTeam = { team -> viewModel.selectTeam(team) },
                    onDismiss = { viewModel.closeTeamPickerIfTeamAvailable() },
                    onSignOut = performSignOut
                )
            }

            else -> {
                val team = activeTeam!!
                val isTeamOwner = team.ownerId == uid

                BackHandler(enabled = currentTabRoute != NavTab.Dashboard.route) {
                    currentTabRoute = NavTab.Dashboard.route
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    topBar = {
                        TopNavBar(
                            language = language,
                            isDarkMode = isDarkMode,
                            unreadNotificationCount = unreadCount,
                            isRealtimeSyncActive = isRealtimeSyncActive,
                            activeTeamName = team.name,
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
                                    activeTeam = team,
                                    currentUserId = uid,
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
                                    activeTeam = team,
                                    currentUserId = uid,
                                    meetings = meetings,
                                    members = members,
                                    language = language
                                )
                            }
                            NavTab.Tasks.route -> {
                                TasksScreen(
                                    viewModel = viewModel,
                                    activeTeam = team,
                                    currentUserId = uid,
                                    currentUserName = displayName,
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
                                    activeTeam = team,
                                    isTeamOwner = isTeamOwner,
                                    userName = displayName,
                                    userEmail = user.email,
                                    isDarkMode = isDarkMode,
                                    language = language,
                                    isRealtimeSyncActive = isRealtimeSyncActive,
                                    onSwitchTeam = { viewModel.openTeamPicker() },
                                    onLeaveTeam = { viewModel.leaveActiveTeam() },
                                    onSignOut = performSignOut
                                )
                            }
                        }

                        if (showNotificationSheet) {
                            NotificationSheet(
                                notifications = notifications,
                                onDismiss = { showNotificationSheet = false },
                                onMarkAllRead = { viewModel.markNotificationsRead() },
                                onSendTestNotif = { viewModel.sendTeamAlert(context) }
                            )
                        }
                    }
                }
            }
        }
    }
}
