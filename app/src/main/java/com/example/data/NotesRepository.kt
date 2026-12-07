package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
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

  fun observeNotes(userId: String): Flow<List<UserNote>> = flow {
    require(userId.isNotBlank()) { "User ID must not be blank" }
    val path = "users/$userId/notes"
    emitAll(
      db.collection("users")
        .document(userId)
        .collection("notes")
        .orderBy("updatedAt", Query.Direction.DESCENDING)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
            UserNote::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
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

  suspend fun addNote(
    title: String,
    content: String,
    category: NoteCategory
  ): Result<Unit> {
    val trimmedTitle = title.trim()
    val trimmedContent = content.trim()
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes"
    return try {
      require(trimmedTitle.length in 1..120) { "Title must be 1 to 120 characters." }
      require(trimmedContent.length in 1..4000) { "Content must be 1 to 4000 characters." }
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid).collection("notes").document()
      docPath = docRef.path
      val payload = mapOf(
        "userId" to uid,
        "title" to trimmedTitle,
        "content" to trimmedContent,
        "category" to category.name,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
      )
      docRef.set(payload).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun updateNote(
    noteId: String,
    title: String,
    content: String,
    category: NoteCategory
  ): Result<Unit> {
    val trimmedTitle = title.trim()
    val trimmedContent = content.trim()
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes/$noteId"
    return try {
      require(noteId.isNotBlank()) { "Note ID must not be blank for update." }
      require(trimmedTitle.length in 1..120) { "Title must be 1 to 120 characters." }
      require(trimmedContent.length in 1..4000) { "Content must be 1 to 4000 characters." }
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid).collection("notes").document(noteId)
      docPath = docRef.path
      docRef.update(
        mapOf(
          "title" to trimmedTitle,
          "content" to trimmedContent,
          "category" to category.name,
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

  suspend fun deleteNote(noteId: String): Result<Unit> {
    var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/notes/$noteId"
    return try {
      require(noteId.isNotBlank()) { "Note ID must not be blank for delete." }
      val uid = requireUserId()
      val docRef = db.collection("users").document(uid).collection("notes").document(noteId)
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
