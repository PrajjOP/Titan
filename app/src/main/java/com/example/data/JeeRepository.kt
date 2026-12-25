package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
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

class JeeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireMatchingUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to sync your notebook.")
        check(uid == expectedUserId) { "Signed-in account changed; please retry." }
        return uid
    }

    // --- Real-time Observation Streams ---

    fun observeNotes(userId: String): Flow<List<StudyNote>> = flow {
        val path = "users/$userId/notes"
        emitAll(
            db.collection("users").document(userId).collection("notes")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyNote::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<StudyNote> { it.pinned }
                            .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeQuestions(userId: String): Flow<List<JeeQuestion>> = flow {
        val path = "users/$userId/questions"
        emitAll(
            db.collection("users").document(userId).collection("questions")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        JeeQuestion::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<JeeQuestion> { it.bookmarked }
                            .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeSketches(userId: String): Flow<List<SketchRecord>> = flow {
        val path = "users/$userId/sketches"
        emitAll(
            db.collection("users").document(userId).collection("sketches")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SketchRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    // --- StudyNote Mutations ---

    suspend fun saveNote(userId: String, note: StudyNote): Result<String> {
        val isCreate = note.id.isBlank()
        var docPath = "users/$userId/notes/${note.id}"
        return try {
            val uid = requireMatchingUserId(userId)
            val cleanTitle = note.title.trim().take(200)
            require(cleanTitle.isNotEmpty()) { "Note title cannot be empty." }
            val cleanContent = note.content.take(50000)
            val cleanChapter = note.chapter.trim().take(120)
            val cleanTags = note.tags
                .map { it.trim().take(40) }
                .filter { it.isNotEmpty() }
                .distinct()
                .take(10)
            val cleanSketchFile = note.sketchFileId?.trim()?.take(200)?.takeIf { it.isNotEmpty() }
            val cleanStrokeCount = note.sketchStrokeCount?.coerceIn(0L, 50000L)

            val col = db.collection("users").document(uid).collection("notes")
            val docRef = if (isCreate) col.document() else col.document(note.id)
            docPath = docRef.path

            if (isCreate) {
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "content" to cleanContent,
                    "subject" to Subject.fromRaw(note.subject).name,
                    "chapter" to cleanChapter,
                    "tags" to cleanTags,
                    "pinned" to note.pinned,
                    "paperStyle" to PaperStyle.fromRaw(note.paperStyle).name,
                    "sketchFileId" to cleanSketchFile,
                    "sketchStrokeCount" to cleanStrokeCount,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mapOf<String, Any?>(
                    "title" to cleanTitle,
                    "content" to cleanContent,
                    "subject" to Subject.fromRaw(note.subject).name,
                    "chapter" to cleanChapter,
                    "tags" to cleanTags,
                    "pinned" to note.pinned,
                    "paperStyle" to PaperStyle.fromRaw(note.paperStyle).name,
                    "sketchFileId" to cleanSketchFile,
                    "sketchStrokeCount" to cleanStrokeCount,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updates).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleNotePin(userId: String, noteId: String, pinned: Boolean): Result<Unit> {
        val docPath = "users/$userId/notes/$noteId"
        return try {
            val uid = requireMatchingUserId(userId)
            require(noteId.isNotBlank()) { "Note ID missing." }
            db.collection("users").document(uid).collection("notes").document(noteId)
                .update(
                    mapOf(
                        "pinned" to pinned,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteNote(userId: String, noteId: String): Result<Unit> {
        val docPath = "users/$userId/notes/$noteId"
        return try {
            val uid = requireMatchingUserId(userId)
            require(noteId.isNotBlank()) { "Note ID missing." }
            db.collection("users").document(uid).collection("notes").document(noteId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- JeeQuestion Mutations ---

    suspend fun saveQuestion(userId: String, question: JeeQuestion): Result<String> {
        val isCreate = question.id.isBlank()
        var docPath = "users/$userId/questions/${question.id}"
        return try {
            val uid = requireMatchingUserId(userId)
            val cleanChapter = question.chapter.trim().take(120)
            require(cleanChapter.isNotEmpty()) { "Chapter name is required." }
            val cleanTitle = question.title.trim().take(200)
            require(cleanTitle.isNotEmpty()) { "Question title is required." }
            val cleanPrompt = question.prompt.take(10000)
            val cleanSolution = question.solutionNotes.take(20000)
            val cleanTime = question.timeMinutes.coerceIn(0L, 300L)
            val cleanSketchFile = question.sketchFileId?.trim()?.take(200)?.takeIf { it.isNotEmpty() }

            val col = db.collection("users").document(uid).collection("questions")
            val docRef = if (isCreate) col.document() else col.document(question.id)
            docPath = docRef.path

            if (isCreate) {
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "subject" to Subject.jeeFromRaw(question.subject).name,
                    "chapter" to cleanChapter,
                    "title" to cleanTitle,
                    "prompt" to cleanPrompt,
                    "source" to QuestionSource.fromRaw(question.source).name,
                    "difficulty" to Difficulty.fromRaw(question.difficulty).name,
                    "status" to QuestionStatus.fromRaw(question.status).name,
                    "mistakeType" to MistakeType.fromRaw(question.mistakeType).name,
                    "timeMinutes" to cleanTime,
                    "solutionNotes" to cleanSolution,
                    "bookmarked" to question.bookmarked,
                    "sketchFileId" to cleanSketchFile,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mapOf<String, Any?>(
                    "subject" to Subject.jeeFromRaw(question.subject).name,
                    "chapter" to cleanChapter,
                    "title" to cleanTitle,
                    "prompt" to cleanPrompt,
                    "source" to QuestionSource.fromRaw(question.source).name,
                    "difficulty" to Difficulty.fromRaw(question.difficulty).name,
                    "status" to QuestionStatus.fromRaw(question.status).name,
                    "mistakeType" to MistakeType.fromRaw(question.mistakeType).name,
                    "timeMinutes" to cleanTime,
                    "solutionNotes" to cleanSolution,
                    "bookmarked" to question.bookmarked,
                    "sketchFileId" to cleanSketchFile,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.update(updates).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateQuestionStatus(
        userId: String,
        questionId: String,
        status: QuestionStatus
    ): Result<Unit> {
        val docPath = "users/$userId/questions/$questionId"
        return try {
            val uid = requireMatchingUserId(userId)
            require(questionId.isNotBlank()) { "Question ID missing." }
            db.collection("users").document(uid).collection("questions").document(questionId)
                .update(
                    mapOf(
                        "status" to status.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleQuestionBookmark(
        userId: String,
        questionId: String,
        bookmarked: Boolean
    ): Result<Unit> {
        val docPath = "users/$userId/questions/$questionId"
        return try {
            val uid = requireMatchingUserId(userId)
            require(questionId.isNotBlank()) { "Question ID missing." }
            db.collection("users").document(uid).collection("questions").document(questionId)
                .update(
                    mapOf(
                        "bookmarked" to bookmarked,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteQuestion(userId: String, questionId: String): Result<Unit> {
        val docPath = "users/$userId/questions/$questionId"
        return try {
            val uid = requireMatchingUserId(userId)
            require(questionId.isNotBlank()) { "Question ID missing." }
            db.collection("users").document(uid).collection("questions").document(questionId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- SketchRecord Mutations ---

    suspend fun saveSketchRecord(userId: String, record: SketchRecord): Result<String> {
        val isCreate = record.id.isBlank()
        var docPath = "users/$userId/sketches/${record.id}"
        return try {
            val uid = requireMatchingUserId(userId)
            val cleanTitle = record.title.trim().take(150)
            require(cleanTitle.isNotEmpty()) { "Sketch title cannot be empty." }
            val cleanFile = record.localFileName.trim().take(200)
            require(cleanFile.isNotEmpty()) { "Sketch file name missing." }
            val cleanStrokes = record.strokeCount.coerceIn(0L, 50000L)

            val col = db.collection("users").document(uid).collection("sketches")
            val docRef = if (isCreate) col.document() else col.document(record.id)
            docPath = docRef.path

            val payload = mapOf<String, Any>(
                "userId" to uid,
                "title" to cleanTitle,
                "subject" to Subject.fromRaw(record.subject).name,
                "paperStyle" to PaperStyle.fromRaw(record.paperStyle).name,
                "localFileName" to cleanFile,
                "hasBackgroundMedia" to record.hasBackgroundMedia,
                "mediaType" to MediaType.fromRaw(record.mediaType).name,
                "strokeCount" to cleanStrokes,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSketchRecord(userId: String, sketchId: String): Result<Unit> {
        val docPath = "users/$userId/sketches/$sketchId"
        return try {
            val uid = requireMatchingUserId(userId)
            require(sketchId.isNotBlank()) { "Sketch ID missing." }
            db.collection("users").document(uid).collection("sketches").document(sketchId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
