package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.HistoryEdu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.HistoryEdu
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.PreferencesStore
import com.example.data.ReminderSettings
import com.example.data.StoryMediaUploader
import com.example.data.StoryRepository
import com.example.data.model.CustomQuestion
import com.example.data.model.IdentityMode
import com.example.data.model.JournalThemeId
import com.example.data.model.MutedAuthor
import com.example.data.model.Question
import com.example.data.model.Story
import com.example.data.model.StoryCategory
import com.example.data.model.UiState
import com.example.data.questions.QuestionBank
import com.example.reminder.ReminderScheduler
import com.example.ui.MainViewModel
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutFromMyStory
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.SharingWallScreen
import com.example.ui.screens.StoryDetailScreen
import com.example.ui.screens.StoryEditorScreen
import com.example.ui.screens.TimelineScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.MyStoryTheme
import com.example.widget.MyStoryWidgetProvider
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    TODAY("Today", Icons.Filled.WbSunny, Icons.Outlined.WbSunny),
    LIBRARY("Library", Icons.Filled.AutoStories, Icons.Outlined.AutoStories),
    WALL("Wall", Icons.Filled.Public, Icons.Outlined.Public),
    TIMELINE("Timeline", Icons.Filled.HistoryEdu, Icons.Outlined.HistoryEdu),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person)
}

private data class EditorTarget(
    val question: Question,
    val existingStory: Story? = null
)

private data class WidgetLaunchRequest(
    val questionId: String,
    val openEditor: Boolean,
    val nonce: Long = System.nanoTime()
)

class MainActivity : ComponentActivity() {
    private var widgetLaunchState by mutableStateOf<WidgetLaunchRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consumeWidgetIntent(intent)
        setContent {
            var activeTheme by remember { mutableStateOf(JournalThemeId.PARCHMENT) }

            MyStoryTheme(themeId = activeTheme) {
                Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
                    MyStoryRoot(
                        activeTheme = activeTheme,
                        widgetLaunchRequest = widgetLaunchState,
                        onConsumeWidgetLaunch = { widgetLaunchState = null },
                        onThemeChanged = { activeTheme = it }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeWidgetIntent(intent)
    }

    private fun consumeWidgetIntent(intent: Intent?) {
        val qid = intent?.getStringExtra(MyStoryWidgetProvider.EXTRA_QUESTION_ID)
        if (!qid.isNullOrBlank()) {
            widgetLaunchState = WidgetLaunchRequest(
                questionId = qid,
                openEditor = intent.getBooleanExtra(MyStoryWidgetProvider.EXTRA_OPEN_EDITOR, false)
            )
            intent.removeExtra(MyStoryWidgetProvider.EXTRA_QUESTION_ID)
            intent.removeExtra(MyStoryWidgetProvider.EXTRA_OPEN_EDITOR)
        }
    }
}

@Composable
private fun MyStoryRoot(
    activeTheme: JournalThemeId,
    widgetLaunchRequest: WidgetLaunchRequest?,
    onConsumeWidgetLaunch: () -> Unit,
    onThemeChanged: (JournalThemeId) -> Unit
) {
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
        val uid = user.uid
        val fallbackName = user.displayName?.takeIf { it.isNotBlank() }
            ?: user.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
            ?: "Storyteller"

        key(uid) {
            AuthenticatedMyStoryApp(
                currentUserId = uid,
                fallbackDisplayName = fallbackName,
                activeTheme = activeTheme,
                widgetLaunchRequest = widgetLaunchRequest,
                onConsumeWidgetLaunch = onConsumeWidgetLaunch,
                onThemeChanged = onThemeChanged
            )
        }
    }
}

@Composable
private fun AuthenticatedMyStoryApp(
    currentUserId: String,
    fallbackDisplayName: String,
    activeTheme: JournalThemeId,
    widgetLaunchRequest: WidgetLaunchRequest?,
    onConsumeWidgetLaunch: () -> Unit,
    onThemeChanged: (JournalThemeId) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MainViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY])
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                MainViewModel(
                    repository = StoryRepository(db = db, mediaUploader = StoryMediaUploader(app)),
                    preferencesStore = PreferencesStore(app),
                    currentUserId = currentUserId,
                    fallbackDisplayName = fallbackDisplayName,
                    onThemeApplied = onThemeChanged,
                    onWidgetQuestionChanged = { q -> MyStoryWidgetProvider.pushUpdate(app, q) },
                    onReminderChanged = { settings ->
                        if (settings.enabled) {
                            ReminderScheduler.schedule(
                                context = app,
                                frequency = settings.frequency,
                                hourOfDay = settings.hour,
                                minute = settings.minute
                            )
                        } else {
                            ReminderScheduler.cancel(app)
                        }
                    }
                )
            }
        }
    )

    val dailyQuestion by viewModel.dailyQuestion.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val storiesState by viewModel.storiesState.collectAsStateWithLifecycle()
    val milestonesState by viewModel.milestonesState.collectAsStateWithLifecycle()
    val publicStoriesState by viewModel.publicStoriesState.collectAsStateWithLifecycle()
    val customQuestionsState by viewModel.customQuestionsState.collectAsStateWithLifecycle()
    val mutedAuthorsState by viewModel.mutedAuthorsState.collectAsStateWithLifecycle()
    val reflectionsState by viewModel.reflectionsState.collectAsStateWithLifecycle()
    val commentsState by viewModel.commentsState.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val uploadProgress by viewModel.uploadProgress.collectAsStateWithLifecycle()
    val reminderSettings by viewModel.reminderSettings.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val stories = (storiesState as? UiState.Success)?.data.orEmpty()
    val customQuestions = (customQuestionsState as? UiState.Success)?.data.orEmpty()
    val mutedAuthors = (mutedAuthorsState as? UiState.Success)?.data.orEmpty()
    val answeredIds = remember(stories) { stories.map { it.questionId }.toSet() }
    val authorDisplayName = profile?.resolveDisplayName(fallbackDisplayName) ?: fallbackDisplayName
    val authorIdentityMode = IdentityMode.fromRaw(profile?.identityMode)

    var currentTab by remember { mutableStateOf(MainTab.TODAY) }
    var editorTarget by remember { mutableStateOf<EditorTarget?>(null) }
    var activeDetailStoryId by remember { mutableStateOf<String?>(null) }
    val activeDetailStory = remember(activeDetailStoryId, stories) {
        stories.firstOrNull { it.id == activeDetailStoryId }
    }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(widgetLaunchRequest?.nonce) {
        val req = widgetLaunchRequest ?: return@LaunchedEffect
        val q = QuestionBank.byId(req.questionId)
        if (q != null) {
            viewModel.setDailyQuestion(q)
            if (req.openEditor) {
                editorTarget = EditorTarget(question = q)
            } else {
                currentTab = MainTab.TODAY
            }
        }
        onConsumeWidgetLaunch()
    }

    LaunchedEffect(activeDetailStoryId) {
        viewModel.selectStoryForReflections(activeDetailStoryId)
    }

    // Sub-screens take full focus cleanly
    val editor = editorTarget
    if (editor != null) {
        StoryEditorScreen(
            question = editor.question,
            existingStory = editor.existingStory,
            isSaving = isSaving,
            uploadProgress = uploadProgress,
            authorDisplayName = authorDisplayName,
            authorIdentityMode = authorIdentityMode,
            onLoadDraft = viewModel::loadDraft,
            onSaveDraft = viewModel::saveDraft,
            onClearDraft = viewModel::clearDraft,
            onBack = { editorTarget = null },
            onSave = { title, body, mood, lifeStage, visibility, commentPolicy, mediaUris, mediaTypes, shareMedia ->
                viewModel.saveStory(
                    existing = editor.existingStory,
                    question = editor.question,
                    title = title,
                    body = body,
                    mood = mood,
                    lifeStage = lifeStage,
                    visibility = visibility,
                    commentPolicy = commentPolicy,
                    mediaUris = mediaUris,
                    mediaTypes = mediaTypes,
                    shareMedia = shareMedia,
                    onSuccess = { savedId ->
                        editorTarget = null
                        activeDetailStoryId = savedId
                    }
                )
            }
        )
        return
    }

    if (activeDetailStory != null) {
        StoryDetailScreen(
            story = activeDetailStory,
            reflectionsState = reflectionsState,
            isSaving = isSaving,
            onBack = { activeDetailStoryId = null },
            onEditStory = { s ->
                val q = QuestionBank.byId(s.questionId) ?: Question(
                    id = s.questionId,
                    category = StoryCategory.fromRaw(s.category),
                    text = s.questionText,
                    isCustom = s.questionId.startsWith("custom_")
                )
                editorTarget = EditorTarget(question = q, existingStory = s)
            },
            onDeleteStory = { id ->
                viewModel.deleteStory(id) {
                    activeDetailStoryId = null
                }
            },
            onAddReflection = { body, tag, mood, onDone ->
                viewModel.addReflection(activeDetailStory.id, body, tag, mood, onDone)
            }
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        if (useRail) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        MainTabContent(
                            currentTab = currentTab,
                            currentUserId = currentUserId,
                            displayName = authorDisplayName,
                            fallbackName = fallbackDisplayName,
                            dailyQuestion = dailyQuestion,
                            profile = profile,
                            storiesState = storiesState,
                            milestonesState = milestonesState,
                            publicStoriesState = publicStoriesState,
                            commentsState = commentsState,
                            customQuestions = customQuestions,
                            mutedAuthors = mutedAuthors,
                            answeredIds = answeredIds,
                            activeTheme = activeTheme,
                            reminderSettings = reminderSettings,
                            isSaving = isSaving,
                            onAnswerQuestion = { q -> editorTarget = EditorTarget(question = q) },
                            onAnotherQuestion = { viewModel.pickAnotherDailyQuestion() },
                            onOpenStory = { s -> activeDetailStoryId = s.id },
                            onNavigateTab = { currentTab = it },
                            onAddCustomQuestion = viewModel::addCustomQuestion,
                            onDeleteCustomQuestion = viewModel::deleteCustomQuestion,
                            onAddMilestone = viewModel::addMilestone,
                            onDeleteMilestone = viewModel::deleteMilestone,
                            onSelectPublicStory = viewModel::selectPublicStoryForComments,
                            onAddComment = viewModel::addComment,
                            onDeleteComment = viewModel::deleteComment,
                            onReportPublicStory = viewModel::reportPublicStory,
                            onMuteAuthor = viewModel::muteAuthor,
                            onUnmuteAuthor = viewModel::unmuteAuthor,
                            onQuickToggleComments = viewModel::quickToggleComments,
                            onQuickUnpublishStory = viewModel::quickUnpublishStory,
                            onSelectTheme = viewModel::applyTheme,
                            onSaveProfile = viewModel::saveProfile,
                            onUpdateReminderSettings = viewModel::updateReminderSettings,
                            onPrepareExport = viewModel::prepareExportContent,
                            onDeleteAccount = { onDone ->
                                viewModel.deleteAccountAndData {
                                    onDone()
                                    signOutFromMyStory(credentialManager, scope)
                                }
                            },
                            onSignOut = {
                                signOutFromMyStory(credentialManager, scope)
                            }
                        )
                    }
                }
            }
        } else {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    MainTabContent(
                        currentTab = currentTab,
                        currentUserId = currentUserId,
                        displayName = authorDisplayName,
                        fallbackName = fallbackDisplayName,
                        dailyQuestion = dailyQuestion,
                        profile = profile,
                        storiesState = storiesState,
                        milestonesState = milestonesState,
                        publicStoriesState = publicStoriesState,
                        commentsState = commentsState,
                        customQuestions = customQuestions,
                        mutedAuthors = mutedAuthors,
                        answeredIds = answeredIds,
                        activeTheme = activeTheme,
                        reminderSettings = reminderSettings,
                        isSaving = isSaving,
                        onAnswerQuestion = { q -> editorTarget = EditorTarget(question = q) },
                        onAnotherQuestion = { viewModel.pickAnotherDailyQuestion() },
                        onOpenStory = { s -> activeDetailStoryId = s.id },
                        onNavigateTab = { currentTab = it },
                        onAddCustomQuestion = viewModel::addCustomQuestion,
                        onDeleteCustomQuestion = viewModel::deleteCustomQuestion,
                        onAddMilestone = viewModel::addMilestone,
                        onDeleteMilestone = viewModel::deleteMilestone,
                        onSelectPublicStory = viewModel::selectPublicStoryForComments,
                        onAddComment = viewModel::addComment,
                        onDeleteComment = viewModel::deleteComment,
                        onReportPublicStory = viewModel::reportPublicStory,
                        onMuteAuthor = viewModel::muteAuthor,
                        onUnmuteAuthor = viewModel::unmuteAuthor,
                        onQuickToggleComments = viewModel::quickToggleComments,
                        onQuickUnpublishStory = viewModel::quickUnpublishStory,
                        onSelectTheme = viewModel::applyTheme,
                        onSaveProfile = viewModel::saveProfile,
                        onUpdateReminderSettings = viewModel::updateReminderSettings,
                        onPrepareExport = viewModel::prepareExportContent,
                        onDeleteAccount = { onDone ->
                            viewModel.deleteAccountAndData {
                                onDone()
                                signOutFromMyStory(credentialManager, scope)
                            }
                        },
                        onSignOut = {
                            signOutFromMyStory(credentialManager, scope)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MainTabContent(
    currentTab: MainTab,
    currentUserId: String,
    displayName: String,
    fallbackName: String,
    dailyQuestion: Question,
    profile: com.example.data.model.UserProfile?,
    storiesState: UiState<List<Story>>,
    milestonesState: UiState<List<com.example.data.model.Milestone>>,
    publicStoriesState: UiState<List<com.example.data.model.PublicStory>>,
    commentsState: UiState<List<com.example.data.model.StoryComment>>,
    customQuestions: List<CustomQuestion>,
    mutedAuthors: List<MutedAuthor>,
    answeredIds: Set<String>,
    activeTheme: JournalThemeId,
    reminderSettings: ReminderSettings,
    isSaving: Boolean,
    onAnswerQuestion: (Question) -> Unit,
    onAnotherQuestion: () -> Unit,
    onOpenStory: (Story) -> Unit,
    onNavigateTab: (MainTab) -> Unit,
    onAddCustomQuestion: (StoryCategory, String, () -> Unit) -> Unit,
    onDeleteCustomQuestion: (String) -> Unit,
    onAddMilestone: (String, String, Int, Int, StoryCategory, () -> Unit) -> Unit,
    onDeleteMilestone: (String) -> Unit,
    onSelectPublicStory: (String?) -> Unit,
    onAddComment: (String, String, () -> Unit) -> Unit,
    onDeleteComment: (String, String) -> Unit,
    onReportPublicStory: (String, String, () -> Unit) -> Unit,
    onMuteAuthor: (String, String) -> Unit,
    onUnmuteAuthor: (String, String) -> Unit,
    onQuickToggleComments: (String, Boolean) -> Unit,
    onQuickUnpublishStory: (String) -> Unit,
    onSelectTheme: (JournalThemeId) -> Unit,
    onSaveProfile: (com.example.data.model.IdentityMode, String, String, String, JournalThemeId) -> Unit,
    onUpdateReminderSettings: (ReminderSettings) -> Unit,
    onPrepareExport: (Boolean, (String) -> Unit) -> Unit,
    onDeleteAccount: (() -> Unit) -> Unit,
    onSignOut: () -> Unit
) {
    val stories = (storiesState as? UiState.Success)?.data.orEmpty()
    val publicStoryCount = (publicStoriesState as? UiState.Success)?.data?.size ?: 0
    when (currentTab) {
        MainTab.TODAY -> TodayScreen(
            dailyQuestion = dailyQuestion,
            storiesState = storiesState,
            publicStoryCount = publicStoryCount,
            displayName = displayName,
            onAnswerQuestion = onAnswerQuestion,
            onAnotherQuestion = onAnotherQuestion,
            onOpenStory = onOpenStory,
            onExploreLibrary = { onNavigateTab(MainTab.LIBRARY) },
            onOpenWall = { onNavigateTab(MainTab.WALL) },
            onOpenTimeline = { onNavigateTab(MainTab.TIMELINE) }
        )
        MainTab.LIBRARY -> LibraryScreen(
            answeredQuestionIds = answeredIds,
            customQuestions = customQuestions,
            isSaving = isSaving,
            onAddCustomQuestion = onAddCustomQuestion,
            onDeleteCustomQuestion = onDeleteCustomQuestion,
            onSelectQuestion = onAnswerQuestion
        )
        MainTab.WALL -> SharingWallScreen(
            currentUserId = currentUserId,
            publicStoriesState = publicStoriesState,
            commentsState = commentsState,
            mutedAuthors = mutedAuthors,
            isSaving = isSaving,
            onAnswerQuestion = onAnswerQuestion,
            onSelectPublicStory = onSelectPublicStory,
            onAddComment = onAddComment,
            onDeleteComment = onDeleteComment,
            onReportPublicStory = onReportPublicStory,
            onMuteAuthor = onMuteAuthor,
            onUnmuteAuthor = onUnmuteAuthor,
            onQuickToggleComments = onQuickToggleComments,
            onQuickUnpublishStory = onQuickUnpublishStory
        )
        MainTab.TIMELINE -> TimelineScreen(
            storiesState = storiesState,
            milestonesState = milestonesState,
            isSaving = isSaving,
            onOpenStory = onOpenStory,
            onAddMilestone = onAddMilestone,
            onDeleteMilestone = onDeleteMilestone
        )
        MainTab.PROFILE -> ProfileScreen(
            profile = profile,
            stories = stories,
            dailyQuestion = dailyQuestion,
            activeTheme = activeTheme,
            reminderSettings = reminderSettings,
            isSaving = isSaving,
            fallbackName = fallbackName,
            onSelectTheme = onSelectTheme,
            onSaveProfile = onSaveProfile,
            onUpdateReminderSettings = onUpdateReminderSettings,
            onPrepareExport = onPrepareExport,
            onDeleteAccount = onDeleteAccount,
            onSignOut = onSignOut
        )
    }
}
