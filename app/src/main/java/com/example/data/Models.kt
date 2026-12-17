package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class NoteSourceType(val label: String) {
    LIVE_SESSION("Live Session"),
    AI_GUIDE("ThinkPal Study Guide"),
    STUDY_NOTE("Study Note");

    companion object {
        fun fromRaw(raw: String): NoteSourceType =
            entries.firstOrNull { it.name == raw } ?: STUDY_NOTE
    }
}

enum class VaultAssetType(val label: String) {
    RECORDING("Recording"),
    NOTE("Note"),
    DOCUMENT("Document"),
    SLIDE("Slides"),
    PHOTO("Photo"),
    AUDIO("Audio");

    companion object {
        fun fromRaw(raw: String): VaultAssetType =
            entries.firstOrNull { it.name == raw } ?: DOCUMENT
    }
}

enum class SessionEventType(val label: String) {
    MEETING("Live Meeting"),
    WEBINAR("Webinar"),
    SEMINAR("Seminar"),
    ORIENTATION("Orientation"),
    AI_STUDY("AI Study");

    companion object {
        fun fromRaw(raw: String): SessionEventType =
            entries.firstOrNull { it.name == raw } ?: MEETING
    }
}

@Keep
@IgnoreExtraProperties
data class MeetingNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val sessionTitle: String = "",
    val content: String = "",
    val takeaways: String = "",
    val sourceType: String = NoteSourceType.LIVE_SESSION.name,
    val roomCode: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VaultItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val assetType: String = VaultAssetType.DOCUMENT.name,
    val mimeType: String = "",
    val localUri: String = "",
    val summaryText: String = "",
    val sessionTitle: String = "",
    val durationSeconds: Long = 0L,
    val fileSizeLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SessionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val eventType: String = SessionEventType.MEETING.name,
    val roomCode: String = "",
    val durationSeconds: Long = 0L,
    val participantCount: Long = 1L,
    val recordingSaved: Boolean = false,
    val summarySnippet: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveRoom(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val title: String = "",
    val eventType: String = SessionEventType.MEETING.name,
    val roomCode: String = "",
    val capacity: Long = 250L,
    val recordingActive: Boolean = false,
    val status: String = "LIVE",
    val memberUids: List<String> = emptyList(),
    val activeSlideTitle: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomMessage(
    @DocumentId val id: String = "",
    val roomId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuizQuestion(
    val prompt: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class Quiz(
    @DocumentId val id: String = "",
    val hostId: String = "",
    val hostName: String = "",
    val title: String = "",
    val topic: String = "",
    val quizCode: String = "",
    val proctoringRequired: Boolean = false,
    val timeLimitMinutes: Long = 15L,
    val status: String = "ACTIVE",
    val questions: List<QuizQuestion> = emptyList(),
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class QuizSubmission(
    @DocumentId val id: String = "",
    val quizId: String = "",
    val quizTitle: String = "",
    val hostId: String = "",
    val userId: String = "",
    val studentName: String = "",
    val selectedAnswers: List<Long> = emptyList(),
    val autoScore: Long = 0L,
    val finalScore: Long = 0L,
    val maxScore: Long = 1L,
    val gradeStatus: String = "SUBMITTED",
    val hostFeedback: String = "",
    val proctoringActive: Boolean = false,
    val focusWarnings: Long = 0L,
    val cameraSnapshotsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
