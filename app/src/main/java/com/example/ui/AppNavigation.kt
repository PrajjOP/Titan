package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Quiz
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.data.JeeQuestion
import com.example.data.JeeRepository
import com.example.data.QuestionStatus
import com.example.data.SketchStorage
import com.example.data.StudyNote
import com.example.data.Subject
import com.example.data.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.performSignOut
import com.example.ui.components.AccountProfileDialog
import com.example.ui.draw.DrawingScreen
import com.example.ui.notebook.NoteEditorScreen
import com.example.ui.notebook.NotebookScreen
import com.example.ui.questions.QuestionEditorScreen
import com.example.ui.questions.QuestionsScreen
import com.example.ui.tutor.AiTutorScreen
import com.example.ui.tutor.AiTutorViewModel
import com.example.viewmodel.JeeViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    NOTEBOOK("Notebook", Icons.Rounded.MenuBook, Icons.Outlined.MenuBook, "nav_notebook"),
    QUESTIONS("Questions", Icons.Rounded.Quiz, Icons.Outlined.Quiz, "nav_questions"),
    DRAW("Draw", Icons.Rounded.Brush, Icons.Outlined.Brush, "nav_draw"),
    TUTOR("AI Tutor", Icons.Rounded.GraphicEq, Icons.Outlined.GraphicEq, "nav_tutor")
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedWorkspace(
                currentUserId = user.uid,
                userDisplayName = user.displayName.orEmpty(),
                userEmail = user.email.orEmpty()
            )
        }
    }
}

@Composable
private fun AuthenticatedWorkspace(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val jeeViewModel: JeeViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val repo = JeeRepository(db)
                val storage = SketchStorage(app)
                JeeViewModel(repo, storage, currentUserId)
            }
        }
    )

    val tutorViewModel: AiTutorViewModel = viewModel(key = "tutor_$currentUserId")

    val notesState by jeeViewModel.notesState.collectAsStateWithLifecycle()
    val questionsState by jeeViewModel.questionsState.collectAsStateWithLifecycle()
    val sketchesState by jeeViewModel.sketchesState.collectAsStateWithLifecycle()
    val selectedNoteSubject by jeeViewModel.selectedNoteSubject.collectAsStateWithLifecycle()
    val selectedQuestionSubject by jeeViewModel.selectedQuestionSubject.collectAsStateWithLifecycle()
    val noteSearchQuery by jeeViewModel.noteSearchQuery.collectAsStateWithLifecycle()
    val questionSearchQuery by jeeViewModel.questionSearchQuery.collectAsStateWithLifecycle()
    val pendingTutorSubject by jeeViewModel.pendingTutorSubject.collectAsStateWithLifecycle()
    val pendingTargetNote by jeeViewModel.pendingSketchLinkNote.collectAsStateWithLifecycle()
    val pendingTargetQuestion by jeeViewModel.pendingSketchLinkQuestion.collectAsStateWithLifecycle()

    var currentTab by remember { mutableStateOf(MainTab.NOTEBOOK) }
    var editingNote by remember { mutableStateOf<StudyNote?>(null) }
    var editingQuestion by remember { mutableStateOf<JeeQuestion?>(null) }
    var showProfileDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(jeeViewModel) {
        jeeViewModel.statusMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Secondary Full-Screen Editors (each has BackHandler internally!)
    val activeNote = editingNote
    if (activeNote != null) {
        NoteEditorScreen(
            initialNote = activeNote,
            userId = currentUserId,
            sketchStorage = jeeViewModel.sketchStorage,
            onBack = { editingNote = null },
            onSave = { updated ->
                jeeViewModel.saveNote(updated) { editingNote = null }
            },
            onDelete = { id ->
                jeeViewModel.deleteNote(id) { editingNote = null }
            },
            onOpenInDrawTab = { draft ->
                jeeViewModel.saveNote(draft) { savedId ->
                    jeeViewModel.setPendingSketchTarget(note = draft.copy(id = savedId))
                    editingNote = null
                    currentTab = MainTab.DRAW
                }
            },
            onAskVoiceTutor = { subj, prompt ->
                jeeViewModel.prepareTutorContext(subj, prompt)
                editingNote = null
                currentTab = MainTab.TUTOR
            }
        )
        return
    }

    val activeQuestion = editingQuestion
    if (activeQuestion != null) {
        QuestionEditorScreen(
            initialQuestion = activeQuestion,
            userId = currentUserId,
            sketchStorage = jeeViewModel.sketchStorage,
            onBack = { editingQuestion = null },
            onSave = { updated ->
                jeeViewModel.saveQuestion(updated) { editingQuestion = null }
            },
            onDelete = { id ->
                jeeViewModel.deleteQuestion(id) { editingQuestion = null }
            },
            onOpenInDrawTab = { draft ->
                jeeViewModel.saveQuestion(draft) { savedId ->
                    jeeViewModel.setPendingSketchTarget(question = draft.copy(id = savedId))
                    editingQuestion = null
                    currentTab = MainTab.DRAW
                }
            },
            onAskVoiceTutor = { subj, prompt ->
                jeeViewModel.prepareTutorContext(subj, prompt)
                editingQuestion = null
                currentTab = MainTab.TUTOR
            }
        )
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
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
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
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
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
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
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                when (currentTab) {
                    MainTab.NOTEBOOK -> NotebookScreen(
                        notesState = notesState,
                        questionsState = questionsState,
                        selectedSubject = selectedNoteSubject,
                        searchQuery = noteSearchQuery,
                        userDisplayName = userDisplayName,
                        onSubjectSelected = jeeViewModel::setNoteSubjectFilter,
                        onSearchQueryChange = jeeViewModel::setNoteSearchQuery,
                        onOpenNote = { editingNote = it },
                        onCreateNote = { subj ->
                            editingNote = StudyNote(userId = currentUserId, subject = subj.name)
                        },
                        onTogglePin = jeeViewModel::toggleNotePin,
                        onDeleteNote = { jeeViewModel.deleteNote(it.id) },
                        onQuickJumpDraw = { currentTab = MainTab.DRAW },
                        onOpenProfile = { showProfileDialog = true },
                        modifier = Modifier.weight(1f)
                    )
                    MainTab.QUESTIONS -> QuestionsScreen(
                        questionsState = questionsState,
                        selectedSubject = selectedQuestionSubject,
                        searchQuery = questionSearchQuery,
                        onSubjectSelected = jeeViewModel::setQuestionSubject,
                        onSearchQueryChange = jeeViewModel::setQuestionSearchQuery,
                        onAddQuestion = { subj ->
                            editingQuestion = JeeQuestion(userId = currentUserId, subject = subj.name)
                        },
                        onOpenQuestion = { editingQuestion = it },
                        onCycleStatus = { q ->
                            val next = when (q.statusEnum) {
                                QuestionStatus.UNSOLVED -> QuestionStatus.SOLVED
                                QuestionStatus.SOLVED -> QuestionStatus.NEEDS_REVISION
                                QuestionStatus.NEEDS_REVISION -> QuestionStatus.UNSOLVED
                            }
                            jeeViewModel.updateQuestionStatus(q.id, next)
                        },
                        onToggleBookmark = jeeViewModel::toggleQuestionBookmark,
                        onDeleteQuestion = { jeeViewModel.deleteQuestion(it.id) },
                        onAskVoiceTutor = { subj, prompt ->
                            jeeViewModel.prepareTutorContext(subj, prompt)
                            currentTab = MainTab.TUTOR
                        },
                        modifier = Modifier.weight(1f)
                    )
                    MainTab.DRAW -> DrawingScreen(
                        userId = currentUserId,
                        sketchStorage = jeeViewModel.sketchStorage,
                        savedSketches = (sketchesState as? UiState.Success)?.data.orEmpty(),
                        pendingTargetNote = pendingTargetNote,
                        pendingTargetQuestion = pendingTargetQuestion,
                        onClearPendingTarget = jeeViewModel::clearPendingSketchTarget,
                        onSaveSketch = { bmp, title, subj, paper, hasMedia, mediaType, strokes ->
                            jeeViewModel.saveSketch(
                                bitmap = bmp,
                                title = title,
                                subject = subj,
                                paperStyle = paper,
                                hasBackgroundMedia = hasMedia,
                                mediaType = mediaType,
                                strokeCount = strokes
                            )
                        },
                        onDeleteSketch = jeeViewModel::deleteSketch,
                        onNotify = jeeViewModel::notify,
                        modifier = Modifier.weight(1f)
                    )
                    MainTab.TUTOR -> AiTutorScreen(
                        tutorViewModel = tutorViewModel,
                        sketchStorage = jeeViewModel.sketchStorage,
                        pendingSubject = pendingTutorSubject,
                        consumePendingPrompt = jeeViewModel::consumePendingTutorPrompt,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    if (showProfileDialog) {
        AccountProfileDialog(
            displayName = userDisplayName,
            email = userEmail,
            notesCount = (notesState as? UiState.Success)?.data?.size ?: 0,
            questions = (questionsState as? UiState.Success)?.data.orEmpty(),
            onDismiss = { showProfileDialog = false },
            onSignOut = {
                performSignOut(context = context, scope = scope)
            }
        )
    }
}
