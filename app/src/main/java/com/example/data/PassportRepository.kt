package com.example.data

import android.content.Context
import com.example.R
import com.example.util.OperationType
import com.example.util.handleFirestoreError
import com.google.firebase.Firebase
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

class PassportRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        check(!uid.isNullOrBlank()) { "User must be signed in with Google before accessing Firestore." }
        return uid
    }

    fun observePassport(year: Int): Flow<BuilderPassport?> = flow {
        val uid = requireUserId()
        val yearKey = year.toString()
        val path = "users/$uid/passports/$yearKey"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("passports")
                .document(yearKey)
                .snapshots()
                .map { snapshot ->
                    if (!snapshot.exists()) null
                    else snapshot.toObject(
                        BuilderPassport::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeMilestones(year: Int): Flow<List<MilestoneStamp>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/milestones"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("milestones")
                .whereEqualTo("year", year)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MilestoneStamp::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<MilestoneStamp> { it.month }
                            .thenByDescending { it.createdAt?.seconds ?: 0L }
                    )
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

    suspend fun ensurePassportExists(
        year: Int,
        defaultName: String,
        defaultRole: String = "Builder & Creator",
        defaultLocation: String = "India",
        defaultLanguage: String = "hinglish"
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/passports/$year"
        return try {
            val uid = requireUserId()
            val yearKey = year.toString()
            require(year in 2020..2035) { "Year must be between 2020 and 2035." }
            val docRef = db.collection("users").document(uid).collection("passports").document(yearKey)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeName = defaultName.trim().ifBlank { "Builder" }.take(80)
                val safeLang = if (defaultLanguage == "en") "en" else "hinglish"
                val payload = mapOf(
                    "userId" to uid,
                    "year" to year,
                    "fullName" to safeName,
                    "roleTitle" to defaultRole.trim().take(80),
                    "location" to defaultLocation.trim().take(60),
                    "passportNumber" to buildPassportNumber(year, uid),
                    "language" to safeLang,
                    "aiBio" to "",
                    "aiArchetype" to "",
                    "aiMotto" to "",
                    "aiHighlights" to emptyList<String>(),
                    "aiSkills" to emptyList<String>(),
                    "aiNextYearVision" to "",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePassportProfile(
        year: Int,
        fullName: String,
        roleTitle: String,
        location: String,
        language: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/passports/$year"
        return try {
            val uid = requireUserId()
            val safeName = fullName.trim().take(80)
            require(safeName.isNotEmpty()) { "Full name is required." }
            val safeRole = roleTitle.trim().take(80)
            val safeLocation = location.trim().take(60)
            val safeLang = if (language == "en") "en" else "hinglish"

            val docRef = db.collection("users").document(uid).collection("passports").document(year.toString())
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "fullName" to safeName,
                    "roleTitle" to safeRole,
                    "location" to safeLocation,
                    "language" to safeLang,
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

    suspend fun saveAiBiodata(
        year: Int,
        language: String,
        biodata: AiBiodataResult
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/passports/$year"
        return try {
            val uid = requireUserId()
            val safeLang = if (language == "en") "en" else "hinglish"
            val docRef = db.collection("users").document(uid).collection("passports").document(year.toString())
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "aiBio" to biodata.bio.trim().take(1000),
                    "aiArchetype" to biodata.archetype.trim().take(80),
                    "aiMotto" to biodata.motto.trim().take(200),
                    "aiHighlights" to biodata.highlights.map { it.trim().take(160) }.filter { it.isNotEmpty() }.take(8),
                    "aiSkills" to biodata.topSkills.map { it.trim().take(40) }.filter { it.isNotEmpty() }.take(12),
                    "aiNextYearVision" to biodata.nextYearVision.trim().take(400),
                    "language" to safeLang,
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

    suspend fun addMilestone(
        year: Int,
        title: String,
        description: String,
        category: StampCategory,
        month: Int,
        impactMetric: String,
        skills: List<String>
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/milestones"
        return try {
            val uid = requireUserId()
            val safeTitle = title.trim().take(120)
            require(safeTitle.isNotEmpty()) { "Stamp title is required." }
            val safeYear = year.coerceIn(2020, 2035)
            val safeMonth = month.coerceIn(1, 12)
            val docRef = db.collection("users").document(uid).collection("milestones").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "year" to safeYear,
                "title" to safeTitle,
                "description" to description.trim().take(600),
                "category" to category.name,
                "month" to safeMonth,
                "impactMetric" to impactMetric.trim().take(80),
                "skills" to skills.map { it.trim().take(32) }.filter { it.isNotEmpty() }.distinct().take(8),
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

    suspend fun updateMilestone(
        milestoneId: String,
        year: Int,
        title: String,
        description: String,
        category: StampCategory,
        month: Int,
        impactMetric: String,
        skills: List<String>
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/milestones/$milestoneId"
        return try {
            val uid = requireUserId()
            require(milestoneId.isNotBlank()) { "Milestone ID must not be blank." }
            val safeTitle = title.trim().take(120)
            require(safeTitle.isNotEmpty()) { "Stamp title is required." }
            val docRef = db.collection("users").document(uid).collection("milestones").document(milestoneId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "year" to year.coerceIn(2020, 2035),
                    "title" to safeTitle,
                    "description" to description.trim().take(600),
                    "category" to category.name,
                    "month" to month.coerceIn(1, 12),
                    "impactMetric" to impactMetric.trim().take(80),
                    "skills" to skills.map { it.trim().take(32) }.filter { it.isNotEmpty() }.distinct().take(8),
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

    suspend fun deleteMilestone(milestoneId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/milestones/$milestoneId"
        return try {
            val uid = requireUserId()
            require(milestoneId.isNotBlank()) { "Milestone ID must not be blank." }
            val docRef = db.collection("users").document(uid).collection("milestones").document(milestoneId)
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
