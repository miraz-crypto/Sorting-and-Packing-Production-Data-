package com.example.data

import com.example.model.ProductionEntry
import com.example.model.TileCatalog
import com.example.model.UserProfile
import com.example.model.UserRole
import com.google.firebase.Firebase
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

private val DATE_REGEX = Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")
private const val BOOTSTRAPPED_ADMIN_EMAIL = "mirson2021@gmail.com"

class ProductionRepository(private val db: FirebaseFirestore) {

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Please sign in with Google before accessing production data.")
        }
        return uid
    }

    private fun profilesCol() = db.collection("userProfiles")
    private fun entriesCol() = db.collection("productionEntries")

    suspend fun ensureCurrentUserProfile(): Result<UserProfile> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Not signed in."))
        val uid = user.uid
        val docRef = profilesCol().document(uid)
        val docPath = docRef.path
        return try {
            val snap = docRef.get().await()
            if (snap.exists()) {
                val existing = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) {
                    return Result.success(existing)
                }
            }
            val safeEmail = (user.email?.trim()?.take(120)).takeIf { !it.isNullOrBlank() && it.length >= 3 }
                ?: "unknown@user.local"
            val safeName = (user.displayName?.trim()?.take(80)).takeIf { !it.isNullOrBlank() }
                ?: safeEmail.substringBefore("@").take(80).ifBlank { "Factory User" }

            val initialRole = if (
                user.isEmailVerified &&
                safeEmail.equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)
            ) {
                UserRole.ADMIN.name
            } else {
                UserRole.OPERATOR.name
            }

            val payload = mapOf(
                "userId" to uid,
                "displayName" to safeName,
                "email" to safeEmail,
                "role" to initialRole,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                UserProfile(
                    id = uid,
                    userId = uid,
                    displayName = safeName,
                    email = safeEmail,
                    role = initialRole
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    fun observeCurrentUserProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "userProfiles/$uid"
        emitAll(
            profilesCol().document(uid)
                .snapshots()
                .map { snap ->
                    snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeAllUserProfiles(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        val path = "userProfiles"
        emitAll(
            profilesCol()
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.displayName.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val ex = firestoreError ?: (error as? Exception)
                    if (ex != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(ex, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun updateUserRole(targetUserId: String, newRole: UserRole): Result<Unit> {
        val docPath = "userProfiles/$targetUserId"
        return try {
            requireUserId()
            require(targetUserId.isNotBlank()) { "Target user ID is required." }
            profilesCol().document(targetUserId).update(
                mapOf(
                    "role" to newRole.name,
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

    fun observeEntries(): Flow<List<ProductionEntry>> = flow {
        val uid = requireUserId()
        val path = "productionEntries"
        emitAll(
            entriesCol()
                .orderBy("date", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ProductionEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareByDescending<ProductionEntry> { it.date }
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

    suspend fun addEntry(
        date: String,
        plant: String,
        size: String,
        sqmPerBox: Double,
        model: String,
        aGradeBoxes: Long,
        bGradeBoxes: Long,
        rejectionBoxes: Long,
        notes: String
    ): Result<Unit> {
        var docPath = "productionEntries"
        return try {
            val uid = requireUserId()
            val user = auth.currentUser
            val label = (user?.displayName?.trim()?.take(80)).takeIf { !it.isNullOrBlank() }
                ?: "Operator"
            val clean = validateInputs(date, plant, size, sqmPerBox, model, aGradeBoxes, bGradeBoxes, rejectionBoxes, notes)
            val docRef = entriesCol().document()
            docPath = docRef.path

            val payload = mutableMapOf<String, Any?>(
                "createdBy" to uid,
                "createdByLabel" to label,
                "date" to clean.date,
                "plant" to clean.plant,
                "size" to clean.size,
                "sqmPerBox" to clean.sqmPerBox,
                "model" to clean.model,
                "aGradeBoxes" to clean.aBoxes,
                "bGradeBoxes" to clean.bBoxes,
                "rejectionBoxes" to clean.rBoxes,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (clean.notes.isNotEmpty()) {
                payload["notes"] = clean.notes
            }

            docRef.set(payload.filterValues { it != null }).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateEntry(
        entryId: String,
        date: String,
        plant: String,
        size: String,
        sqmPerBox: Double,
        model: String,
        aGradeBoxes: Long,
        bGradeBoxes: Long,
        rejectionBoxes: Long,
        notes: String
    ): Result<Unit> {
        var docPath = "productionEntries/$entryId"
        return try {
            requireUserId()
            require(entryId.isNotBlank()) { "Entry ID must not be blank" }
            val clean = validateInputs(date, plant, size, sqmPerBox, model, aGradeBoxes, bGradeBoxes, rejectionBoxes, notes)
            val docRef = entriesCol().document(entryId)
            docPath = docRef.path

            val payload = mutableMapOf<String, Any>(
                "date" to clean.date,
                "plant" to clean.plant,
                "size" to clean.size,
                "sqmPerBox" to clean.sqmPerBox,
                "model" to clean.model,
                "aGradeBoxes" to clean.aBoxes,
                "bGradeBoxes" to clean.bBoxes,
                "rejectionBoxes" to clean.rBoxes,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (clean.notes.isNotEmpty()) {
                payload["notes"] = clean.notes
            } else {
                payload["notes"] = FieldValue.delete()
            }

            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteEntry(entryId: String): Result<Unit> {
        var docPath = "productionEntries/$entryId"
        return try {
            requireUserId()
            require(entryId.isNotBlank()) { "Entry ID must not be blank" }
            val docRef = entriesCol().document(entryId)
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

    private data class ValidatedEntry(
        val date: String,
        val plant: String,
        val size: String,
        val sqmPerBox: Double,
        val model: String,
        val aBoxes: Long,
        val bBoxes: Long,
        val rBoxes: Long,
        val notes: String
    )

    private fun validateInputs(
        date: String,
        plant: String,
        size: String,
        sqmPerBox: Double,
        model: String,
        aGradeBoxes: Long,
        bGradeBoxes: Long,
        rejectionBoxes: Long,
        notes: String
    ): ValidatedEntry {
        val trimmedDate = date.trim()
        require(DATE_REGEX.matches(trimmedDate)) { "Date must be in YYYY-MM-DD format." }
        require(plant in TileCatalog.PLANTS) { "Please select Plant 1, Plant 2, or Plant 3." }
        val trimmedSize = size.trim()
        require(trimmedSize.length in 1..40) { "Tile size must be 1 to 40 characters." }
        require(sqmPerBox > 0.0 && sqmPerBox <= 100.0 && !sqmPerBox.isNaN() && !sqmPerBox.isInfinite()) {
            "m² per box must be between 0.001 and 100."
        }
        val trimmedModel = model.trim()
        require(trimmedModel.length in 1..80) { "Model name must be 1 to 80 characters." }
        require(aGradeBoxes in 0L..1_000_000L) { "A Grade boxes must be between 0 and 1,000,000." }
        require(bGradeBoxes in 0L..1_000_000L) { "B Grade boxes must be between 0 and 1,000,000." }
        require(rejectionBoxes in 0L..1_000_000L) { "Rejection boxes must be between 0 and 1,000,000." }
        require(aGradeBoxes + bGradeBoxes + rejectionBoxes > 0L) {
            "Enter at least 1 box in A Grade, B Grade, or Rejection."
        }
        val trimmedNotes = notes.trim()
        require(trimmedNotes.length <= 300) { "Notes must be 300 characters or fewer." }
        return ValidatedEntry(
            date = trimmedDate,
            plant = plant,
            size = trimmedSize,
            sqmPerBox = sqmPerBox,
            model = trimmedModel,
            aBoxes = aGradeBoxes,
            bBoxes = bGradeBoxes,
            rBoxes = rejectionBoxes,
            notes = trimmedNotes
        )
    }
}
