package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Person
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutFromGoogle
import com.example.core.configureAppCheck
import com.example.data.AiRepository
import com.example.data.NotesRepository
import com.example.data.PreferencesRepository
import com.example.data.StudyDocsRepository
import com.example.data.docs.CanvasStorageManager
import com.example.data.docs.DocumentStorageManager
import com.example.data.model.NotesViewMode
import com.example.data.model.ThemeMode
import com.example.ui.AppTab
import com.example.ui.CanvasViewModel
import com.example.ui.MidadViewModel
import com.example.ui.UiState
import com.example.ui.screens.AccountScreen
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DocumentStudioScreen
import com.example.ui.screens.DocumentsScreen
import com.example.ui.screens.NoteEditorScreen
import com.example.ui.screens.NotebooksScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.canvas.CanvasNotebookScreen
import com.example.ui.theme.MidadTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure App Check with launch intent before any UI or Firebase operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val prefsRepo = PreferencesRepository(applicationContext)

        setContent {
            val themeMode by prefsRepo.themeMode.collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val isDark = when (themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            MidadTheme(darkTheme = isDark) {
                MidadRoot(preferencesRepository = prefsRepo)
            }
        }
    }
}

@Composable
private fun MidadRoot(preferencesRepository: PreferencesRepository) {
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
            MidadAuthenticatedApp(
                currentUserId = user.uid,
                displayName = user.displayName.orEmpty(),
                email = user.email.orEmpty(),
                photoUrl = user.photoUrl?.toString(),
                preferencesRepository = preferencesRepository
            )
        }
    }
}

private data class NavDestination(
    val tab: AppTab,
    val labelRes: Int,
    val icon: ImageVector,
    val selectedIcon: ImageVector,
    val testTag: String
)

@Composable
private fun MidadAuthenticatedApp(
    currentUserId: String,
    displayName: String,
    email: String,
    photoUrl: String?,
    preferencesRepository: PreferencesRepository
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: MidadViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                MidadViewModel(
                    notesRepository = NotesRepository(db),
                    studyDocsRepository = StudyDocsRepository(db),
                    documentStorageManager = DocumentStorageManager(app.applicationContext),
                    aiRepository = AiRepository(),
                    preferencesRepository = preferencesRepository,
                    currentUserId = currentUserId
                )
            }
        }
    )

    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val notebooksState by viewModel.notebooksState.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val viewMode by viewModel.viewMode.collectAsStateWithLifecycle()
    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val selectedNotebookId by viewModel.selectedNotebookId.collectAsStateWithLifecycle()
    val activeNoteId by viewModel.activeNoteId.collectAsStateWithLifecycle()
    val pendingAutoScan by viewModel.pendingAutoScan.collectAsStateWithLifecycle()
    val noteAiState by viewModel.noteAiState.collectAsStateWithLifecycle()
    val assistantMessages by viewModel.assistantMessages.collectAsStateWithLifecycle()
    val assistantBusy by viewModel.assistantBusy.collectAsStateWithLifecycle()
    val documentsState by viewModel.documentsState.collectAsStateWithLifecycle()
    val docSearchQuery by viewModel.docSearchQuery.collectAsStateWithLifecycle()
    val docFilter by viewModel.docFilter.collectAsStateWithLifecycle()
    val activeDocumentId by viewModel.activeDocumentId.collectAsStateWithLifecycle()
    val activeDocContent by viewModel.activeDocContent.collectAsStateWithLifecycle()
    val isImportingDoc by viewModel.isImportingDoc.collectAsStateWithLifecycle()
    val studyAiState by viewModel.studyAiState.collectAsStateWithLifecycle()

    val canvasViewModel: CanvasViewModel = viewModel(
        key = "canvas_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                CanvasViewModel(CanvasStorageManager(app.applicationContext))
            }
        }
    )

    val canvasNotebooks by canvasViewModel.notebooks.collectAsStateWithLifecycle()
    val activeCanvasNotebook by canvasViewModel.activeNotebook.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }
    LaunchedEffect(canvasViewModel) {
        canvasViewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val allNotes = (notesState as? UiState.Success)?.data.orEmpty()
    val allNotebooks = (notebooksState as? UiState.Success)?.data.orEmpty()
    val allDocuments = (documentsState as? UiState.Success)?.data.orEmpty()
    val activeNote = activeNoteId?.let { id -> allNotes.firstOrNull { it.id == id } }
    val activeDocument = activeDocumentId?.let { id -> allDocuments.firstOrNull { it.id == id } }

    activeCanvasNotebook?.let { canvasNb ->
        Box(modifier = Modifier.fillMaxSize()) {
            CanvasNotebookScreen(
                initialNotebook = canvasNb,
                renderPdfPage = canvasViewModel::renderPdfPage,
                copyPhotoFromUri = canvasViewModel::copyPhotoFromUri,
                loadImageBitmap = canvasViewModel::loadImageBitmap,
                onSaveNotebook = canvasViewModel::saveNotebook,
                onExportPng = canvasViewModel::exportPagePng,
                onExportPdf = canvasViewModel::exportNotebookPdf,
                onBack = canvasViewModel::closeNotebook
            )
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(androidx.compose.ui.Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 86.dp)
            )
        }
        return
    }

    if (activeNote != null) {
        Box(modifier = Modifier.fillMaxSize()) {
            NoteEditorScreen(
                initialNote = activeNote,
                notebooks = allNotebooks,
                aiState = noteAiState,
                autoOpenScan = pendingAutoScan,
                onAutoScanConsumed = viewModel::consumePendingAutoScan,
                onBack = viewModel::closeNoteEditor,
                onSave = viewModel::saveNoteSuspend,
                onDeleteForever = { viewModel.deleteNoteForever(activeNote.id) },
                onRunAiAction = viewModel::runNoteAiAction,
                onExtractTasks = viewModel::runExtractTasks,
                onSuggestMeta = viewModel::runSuggestMeta,
                onCustomPrompt = viewModel::runCustomNotePrompt,
                onAnalyzeImage = viewModel::runAnalyzeImage,
                onResetAiState = viewModel::resetNoteAiState,
                onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
            )
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(androidx.compose.ui.Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 72.dp)
            )
        }
        return
    }

    if (activeDocument != null) {
        Box(modifier = Modifier.fillMaxSize()) {
            DocumentStudioScreen(
                record = activeDocument,
                loadedContent = activeDocContent,
                studyAiState = studyAiState,
                renderPdfPage = { pageIdx -> viewModel.renderPdfPageBitmap(activeDocument, pageIdx) },
                onBack = viewModel::closeDocumentStudio,
                onSave = viewModel::saveDocumentContent,
                onDelete = { viewModel.deleteDocument(activeDocument) },
                onExport = viewModel::exportDocument,
                onSaveToNotes = viewModel::saveDocExcerptToNotes,
                onRunSummary = viewModel::runStudySummary,
                onRunKeyTerms = viewModel::runStudyKeyTerms,
                onRunAnalyzeData = viewModel::runAnalyzeSpreadsheet,
                onRunFlashcards = viewModel::runGenerateFlashcards,
                onRunQuiz = viewModel::runGenerateQuiz,
                onRunCustomPrompt = viewModel::runCustomStudyPrompt,
                onRunOcrPdfPage = viewModel::runOcrPdfPage,
                onResetAiState = viewModel::resetStudyAiState,
                onAnnotatePdf = {
                    val raw = viewModel.getPdfRawFile(activeDocument)
                    canvasViewModel.openRawPdfInCanvas(raw, activeDocument.title)
                }
            )
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(androidx.compose.ui.Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 78.dp)
            )
        }
        return
    }

    val destinations = remember {
        listOf(
            NavDestination(
                tab = AppTab.NOTES,
                labelRes = R.string.nav_notes,
                icon = Icons.Outlined.Description,
                selectedIcon = Icons.Rounded.Description,
                testTag = "nav_notes"
            ),
            NavDestination(
                tab = AppTab.DOCUMENTS,
                labelRes = R.string.nav_documents,
                icon = Icons.Outlined.FolderOpen,
                selectedIcon = Icons.Rounded.FolderOpen,
                testTag = "nav_documents"
            ),
            NavDestination(
                tab = AppTab.NOTEBOOKS,
                labelRes = R.string.nav_notebooks,
                icon = Icons.Outlined.Book,
                selectedIcon = Icons.Rounded.Book,
                testTag = "nav_notebooks"
            ),
            NavDestination(
                tab = AppTab.ASSISTANT,
                labelRes = R.string.nav_assistant,
                icon = Icons.Outlined.AutoAwesome,
                selectedIcon = Icons.Rounded.AutoAwesome,
                testTag = "nav_assistant"
            ),
            NavDestination(
                tab = AppTab.ACCOUNT,
                labelRes = R.string.nav_account,
                icon = Icons.Outlined.Person,
                selectedIcon = Icons.Rounded.Person,
                testTag = "nav_account"
            ),
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!isWideScreen) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        destinations.forEach { dest ->
                            val selected = selectedTab == dest.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.icon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                modifier = Modifier.testTag(dest.testTag)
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
                    .statusBarsPadding()
            ) {
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        destinations.forEach { dest ->
                            val selected = selectedTab == dest.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(dest.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.icon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (selectedTab) {
                        AppTab.NOTES -> NotesScreen(
                            notesState = notesState,
                            notebooksState = notebooksState,
                            searchQuery = searchQuery,
                            selectedFilter = selectedFilter,
                            selectedNotebookId = selectedNotebookId,
                            viewMode = viewMode,
                            isWideScreen = isWideScreen,
                            onSearchChange = viewModel::updateSearchQuery,
                            onSelectFilter = viewModel::selectFilter,
                            onClearNotebookFilter = { viewModel.selectNotebook("") },
                            onClearAllFilters = viewModel::clearFilters,
                            onToggleViewMode = {
                                viewModel.setViewMode(
                                    if (viewMode == NotesViewMode.GRID) NotesViewMode.LIST else NotesViewMode.GRID
                                )
                            },
                            onOpenNote = viewModel::openNote,
                            onTogglePin = viewModel::togglePin,
                            onCreateTextNote = { viewModel.createNewNote("text", false) },
                            onCreateChecklistNote = { viewModel.createNewNote("checklist", false) },
                            onCreateScanNote = { viewModel.createNewNote("text", true) }
                        )

                        AppTab.DOCUMENTS -> DocumentsScreen(
                            documentsState = documentsState,
                            searchQuery = docSearchQuery,
                            selectedFilter = docFilter,
                            isImporting = isImportingDoc,
                            isWideScreen = isWideScreen,
                            onSearchChange = viewModel::updateDocSearchQuery,
                            onSelectFilter = viewModel::selectDocFilter,
                            onImportDocument = viewModel::importDocument,
                            onCreateBlankDocument = { fmt -> viewModel.createBlankDocument(fmt) },
                            onOpenDocument = viewModel::openDocument,
                            onToggleFavorite = viewModel::toggleDocumentFavorite,
                            onDeleteDocument = viewModel::deleteDocument,
                            canvasNotebooks = canvasNotebooks,
                            onCreateCanvasNotebook = canvasViewModel::createBlankNotebook,
                            onImportPdfForCanvas = canvasViewModel::importPdfNotebook,
                            onOpenCanvasNotebook = canvasViewModel::openNotebook,
                            onRenameCanvasNotebook = canvasViewModel::renameNotebook,
                            onDeleteCanvasNotebook = canvasViewModel::deleteNotebook
                        )

                        AppTab.NOTEBOOKS -> NotebooksScreen(
                            notebooksState = notebooksState,
                            notesState = notesState,
                            isWideScreen = isWideScreen,
                            onOpenNotebook = viewModel::openNotebookNotes,
                            onCreateNotebook = viewModel::createNotebook,
                            onUpdateNotebook = viewModel::updateNotebook,
                            onDeleteNotebook = viewModel::deleteNotebook
                        )

                        AppTab.ASSISTANT -> AssistantScreen(
                            messages = assistantMessages,
                            isBusy = assistantBusy,
                            notesCount = allNotes.count { !it.trashed },
                            onSendMessage = viewModel::sendAssistantMessage,
                            onClearChat = viewModel::clearAssistantChat,
                            onSaveReplyAsNote = viewModel::saveAssistantReplyAsNote,
                            onShowMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                        )

                        AppTab.ACCOUNT -> AccountScreen(
                            displayName = displayName,
                            email = email,
                            photoUrl = photoUrl,
                            notes = allNotes,
                            themeMode = themeMode,
                            viewMode = viewMode,
                            onSetThemeMode = viewModel::setThemeMode,
                            onSetViewMode = viewModel::setViewMode,
                            onOpenQuickFilter = viewModel::openFilterFromAccount,
                            onSignOut = {
                                signOutFromGoogle(credentialManager, scope)
                            }
                        )
                    }
                }
            }
        }
    }
}
