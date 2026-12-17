package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.CloudQueue
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.outlined.VideoCall
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.VideoCall
import androidx.compose.material3.Icon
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
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.core.attemptAutoSignIn
import com.example.core.authStateFlow
import com.example.core.configureAppCheck
import com.example.core.signOut
import com.example.data.MeetvaultRepository
import com.example.data.Quiz
import com.example.data.ThinkPalAiRepository
import com.example.ui.MeetvaultViewModel
import com.example.ui.components.MeetvaultLogoBadge
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HomeMeetingsScreen
import com.example.ui.screens.LiveSessionScreen
import com.example.ui.screens.PostSignInIntent
import com.example.ui.screens.ProctoredQuizScreen
import com.example.ui.screens.QuizzesScreen
import com.example.ui.screens.ThinkPalChatScreen
import com.example.ui.screens.ThinkPalHubScreen
import com.example.ui.screens.VaultLibraryScreen
import com.example.ui.theme.MeetvaultTheme
import com.example.ui.theme.MvBluePrimary
import com.example.ui.theme.MvDockCharcoal
import com.example.ui.theme.MvNavyCanvas
import com.example.ui.theme.MvTextPrimary
import com.example.ui.theme.MvTextSecondary
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

const val ROUTE_TABS = "tabs"
const val ROUTE_LIVE_ROOM = "live_room"
const val ROUTE_THINKPAL_CHAT = "thinkpal_chat"
const val ROUTE_PROCTORED_QUIZ = "proctored_quiz"

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    MEETINGS("Meetings", Icons.Rounded.VideoCall, Icons.Outlined.VideoCall, "tab_meetings"),
    THINKPAL("ThinkPal AI", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome, "tab_thinkpal"),
    VAULT("Vault", Icons.Rounded.CloudDone, Icons.Outlined.CloudQueue, "tab_vault"),
    QUIZZES("Quizzes", Icons.Rounded.Quiz, Icons.Outlined.Quiz, "tab_quizzes")
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            MeetvaultTheme {
                MeetvaultRoot()
            }
        }
    }
}

@Composable
fun MeetvaultRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    var pendingIntent by remember { mutableStateOf(PostSignInIntent.HOME) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {},
            onUnauthenticated = {},
            scope = scope
        )
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { intentAfterAuth ->
                pendingIntent = intentAfterAuth
            }
        )
    } else {
        val uid = user.uid
        val displayName = user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")
            ?: "Meetvault Member"

        key(uid) {
            val viewModel: MeetvaultViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY])
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        MeetvaultViewModel(
                            repo = MeetvaultRepository(db = db, auth = auth),
                            aiRepo = ThinkPalAiRepository(),
                            currentUserId = uid,
                            currentUserName = displayName
                        )
                    }
                }
            )

            AuthenticatedMeetvaultApp(
                viewModel = viewModel,
                initialIntent = pendingIntent,
                onConsumeInitialIntent = { pendingIntent = PostSignInIntent.HOME },
                onSignOut = {
                    signOut(credentialManager = credentialManager, scope = scope)
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedMeetvaultApp(
    viewModel: MeetvaultViewModel,
    initialIntent: PostSignInIntent,
    onConsumeInitialIntent: () -> Unit,
    onSignOut: () -> Unit
) {
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val banner by viewModel.statusBanner.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(MainTab.MEETINGS) }
    var openJoinRoomDialogOnHome by remember { mutableStateOf(false) }
    var activeQuizForExam by remember { mutableStateOf<Quiz?>(null) }

    LaunchedEffect(initialIntent) {
        when (initialIntent) {
            PostSignInIntent.JOIN_MEETING -> {
                selectedTab = MainTab.MEETINGS
                openJoinRoomDialogOnHome = true
                onConsumeInitialIntent()
            }
            PostSignInIntent.THINKPAL_AI -> {
                selectedTab = MainTab.THINKPAL
                onConsumeInitialIntent()
            }
            PostSignInIntent.HOME -> Unit
        }
    }

    LaunchedEffect(banner) {
        val msg = banner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    NavHost(
        navController = navController,
        startDestination = ROUTE_TABS,
        modifier = Modifier
            .fillMaxSize()
            .background(MvNavyCanvas)
    ) {
        composable(ROUTE_TABS) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp

                Scaffold(
                    containerColor = MvNavyCanvas,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (!useNavigationRail) {
                            NavigationBar(
                                containerColor = MvDockCharcoal,
                                modifier = Modifier.navigationBarsPadding()
                            ) {
                                MainTab.entries.forEach { tab ->
                                    val selected = selectedTab == tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { selectedTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = Color.White,
                                            selectedTextColor = MvTextPrimary,
                                            indicatorColor = MvBluePrimary,
                                            unselectedIconColor = MvTextSecondary,
                                            unselectedTextColor = MvTextSecondary
                                        ),
                                        modifier = Modifier.testTag(tab.tag)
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
                        if (useNavigationRail) {
                            NavigationRail(
                                containerColor = MvDockCharcoal,
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .statusBarsPadding()
                                    .navigationBarsPadding()
                            ) {
                                Spacer(modifier = Modifier.height(12.dp))
                                MeetvaultLogoBadge(size = 40.dp)
                                Spacer(modifier = Modifier.height(20.dp))
                                MainTab.entries.forEach { tab ->
                                    val selected = selectedTab == tab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { selectedTab = tab },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        },
                                        label = { Text(tab.label) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = Color.White,
                                            selectedTextColor = MvTextPrimary,
                                            indicatorColor = MvBluePrimary,
                                            unselectedIconColor = MvTextSecondary,
                                            unselectedTextColor = MvTextSecondary
                                        ),
                                        modifier = Modifier.testTag(tab.tag)
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            when (selectedTab) {
                                MainTab.MEETINGS -> {
                                    HomeMeetingsScreen(
                                        viewModel = viewModel,
                                        initialOpenJoinDialog = openJoinRoomDialogOnHome,
                                        onConsumeJoinDialog = { openJoinRoomDialogOnHome = false },
                                        onEnterRoom = {
                                            navController.navigate(ROUTE_LIVE_ROOM)
                                        },
                                        onOpenThinkPal = { selectedTab = MainTab.THINKPAL },
                                        onOpenVault = { selectedTab = MainTab.VAULT },
                                        onOpenQuizzes = { selectedTab = MainTab.QUIZZES },
                                        onSignOutClicked = onSignOut
                                    )
                                }

                                MainTab.THINKPAL -> {
                                    ThinkPalHubScreen(
                                        viewModel = viewModel,
                                        showBackButton = true,
                                        onBack = { selectedTab = MainTab.MEETINGS },
                                        onOpenChat = {
                                            navController.navigate(ROUTE_THINKPAL_CHAT)
                                        },
                                        onStartGeneratedQuiz = { quiz ->
                                            activeQuizForExam = quiz
                                            navController.navigate(ROUTE_PROCTORED_QUIZ)
                                        }
                                    )
                                }

                                MainTab.VAULT -> {
                                    VaultLibraryScreen(
                                        viewModel = viewModel,
                                        onStudyInThinkPal = { title, body ->
                                            viewModel.attachStudyContext(title, body)
                                            navController.navigate(ROUTE_THINKPAL_CHAT)
                                        }
                                    )
                                }

                                MainTab.QUIZZES -> {
                                    QuizzesScreen(
                                        viewModel = viewModel,
                                        onStartQuiz = { quiz ->
                                            activeQuizForExam = quiz
                                            navController.navigate(ROUTE_PROCTORED_QUIZ)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        composable(ROUTE_LIVE_ROOM) {
            LiveSessionScreen(
                viewModel = viewModel,
                onOpenThinkPalFromRoom = {
                    navController.navigate(ROUTE_THINKPAL_CHAT)
                },
                onLeaveCompleted = {
                    navController.popBackStack(ROUTE_TABS, inclusive = false)
                    selectedTab = MainTab.VAULT
                }
            )
        }

        composable(ROUTE_THINKPAL_CHAT) {
            ThinkPalChatScreen(
                viewModel = viewModel,
                onBack = { navController.popBackStack() }
            )
        }

        composable(ROUTE_PROCTORED_QUIZ) {
            val quiz = activeQuizForExam
            if (quiz != null) {
                ProctoredQuizScreen(
                    quiz = quiz,
                    viewModel = viewModel,
                    onExit = { navController.popBackStack() }
                )
            } else {
                LaunchedEffect(Unit) { navController.popBackStack() }
            }
        }
    }
}
