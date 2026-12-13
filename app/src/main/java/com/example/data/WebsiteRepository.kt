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

class WebsiteRepository(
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

    fun observeWebsites(userId: String): Flow<List<WebsiteProject>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user changed; refusing cross-user read." }
        val path = "users/$uid/websites"
        emitAll(
            db.collection("users").document(uid).collection("websites")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        WebsiteProject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending {
                        it.updatedAt ?: it.createdAt ?: Timestamp(0, 0)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveNewWebsite(
        userId: String,
        title: String,
        prompt: String,
        stylePreset: String,
        summary: String,
        htmlContent: String
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/websites"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }

            val cleanTitle = title.trim().ifEmpty { "Untitled Website" }.take(120)
            val cleanPrompt = prompt.trim().ifEmpty { "Generated website" }.take(2000)
            val cleanStyle = stylePreset.trim().take(60)
            val cleanSummary = summary.trim().take(500)
            val cleanHtml = htmlContent.trim()
            require(cleanHtml.isNotEmpty() && cleanHtml.length <= 400_000) {
                "Website HTML must be between 1 and 400,000 characters."
            }

            val docRef = db.collection("users").document(uid).collection("websites").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "prompt" to cleanPrompt,
                "stylePreset" to cleanStyle,
                "summary" to cleanSummary,
                "htmlContent" to cleanHtml,
                "revisionCount" to 1L,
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

    suspend fun updateWebsite(
        userId: String,
        siteId: String,
        title: String,
        prompt: String,
        stylePreset: String,
        summary: String,
        htmlContent: String,
        revisionCount: Long
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/websites/$siteId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user update." }
            require(siteId.isNotBlank()) { "Site ID must not be blank for update." }

            val cleanTitle = title.trim().ifEmpty { "Untitled Website" }.take(120)
            val cleanPrompt = prompt.trim().ifEmpty { "Generated website" }.take(2000)
            val cleanStyle = stylePreset.trim().take(60)
            val cleanSummary = summary.trim().take(500)
            val cleanHtml = htmlContent.trim()
            val clampedRev = revisionCount.coerceIn(1L, 1000L)
            require(cleanHtml.isNotEmpty() && cleanHtml.length <= 400_000) {
                "Website HTML must be between 1 and 400,000 characters."
            }

            val docRef = db.collection("users").document(uid).collection("websites").document(siteId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "title" to cleanTitle,
                    "prompt" to cleanPrompt,
                    "stylePreset" to cleanStyle,
                    "summary" to cleanSummary,
                    "htmlContent" to cleanHtml,
                    "revisionCount" to clampedRev,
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

    suspend fun deleteWebsite(userId: String, siteId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/websites/$siteId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user delete." }
            require(siteId.isNotBlank()) { "Site ID must not be blank for delete." }
            val docRef = db.collection("users").document(uid).collection("websites").document(siteId)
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
