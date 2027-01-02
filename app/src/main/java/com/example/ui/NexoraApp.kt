package com.example.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.NexoraLocalStore
import com.example.data.NexoraTab
import com.example.data.TaskPriority
import com.example.data.firebase.NexoraCloudRepository
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CreatorStudioScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.ModelManagerScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StudyMasterScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.NexoraTheme
import com.example.ui.theme.NexoraThemeExtras
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

@Composable
fun NexoraRoot(onThemeChanged: (Boolean) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val localStore = remember(context) { NexoraLocalStore(context.applicationContext) }
    val initialDark = remember(localStore) { localStore.loadState().isDarkTheme }

    var showSplash by remember { mutableStateOf(true) }
    var currentDarkTheme by remember { mutableStateOf(initialDark) }
    var offlineMode by remember { mutableStateOf(false) }
    val hasFirebaseConfig = remember(context) { FirebaseApp.getApps(context).isNotEmpty() }
    val currentUser by if (hasFirebaseConfig) {
        Firebase.auth.authStateFlow()
            .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
    } else {
        remember { mutableStateOf(null) }
    }

    LaunchedEffect(hasFirebaseConfig) {
        if (hasFirebaseConfig && Firebase.auth.currentUser == null) {
            val credentialManager = CredentialManager.create(context)
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {},
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    LaunchedEffect(currentDarkTheme) {
        onThemeChanged(currentDarkTheme)
    }

    NexoraTheme(darkTheme = currentDarkTheme) {
        Box(modifier = Modifier.fillMaxSize()) {
            val user = currentUser
            if (!hasFirebaseConfig && offlineMode) {
                val localViewModel: NexoraLocalViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            NexoraLocalViewModel(
                                appContext = app,
                                localStore = NexoraLocalStore(app)
                            )
                        }
                    }
                )
                val state by localViewModel.uiState.collectAsStateWithLifecycle()
                LaunchedEffect(state.isDarkTheme) {
                    currentDarkTheme = state.isDarkTheme
                }
                NexoraWorkspaceShell(
                    viewModel = localViewModel,
                    isOfflineMode = true,
                    onSignOut = { offlineMode = false }
                )
            } else if (!hasFirebaseConfig || user == null) {
                AuthScreen(
                    onAuthSuccess = {},
                    firebaseConfigured = hasFirebaseConfig,
                    onContinueOffline = if (!hasFirebaseConfig) {
                        { offlineMode = true }
                    } else null
                )
            } else {
                val uid = user.uid
                androidx.compose.runtime.key(uid) {
                    val cloudViewModel: NexoraCloudViewModel = viewModel(
                        key = uid,
                        factory = viewModelFactory {
                            initializer {
                                val app = checkNotNull(this[APPLICATION_KEY]) {
                                    "APPLICATION_KEY missing from CreationExtras"
                                }
                                val databaseId = app.getString(R.string.firestore_database_id)
                                val db = FirebaseFirestore.getInstance(databaseId)
                                NexoraCloudViewModel(
                                    appContext = app,
                                    repository = NexoraCloudRepository(db),
                                    localStore = NexoraLocalStore(app),
                                    currentUserId = uid,
                                    initialDisplayName = user.displayName ?: "Explorer",
                                    initialEmail = user.email ?: ""
                                )
                            }
                        }
                    )
                    val state by cloudViewModel.uiState.collectAsStateWithLifecycle()
                    LaunchedEffect(state.isDarkTheme) {
                        currentDarkTheme = state.isDarkTheme
                    }
                    NexoraWorkspaceShell(
                        viewModel = cloudViewModel,
                        isOfflineMode = false,
                        onSignOut = {
                            val credentialManager = CredentialManager.create(context)
                            signOut(credentialManager, scope)
                        }
                    )
                }
            }

            AnimatedVisibility(
                visible = showSplash,
                exit = fadeOut(tween(300))
            ) {
                SplashScreen(
                    onFinished = { showSplash = false },
                    reducedMotion = localStore.loadState().reducedMotionEnabled
                )
            }
        }
    }
}

@Composable
private fun NexoraWorkspaceShell(
    viewModel: NexoraWorkspaceContract,
    isOfflineMode: Boolean,
    onSignOut: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val showSnackbar: (String) -> Unit = { msg ->
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    val exportJson: () -> Unit = {
        val json = viewModel.exportDataJson()
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_SUBJECT, "NEXORA AI Workspace Export")
            putExtra(Intent.EXTRA_TEXT, json)
        }
        context.startActivity(Intent.createChooser(intent, "Export NEXORA AI Data"))
    }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val inOverlayScreen = state.inSettings || state.inModelManager

    BackHandler(enabled = !inOverlayScreen && state.currentTab != NexoraTab.HOME) {
        viewModel.selectTab(NexoraTab.HOME)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier.navigationBarsPadding()
                )
            },
            bottomBar = {
                if (!useRail && !inOverlayScreen) {
                    NexoraBottomNavBar(
                        currentTab = state.currentTab,
                        onSelectTab = { viewModel.selectTab(it) }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .statusBarsPadding()
            ) {
                if (useRail && !inOverlayScreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        NexoraTab.entries.forEach { tab ->
                            val selected = state.currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) }
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 780.dp)

                    if (state.inModelManager) {
                        ModelManagerScreen(
                            state = state,
                            onBack = { viewModel.closeModelManager() },
                            onApplyAndTestModel = viewModel::applyAndTestModel,
                            onOpenSettings = viewModel::openSettings,
                            onShowMessage = showSnackbar,
                            modifier = contentModifier.navigationBarsPadding()
                        )
                    } else if (state.inSettings) {
                        SettingsScreen(
                            state = state,
                            onBack = { viewModel.closeSettings() },
                            onOpenModelManager = viewModel::openModelManager,
                            onSetDarkTheme = viewModel::setDarkTheme,
                            onSetReducedMotion = viewModel::setReducedMotion,
                            onSetLanguage = viewModel::setLanguage,
                            onSetNotifications = viewModel::setNotifications,
                            onSetAiProvider = viewModel::setAiProvider,
                            onSaveProviderConfig = viewModel::saveProviderConfig,
                            onTestProviderConnection = viewModel::testProviderConnection,
                            onExportData = exportJson,
                            onResetData = viewModel::resetAllLocalData,
                            modifier = contentModifier.navigationBarsPadding()
                        )
                    } else {
                        AnimatedContent(
                            targetState = state.currentTab,
                            transitionSpec = {
                                if (state.reducedMotionEnabled) {
                                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                } else {
                                    val forward = targetState.ordinal >= initialState.ordinal
                                    (fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                                        slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { width ->
                                            if (forward) width / 16 else -width / 16
                                        }) togetherWith
                                        (fadeOut(tween(180)) +
                                            slideOutHorizontally(tween(180)) { width ->
                                                if (forward) -width / 20 else width / 20
                                            })
                                }
                            },
                            label = "nexora_tab_transition"
                        ) { tab ->
                            when (tab) {
                                NexoraTab.HOME -> HomeScreen(
                                    state = state,
                                    gateway = viewModel.aiGateway,
                                    searchableTools = viewModel.searchableTools,
                                    onSearchChange = viewModel::updateSearchQuery,
                                    onNavigate = viewModel::selectTab,
                                    onQuickAsk = { prompt ->
                                        viewModel.createNewConversation()
                                        viewModel.selectTab(NexoraTab.AI)
                                        viewModel.sendPromptDraft(prompt)
                                    },
                                    onOpenConversation = { convoId ->
                                        viewModel.selectConversation(convoId)
                                        viewModel.selectTab(NexoraTab.AI)
                                    },
                                    onOpenModelManager = viewModel::openModelManager,
                                    onOpenSettings = viewModel::openSettings,
                                    onToggleTask = viewModel::toggleTask,
                                    onRunAutomation = viewModel::runWorkspaceAutomation,
                                    onClearAutomationReport = viewModel::clearAutomationReport,
                                    modifier = contentModifier
                                )
                                NexoraTab.AI -> AiAssistantScreen(
                                    state = state,
                                    gateway = viewModel.aiGateway,
                                    onNewChat = viewModel::createNewConversation,
                                    onSelectChat = viewModel::selectConversation,
                                    onRenameChat = viewModel::renameConversation,
                                    onDeleteChat = viewModel::deleteConversation,
                                    onAttachUri = viewModel::attachPickedUri,
                                    onRemoveAttachment = viewModel::removePendingAttachment,
                                    onSendPrompt = viewModel::sendPromptDraft,
                                    onStopGeneration = viewModel::stopAiGeneration,
                                    onRegenerate = viewModel::regenerateLastResponse,
                                    onRunAutomation = viewModel::runWorkspaceAutomation,
                                    onClearAutomationReport = viewModel::clearAutomationReport,
                                    onQuickAddTask = { title ->
                                        viewModel.addTask(title, "AI", TaskPriority.MEDIUM)
                                    },
                                    onQuickAddNote = viewModel::addNote,
                                    onQuickAddScript = { title, body ->
                                        viewModel.saveCreatorScript(null, title, "Short", "", body, "", "#Shorts", "")
                                    },
                                    onOpenInDevLab = viewModel::sendCodeToDevLab,
                                    onChangeLanguage = viewModel::setLanguage,
                                    onOpenModelManager = viewModel::openModelManager,
                                    onOpenSettings = viewModel::openSettings,
                                    onShowMessage = showSnackbar,
                                    modifier = contentModifier
                                )
                                NexoraTab.STUDY -> StudyMasterScreen(
                                    state = state,
                                    onSelectClass = viewModel::selectClassLevel,
                                    onSelectSubject = viewModel::selectSubject,
                                    onSelectSubTab = viewModel::setStudySubTab,
                                    onToggleChapter = viewModel::toggleChapterCompleted,
                                    onAddTimetableSlot = viewModel::addTimetableSlot,
                                    onDeleteTimetableSlot = viewModel::deleteTimetableSlot,
                                    onExplainTopic = viewModel::explainStudyTopic,
                                    onGenerateAiQuiz = viewModel::generateAiStudyQuiz,
                                    onGenerateAiFlashcards = viewModel::generateAiStudyFlashcards,
                                    onClearAiOutputs = viewModel::clearStudyAiOutputs,
                                    onSaveExplanationToNotes = viewModel::addNote,
                                    modifier = contentModifier
                                )
                                NexoraTab.STUDIO -> CreatorStudioScreen(
                                    state = state,
                                    onSelectSubTab = viewModel::setStudioSubTab,
                                    onAddIdea = viewModel::addCreatorIdea,
                                    onUpdateIdea = viewModel::updateCreatorIdea,
                                    onCycleIdeaStatus = viewModel::cycleIdeaStatus,
                                    onDeleteIdea = viewModel::deleteCreatorIdea,
                                    onSaveScript = viewModel::saveCreatorScript,
                                    onDeleteScript = viewModel::deleteCreatorScript,
                                    onGenerateAiIdeas = viewModel::generateAiCreatorIdeas,
                                    onGenerateAiFullScript = viewModel::generateAiFullScript,
                                    onSetYouTubeConnecting = viewModel::setYouTubeConnecting,
                                    onYouTubeAuthorized = viewModel::onYouTubeAuthorized,
                                    onConnectYouTubeWithApiKey = viewModel::connectYouTubeWithApiKey,
                                    onConnectYouTubeWithAccessToken = viewModel::connectYouTubeWithAccessToken,
                                    onYouTubeError = viewModel::setYouTubeError,
                                    onDisconnectYouTube = viewModel::disconnectYouTube,
                                    onApproveAndUploadVideo = viewModel::approveAndUploadVideo,
                                    onClearUploadProgress = viewModel::clearUploadProgress,
                                    onDeleteUploadRecord = viewModel::deleteUploadRecord,
                                    onShowMessage = showSnackbar,
                                    modifier = contentModifier
                                )
                                NexoraTab.TOOLS -> ToolsScreen(
                                    state = state,
                                    onSelectSubTab = viewModel::setToolsSubTab,
                                    onAddTask = viewModel::addTask,
                                    onToggleTask = viewModel::toggleTask,
                                    onDeleteTask = viewModel::deleteTask,
                                    onAddHabit = viewModel::addHabit,
                                    onToggleHabit = viewModel::toggleHabit,
                                    onAddGoal = viewModel::addGoal,
                                    onUpdateGoalProgress = viewModel::updateGoalProgress,
                                    onDeleteGoal = viewModel::deleteGoal,
                                    onAddNote = viewModel::addNote,
                                    onDeleteNote = viewModel::deleteNote,
                                    onUpdateDevCode = viewModel::updateDevCode,
                                    onFormatDevCode = viewModel::formatDevCode,
                                    onAssistDevCode = viewModel::assistDevLabCode,
                                    onSetDevRunJs = viewModel::setDevRunJsEnabled,
                                    onSelectAspectRatio = viewModel::selectAspectRatio,
                                    onAddCreativeAsset = viewModel::addCreativeAsset,
                                    onGenerateAiImage = viewModel::generateCreativeAiImage,
                                    onClearImageGenError = viewModel::clearImageGenError,
                                    onRemoveCreativeAsset = viewModel::removeCreativeAsset,
                                    modifier = contentModifier
                                )
                                NexoraTab.PROFILE -> ProfileScreen(
                                    state = state,
                                    onUpdateProfile = viewModel::updateProfile,
                                    onOpenModelManager = viewModel::openModelManager,
                                    onOpenSettings = viewModel::openSettings,
                                    onExportData = exportJson,
                                    onSignOut = onSignOut,
                                    isOfflineMode = isOfflineMode,
                                    modifier = contentModifier
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NexoraBottomNavBar(
    currentTab: NexoraTab,
    onSelectTab: (NexoraTab) -> Unit
) {
    Surface(
        color = NexoraThemeExtras.colors.glassSurface,
        border = BorderStroke(0.5.dp, NexoraThemeExtras.colors.cardBorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            NexoraTab.entries.forEach { tab ->
                val selected = currentTab == tab
                val tint = if (selected) NexoraThemeExtras.colors.accentBlue else NexoraThemeExtras.colors.textMuted

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 52.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 4.dp)
                        .testTag("nav_${tab.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                else Color.Transparent
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = tabIcon(tab, selected),
                            contentDescription = tab.label,
                            tint = tint,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = tab.label,
                        fontSize = 10.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = tint,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip
                    )
                }
            }
        }
    }
}

private fun tabIcon(tab: NexoraTab, selected: Boolean): ImageVector = when (tab) {
    NexoraTab.HOME -> if (selected) Icons.Filled.Home else Icons.Outlined.Home
    NexoraTab.AI -> if (selected) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome
    NexoraTab.STUDY -> if (selected) Icons.Filled.School else Icons.Outlined.School
    NexoraTab.STUDIO -> if (selected) Icons.Filled.VideoLibrary else Icons.Outlined.VideoLibrary
    NexoraTab.TOOLS -> if (selected) Icons.Filled.Build else Icons.Outlined.Build
    NexoraTab.PROFILE -> if (selected) Icons.Filled.Person else Icons.Outlined.Person
}
