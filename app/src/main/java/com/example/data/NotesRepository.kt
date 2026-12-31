package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.ChecklistItem
import com.example.data.model.NoteItem
import com.example.data.model.NotebookItem
import com.example.data.model.countWords
import com.example.data.model.safeNoteType
import com.example.data.model.safeNotebookColorKey
import com.example.data.model.safeNotebookIconKey
import com.example.data.model.safePaperColorKey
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

class NotesRepository(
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
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun notesCollection(uid: String) =
        db.collection("users").document(uid).collection("notes")

    private fun notebooksCollection(uid: String) =
        db.collection("users").document(uid).collection("notebooks")

    fun observeNotes(userId: String): Flow<List<NoteItem>> = flow {
        val path = "users/$userId/notes"
        emitAll(
            notesCollection(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        NoteItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<NoteItem> { it.pinned }
                            .thenByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeNotebooks(userId: String): Flow<List<NotebookItem>> = flow {
        val path = "users/$userId/notebooks"
        emitAll(
            notebooksCollection(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        NotebookItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createNote(
        title: String = "",
        content: String = "",
        checklist: List<ChecklistItem> = emptyList(),
        tags: List<String> = emptyList(),
        colorKey: String = "ivory",
        notebookId: String = "",
        pinned: Boolean = false,
        aiSummary: String = "",
        noteType: String = "text",
        reminderAtMillis: Long = 0L
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes"
        return try {
            val uid = requireUserId()
            val docRef = notesCollection(uid).document()
            docPath = docRef.path

            val safeTitle = title.take(200)
            val safeContent = content.take(50_000)
            val safeChecklist = checklist.take(100)
            val safeTags = tags.map { it.trim().take(32) }.filter { it.isNotEmpty() }.distinct().take(15)
            val safeSummary = aiSummary.take(4_000)
            val wc = countWords(safeTitle, safeContent, safeChecklist)

            val payload = mapOf(
                "userId" to uid,
                "title" to safeTitle,
                "content" to safeContent,
                "checklist" to safeChecklist.map { it.toMap() },
                "tags" to safeTags,
                "colorKey" to safePaperColorKey(colorKey),
                "notebookId" to notebookId.take(128),
                "pinned" to pinned,
                "archived" to false,
                "trashed" to false,
                "aiSummary" to safeSummary,
                "wordCount" to wc,
                "reminderAtMillis" to reminderAtMillis.coerceAtLeast(0L),
                "noteType" to safeNoteType(noteType),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateNote(note: NoteItem): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes/${note.id}"
        return try {
            val uid = requireUserId()
            require(note.id.isNotBlank()) { "Note ID must not be blank for update" }
            val docRef = notesCollection(uid).document(note.id)
            docPath = docRef.path

            val safeTitle = note.title.take(200)
            val safeContent = note.content.take(50_000)
            val safeChecklist = note.checklist.take(100)
            val safeTags = note.tags.map { it.trim().take(32) }.filter { it.isNotEmpty() }.distinct().take(15)
            val safeSummary = note.aiSummary.take(4_000)
            val wc = countWords(safeTitle, safeContent, safeChecklist)

            // Partial update preserves immutable userId and createdAt fields
            val updates = mapOf(
                "title" to safeTitle,
                "content" to safeContent,
                "checklist" to safeChecklist.map { it.toMap() },
                "tags" to safeTags,
                "colorKey" to safePaperColorKey(note.colorKey),
                "notebookId" to note.notebookId.take(128),
                "pinned" to note.pinned,
                "archived" to note.archived,
                "trashed" to note.trashed,
                "aiSummary" to safeSummary,
                "wordCount" to wc,
                "reminderAtMillis" to note.reminderAtMillis.coerceAtLeast(0L),
                "noteType" to safeNoteType(note.noteType),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateNoteFlags(
        noteId: String,
        pinned: Boolean? = null,
        archived: Boolean? = null,
        trashed: Boolean? = null
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes/$noteId"
        return try {
            val uid = requireUserId()
            require(noteId.isNotBlank()) { "Note ID must not be blank" }
            val docRef = notesCollection(uid).document(noteId)
            docPath = docRef.path

            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (pinned != null) updates["pinned"] = pinned
            if (archived != null) updates["archived"] = archived
            if (trashed != null) updates["trashed"] = trashed
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteNotePermanently(noteId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes/$noteId"
        return try {
            val uid = requireUserId()
            require(noteId.isNotBlank()) { "Note ID must not be blank" }
            val docRef = notesCollection(uid).document(noteId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createNotebook(
        name: String,
        iconKey: String = "folder",
        colorKey: String = "teal"
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notebooks"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(50)
            require(cleanName.isNotEmpty()) { "Notebook name cannot be blank" }
            val docRef = notebooksCollection(uid).document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "iconKey" to safeNotebookIconKey(iconKey),
                "colorKey" to safeNotebookColorKey(colorKey),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateNotebook(
        notebookId: String,
        name: String,
        iconKey: String,
        colorKey: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notebooks/$notebookId"
        return try {
            val uid = requireUserId()
            require(notebookId.isNotBlank()) { "Notebook ID must not be blank" }
            val cleanName = name.trim().take(50)
            require(cleanName.isNotEmpty()) { "Notebook name cannot be blank" }
            val docRef = notebooksCollection(uid).document(notebookId)
            docPath = docRef.path
            val updates = mapOf(
                "name" to cleanName,
                "iconKey" to safeNotebookIconKey(iconKey),
                "colorKey" to safeNotebookColorKey(colorKey),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteNotebook(notebookId: String, notesInNotebook: List<NoteItem>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notebooks/$notebookId"
        return try {
            val uid = requireUserId()
            require(notebookId.isNotBlank()) { "Notebook ID must not be blank" }

            // Detach notes first in chunks so they stay safely saved without a broken reference
            notesInNotebook.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { note ->
                    if (note.id.isNotBlank()) {
                        batch.update(
                            notesCollection(uid).document(note.id),
                            mapOf(
                                "notebookId" to "",
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                batch.commit().await()
            }

            val docRef = notebooksCollection(uid).document(notebookId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
