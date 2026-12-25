package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.JeeQuestion
import com.example.data.JeeRepository
import com.example.data.QuestionStatus
import com.example.data.SketchRecord
import com.example.data.SketchStorage
import com.example.data.StudyNote
import com.example.data.Subject
import com.example.data.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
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

class JeeViewModel(
    private val repository: JeeRepository,
    val sketchStorage: SketchStorage,
    val currentUserId: String
) : ViewModel() {

    private companion object {
        const val TAG = "JeeViewModel"
        const val STOP_TIMEOUT_MS = 5000L
    }

    val notesState: StateFlow<UiState<List<StudyNote>>> = repository.observeNotes(currentUserId)
        .map<List<StudyNote>, UiState<List<StudyNote>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val rootError = fsError ?: error
            Log.w(TAG, "Error observing notes", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load notes."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val questionsState: StateFlow<UiState<List<JeeQuestion>>> = repository.observeQuestions(currentUserId)
        .map<List<JeeQuestion>, UiState<List<JeeQuestion>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val rootError = fsError ?: error
            Log.w(TAG, "Error observing questions", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load questions."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    val sketchesState: StateFlow<UiState<List<SketchRecord>>> = repository.observeSketches(currentUserId)
        .map<List<SketchRecord>, UiState<List<SketchRecord>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val rootError = fsError ?: error
            Log.w(TAG, "Error observing sketches", rootError)
            emit(UiState.Error(rootError.message ?: "Failed to load sketches."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    private val _selectedNoteSubject = MutableStateFlow<Subject?>(null)
    val selectedNoteSubject: StateFlow<Subject?> = _selectedNoteSubject.asStateFlow()

    private val _selectedQuestionSubject = MutableStateFlow(Subject.MATHS)
    val selectedQuestionSubject: StateFlow<Subject> = _selectedQuestionSubject.asStateFlow()

    private val _noteSearchQuery = MutableStateFlow("")
    val noteSearchQuery: StateFlow<String> = _noteSearchQuery.asStateFlow()

    private val _questionSearchQuery = MutableStateFlow("")
    val questionSearchQuery: StateFlow<String> = _questionSearchQuery.asStateFlow()

    private val _statusMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val statusMessage: SharedFlow<String> = _statusMessage.asSharedFlow()

    // Pending context when jumping from Note/Question -> Draw tab or AI Tutor
    private val _pendingTutorSubject = MutableStateFlow(Subject.GENERAL)
    val pendingTutorSubject: StateFlow<Subject> = _pendingTutorSubject.asStateFlow()

    private val _pendingTutorPrompt = MutableStateFlow("")
    val pendingTutorPrompt: StateFlow<String> = _pendingTutorPrompt.asStateFlow()

    private val _pendingSketchLinkNote = MutableStateFlow<StudyNote?>(null)
    val pendingSketchLinkNote: StateFlow<StudyNote?> = _pendingSketchLinkNote.asStateFlow()

    private val _pendingSketchLinkQuestion = MutableStateFlow<JeeQuestion?>(null)
    val pendingSketchLinkQuestion: StateFlow<JeeQuestion?> = _pendingSketchLinkQuestion.asStateFlow()

    fun setNoteSubjectFilter(subject: Subject?) {
        _selectedNoteSubject.value = subject
    }

    fun setQuestionSubject(subject: Subject) {
        if (subject in Subject.jeeSubjects) {
            _selectedQuestionSubject.value = subject
        }
    }

    fun setNoteSearchQuery(q: String) {
        _noteSearchQuery.value = q
    }

    fun setQuestionSearchQuery(q: String) {
        _questionSearchQuery.value = q
    }

    fun prepareTutorContext(subject: Subject, prompt: String = "") {
        _pendingTutorSubject.value = subject
        _pendingTutorPrompt.value = prompt
    }

    fun consumePendingTutorPrompt(): String {
        val p = _pendingTutorPrompt.value
        _pendingTutorPrompt.value = ""
        return p
    }

    fun setPendingSketchTarget(note: StudyNote? = null, question: JeeQuestion? = null) {
        _pendingSketchLinkNote.value = note
        _pendingSketchLinkQuestion.value = question
    }

    fun clearPendingSketchTarget() {
        _pendingSketchLinkNote.value = null
        _pendingSketchLinkQuestion.value = null
    }

    fun notify(message: String) {
        _statusMessage.tryEmit(message)
    }

    // --- Note Actions ---

    fun saveNote(note: StudyNote, onSaved: (String) -> Unit = {}) {
        viewModelScope.launch {
            repository.saveNote(currentUserId, note)
                .onSuccess { id ->
                    _statusMessage.tryEmit("Note saved")
                    onSaved(id)
                }
                .onFailure { e ->
                    _statusMessage.tryEmit(e.localizedMessage ?: "Failed to save note")
                }
        }
    }

    fun toggleNotePin(note: StudyNote) {
        viewModelScope.launch {
            repository.toggleNotePin(currentUserId, note.id, !note.pinned)
                .onFailure { e ->
                    _statusMessage.tryEmit(e.localizedMessage ?: "Could not update pin")
                }
        }
    }

    fun deleteNote(noteId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteNote(currentUserId, noteId)
                .onSuccess {
                    _statusMessage.tryEmit("Note deleted")
                    onDeleted()
                }
                .onFailure { e ->
                    _statusMessage.tryEmit(e.localizedMessage ?: "Failed to delete note")
                }
        }
    }

    // --- Question Actions ---

    fun saveQuestion(question: JeeQuestion, onSaved: (String) -> Unit = {}) {
        viewModelScope.launch {
            repository.saveQuestion(currentUserId, question)
                .onSuccess { id ->
                    _statusMessage.tryEmit("Question logged")
                    onSaved(id)
                }
                .onFailure { e ->
                    _statusMessage.tryEmit(e.localizedMessage ?: "Failed to save question")
                }
        }
    }

    fun updateQuestionStatus(questionId: String, status: QuestionStatus) {
        viewModelScope.launch {
            repository.updateQuestionStatus(currentUserId, questionId, status)
                .onFailure { e ->
                    _statusMessage.tryEmit(e.localizedMessage ?: "Failed to update status")
                }
        }
    }

    fun toggleQuestionBookmark(question: JeeQuestion) {
        viewModelScope.launch {
            repository.toggleQuestionBookmark(currentUserId, question.id, !question.bookmarked)
                .onFailure { e ->
                    _statusMessage.tryEmit(e.localizedMessage ?: "Could not update bookmark")
                }
        }
    }

    fun deleteQuestion(questionId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteQuestion(currentUserId, questionId)
                .onSuccess {
                    _statusMessage.tryEmit("Question deleted")
                    onDeleted()
                }
                .onFailure { e ->
                    _statusMessage.tryEmit(e.localizedMessage ?: "Failed to delete question")
                }
        }
    }

    // --- Sketch Actions ---

    fun saveSketch(
        bitmap: android.graphics.Bitmap,
        title: String,
        subject: Subject,
        paperStyle: com.example.data.PaperStyle,
        hasBackgroundMedia: Boolean,
        mediaType: com.example.data.MediaType,
        strokeCount: Long,
        onSaved: (SketchRecord) -> Unit = {}
    ) {
        viewModelScope.launch {
            val savedFileResult = sketchStorage.saveBitmap(currentUserId, bitmap, "sketch")
            val fileName = savedFileResult.getOrElse { e ->
                _statusMessage.tryEmit(e.localizedMessage ?: "Failed to save image file")
                return@launch
            }
            val record = SketchRecord(
                userId = currentUserId,
                title = title.ifBlank { "Untitled Sketch" },
                subject = subject.name,
                paperStyle = paperStyle.name,
                localFileName = fileName,
                hasBackgroundMedia = hasBackgroundMedia,
                mediaType = mediaType.name,
                strokeCount = strokeCount
            )
            repository.saveSketchRecord(currentUserId, record)
                .onSuccess { docId ->
                    val savedRecord = record.copy(id = docId)
                    // If user came from a note or question, attach immediately!
                    val targetNote = _pendingSketchLinkNote.value
                    val targetQ = _pendingSketchLinkQuestion.value
                    if (targetNote != null) {
                        repository.saveNote(
                            currentUserId,
                            targetNote.copy(
                                sketchFileId = fileName,
                                sketchStrokeCount = strokeCount,
                                paperStyle = paperStyle.name
                            )
                        )
                        _pendingSketchLinkNote.value = null
                        _statusMessage.tryEmit("Sketch attached to note!")
                    } else if (targetQ != null) {
                        repository.saveQuestion(
                            currentUserId,
                            targetQ.copy(sketchFileId = fileName)
                        )
                        _pendingSketchLinkQuestion.value = null
                        _statusMessage.tryEmit("Sketch attached to question!")
                    } else {
                        _statusMessage.tryEmit("Sketch saved to library")
                    }
                    onSaved(savedRecord)
                }
                .onFailure { e ->
                    _statusMessage.tryEmit(e.localizedMessage ?: "Failed to sync sketch metadata")
                }
        }
    }

    fun deleteSketch(record: SketchRecord) {
        viewModelScope.launch {
            repository.deleteSketchRecord(currentUserId, record.id)
                .onSuccess {
                    sketchStorage.deleteSketchFile(currentUserId, record.localFileName)
                    _statusMessage.tryEmit("Sketch removed")
                }
                .onFailure { e ->
                    _statusMessage.tryEmit(e.localizedMessage ?: "Failed to delete sketch")
                }
        }
    }
}
