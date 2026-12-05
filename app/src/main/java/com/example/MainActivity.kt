package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.School
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.MecHubRepository
import com.example.data.authStateFlow
import com.example.data.signOutUser
import com.example.ui.screens.AcademicsScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.ResourcesScreen
import com.example.ui.theme.MecHubTheme
import com.example.util.NotificationHelper
import com.example.viewmodel.MecHubViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                Color.Transparent.toArgb(),
                Color.Transparent.toArgb()
            ),
            navigationBarStyle = SystemBarStyle.light(
                Color.White.toArgb(),
                Color.White.toArgb()
            )
        )
        NotificationHelper.ensureChannel(this)

        setContent {
            MecHubTheme(darkTheme = false) {
                AppNavigation()
            }
        }
    }
}

private enum class MecTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    ACADEMICS("academics", "Academics", Icons.Rounded.School, Icons.Outlined.School),
    RESOURCES("resources", "Resources", Icons.Rounded.MenuBook, Icons.Outlined.MenuBook),
    CHAT("chat", "Chat", Icons.Rounded.Forum, Icons.Outlined.Forum),
    PROFILE("profile", "Profile", Icons.Rounded.Person, Icons.Outlined.Person)
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { /* authStateFlow reacts automatically */ })
    } else {
        key(user.uid) {
            MecHubShell(
                currentUserId = user.uid,
                initialDisplayName = user.displayName ?: "MEC Student",
                userEmail = user.email
            )
        }
    }
}

@Composable
private fun MecHubShell(
    currentUserId: String,
    initialDisplayName: String,
    userEmail: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val viewModel: MecHubViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MecHubViewModel(
                    repository = MecHubRepository(db),
                    currentUserId = currentUserId,
                    initialDisplayName = initialDisplayName,
                    currentUserEmail = userEmail
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val coursesState by viewModel.coursesState.collectAsStateWithLifecycle()
    val resultsState by viewModel.resultsState.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val resourcesState by viewModel.resourcesState.collectAsStateWithLifecycle()
    val chatMessagesState by viewModel.chatMessagesState.collectAsStateWithLifecycle()
    val selectedChannel by viewModel.selectedChannel.collectAsStateWithLifecycle()

    LaunchedEffect(viewModel) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.newAnnouncementAlerts.collect { announcement ->
            NotificationHelper.notifyAnnouncement(context, announcement)
            snackbarHostState.showSnackbar("New notice: ${announcement.title}")
        }
    }

    var currentTabName by rememberSaveable { mutableStateOf(MecTab.HOME.name) }
    val currentTab = remember(currentTabName) {
        MecTab.entries.firstOrNull { it.name == currentTabName } ?: MecTab.HOME
    }

    if (currentTab != MecTab.HOME) {
        BackHandler {
            currentTabName = MecTab.HOME.name
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 680.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        MecTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTabName = tab.name },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_tab_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.statusBarsPadding()
                    ) {
                        MecTab.entries.forEach { tab ->
                            val selected = tab == currentTab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTabName = tab.name },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("nav_rail_${tab.route}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (currentTab) {
                        MecTab.HOME -> HomeScreen(
                            profileState = profileState,
                            coursesState = coursesState,
                            resultsState = resultsState,
                            announcementsState = announcementsState,
                            currentUserId = currentUserId,
                            isAdmin = viewModel.isAdminUser,
                            onPostAnnouncement = viewModel::postAnnouncement,
                            onDeleteAnnouncement = viewModel::deleteAnnouncement,
                            onToggleNotifications = viewModel::toggleNotifications,
                            onNavigateToAcademics = { currentTabName = MecTab.ACADEMICS.name },
                            onNavigateToProfile = { currentTabName = MecTab.PROFILE.name }
                        )
                        MecTab.ACADEMICS -> AcademicsScreen(
                            profileState = profileState,
                            coursesState = coursesState,
                            resultsState = resultsState,
                            onAddCourse = viewModel::addCourse,
                            onMarkPresent = viewModel::markPresent,
                            onMarkAbsent = viewModel::markAbsent,
                            onSyncEzyGo = viewModel::syncCoursesWithEzyGo,
                            onUpdateEzyGoId = viewModel::updateEzyGoId,
                            onDeleteCourse = viewModel::deleteCourse,
                            onAddExamResult = viewModel::addExamResult,
                            onDeleteExamResult = viewModel::deleteExamResult
                        )
                        MecTab.RESOURCES -> ResourcesScreen(
                            profileState = profileState,
                            resourcesState = resourcesState,
                            currentUserId = currentUserId,
                            isAdmin = viewModel.isAdminUser,
                            onAddResource = viewModel::addStudyResource,
                            onUpvote = viewModel::upvoteResource,
                            onDelete = viewModel::deleteResource
                        )
                        MecTab.CHAT -> ChatScreen(
                            selectedChannelId = selectedChannel,
                            messagesState = chatMessagesState,
                            currentUserId = currentUserId,
                            isAdmin = viewModel.isAdminUser,
                            onSelectChannel = viewModel::selectChannel,
                            onSendMessage = viewModel::sendChatMessage,
                            onDeleteMessage = viewModel::deleteChatMessage
                        )
                        MecTab.PROFILE -> ProfileScreen(
                            profileState = profileState,
                            coursesState = coursesState,
                            resultsState = resultsState,
                            userEmail = userEmail,
                            onUpdateProfile = viewModel::updateProfile,
                            onToggleNotifications = viewModel::toggleNotifications,
                            onSignOut = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}
