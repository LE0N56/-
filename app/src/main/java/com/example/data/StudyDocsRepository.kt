package com.example.data

import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.StudyDocumentRecord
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

class StudyDocsRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun docsCollection(uid: String) =
        db.collection("users").document(uid).collection("documents")

    fun observeDocuments(userId: String): Flow<List<StudyDocumentRecord>> = flow {
        val path = "users/$userId/documents"
        emitAll(
            docsCollection(userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        StudyDocumentRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<StudyDocumentRecord> { it.favorite }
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

    suspend fun createDocumentRecord(
        title: String,
        format: String,
        fileName: String,
        localStorageKey: String,
        fileSizeBytes: Long,
        unitCount: Long,
        previewExcerpt: String,
        notebookId: String = ""
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/documents"
        return try {
            val uid = requireUserId()
            val docRef = docsCollection(uid).document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "مستند دراسي" }.take(200),
                "format" to format.lowercase().take(16),
                "fileName" to fileName.take(255),
                "localStorageKey" to localStorageKey.take(160),
                "fileSizeBytes" to fileSizeBytes.coerceAtLeast(0L),
                "unitCount" to unitCount.coerceIn(0L, 100_000L),
                "previewExcerpt" to previewExcerpt.take(1_000),
                "studyNotes" to "",
                "aiSummary" to "",
                "notebookId" to notebookId.take(128),
                "favorite" to false,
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

    suspend fun updateDocumentRecord(record: StudyDocumentRecord): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/documents/${record.id}"
        return try {
            val uid = requireUserId()
            require(record.id.isNotBlank()) { "Document ID must not be blank" }
            val docRef = docsCollection(uid).document(record.id)
            docPath = docRef.path
            val updates = mapOf(
                "title" to record.title.trim().ifBlank { "مستند دراسي" }.take(200),
                "format" to record.format.lowercase().take(16),
                "fileName" to record.fileName.take(255),
                "localStorageKey" to record.localStorageKey.take(160),
                "fileSizeBytes" to record.fileSizeBytes.coerceAtLeast(0L),
                "unitCount" to record.unitCount.coerceIn(0L, 100_000L),
                "previewExcerpt" to record.previewExcerpt.take(1_000),
                "studyNotes" to record.studyNotes.take(20_000),
                "aiSummary" to record.aiSummary.take(4_000),
                "notebookId" to record.notebookId.take(128),
                "favorite" to record.favorite,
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

    suspend fun toggleFavorite(docId: String, favorite: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/documents/$docId"
        return try {
            val uid = requireUserId()
            val docRef = docsCollection(uid).document(docId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "favorite" to favorite,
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

    suspend fun deleteDocumentRecord(docId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/documents/$docId"
        return try {
            val uid = requireUserId()
            val docRef = docsCollection(uid).document(docId)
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
