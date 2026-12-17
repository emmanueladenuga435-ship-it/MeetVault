package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MeetvaultRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to access Meetvault.")
    }

    private fun <T> wrapFirestoreStream(
        uid: String,
        path: String,
        source: Flow<T>
    ): Flow<T> = source.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val toLog = firestoreError ?: (error as? Exception)
        if (toLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(toLog, OperationType.LIST, path)
        }
        throw error
    }

    // --- 1. Notes (Auto-Save & AI Guides) ---

    fun observeNotes(userId: String): Flow<List<MeetingNote>> = flow {
        require(userId.isNotBlank()) { "User ID required" }
        val path = "users/$userId/notes"
        emitAll(
            wrapFirestoreStream(
                uid = userId,
                path = path,
                source = db.collection("users").document(userId).collection("notes")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(
                            MeetingNote::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.updatedAt?.seconds ?: 0L }
                    }
            )
        )
    }

    suspend fun createNote(
        title: String,
        sessionTitle: String,
        content: String,
        takeaways: String,
        sourceType: NoteSourceType,
        roomCode: String? = null
    ): Result<String> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        var path = "users/$uidPreview/notes"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().ifBlank { "Untitled Session Note" }.take(140)
            val cleanSession = sessionTitle.trim().take(140)
            val cleanContent = content.take(50_000)
            val cleanTakeaways = takeaways.take(10_000)
            val cleanCode = roomCode?.trim()?.takeIf { it.isNotEmpty() }?.take(16)

            val docRef = db.collection("users").document(uid).collection("notes").document()
            path = docRef.path

            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "title" to cleanTitle,
                "sessionTitle" to cleanSession,
                "content" to cleanContent,
                "takeaways" to cleanTakeaways,
                "sourceType" to sourceType.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanCode != null) {
                payload["roomCode"] = cleanCode
            }

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateNote(
        noteId: String,
        title: String,
        sessionTitle: String,
        content: String,
        takeaways: String
    ): Result<Unit> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        var path = "users/$uidPreview/notes/$noteId"
        return try {
            val uid = requireUserId()
            require(noteId.isNotBlank()) { "Note ID must not be blank" }
            val cleanTitle = title.trim().ifBlank { "Untitled Session Note" }.take(140)
            val docRef = db.collection("users").document(uid).collection("notes").document(noteId)
            path = docRef.path

            docRef.update(
                mapOf(
                    "title" to cleanTitle,
                    "sessionTitle" to sessionTitle.trim().take(140),
                    "content" to content.take(50_000),
                    "takeaways" to takeaways.take(10_000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(noteId: String): Result<Unit> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uidPreview/notes/$noteId"
        return try {
            val uid = requireUserId()
            require(noteId.isNotBlank())
            db.collection("users").document(uid).collection("notes").document(noteId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 2. Cloud Library (Vault Items) ---

    fun observeVaultItems(userId: String): Flow<List<VaultItem>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/vaultItems"
        emitAll(
            wrapFirestoreStream(
                uid = userId,
                path = path,
                source = db.collection("users").document(userId).collection("vaultItems")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(
                            VaultItem::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                    }
            )
        )
    }

    suspend fun addVaultItem(
        title: String,
        assetType: VaultAssetType,
        mimeType: String,
        localUri: String,
        summaryText: String,
        sessionTitle: String,
        durationSeconds: Long = 0L,
        fileSizeLabel: String = "Cloud Synced"
    ): Result<String> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        var path = "users/$uidPreview/vaultItems"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("vaultItems").document()
            path = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "Vault Asset" }.take(140),
                "assetType" to assetType.name,
                "mimeType" to mimeType.take(120),
                "localUri" to localUri.take(1000),
                "summaryText" to summaryText.take(20_000),
                "sessionTitle" to sessionTitle.trim().take(140),
                "durationSeconds" to durationSeconds.coerceIn(0L, 86_400L),
                "fileSizeLabel" to fileSizeLabel.take(40),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateVaultSummary(itemId: String, summaryText: String): Result<Unit> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uidPreview/vaultItems/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank())
            db.collection("users").document(uid).collection("vaultItems").document(itemId)
                .update(
                    mapOf(
                        "summaryText" to summaryText.take(20_000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteVaultItem(itemId: String): Result<Unit> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        val path = "users/$uidPreview/vaultItems/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank())
            db.collection("users").document(uid).collection("vaultItems").document(itemId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- 3. Study & Meeting History ---

    fun observeSessions(userId: String): Flow<List<SessionRecord>> = flow {
        require(userId.isNotBlank())
        val path = "users/$userId/sessions"
        emitAll(
            wrapFirestoreStream(
                uid = userId,
                path = path,
                source = db.collection("users").document(userId).collection("sessions")
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(
                            SessionRecord::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                    }
            )
        )
    }

    suspend fun recordSession(
        title: String,
        eventType: SessionEventType,
        roomCode: String,
        durationSeconds: Long,
        participantCount: Long,
        recordingSaved: Boolean,
        summarySnippet: String
    ): Result<String> {
        val uidPreview = auth.currentUser?.uid ?: "unauthenticated"
        var path = "users/$uidPreview/sessions"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("sessions").document()
            path = docRef.path

            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "Meetvault Session" }.take(140),
                "eventType" to eventType.name,
                "roomCode" to roomCode.trim().take(16),
                "durationSeconds" to durationSeconds.coerceIn(0L, 86_400L),
                "participantCount" to participantCount.coerceIn(1L, 10_000L),
                "recordingSaved" to recordingSaved,
                "summarySnippet" to summarySnippet.take(2_000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- 4. Live Meeting Rooms & Real-Time Chat ---

    fun observeMyRooms(userId: String): Flow<List<LiveRoom>> = flow {
        require(userId.isNotBlank())
        val path = "rooms"
        emitAll(
            wrapFirestoreStream(
                uid = userId,
                path = path,
                source = db.collection("rooms")
                    .whereArrayContains("memberUids", userId)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(
                            LiveRoom::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                    }
            )
        )
    }

    fun observeRoom(roomId: String): Flow<LiveRoom?> = flow {
        val uid = requireUserId()
        val path = "rooms/$roomId"
        emitAll(
            wrapFirestoreStream(
                uid = uid,
                path = path,
                source = db.collection("rooms").document(roomId)
                    .snapshots()
                    .map { snap ->
                        if (snap.exists()) {
                            snap.toObject(
                                LiveRoom::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        } else null
                    }
            )
        )
    }

    fun observeRoomMessages(roomId: String, userId: String): Flow<List<RoomMessage>> = flow {
        require(userId.isNotBlank() && roomId.isNotBlank())
        val path = "rooms/$roomId/messages"
        emitAll(
            wrapFirestoreStream(
                uid = userId,
                path = path,
                source = db.collection("rooms").document(roomId).collection("messages")
                    .whereArrayContains("memberUids", userId)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(
                            RoomMessage::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                    }
            )
        )
    }

    suspend fun createLiveRoom(
        title: String,
        eventType: SessionEventType,
        capacity: Long,
        hostName: String,
        startRecording: Boolean
    ): Result<LiveRoom> {
        var path = "rooms"
        return try {
            val uid = requireUserId()
            val code = generateCode("MV")
            val roomId = "room_$code"
            val docRef = db.collection("rooms").document(roomId)
            path = docRef.path

            val cleanHost = hostName.trim().ifBlank { "Host" }.take(80)
            val cleanTitle = title.trim().ifBlank { "Live Meetvault Session" }.take(140)
            val safeCapacity = capacity.coerceIn(10L, 5000L)

            val payload = mapOf(
                "hostId" to uid,
                "hostName" to cleanHost,
                "title" to cleanTitle,
                "eventType" to eventType.name,
                "roomCode" to code,
                "capacity" to safeCapacity,
                "recordingActive" to startRecording,
                "status" to "LIVE",
                "memberUids" to listOf(uid),
                "activeSlideTitle" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            val created = docRef.get().await().toObject(
                LiveRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: LiveRoom(
                id = roomId,
                hostId = uid,
                hostName = cleanHost,
                title = cleanTitle,
                eventType = eventType.name,
                roomCode = code,
                capacity = safeCapacity,
                recordingActive = startRecording,
                status = "LIVE",
                memberUids = listOf(uid)
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinRoomByCode(rawCode: String): Result<LiveRoom> {
        val code = rawCode.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "")
        if (code.length < 4) {
            return Result.failure(IllegalArgumentException("Enter a valid room code (4+ characters)."))
        }
        val roomId = "room_$code"
        val path = "rooms/$roomId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("rooms").document(roomId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("No live room found for code $code."))
            }
            val room = snap.toObject(
                LiveRoom::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("Room data unreadable."))
            if (room.status != "LIVE") {
                return Result.failure(IllegalStateException("This session has already ended."))
            }
            if (uid !in room.memberUids) {
                docRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(room.copy(memberUids = (room.memberUids + uid).distinct()))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun updateRoomState(
        roomId: String,
        recordingActive: Boolean? = null,
        activeSlideTitle: String? = null,
        status: String? = null
    ): Result<Unit> {
        val path = "rooms/$roomId"
        return try {
            requireUserId()
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (recordingActive != null) updates["recordingActive"] = recordingActive
            if (activeSlideTitle != null) updates["activeSlideTitle"] = activeSlideTitle.take(140)
            if (status != null) updates["status"] = status
            db.collection("rooms").document(roomId).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendRoomMessage(
        roomId: String,
        senderName: String,
        text: String,
        memberUids: List<String>
    ): Result<Unit> {
        var path = "rooms/$roomId/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(1000)
            require(cleanText.isNotEmpty()) { "Message cannot be empty" }
            val docRef = db.collection("rooms").document(roomId).collection("messages").document()
            path = docRef.path
            val safeMembers = (memberUids + uid).distinct().take(500)

            val payload = mapOf(
                "roomId" to roomId,
                "senderId" to uid,
                "senderName" to senderName.trim().ifBlank { "Participant" }.take(80),
                "text" to cleanText,
                "memberUids" to safeMembers,
                "createdAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- 5. Quizzes & Proctored Assessments ---

    fun observeMyQuizzes(userId: String): Flow<List<Quiz>> = flow {
        require(userId.isNotBlank())
        val path = "quizzes"
        emitAll(
            wrapFirestoreStream(
                uid = userId,
                path = path,
                source = db.collection("quizzes")
                    .whereArrayContains("memberUids", userId)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(
                            Quiz::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                    }
            )
        )
    }

    fun observeQuiz(quizId: String): Flow<Quiz?> = flow {
        val uid = requireUserId()
        val path = "quizzes/$quizId"
        emitAll(
            wrapFirestoreStream(
                uid = uid,
                path = path,
                source = db.collection("quizzes").document(quizId)
                    .snapshots()
                    .map { snap ->
                        if (snap.exists()) {
                            snap.toObject(
                                Quiz::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                        } else null
                    }
            )
        )
    }

    fun observeHostSubmissions(quizId: String, hostId: String): Flow<List<QuizSubmission>> = flow {
        require(quizId.isNotBlank() && hostId.isNotBlank())
        val path = "quizzes/$quizId/submissions"
        emitAll(
            wrapFirestoreStream(
                uid = hostId,
                path = path,
                source = db.collection("quizzes").document(quizId).collection("submissions")
                    .whereEqualTo("hostId", hostId)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(
                            QuizSubmission::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                    }
            )
        )
    }

    fun observeMySubmissions(quizId: String, userId: String): Flow<List<QuizSubmission>> = flow {
        require(quizId.isNotBlank() && userId.isNotBlank())
        val path = "quizzes/$quizId/submissions"
        emitAll(
            wrapFirestoreStream(
                uid = userId,
                path = path,
                source = db.collection("quizzes").document(quizId).collection("submissions")
                    .whereEqualTo("userId", userId)
                    .snapshots()
                    .map { snap ->
                        snap.toObjects(
                            QuizSubmission::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ).sortedByDescending { it.createdAt?.seconds ?: 0L }
                    }
            )
        )
    }

    suspend fun createQuiz(
        title: String,
        topic: String,
        hostName: String,
        proctoringRequired: Boolean,
        timeLimitMinutes: Long,
        questions: List<QuizQuestion>
    ): Result<Quiz> {
        var path = "quizzes"
        return try {
            val uid = requireUserId()
            require(questions.isNotEmpty()) { "Quiz must include at least one question." }
            val code = generateCode("QZ")
            val quizId = "quiz_$code"
            val docRef = db.collection("quizzes").document(quizId)
            path = docRef.path

            val cleanQuestions = questions.take(50).map { q ->
                mapOf(
                    "prompt" to q.prompt.trim().take(500),
                    "options" to q.options.take(6).map { it.trim().take(200) },
                    "correctIndex" to q.correctIndex.coerceIn(0L, 5L)
                )
            }

            val cleanTitle = title.trim().ifBlank { "Meetvault Quiz" }.take(140)
            val cleanTopic = topic.trim().take(140)
            val cleanHost = hostName.trim().ifBlank { "Host" }.take(80)
            val safeLimit = timeLimitMinutes.coerceIn(1L, 180L)

            val payload = mapOf(
                "hostId" to uid,
                "hostName" to cleanHost,
                "title" to cleanTitle,
                "topic" to cleanTopic,
                "quizCode" to code,
                "proctoringRequired" to proctoringRequired,
                "timeLimitMinutes" to safeLimit,
                "status" to "ACTIVE",
                "questions" to cleanQuestions,
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            val created = docRef.get().await().toObject(
                Quiz::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: Quiz(
                id = quizId,
                hostId = uid,
                hostName = cleanHost,
                title = cleanTitle,
                topic = cleanTopic,
                quizCode = code,
                proctoringRequired = proctoringRequired,
                timeLimitMinutes = safeLimit,
                status = "ACTIVE",
                questions = questions,
                memberUids = listOf(uid)
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun joinQuizByCode(rawCode: String): Result<Quiz> {
        val code = rawCode.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "")
        if (code.length < 4) {
            return Result.failure(IllegalArgumentException("Enter a valid quiz code (4+ characters)."))
        }
        val quizId = "quiz_$code"
        val path = "quizzes/$quizId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("quizzes").document(quizId)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("No quiz found for code $code."))
            }
            val quiz = snap.toObject(
                Quiz::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("Quiz data unreadable."))
            if (quiz.status != "ACTIVE") {
                return Result.failure(IllegalStateException("This quiz is closed for submissions."))
            }
            if (uid !in quiz.memberUids) {
                docRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(quiz.copy(memberUids = (quiz.memberUids + uid).distinct()))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun closeQuiz(quizId: String): Result<Unit> {
        val path = "quizzes/$quizId"
        return try {
            requireUserId()
            db.collection("quizzes").document(quizId)
                .update(
                    mapOf(
                        "status" to "CLOSED",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitQuizAttempt(
        quiz: Quiz,
        studentName: String,
        selectedAnswers: List<Long>,
        autoScore: Long,
        proctoringActive: Boolean,
        focusWarnings: Long,
        cameraSnapshotsCount: Long
    ): Result<String> {
        var path = "quizzes/${quiz.id}/submissions"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("quizzes").document(quiz.id).collection("submissions").document()
            path = docRef.path

            val maxScore = quiz.questions.size.coerceAtLeast(1).toLong()
            val safeAuto = autoScore.coerceIn(0L, maxScore)

            val payload = mapOf(
                "quizId" to quiz.id,
                "quizTitle" to quiz.title.take(140),
                "hostId" to quiz.hostId,
                "userId" to uid,
                "studentName" to studentName.trim().ifBlank { "Participant" }.take(80),
                "selectedAnswers" to selectedAnswers.take(50),
                "autoScore" to safeAuto,
                "finalScore" to safeAuto,
                "maxScore" to maxScore,
                "gradeStatus" to "SUBMITTED",
                "hostFeedback" to "",
                "proctoringActive" to proctoringActive,
                "focusWarnings" to focusWarnings.coerceIn(0L, 999L),
                "cameraSnapshotsCount" to cameraSnapshotsCount.coerceIn(0L, 999L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun gradeSubmission(
        quizId: String,
        submissionId: String,
        finalScore: Long,
        maxScore: Long,
        hostFeedback: String
    ): Result<Unit> {
        val path = "quizzes/$quizId/submissions/$submissionId"
        return try {
            requireUserId()
            val safeScore = finalScore.coerceIn(0L, maxScore.coerceAtLeast(1L))
            db.collection("quizzes").document(quizId).collection("submissions")
                .document(submissionId)
                .update(
                    mapOf(
                        "finalScore" to safeScore,
                        "gradeStatus" to "GRADED",
                        "hostFeedback" to hostFeedback.trim().take(1000),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private fun generateCode(prefix: String): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val suffix = (1..4).map { chars.random() }.joinToString("")
        return "$prefix$suffix"
    }
}
