package com.example.ui

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ChatMessageUi
import com.example.data.LiveRoom
import com.example.data.MeetingNote
import com.example.data.MeetvaultRepository
import com.example.data.NoteSourceType
import com.example.data.Quiz
import com.example.data.QuizQuestion
import com.example.data.QuizSubmission
import com.example.data.RoomMessage
import com.example.data.SessionEventType
import com.example.data.SessionRecord
import com.example.data.ThinkPalAiRepository
import com.example.data.UiState
import com.example.data.VaultAssetType
import com.example.data.VaultItem
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class NoteSaveStatus {
    IDLE,
    SAVING,
    SAVED,
    ERROR
}

@OptIn(ExperimentalCoroutinesApi::class)
class MeetvaultViewModel(
    private val repo: MeetvaultRepository,
    private val aiRepo: ThinkPalAiRepository,
    val currentUserId: String,
    val currentUserName: String
) : ViewModel() {

    private companion object {
        const val TAG = "MeetvaultVM"
        const val STOP_TIMEOUT_MS = 5000L
    }

    private fun <T> Flow<T>.toUiStateFlow(fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, fallbackError, root)
                emit(UiState.Error(root.message ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    // --- Core User Streams ---

    val notesState: StateFlow<UiState<List<MeetingNote>>> =
        repo.observeNotes(currentUserId).toUiStateFlow("Failed to load notes")

    val vaultState: StateFlow<UiState<List<VaultItem>>> =
        repo.observeVaultItems(currentUserId).toUiStateFlow("Failed to load Cloud Library")

    val sessionsState: StateFlow<UiState<List<SessionRecord>>> =
        repo.observeSessions(currentUserId).toUiStateFlow("Failed to load session history")

    val myRoomsState: StateFlow<UiState<List<LiveRoom>>> =
        repo.observeMyRooms(currentUserId).toUiStateFlow("Failed to load live rooms")

    val myQuizzesState: StateFlow<UiState<List<Quiz>>> =
        repo.observeMyQuizzes(currentUserId).toUiStateFlow("Failed to load quizzes")

    // --- Transient Banner / Snackbar Feedback ---

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    private fun postBanner(msg: String) {
        _statusBanner.value = msg
    }

    // --- Active Live Room & Auto-Save Session Notes ---

    private val _activeRoomId = MutableStateFlow<String?>(null)
    val activeRoomId: StateFlow<String?> = _activeRoomId.asStateFlow()

    val activeRoom: StateFlow<LiveRoom?> = _activeRoomId
        .flatMapLatest { roomId ->
            if (roomId.isNullOrBlank()) flowOf(null)
            else repo.observeRoom(roomId).catch { err ->
                if (err is CancellationException) throw err
                Log.w(TAG, "Failed to observe room $roomId", err)
                emit(null)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val activeRoomMessages: StateFlow<List<RoomMessage>> = _activeRoomId
        .flatMapLatest { roomId ->
            if (roomId.isNullOrBlank()) flowOf(emptyList())
            else repo.observeRoomMessages(roomId, currentUserId).catch { err ->
                if (err is CancellationException) throw err
                Log.w(TAG, "Failed to observe room messages", err)
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val _roomElapsedSeconds = MutableStateFlow(0L)
    val roomElapsedSeconds: StateFlow<Long> = _roomElapsedSeconds.asStateFlow()

    private val _localRecordingActive = MutableStateFlow(true)
    val localRecordingActive: StateFlow<Boolean> = _localRecordingActive.asStateFlow()

    private val _activeNoteId = MutableStateFlow<String?>(null)
    private val _liveNoteTitle = MutableStateFlow("")
    val liveNoteTitle: StateFlow<String> = _liveNoteTitle.asStateFlow()

    private val _liveNoteContent = MutableStateFlow("")
    val liveNoteContent: StateFlow<String> = _liveNoteContent.asStateFlow()

    private val _liveNoteTakeaways = MutableStateFlow("")
    val liveNoteTakeaways: StateFlow<String> = _liveNoteTakeaways.asStateFlow()

    private val _noteSaveStatus = MutableStateFlow(NoteSaveStatus.IDLE)
    val noteSaveStatus: StateFlow<NoteSaveStatus> = _noteSaveStatus.asStateFlow()

    private var timerJob: Job? = null
    private var autoSaveJob: Job? = null

    fun createAndEnterRoom(
        title: String,
        eventType: SessionEventType,
        capacity: Long,
        startRecording: Boolean,
        onRoomReady: (String) -> Unit
    ) {
        viewModelScope.launch {
            val res = repo.createLiveRoom(
                title = title,
                eventType = eventType,
                capacity = capacity,
                hostName = currentUserName,
                startRecording = startRecording
            )
            res.onSuccess { room ->
                enterRoom(room, isRecordingInitial = startRecording)
                onRoomReady(room.id)
            }.onFailure { e ->
                postBanner(e.localizedMessage ?: "Could not create live room")
            }
        }
    }

    fun joinAndEnterRoom(code: String, onRoomReady: (String) -> Unit) {
        viewModelScope.launch {
            val res = repo.joinRoomByCode(code)
            res.onSuccess { room ->
                enterRoom(room, isRecordingInitial = room.recordingActive)
                onRoomReady(room.id)
            }.onFailure { e ->
                postBanner(e.localizedMessage ?: "Could not join room")
            }
        }
    }

    fun openExistingRoom(room: LiveRoom) {
        enterRoom(room, isRecordingInitial = room.recordingActive)
    }

    private fun enterRoom(room: LiveRoom, isRecordingInitial: Boolean) {
        _activeRoomId.value = room.id
        _localRecordingActive.value = isRecordingInitial
        _roomElapsedSeconds.value = 0L
        _activeNoteId.value = null
        _liveNoteTitle.value = "${room.title} Notes"
        _liveNoteContent.value = ""
        _liveNoteTakeaways.value = ""
        _noteSaveStatus.value = NoteSaveStatus.IDLE

        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1000L)
                _roomElapsedSeconds.value += 1L
            }
        }
    }

    fun toggleRecording() {
        val next = !_localRecordingActive.value
        _localRecordingActive.value = next
        val room = activeRoom.value ?: return
        if (room.hostId == currentUserId && room.status == "LIVE") {
            viewModelScope.launch {
                repo.updateRoomState(room.id, recordingActive = next)
            }
        }
    }

    fun shareVaultSlideInRoom(slideTitle: String) {
        val room = activeRoom.value ?: return
        if (room.hostId != currentUserId) {
            postBanner("Sharing preview locally: $slideTitle")
            return
        }
        viewModelScope.launch {
            repo.updateRoomState(room.id, activeSlideTitle = slideTitle)
                .onSuccess { postBanner("Presenting \"$slideTitle\" to room") }
                .onFailure { postBanner(it.localizedMessage ?: "Failed to share slide") }
        }
    }

    fun sendChatMessage(text: String) {
        val room = activeRoom.value ?: return
        viewModelScope.launch {
            repo.sendRoomMessage(
                roomId = room.id,
                senderName = currentUserName,
                text = text,
                memberUids = room.memberUids
            ).onFailure {
                postBanner(it.localizedMessage ?: "Message failed to send")
            }
        }
    }

    fun onLiveNoteEdited(title: String? = null, content: String? = null, takeaways: String? = null) {
        if (title != null) _liveNoteTitle.value = title
        if (content != null) _liveNoteContent.value = content
        if (takeaways != null) _liveNoteTakeaways.value = takeaways

        _noteSaveStatus.value = NoteSaveStatus.SAVING
        autoSaveJob?.cancel()
        autoSaveJob = viewModelScope.launch {
            delay(850L)
            persistLiveNoteNow()
        }
    }

    private suspend fun persistLiveNoteNow() {
        val room = activeRoom.value
        val title = _liveNoteTitle.value.ifBlank {
            "${room?.title ?: "Session"} Notes"
        }
        val sessionTitle = room?.title ?: "Live Session"
        val content = _liveNoteContent.value
        val takeaways = _liveNoteTakeaways.value

        if (content.isBlank() && takeaways.isBlank()) {
            _noteSaveStatus.value = NoteSaveStatus.IDLE
            return
        }

        val existingId = _activeNoteId.value
        val result = if (existingId == null) {
            repo.createNote(
                title = title,
                sessionTitle = sessionTitle,
                content = content,
                takeaways = takeaways,
                sourceType = NoteSourceType.LIVE_SESSION,
                roomCode = room?.roomCode
            ).onSuccess { newId ->
                _activeNoteId.value = newId
            }.map { Unit }
        } else {
            repo.updateNote(
                noteId = existingId,
                title = title,
                sessionTitle = sessionTitle,
                content = content,
                takeaways = takeaways
            )
        }

        _noteSaveStatus.value = if (result.isSuccess) NoteSaveStatus.SAVED else NoteSaveStatus.ERROR
    }

    fun leaveRoomAndSaveArtifacts(endForAllIfHost: Boolean = false, onLeft: () -> Unit) {
        val room = activeRoom.value
        val elapsed = _roomElapsedSeconds.value
        val wasRecording = _localRecordingActive.value || (room?.recordingActive == true)

        timerJob?.cancel()
        autoSaveJob?.cancel()

        viewModelScope.launch {
            if (_liveNoteContent.value.isNotBlank() || _liveNoteTakeaways.value.isNotBlank()) {
                persistLiveNoteNow()
            }

            if (room != null) {
                val eventType = SessionEventType.fromRaw(room.eventType)
                if (endForAllIfHost && room.hostId == currentUserId && room.status == "LIVE") {
                    repo.updateRoomState(room.id, recordingActive = false, status = "ENDED")
                }

                if (wasRecording) {
                    repo.addVaultItem(
                        title = "${room.title} — Session Recording",
                        assetType = VaultAssetType.RECORDING,
                        mimeType = "video/mp4",
                        localUri = "meetvault://recordings/${room.roomCode}",
                        summaryText = _liveNoteTakeaways.value.ifBlank {
                            "Recorded live ${eventType.label.lowercase()} (${formatDuration(elapsed)})."
                        },
                        sessionTitle = room.title,
                        durationSeconds = elapsed.coerceAtLeast(1L),
                        fileSizeLabel = formatDuration(elapsed.coerceAtLeast(1L))
                    )
                }

                repo.recordSession(
                    title = room.title,
                    eventType = eventType,
                    roomCode = room.roomCode,
                    durationSeconds = elapsed.coerceAtLeast(1L),
                    participantCount = room.memberUids.size.toLong().coerceAtLeast(1L),
                    recordingSaved = wasRecording,
                    summarySnippet = _liveNoteTakeaways.value.ifBlank {
                        "Attended ${room.title} (${room.roomCode})"
                    }
                )
            }

            _activeRoomId.value = null
            onLeft()
        }
    }

    // --- Notes CRUD (Outside Room) ---

    fun saveStandaloneNote(
        noteId: String?,
        title: String,
        sessionTitle: String,
        content: String,
        takeaways: String,
        sourceType: NoteSourceType = NoteSourceType.STUDY_NOTE,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = if (noteId.isNullOrBlank()) {
                repo.createNote(title, sessionTitle, content, takeaways, sourceType).map { Unit }
            } else {
                repo.updateNote(noteId, title, sessionTitle, content, takeaways)
            }
            res.onSuccess {
                postBanner("Note saved to Cloud Vault")
                onComplete()
            }.onFailure {
                postBanner(it.localizedMessage ?: "Failed to save note")
            }
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            repo.deleteNote(noteId)
                .onSuccess { postBanner("Note deleted") }
                .onFailure { postBanner(it.localizedMessage ?: "Failed to delete note") }
        }
    }

    // --- Cloud Library (Vault) CRUD ---

    fun addVaultAsset(
        title: String,
        assetType: VaultAssetType,
        mimeType: String,
        localUri: String,
        summaryText: String,
        sessionTitle: String,
        durationSeconds: Long = 0L,
        fileSizeLabel: String = "Cloud Synced"
    ) {
        viewModelScope.launch {
            repo.addVaultItem(
                title = title,
                assetType = assetType,
                mimeType = mimeType,
                localUri = localUri,
                summaryText = summaryText,
                sessionTitle = sessionTitle,
                durationSeconds = durationSeconds,
                fileSizeLabel = fileSizeLabel
            ).onSuccess {
                postBanner("Saved \"$title\" to Cloud Library")
            }.onFailure {
                postBanner(it.localizedMessage ?: "Failed to save asset")
            }
        }
    }

    fun deleteVaultAsset(itemId: String) {
        viewModelScope.launch {
            repo.deleteVaultItem(itemId)
                .onSuccess { postBanner("Removed from Cloud Library") }
                .onFailure { postBanner(it.localizedMessage ?: "Could not delete item") }
        }
    }

    // --- ThinkPal AI Companion ---

    private val _chatMessages = MutableStateFlow(
        listOf(
            ChatMessageUi(
                id = "welcome",
                isUser = false,
                text = "Hi! I'm ThinkPal AI. Ask me to summarize your meeting notes, break down uploaded slides, or drill you for an upcoming quiz."
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessageUi>> = _chatMessages.asStateFlow()

    private val _chatStreamingText = MutableStateFlow<String?>(null)
    val chatStreamingText: StateFlow<String?> = _chatStreamingText.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _attachedContextTitle = MutableStateFlow<String?>(null)
    val attachedContextTitle: StateFlow<String?> = _attachedContextTitle.asStateFlow()

    private val _attachedContextBody = MutableStateFlow("")
    private var _attachedBitmap: Bitmap? = null

    fun attachStudyContext(title: String?, body: String, bitmap: Bitmap? = null) {
        _attachedContextTitle.value = title
        _attachedContextBody.value = body
        _attachedBitmap = bitmap
    }

    fun clearStudyContext() {
        _attachedContextTitle.value = null
        _attachedContextBody.value = ""
        _attachedBitmap = null
    }

    fun sendThinkPalChat(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty() || _chatStreamingText.value != null) return

        _chatError.value = null
        val priorHistory = _chatMessages.value
        val userMsg = ChatMessageUi(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = clean
        )
        _chatMessages.value = priorHistory + userMsg
        _chatStreamingText.value = ""

        val ctxBody = _attachedContextBody.value
        val bmp = _attachedBitmap

        viewModelScope.launch {
            try {
                val finalReply = aiRepo.streamChatTurn(
                    history = priorHistory,
                    userPrompt = clean,
                    contextSnippet = ctxBody,
                    attachedBitmap = bmp,
                    onPartialText = { partial ->
                        _chatStreamingText.value = partial
                    }
                )
                if (finalReply.isNotBlank()) {
                    _chatMessages.value = _chatMessages.value + ChatMessageUi(
                        id = "m_${System.currentTimeMillis()}",
                        isUser = false,
                        text = finalReply
                    )
                } else {
                    _chatError.value = "ThinkPal AI returned an empty response."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "ThinkPal chat timed out", e)
                _chatError.value = "ThinkPal AI timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "ThinkPal chat failed", e)
                _chatError.value = e.localizedMessage ?: "ThinkPal AI request failed."
            } finally {
                _chatStreamingText.value = null
            }
        }
    }

    // --- ThinkPal AI Study Guide Generator ---

    private val _studyGuideState = MutableStateFlow<UiState<String>>(UiState.Success(""))
    val studyGuideState: StateFlow<UiState<String>> = _studyGuideState.asStateFlow()

    private val _studyGuideStreaming = MutableStateFlow<String?>(null)
    val studyGuideStreaming: StateFlow<String?> = _studyGuideStreaming.asStateFlow()

    fun generateStudyGuide(topicOrSource: String, titleHint: String) {
        val clean = topicOrSource.trim()
        if (clean.isEmpty()) return

        _studyGuideState.value = UiState.Loading
        _studyGuideStreaming.value = ""

        viewModelScope.launch {
            try {
                val fullGuide = aiRepo.streamStudyGuide(
                    topicOrNotes = clean,
                    onPartialText = { partial ->
                        _studyGuideStreaming.value = partial
                    }
                )
                _studyGuideStreaming.value = null
                if (fullGuide.isNotBlank()) {
                    _studyGuideState.value = UiState.Success(fullGuide)
                    repo.createNote(
                        title = "${titleHint.ifBlank { "AI Study Guide" }.take(100)} — Study Guide",
                        sessionTitle = titleHint.ifBlank { "ThinkPal AI" },
                        content = fullGuide,
                        takeaways = "Generated by ThinkPal AI",
                        sourceType = NoteSourceType.AI_GUIDE
                    )
                    repo.recordSession(
                        title = "AI Study Guide: ${titleHint.ifBlank { clean.take(40) }}",
                        eventType = SessionEventType.AI_STUDY,
                        roomCode = "",
                        durationSeconds = 60L,
                        participantCount = 1L,
                        recordingSaved = false,
                        summarySnippet = fullGuide.take(240)
                    )
                } else {
                    _studyGuideState.value = UiState.Error("Generated study guide was empty.")
                }
            } catch (e: TimeoutCancellationException) {
                _studyGuideStreaming.value = null
                _studyGuideState.value = UiState.Error("Study guide generation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _studyGuideStreaming.value = null
                Log.e(TAG, "Study guide generation failed", e)
                _studyGuideState.value = UiState.Error(e.localizedMessage ?: "Failed to generate study guide.")
            }
        }
    }

    // --- Quizzes, AI Quiz Generation & Proctored Assessment ---

    private val _selectedQuizId = MutableStateFlow<String?>(null)
    val selectedQuizId: StateFlow<String?> = _selectedQuizId.asStateFlow()

    val selectedQuiz: StateFlow<Quiz?> = _selectedQuizId
        .flatMapLatest { qId ->
            if (qId.isNullOrBlank()) flowOf(null)
            else repo.observeQuiz(qId).catch { err ->
                if (err is CancellationException) throw err
                emit(null)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val hostSubmissionsForSelectedQuiz: StateFlow<List<QuizSubmission>> = _selectedQuizId
        .flatMapLatest { qId ->
            if (qId.isNullOrBlank()) flowOf(emptyList())
            else repo.observeHostSubmissions(qId, currentUserId).catch { err ->
                if (err is CancellationException) throw err
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val mySubmissionsForSelectedQuiz: StateFlow<List<QuizSubmission>> = _selectedQuizId
        .flatMapLatest { qId ->
            if (qId.isNullOrBlank()) flowOf(emptyList())
            else repo.observeMySubmissions(qId, currentUserId).catch { err ->
                if (err is CancellationException) throw err
                emit(emptyList())
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val _aiQuizGenState = MutableStateFlow<UiState<Quiz?>>(UiState.Success(null))
    val aiQuizGenState: StateFlow<UiState<Quiz?>> = _aiQuizGenState.asStateFlow()

    fun selectQuiz(quizId: String) {
        _selectedQuizId.value = quizId
    }

    fun resetAiQuizGenState() {
        _aiQuizGenState.value = UiState.Success(null)
    }

    fun generateAndPublishAiQuiz(
        topicOrNotes: String,
        questionCount: Int,
        proctoringRequired: Boolean,
        timeLimitMinutes: Long,
        onCreated: (Quiz) -> Unit
    ) {
        val clean = topicOrNotes.trim()
        if (clean.isEmpty()) return

        _aiQuizGenState.value = UiState.Loading
        viewModelScope.launch {
            try {
                val (generatedTitle, questions) = aiRepo.generateStructuredQuiz(clean, questionCount)
                val res = repo.createQuiz(
                    title = generatedTitle,
                    topic = clean.take(120),
                    hostName = currentUserName,
                    proctoringRequired = proctoringRequired,
                    timeLimitMinutes = timeLimitMinutes,
                    questions = questions
                )
                res.onSuccess { quiz ->
                    _selectedQuizId.value = quiz.id
                    _aiQuizGenState.value = UiState.Success(quiz)
                    postBanner("Quiz \"${quiz.title}\" ready (Code: ${quiz.quizCode})")
                    onCreated(quiz)
                }.onFailure { err ->
                    _aiQuizGenState.value = UiState.Error(err.localizedMessage ?: "Failed to save quiz")
                }
            } catch (e: TimeoutCancellationException) {
                _aiQuizGenState.value = UiState.Error("Quiz generation timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI quiz generation failed", e)
                _aiQuizGenState.value = UiState.Error(e.localizedMessage ?: "Failed to generate quiz.")
            }
        }
    }

    fun createManualQuiz(
        title: String,
        topic: String,
        proctoringRequired: Boolean,
        timeLimitMinutes: Long,
        questions: List<QuizQuestion>,
        onCreated: (Quiz) -> Unit
    ) {
        viewModelScope.launch {
            repo.createQuiz(
                title = title,
                topic = topic,
                hostName = currentUserName,
                proctoringRequired = proctoringRequired,
                timeLimitMinutes = timeLimitMinutes,
                questions = questions
            ).onSuccess { quiz ->
                _selectedQuizId.value = quiz.id
                postBanner("Created quiz ${quiz.quizCode}")
                onCreated(quiz)
            }.onFailure { e ->
                postBanner(e.localizedMessage ?: "Could not create quiz")
            }
        }
    }

    fun joinQuizByCode(code: String, onJoined: (Quiz) -> Unit) {
        viewModelScope.launch {
            repo.joinQuizByCode(code)
                .onSuccess { quiz ->
                    _selectedQuizId.value = quiz.id
                    onJoined(quiz)
                }
                .onFailure { e ->
                    postBanner(e.localizedMessage ?: "Could not join quiz")
                }
        }
    }

    fun submitQuizAttempt(
        quiz: Quiz,
        selectedAnswers: List<Long>,
        proctoringActive: Boolean,
        focusWarnings: Long,
        cameraSnapshotsCount: Long,
        onSubmitted: (Long, Long) -> Unit
    ) {
        val maxScore = quiz.questions.size.toLong().coerceAtLeast(1L)
        var autoScore = 0L
        quiz.questions.forEachIndexed { idx, q ->
            val picked = selectedAnswers.getOrNull(idx) ?: -1L
            if (picked == q.correctIndex) autoScore += 1L
        }

        viewModelScope.launch {
            repo.submitQuizAttempt(
                quiz = quiz,
                studentName = currentUserName,
                selectedAnswers = selectedAnswers,
                autoScore = autoScore,
                proctoringActive = proctoringActive,
                focusWarnings = focusWarnings,
                cameraSnapshotsCount = cameraSnapshotsCount
            ).onSuccess {
                postBanner("Submitted! Score: $autoScore / $maxScore")
                onSubmitted(autoScore, maxScore)
            }.onFailure { e ->
                postBanner(e.localizedMessage ?: "Submission failed")
            }
        }
    }

    fun gradeSubmission(
        quizId: String,
        submissionId: String,
        finalScore: Long,
        maxScore: Long,
        feedback: String
    ) {
        viewModelScope.launch {
            repo.gradeSubmission(quizId, submissionId, finalScore, maxScore, feedback)
                .onSuccess { postBanner("Grade published to learner") }
                .onFailure { postBanner(it.localizedMessage ?: "Failed to save grade") }
        }
    }

    fun closeQuiz(quizId: String) {
        viewModelScope.launch {
            repo.closeQuiz(quizId)
                .onSuccess { postBanner("Quiz closed") }
                .onFailure { postBanner(it.localizedMessage ?: "Failed to close quiz") }
        }
    }

    override fun onCleared() {
        super.onCleared()
        timerJob?.cancel()
        autoSaveJob?.cancel()
    }
}

fun formatDuration(totalSeconds: Long): String {
    val safe = totalSeconds.coerceAtLeast(0L)
    val hrs = safe / 3600
    val mins = (safe % 3600) / 60
    val secs = safe % 60
    return if (hrs > 0) "%d:%02d:%02d".format(hrs, mins, secs)
    else "%02d:%02d".format(mins, secs)
}
