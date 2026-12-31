package com.example.ui

import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiRepository
import com.example.data.NoteAiAction
import com.example.data.NotesRepository
import com.example.data.PreferencesRepository
import com.example.data.StudyDocsRepository
import com.example.data.docs.DocumentStorageManager
import com.example.data.docs.OfficeFormatParser
import com.example.data.model.AiChatMessage
import com.example.data.model.ChecklistItem
import com.example.data.model.DocFilter
import com.example.data.model.DocFormat
import com.example.data.model.EditableDocumentContent
import com.example.data.model.NoteFilter
import com.example.data.model.NoteItem
import com.example.data.model.NotebookItem
import com.example.data.model.NotesViewMode
import com.example.data.model.StudyDocumentRecord
import com.example.data.model.StudyFlashcard
import com.example.data.model.StudyQuizQuestion
import com.example.data.model.SuggestedNoteMeta
import com.example.data.model.ThemeMode
import com.example.data.model.flattenDocumentForAi
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface NoteAiUiState {
    data object Idle : NoteAiUiState
    data class Loading(val label: String) : NoteAiUiState
    data class StreamingText(val label: String, val text: String, val action: NoteAiAction?) : NoteAiUiState
    data class TextResult(val label: String, val text: String, val action: NoteAiAction?) : NoteAiUiState
    data class TasksResult(val tasks: List<String>) : NoteAiUiState
    data class MetaResult(val meta: SuggestedNoteMeta) : NoteAiUiState
    data class Error(val message: String) : NoteAiUiState
}

sealed interface StudyAiUiState {
    data object Idle : StudyAiUiState
    data class Loading(val label: String) : StudyAiUiState
    data class StreamingText(val label: String, val text: String) : StudyAiUiState
    data class TextResult(val label: String, val text: String) : StudyAiUiState
    data class FlashcardsResult(val cards: List<StudyFlashcard>) : StudyAiUiState
    data class QuizResult(val questions: List<StudyQuizQuestion>) : StudyAiUiState
    data class Error(val message: String) : StudyAiUiState
}

enum class AppTab { NOTES, DOCUMENTS, NOTEBOOKS, ASSISTANT, ACCOUNT }

private const val TAG = "MidadViewModel"
private const val STOP_TIMEOUT_MILLIS = 5000L

class MidadViewModel(
    private val notesRepository: NotesRepository,
    private val studyDocsRepository: StudyDocsRepository,
    private val documentStorageManager: DocumentStorageManager,
    private val aiRepository: AiRepository,
    private val preferencesRepository: PreferencesRepository,
    val currentUserId: String
) : ViewModel() {

    val notesState: StateFlow<UiState<List<NoteItem>>> = notesRepository.observeNotes(currentUserId)
        .map<List<NoteItem>, UiState<List<NoteItem>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing notes", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "تعذر تحميل الملاحظات"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val notebooksState: StateFlow<UiState<List<NotebookItem>>> =
        notesRepository.observeNotebooks(currentUserId)
            .map<List<NotebookItem>, UiState<List<NotebookItem>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing notebooks", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "تعذر تحميل الدفاتر"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val themeMode: StateFlow<ThemeMode> = preferencesRepository.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ThemeMode.SYSTEM)

    val viewMode: StateFlow<NotesViewMode> = preferencesRepository.viewMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), NotesViewMode.GRID)

    private val _selectedTab = MutableStateFlow(AppTab.NOTES)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(NoteFilter.ALL)
    val selectedFilter: StateFlow<NoteFilter> = _selectedFilter.asStateFlow()

    private val _selectedNotebookId = MutableStateFlow("")
    val selectedNotebookId: StateFlow<String> = _selectedNotebookId.asStateFlow()

    private val _activeNoteId = MutableStateFlow<String?>(null)
    val activeNoteId: StateFlow<String?> = _activeNoteId.asStateFlow()

    private val _pendingAutoScan = MutableStateFlow(false)
    val pendingAutoScan: StateFlow<Boolean> = _pendingAutoScan.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    private val _noteAiState = MutableStateFlow<NoteAiUiState>(NoteAiUiState.Idle)
    val noteAiState: StateFlow<NoteAiUiState> = _noteAiState.asStateFlow()
    private var noteAiJob: Job? = null

    val documentsState: StateFlow<UiState<List<StudyDocumentRecord>>> =
        studyDocsRepository.observeDocuments(currentUserId)
            .map<List<StudyDocumentRecord>, UiState<List<StudyDocumentRecord>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing study documents", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "تعذر تحميل المكتبة الدراسية"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _docSearchQuery = MutableStateFlow("")
    val docSearchQuery: StateFlow<String> = _docSearchQuery.asStateFlow()

    private val _docFilter = MutableStateFlow(DocFilter.ALL)
    val docFilter: StateFlow<DocFilter> = _docFilter.asStateFlow()

    private val _activeDocumentId = MutableStateFlow<String?>(null)
    val activeDocumentId: StateFlow<String?> = _activeDocumentId.asStateFlow()

    private val _activeDocContent = MutableStateFlow<EditableDocumentContent?>(null)
    val activeDocContent: StateFlow<EditableDocumentContent?> = _activeDocContent.asStateFlow()

    private val _isImportingDoc = MutableStateFlow(false)
    val isImportingDoc: StateFlow<Boolean> = _isImportingDoc.asStateFlow()

    private val _studyAiState = MutableStateFlow<StudyAiUiState>(StudyAiUiState.Idle)
    val studyAiState: StateFlow<StudyAiUiState> = _studyAiState.asStateFlow()
    private var studyAiJob: Job? = null

    private val _assistantMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val assistantMessages: StateFlow<List<AiChatMessage>> = _assistantMessages.asStateFlow()

    private val _assistantBusy = MutableStateFlow(false)
    val assistantBusy: StateFlow<Boolean> = _assistantBusy.asStateFlow()
    private val assistantHistory = mutableListOf<Content>()
    private var assistantJob: Job? = null

    fun selectTab(tab: AppTab) {
        _selectedTab.value = tab
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectFilter(filter: NoteFilter) {
        _selectedFilter.value = filter
    }

    fun selectNotebook(notebookId: String) {
        _selectedNotebookId.value = notebookId
        if (notebookId.isNotEmpty() && _selectedFilter.value in listOf(NoteFilter.ARCHIVE, NoteFilter.TRASH)) {
            _selectedFilter.value = NoteFilter.ALL
        }
    }

    fun openNotebookNotes(notebookId: String) {
        _selectedNotebookId.value = notebookId
        _selectedFilter.value = NoteFilter.ALL
        _selectedTab.value = AppTab.NOTES
    }

    fun openFilterFromAccount(filter: NoteFilter) {
        _selectedNotebookId.value = ""
        _selectedFilter.value = filter
        _selectedTab.value = AppTab.NOTES
    }

    fun clearFilters() {
        _searchQuery.value = ""
        _selectedNotebookId.value = ""
        _selectedFilter.value = NoteFilter.ALL
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepository.setThemeMode(mode)
        }
    }

    fun setViewMode(mode: NotesViewMode) {
        viewModelScope.launch {
            preferencesRepository.setViewMode(mode)
        }
    }

    fun openNote(noteId: String) {
        resetNoteAiState()
        _pendingAutoScan.value = false
        _activeNoteId.value = noteId
    }

    fun closeNoteEditor() {
        resetNoteAiState()
        _pendingAutoScan.value = false
        _activeNoteId.value = null
    }

    fun consumePendingAutoScan() {
        _pendingAutoScan.value = false
    }

    fun createNewNote(noteType: String = "text", triggerScan: Boolean = false) {
        viewModelScope.launch {
            val initialChecklist = if (noteType == "checklist") {
                listOf(ChecklistItem(id = UUID.randomUUID().toString(), text = "", checked = false))
            } else {
                emptyList()
            }
            val result = notesRepository.createNote(
                notebookId = _selectedNotebookId.value,
                noteType = noteType,
                checklist = initialChecklist
            )
            result.onSuccess { newId ->
                resetNoteAiState()
                _pendingAutoScan.value = triggerScan
                _activeNoteId.value = newId
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "تعذر إنشاء الملاحظة")
            }
        }
    }

    suspend fun saveNoteSuspend(note: NoteItem): Result<Unit> {
        val result = notesRepository.updateNote(note)
        if (result.isFailure) {
            _snackbarEvents.tryEmit(result.exceptionOrNull()?.localizedMessage ?: "تعذر حفظ الملاحظة")
        }
        return result
    }

    fun togglePin(note: NoteItem) {
        viewModelScope.launch {
            notesRepository.updateNoteFlags(note.id, pinned = !note.pinned)
                .onFailure { _snackbarEvents.tryEmit("تعذر تحديث التثبيت") }
        }
    }

    fun toggleArchive(note: NoteItem) {
        viewModelScope.launch {
            val nextArchived = !note.archived
            notesRepository.updateNoteFlags(
                noteId = note.id,
                archived = nextArchived,
                pinned = if (nextArchived) false else note.pinned,
                trashed = false
            ).onSuccess {
                _snackbarEvents.tryEmit(if (nextArchived) "تمت أرشفة الملاحظة" else "تمت الاستعادة من الأرشيف")
            }.onFailure {
                _snackbarEvents.tryEmit("تعذر تحديث حالة الأرشفة")
            }
        }
    }

    fun moveToTrash(note: NoteItem) {
        viewModelScope.launch {
            notesRepository.updateNoteFlags(
                noteId = note.id,
                trashed = true,
                pinned = false,
                archived = false
            ).onSuccess {
                _snackbarEvents.tryEmit("نُقلت الملاحظة إلى السلة")
            }.onFailure {
                _snackbarEvents.tryEmit("تعذر نقل الملاحظة إلى السلة")
            }
        }
    }

    fun restoreFromTrash(note: NoteItem) {
        viewModelScope.launch {
            notesRepository.updateNoteFlags(
                noteId = note.id,
                trashed = false
            ).onSuccess {
                _snackbarEvents.tryEmit("تمت استعادة الملاحظة")
            }.onFailure {
                _snackbarEvents.tryEmit("تعذر استعادة الملاحظة")
            }
        }
    }

    fun deleteNoteForever(noteId: String) {
        viewModelScope.launch {
            notesRepository.deleteNotePermanently(noteId)
                .onSuccess {
                    if (_activeNoteId.value == noteId) closeNoteEditor()
                    _snackbarEvents.tryEmit("تم حذف الملاحظة نهائياً")
                }
                .onFailure {
                    _snackbarEvents.tryEmit("تعذر حذف الملاحظة")
                }
        }
    }

    fun createNotebook(name: String, iconKey: String, colorKey: String) {
        viewModelScope.launch {
            notesRepository.createNotebook(name, iconKey, colorKey)
                .onSuccess { _snackbarEvents.tryEmit("تم إنشاء الدفتر بنجاح") }
                .onFailure { _snackbarEvents.tryEmit(it.localizedMessage ?: "تعذر إنشاء الدفتر") }
        }
    }

    fun updateNotebook(notebookId: String, name: String, iconKey: String, colorKey: String) {
        viewModelScope.launch {
            notesRepository.updateNotebook(notebookId, name, iconKey, colorKey)
                .onSuccess { _snackbarEvents.tryEmit("تم تحديث الدفتر") }
                .onFailure { _snackbarEvents.tryEmit(it.localizedMessage ?: "تعذر تحديث الدفتر") }
        }
    }

    fun deleteNotebook(notebookId: String) {
        viewModelScope.launch {
            val currentNotes = (notesState.value as? UiState.Success)?.data.orEmpty()
            val inside = currentNotes.filter { it.notebookId == notebookId }
            notesRepository.deleteNotebook(notebookId, inside)
                .onSuccess {
                    if (_selectedNotebookId.value == notebookId) {
                        _selectedNotebookId.value = ""
                    }
                    _snackbarEvents.tryEmit("تم حذف الدفتر وبقيت الملاحظات محفوظة")
                }
                .onFailure {
                    _snackbarEvents.tryEmit("تعذر حذف الدفتر")
                }
        }
    }

    // --- Note AI Studio ---

    fun resetNoteAiState() {
        noteAiJob?.cancel()
        noteAiJob = null
        _noteAiState.value = NoteAiUiState.Idle
    }

    fun runNoteAiAction(action: NoteAiAction, label: String, noteTitle: String, noteBody: String) {
        if (noteBody.isBlank() && noteTitle.isBlank()) {
            _noteAiState.value = NoteAiUiState.Error("أضف بعض النص في الملاحظة أولاً ليتمكن الذكاء من مساعدتك.")
            return
        }
        noteAiJob?.cancel()
        noteAiJob = viewModelScope.launch {
            _noteAiState.value = NoteAiUiState.Loading(label)
            val prompt = buildString {
                append(action.instructionArabic)
                append("\n\n")
                if (noteTitle.isNotBlank()) append("العنوان: $noteTitle\n")
                append("المحتوى:\n${noteBody.take(20_000)}")
            }
            try {
                val result = aiRepository.streamNoteAction(prompt) { partial ->
                    _noteAiState.value = NoteAiUiState.StreamingText(label, partial, action)
                }
                if (result.isNotBlank()) {
                    _noteAiState.value = NoteAiUiState.TextResult(label, result, action)
                } else {
                    _noteAiState.value = NoteAiUiState.Error("لم يُرجع الذكاء الاصطناعي أي نص.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI note action timed out", e)
                _noteAiState.value = NoteAiUiState.Error("انتهت مهلة الاستجابة. يرجى المحاولة مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI note action failed", e)
                _noteAiState.value = NoteAiUiState.Error(e.localizedMessage ?: "حدث خطأ أثناء معالجة الطلب بالذكاء الاصطناعي.")
            }
        }
    }

    fun runCustomNotePrompt(userPrompt: String, noteTitle: String, noteBody: String) {
        val clean = userPrompt.trim()
        if (clean.isEmpty()) return
        noteAiJob?.cancel()
        noteAiJob = viewModelScope.launch {
            val label = "طلب مخصص"
            _noteAiState.value = NoteAiUiState.Loading(label)
            val prompt = buildString {
                append("طلب المستخدم: $clean\n\n")
                if (noteTitle.isNotBlank() || noteBody.isNotBlank()) {
                    append("سياق الملاحظة الحالية:\n")
                    if (noteTitle.isNotBlank()) append("العنوان: $noteTitle\n")
                    if (noteBody.isNotBlank()) append("المحتوى:\n${noteBody.take(20_000)}")
                }
            }
            try {
                val result = aiRepository.streamNoteAction(prompt) { partial ->
                    _noteAiState.value = NoteAiUiState.StreamingText(label, partial, null)
                }
                if (result.isNotBlank()) {
                    _noteAiState.value = NoteAiUiState.TextResult(label, result, null)
                } else {
                    _noteAiState.value = NoteAiUiState.Error("لم يُرجع النموذج نصاً.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Custom AI prompt timed out", e)
                _noteAiState.value = NoteAiUiState.Error("انتهت مهلة الاستجابة. يرجى المحاولة مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Custom AI prompt failed", e)
                _noteAiState.value = NoteAiUiState.Error(e.localizedMessage ?: "تعذر تنفيذ الطلب.")
            }
        }
    }

    fun runExtractTasks(noteTitle: String, noteBody: String) {
        val combined = listOf(noteTitle, noteBody).filter { it.isNotBlank() }.joinToString("\n\n")
        if (combined.isBlank()) {
            _noteAiState.value = NoteAiUiState.Error("اكتب بعض الأفكار أولاً لاستخراج المهام منها.")
            return
        }
        noteAiJob?.cancel()
        noteAiJob = viewModelScope.launch {
            _noteAiState.value = NoteAiUiState.Loading("استخراج المهام")
            try {
                val tasks = aiRepository.extractActionItems(combined)
                if (tasks.isEmpty()) {
                    _noteAiState.value = NoteAiUiState.Error("لم يتم العثور على مهام واضحة في النص.")
                } else {
                    _noteAiState.value = NoteAiUiState.TasksResult(tasks)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Extract tasks timed out", e)
                _noteAiState.value = NoteAiUiState.Error("انتهت مهلة الاستجابة. يرجى المحاولة مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Extract tasks failed", e)
                _noteAiState.value = NoteAiUiState.Error(e.localizedMessage ?: "تعذر استخراج المهام.")
            }
        }
    }

    fun runSuggestMeta(noteBody: String) {
        if (noteBody.isBlank()) {
            _noteAiState.value = NoteAiUiState.Error("أضف محتوى للملاحظة ليقترح مداد عنواناً ووسوماً مناسبة.")
            return
        }
        noteAiJob?.cancel()
        noteAiJob = viewModelScope.launch {
            _noteAiState.value = NoteAiUiState.Loading("اقتراح عنوان ووسوم")
            try {
                val meta = aiRepository.suggestTitleAndTags(noteBody)
                _noteAiState.value = NoteAiUiState.MetaResult(meta)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Suggest meta timed out", e)
                _noteAiState.value = NoteAiUiState.Error("انتهت مهلة الاستجابة. يرجى المحاولة مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Suggest meta failed", e)
                _noteAiState.value = NoteAiUiState.Error(e.localizedMessage ?: "تعذر اقتراح العنوان والوسوم.")
            }
        }
    }

    fun runAnalyzeImage(bitmap: Bitmap) {
        noteAiJob?.cancel()
        noteAiJob = viewModelScope.launch {
            val label = "تحليل الصورة"
            _noteAiState.value = NoteAiUiState.Loading(label)
            val instruction =
                "استخرج النص الموجود في هذه الصورة بدقة تامة، وإن لم تحتوِ على نص واضح فقدّم وصفاً وملخصاً منظماً ومفيداً لمحتواها باللغة العربية لإضافته إلى ملاحظة."
            try {
                val result = aiRepository.streamAnalyzeImage(bitmap, instruction) { partial ->
                    _noteAiState.value = NoteAiUiState.StreamingText(label, partial, null)
                }
                if (result.isNotBlank()) {
                    _noteAiState.value = NoteAiUiState.TextResult(label, result, null)
                } else {
                    _noteAiState.value = NoteAiUiState.Error("تعذر استخراج محتوى من الصورة.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Image analysis timed out", e)
                _noteAiState.value = NoteAiUiState.Error("انتهت مهلة تحليل الصورة. يرجى المحاولة مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image analysis failed", e)
                _noteAiState.value = NoteAiUiState.Error(e.localizedMessage ?: "تعذر تحليل الصورة.")
            }
        }
    }

    // --- Global AI Assistant ---

    fun sendAssistantMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty() || _assistantBusy.value) return

        val userMsgId = UUID.randomUUID().toString()
        val aiMsgId = UUID.randomUUID().toString()
        _assistantMessages.value = _assistantMessages.value + listOf(
            AiChatMessage(id = userMsgId, isUser = true, text = text),
            AiChatMessage(id = aiMsgId, isUser = false, text = "", isStreaming = true)
        )
        _assistantBusy.value = true

        assistantJob?.cancel()
        assistantJob = viewModelScope.launch {
            val currentNotes = (notesState.value as? UiState.Success)?.data.orEmpty()
            try {
                val reply = aiRepository.streamAssistantReply(
                    history = assistantHistory.toList(),
                    userMessage = text,
                    notesContext = currentNotes
                ) { partial ->
                    _assistantMessages.value = _assistantMessages.value.map { msg ->
                        if (msg.id == aiMsgId) msg.copy(text = partial, isStreaming = true) else msg
                    }
                }
                if (reply.isNotBlank()) {
                    assistantHistory.add(content("user") { text(text) })
                    assistantHistory.add(content("model") { text(reply) })
                    _assistantMessages.value = _assistantMessages.value.map { msg ->
                        if (msg.id == aiMsgId) msg.copy(text = reply, isStreaming = false) else msg
                    }
                } else {
                    _assistantMessages.value = _assistantMessages.value.map { msg ->
                        if (msg.id == aiMsgId) msg.copy(
                            text = "لم يصل رد من المساعد. يرجى المحاولة مرة أخرى.",
                            isStreaming = false,
                            isError = true
                        ) else msg
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Assistant chat timed out", e)
                _assistantMessages.value = _assistantMessages.value.map { msg ->
                    if (msg.id == aiMsgId) msg.copy(
                        text = "انتهت مهلة الاستجابة. يرجى المحاولة مجدداً.",
                        isStreaming = false,
                        isError = true
                    ) else msg
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Assistant chat failed", e)
                _assistantMessages.value = _assistantMessages.value.map { msg ->
                    if (msg.id == aiMsgId) msg.copy(
                        text = e.localizedMessage ?: "حدث خطأ أثناء الاتصال بمساعد مداد.",
                        isStreaming = false,
                        isError = true
                    ) else msg
                }
            } finally {
                _assistantBusy.value = false
            }
        }
    }

    fun clearAssistantChat() {
        assistantJob?.cancel()
        assistantHistory.clear()
        _assistantMessages.value = emptyList()
        _assistantBusy.value = false
    }

    fun saveAssistantReplyAsNote(text: String) {
        viewModelScope.launch {
            val firstLine = text.lineSequence().firstOrNull { it.isNotBlank() }
                ?.replace(Regex("^[#*\\-\\s]+"), "")
                ?.take(60)
                .orEmpty()
                .ifBlank { "ملاحظة من مساعد مداد" }
            notesRepository.createNote(
                title = firstLine,
                content = text,
                tags = listOf("ذكاء اصطناعي")
            ).onSuccess {
                _snackbarEvents.tryEmit("تم حفظ الرد كملاحظة جديدة")
            }.onFailure {
                _snackbarEvents.tryEmit("تعذر حفظ الملاحظة")
            }
        }
    }

    // --- Study Documents Library & Studio ---

    fun updateDocSearchQuery(query: String) {
        _docSearchQuery.value = query
    }

    fun selectDocFilter(filter: DocFilter) {
        _docFilter.value = filter
    }

    fun importDocument(uri: Uri) {
        if (_isImportingDoc.value) return
        viewModelScope.launch {
            _isImportingDoc.value = true
            try {
                val bundleResult = withContext(Dispatchers.IO) {
                    documentStorageManager.importFromUri(uri)
                }
                val bundle = bundleResult.getOrElse { err ->
                    if (err.message == "LEGACY_OFFICE_UNSUPPORTED") {
                        _snackbarEvents.tryEmit("هذا ملف Office قديم (97–2003). يرجى حفظه بصيغة حديثة (.docx / .xlsx / .pptx / .pdf).")
                    } else {
                        _snackbarEvents.tryEmit(err.localizedMessage ?: "تعذر قراءة الملف المحدد")
                    }
                    return@launch
                }
                val createResult = studyDocsRepository.createDocumentRecord(
                    title = bundle.title,
                    format = bundle.format.key,
                    fileName = bundle.fileName,
                    localStorageKey = bundle.storageKey,
                    fileSizeBytes = bundle.fileSizeBytes,
                    unitCount = bundle.unitCount,
                    previewExcerpt = bundle.previewExcerpt
                )
                createResult.onSuccess { newId ->
                    resetStudyAiState()
                    _activeDocContent.value = bundle.content
                    _activeDocumentId.value = newId
                    _snackbarEvents.tryEmit("تم استيراد ${bundle.title} بنجاح")
                }.onFailure { err ->
                    withContext(Dispatchers.IO) {
                        documentStorageManager.deleteDocumentFiles(bundle.storageKey, bundle.format)
                    }
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "تعذر حفظ بيانات الملف")
                }
            } finally {
                _isImportingDoc.value = false
            }
        }
    }

    fun createBlankDocument(format: DocFormat, title: String = "") {
        viewModelScope.launch {
            _isImportingDoc.value = true
            try {
                val bundle = withContext(Dispatchers.IO) {
                    documentStorageManager.createBlankDocument(format, title)
                }
                val createResult = studyDocsRepository.createDocumentRecord(
                    title = bundle.title,
                    format = bundle.format.key,
                    fileName = bundle.fileName,
                    localStorageKey = bundle.storageKey,
                    fileSizeBytes = bundle.fileSizeBytes,
                    unitCount = bundle.unitCount,
                    previewExcerpt = bundle.previewExcerpt
                )
                createResult.onSuccess { newId ->
                    resetStudyAiState()
                    _activeDocContent.value = bundle.content
                    _activeDocumentId.value = newId
                }.onFailure { err ->
                    withContext(Dispatchers.IO) {
                        documentStorageManager.deleteDocumentFiles(bundle.storageKey, bundle.format)
                    }
                    _snackbarEvents.tryEmit(err.localizedMessage ?: "تعذر إنشاء المستند")
                }
            } finally {
                _isImportingDoc.value = false
            }
        }
    }

    fun openDocument(record: StudyDocumentRecord) {
        resetStudyAiState()
        _activeDocumentId.value = record.id
        _activeDocContent.value = null
        viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) {
                documentStorageManager.loadStructuredContent(record.localStorageKey, record.docFormat)
            }
            if (_activeDocumentId.value == record.id) {
                _activeDocContent.value = loaded
            }
        }
    }

    fun closeDocumentStudio() {
        resetStudyAiState()
        _activeDocumentId.value = null
        _activeDocContent.value = null
    }

    fun getPdfRawFile(record: StudyDocumentRecord): File =
        documentStorageManager.getRawFile(record.localStorageKey, DocFormat.PDF)

    suspend fun renderPdfPageBitmap(record: StudyDocumentRecord, pageIndex: Int): Bitmap? =
        withContext(Dispatchers.IO) {
            val rawFile = documentStorageManager.getRawFile(record.localStorageKey, DocFormat.PDF)
            if (!rawFile.exists()) return@withContext null
            OfficeFormatParser.renderPdfPage(rawFile, pageIndex, maxWidth = 1440)
        }

    suspend fun saveDocumentContent(
        record: StudyDocumentRecord,
        content: EditableDocumentContent
    ): Result<Unit> {
        val savedMeta = withContext(Dispatchers.IO) {
            val bytes = documentStorageManager.saveStructuredContent(record.localStorageKey, content)
            val raw = documentStorageManager.getRawFile(record.localStorageKey, record.docFormat)
            val finalBytes = if (record.docFormat == DocFormat.PDF && raw.exists()) raw.length() else bytes
            val units = when (content) {
                is EditableDocumentContent.PdfDocumentState -> content.pageCount.toLong()
                is EditableDocumentContent.SpreadsheetDocument -> content.sheets.size.toLong()
                is EditableDocumentContent.SlideDeckDocument -> content.slides.size.toLong()
                is EditableDocumentContent.TextDocument -> content.text.lines().size.toLong().coerceAtLeast(1L)
            }
            Triple(finalBytes, units, documentStorageManager.buildExcerpt(content))
        }
        val updated = record.copy(
            fileSizeBytes = savedMeta.first,
            unitCount = savedMeta.second,
            previewExcerpt = savedMeta.third
        )
        _activeDocContent.value = content
        val result = studyDocsRepository.updateDocumentRecord(updated)
        if (result.isFailure) {
            _snackbarEvents.tryEmit(result.exceptionOrNull()?.localizedMessage ?: "تعذر حفظ تعديلات المستند")
        }
        return result
    }

    fun toggleDocumentFavorite(record: StudyDocumentRecord) {
        viewModelScope.launch {
            studyDocsRepository.toggleFavorite(record.id, !record.favorite)
                .onFailure { _snackbarEvents.tryEmit("تعذر تحديث المفضلة") }
        }
    }

    fun deleteDocument(record: StudyDocumentRecord) {
        viewModelScope.launch {
            studyDocsRepository.deleteDocumentRecord(record.id)
                .onSuccess {
                    withContext(Dispatchers.IO) {
                        documentStorageManager.deleteDocumentFiles(record.localStorageKey, record.docFormat)
                    }
                    if (_activeDocumentId.value == record.id) {
                        closeDocumentStudio()
                    }
                    _snackbarEvents.tryEmit("تم حذف المستند بنجاح")
                }
                .onFailure {
                    _snackbarEvents.tryEmit("تعذر حذف المستند")
                }
        }
    }

    fun exportDocument(
        uri: Uri,
        targetFormat: DocFormat,
        title: String,
        content: EditableDocumentContent,
        studyNotes: String
    ) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                documentStorageManager.exportToUri(uri, targetFormat, title, content, studyNotes)
            }
            result.onSuccess {
                _snackbarEvents.tryEmit("تم تصدير الملف بصيغة ${targetFormat.label} بنجاح")
            }.onFailure { err ->
                _snackbarEvents.tryEmit(err.localizedMessage ?: "تعذر تصدير الملف")
            }
        }
    }

    fun saveDocExcerptToNotes(title: String, body: String, aiSummary: String = "") {
        viewModelScope.launch {
            notesRepository.createNote(
                title = title.ifBlank { "ملاحظة دراسية" }.take(200),
                content = body.take(20_000),
                tags = listOf("دراسة"),
                aiSummary = aiSummary.take(4_000)
            ).onSuccess {
                _snackbarEvents.tryEmit("تم إنشاء ملاحظة من هذا المستند")
            }.onFailure {
                _snackbarEvents.tryEmit("تعذر حفظ الملاحظة")
            }
        }
    }

    // --- Study Document AI Tools ---

    fun resetStudyAiState() {
        studyAiJob?.cancel()
        studyAiJob = null
        _studyAiState.value = StudyAiUiState.Idle
    }

    private fun launchStudyTextAction(label: String, prompt: String) {
        studyAiJob?.cancel()
        studyAiJob = viewModelScope.launch {
            _studyAiState.value = StudyAiUiState.Loading(label)
            try {
                val result = aiRepository.streamNoteAction(prompt) { partial ->
                    _studyAiState.value = StudyAiUiState.StreamingText(label, partial)
                }
                if (result.isNotBlank()) {
                    _studyAiState.value = StudyAiUiState.TextResult(label, result)
                } else {
                    _studyAiState.value = StudyAiUiState.Error("لم يُرجع الذكاء الاصطناعي أي نص.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Study AI action timed out", e)
                _studyAiState.value = StudyAiUiState.Error("انتهت مهلة الاستجابة. يرجى المحاولة مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Study AI action failed", e)
                _studyAiState.value = StudyAiUiState.Error(e.localizedMessage ?: "حدث خطأ أثناء معالجة الطلب.")
            }
        }
    }

    fun runStudySummary(title: String, content: EditableDocumentContent, studyNotes: String) {
        val text = flattenDocumentForAi(title, content, studyNotes)
        if (text.isBlank()) {
            _studyAiState.value = StudyAiUiState.Error("أضف محتوى أو استخرج نص الصفحة أولاً للتلخيص.")
            return
        }
        val prompt = "قدّم ملخصاً دراسياً واضحاً ومنظماً بالعناوين والنقاط الرئيسية باللغة العربية لهذا المستند:\n\n$text"
        launchStudyTextAction("تلخيص المستند", prompt)
    }

    fun runStudyKeyTerms(title: String, content: EditableDocumentContent, studyNotes: String) {
        val text = flattenDocumentForAi(title, content, studyNotes)
        if (text.isBlank()) {
            _studyAiState.value = StudyAiUiState.Error("لا يوجد نص كافٍ لاستخراج المصطلحات.")
            return
        }
        val prompt = "استخرج أهم المصطلحات والمفاهيم والتعاريف العلمية أو الدراسية من المستند التالي مع شرح مبسط وواضح لكل مصطلح:\n\n$text"
        launchStudyTextAction("المصطلحات والتعاريف", prompt)
    }

    fun runAnalyzeSpreadsheet(title: String, content: EditableDocumentContent, studyNotes: String) {
        val text = flattenDocumentForAi(title, content, studyNotes)
        if (text.isBlank()) {
            _studyAiState.value = StudyAiUiState.Error("الجدول فارغ حالياً.")
            return
        }
        val prompt = "حلّل البيانات والجداول التالية تحليلاً دراسياً وإحصائياً مبسطاً: استخرج الأنماط الرئيسية، أعلى وأدنى القيم، الخلاصة، وأي توصيات مفيدة:\n\n$text"
        launchStudyTextAction("تحليل البيانات", prompt)
    }

    fun runCustomStudyPrompt(userPrompt: String, title: String, content: EditableDocumentContent, studyNotes: String) {
        val clean = userPrompt.trim()
        if (clean.isEmpty()) return
        val docText = flattenDocumentForAi(title, content, studyNotes)
        val prompt = "طلب الطالب: $clean\n\nاعتماداً على المستند التالي:\n$docText"
        launchStudyTextAction("سؤال عن المستند", prompt)
    }

    fun runGenerateFlashcards(title: String, content: EditableDocumentContent, studyNotes: String) {
        val text = flattenDocumentForAi(title, content, studyNotes)
        if (text.isBlank()) {
            _studyAiState.value = StudyAiUiState.Error("لا يوجد محتوى كافٍ لإنشاء بطاقات الحفظ.")
            return
        }
        studyAiJob?.cancel()
        studyAiJob = viewModelScope.launch {
            _studyAiState.value = StudyAiUiState.Loading("إنشاء بطاقات الحفظ")
            try {
                val cards = aiRepository.generateFlashcards(text)
                if (cards.isEmpty()) {
                    _studyAiState.value = StudyAiUiState.Error("تعذر توليد بطاقات من هذا المحتوى.")
                } else {
                    _studyAiState.value = StudyAiUiState.FlashcardsResult(cards)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Flashcards generation timed out", e)
                _studyAiState.value = StudyAiUiState.Error("انتهت مهلة الاستجابة. يرجى المحاولة مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Flashcards generation failed", e)
                _studyAiState.value = StudyAiUiState.Error(e.localizedMessage ?: "تعذر إنشاء بطاقات الحفظ.")
            }
        }
    }

    fun runGenerateQuiz(title: String, content: EditableDocumentContent, studyNotes: String) {
        val text = flattenDocumentForAi(title, content, studyNotes)
        if (text.isBlank()) {
            _studyAiState.value = StudyAiUiState.Error("لا يوجد محتوى كافٍ لإنشاء اختبار.")
            return
        }
        studyAiJob?.cancel()
        studyAiJob = viewModelScope.launch {
            _studyAiState.value = StudyAiUiState.Loading("إعداد اختبار المراجعة")
            try {
                val questions = aiRepository.generateQuiz(text)
                if (questions.isEmpty()) {
                    _studyAiState.value = StudyAiUiState.Error("تعذر إعداد أسئلة من هذا المحتوى.")
                } else {
                    _studyAiState.value = StudyAiUiState.QuizResult(questions)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Quiz generation timed out", e)
                _studyAiState.value = StudyAiUiState.Error("انتهت مهلة الاستجابة. يرجى المحاولة مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Quiz generation failed", e)
                _studyAiState.value = StudyAiUiState.Error(e.localizedMessage ?: "تعذر إنشاء الاختبار.")
            }
        }
    }

    fun runOcrPdfPage(bitmap: Bitmap, pageNumber: Int, onExtracted: (String) -> Unit) {
        studyAiJob?.cancel()
        studyAiJob = viewModelScope.launch {
            val label = "استخراج نص صفحة $pageNumber"
            _studyAiState.value = StudyAiUiState.Loading(label)
            val instruction =
                "استخرج النص الموجود في صفحة المستند هذه بدقة تامة (مع الحفاظ على العناوين والنقاط والجداول إن وجدت). لا تضف مقدمات."
            try {
                val result = aiRepository.streamAnalyzeImage(bitmap, instruction) { partial ->
                    _studyAiState.value = StudyAiUiState.StreamingText(label, partial)
                }
                if (result.isNotBlank()) {
                    onExtracted(result)
                    _studyAiState.value = StudyAiUiState.TextResult(label, result)
                } else {
                    _studyAiState.value = StudyAiUiState.Error("تعذر استخراج نص من هذه الصفحة.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "PDF OCR timed out", e)
                _studyAiState.value = StudyAiUiState.Error("انتهت مهلة استخراج النص. يرجى المحاولة مجدداً.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "PDF OCR failed", e)
                _studyAiState.value = StudyAiUiState.Error(e.localizedMessage ?: "تعذر استخراج نص الصفحة.")
            }
        }
    }
}
