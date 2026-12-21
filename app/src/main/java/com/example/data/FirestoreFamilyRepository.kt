package com.example.data

import android.content.Context
import com.example.R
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Production Firestore implementation strictly bound to the named database ID
 * in R.string.firestore_database_id and gated by Google Sign-In.
 */
class FirestoreFamilyRepository(
    private val db: FirebaseFirestore
) : FamilyRepository {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    override val isDeveloperMode: Boolean = false
    override val currentUserId: String
        get() = auth.currentUser?.uid ?: ""

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Googleログインが必要です。")
        }
        return uid
    }

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return buildString(6) {
            repeat(6) { append(chars.random()) }
        }
    }

    override fun observeUserProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    override fun observeFamilyGroup(familyId: String): Flow<FamilyGroup?> = flow {
        val uid = requireUserId()
        if (familyId.isBlank()) {
            emit(null)
            return@flow
        }
        val path = "families/$familyId"
        emitAll(
            db.collection("families").document(familyId)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(FamilyGroup::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    override fun observeMembers(familyId: String): Flow<List<FamilyMember>> = flow {
        val uid = requireUserId()
        if (familyId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "families/$familyId/members"
        emitAll(
            db.collection("families").document(familyId).collection("members")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FamilyMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    override fun observeEvents(familyId: String): Flow<List<CalendarEvent>> = flow {
        val uid = requireUserId()
        val privatePath = "users/$uid/privateEvents"
        val privateFlow = db.collection("users").document(uid).collection("privateEvents")
            .snapshots()
            .map { snap ->
                snap.toObjects(CalendarEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { it.copy(visibility = VisibilityScope.PRIVATE.name) }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, privatePath, uid)
                throw error
            }

        if (familyId.isBlank()) {
            emitAll(privateFlow.map { list ->
                list.sortedWith(compareBy<CalendarEvent> { it.dateKey }.thenBy { if (it.allDay) "" else it.startTime })
            })
            return@flow
        }

        val sharedPath = "families/$familyId/events"
        val sharedFlow = db.collection("families").document(familyId).collection("events")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(CalendarEvent::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { it.copy(visibility = VisibilityScope.FAMILY.name) }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, sharedPath, uid)
                throw error
            }

        emitAll(
            combine(sharedFlow, privateFlow) { shared, priv ->
                (shared + priv)
                    .sortedWith(compareBy<CalendarEvent> { it.dateKey }.thenBy { if (it.allDay) "" else it.startTime })
            }
        )
    }

    override fun observeNotes(familyId: String): Flow<List<SharedNote>> = flow {
        val uid = requireUserId()
        val privatePath = "users/$uid/privateNotes"
        val privateFlow = db.collection("users").document(uid).collection("privateNotes")
            .snapshots()
            .map { snap ->
                snap.toObjects(SharedNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { it.copy(visibility = VisibilityScope.PRIVATE.name) }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, privatePath, uid)
                throw error
            }

        if (familyId.isBlank()) {
            emitAll(privateFlow.map { list ->
                list.sortedWith(compareByDescending<SharedNote> { it.pinned }.thenByDescending { it.updatedAt?.seconds ?: 0L })
            })
            return@flow
        }

        val sharedPath = "families/$familyId/notes"
        val sharedFlow = db.collection("families").document(familyId).collection("notes")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(SharedNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .map { it.copy(visibility = VisibilityScope.FAMILY.name) }
            }
            .catch { error ->
                logStreamError(error, OperationType.LIST, sharedPath, uid)
                throw error
            }

        emitAll(
            combine(sharedFlow, privateFlow) { shared, priv ->
                (shared + priv)
                    .sortedWith(compareByDescending<SharedNote> { it.pinned }.thenByDescending { it.updatedAt?.seconds ?: 0L })
            }
        )
    }

    override fun observeMessages(familyId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        if (familyId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "families/$familyId/messages"
        emitAll(
            db.collection("families").document(familyId).collection("messages")
                .whereArrayContains("memberUids", uid)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    private fun logStreamError(error: Throwable, op: OperationType, path: String, uid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception) ?: return
        if (auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    override suspend fun upsertUserProfile(displayName: String, colorKey: MemberColor): Result<Unit> {
        val cleanName = displayName.trim().take(50).ifEmpty { "メンバー" }
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "colorKey" to colorKey.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to cleanName,
                        "colorKey" to colorKey.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun createFamily(
        familyName: String,
        displayName: String,
        colorKey: MemberColor
    ): Result<FamilyGroup> {
        val cleanFamily = familyName.trim().take(60)
        val cleanName = displayName.trim().take(50).ifEmpty { "メンバー" }
        if (cleanFamily.isEmpty()) {
            return Result.failure(IllegalArgumentException("家族グループ名を入力してください。"))
        }
        var path = "families"
        return try {
            val uid = requireUserId()
            val familyRef = db.collection("families").document()
            val code = generateInviteCode()
            val inviteRef = db.collection("inviteCodes").document(code)
            val memberRef = familyRef.collection("members").document(uid)
            val userRef = db.collection("users").document(uid)
            path = familyRef.path

            val existingUser = userRef.get().await()
            val batch = db.batch()

            batch.set(
                familyRef,
                mapOf(
                    "name" to cleanFamily,
                    "inviteCode" to code,
                    "creatorUid" to uid,
                    "memberUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                inviteRef,
                mapOf(
                    "familyId" to familyRef.id,
                    "creatorUid" to uid,
                    "familyName" to cleanFamily,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                memberRef,
                mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "colorKey" to colorKey.name,
                    "sharingEnabled" to true,
                    "latitude" to 35.6812,
                    "longitude" to 139.7671,
                    "placeLabel" to "未更新",
                    "accuracyMeters" to 0.0,
                    "memberUids" to listOf(uid),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (existingUser.exists()) {
                batch.update(
                    userRef,
                    mapOf(
                        "displayName" to cleanName,
                        "colorKey" to colorKey.name,
                        "familyId" to familyRef.id,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    userRef,
                    mapOf(
                        "userId" to uid,
                        "displayName" to cleanName,
                        "colorKey" to colorKey.name,
                        "familyId" to familyRef.id,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()

            Result.success(
                FamilyGroup(
                    id = familyRef.id,
                    name = cleanFamily,
                    inviteCode = code,
                    creatorUid = uid,
                    memberUids = listOf(uid)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun joinFamilyByCode(
        inviteCode: String,
        displayName: String,
        colorKey: MemberColor
    ): Result<FamilyGroup> {
        val code = inviteCode.trim().uppercase()
        val cleanName = displayName.trim().take(50).ifEmpty { "メンバー" }
        if (!code.matches(Regex("^[A-Z0-9]{6}$"))) {
            return Result.failure(IllegalArgumentException("6桁の英数字招待コードを入力してください。"))
        }
        var path = "inviteCodes/$code"
        return try {
            val uid = requireUserId()
            val inviteSnap = db.collection("inviteCodes").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("招待コードが見つかりませんでした。"))
            }
            val targetFamilyId = inviteSnap.getString("familyId")
                ?: return Result.failure(IllegalStateException("招待コードが無効です。"))
            val familyName = inviteSnap.getString("familyName") ?: "家族グループ"

            val familyRef = db.collection("families").document(targetFamilyId)
            path = familyRef.path

            val familyBefore = try { familyRef.get().await() } catch (_: Exception) { null }
            val currentMembers = (familyBefore?.get("memberUids") as? List<*>)
                ?.filterIsInstance<String>()
                ?.toMutableList()
                ?: mutableListOf()

            if (!currentMembers.contains(uid)) {
                familyRef.update(
                    mapOf(
                        "memberUids" to FieldValue.arrayUnion(uid),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                currentMembers.add(uid)
            }

            val updatedFamilySnap = familyRef.get().await()
            val finalMembers = (updatedFamilySnap.get("memberUids") as? List<*>)
                ?.filterIsInstance<String>()
                ?.distinct()
                ?: currentMembers.distinct()

            val memberRef = familyRef.collection("members").document(uid)
            val userRef = db.collection("users").document(uid)
            val existingUser = userRef.get().await()
            val batch = db.batch()
            batch.set(
                memberRef,
                mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "colorKey" to colorKey.name,
                    "sharingEnabled" to true,
                    "latitude" to 35.6812,
                    "longitude" to 139.7671,
                    "placeLabel" to "未更新",
                    "accuracyMeters" to 0.0,
                    "memberUids" to finalMembers,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (existingUser.exists()) {
                batch.update(
                    userRef,
                    mapOf(
                        "displayName" to cleanName,
                        "colorKey" to colorKey.name,
                        "familyId" to targetFamilyId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    userRef,
                    mapOf(
                        "userId" to uid,
                        "displayName" to cleanName,
                        "colorKey" to colorKey.name,
                        "familyId" to targetFamilyId,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()

            // Sync memberUids onto existing subcollection documents so queries stay fast & get()-free
            listOf("members", "events", "notes", "messages").forEach { col ->
                try {
                    val colSnap = familyRef.collection(col).get().await()
                    val syncBatch = db.batch()
                    var count = 0
                    colSnap.documents.forEach { doc ->
                        val docMembers = (doc.get("memberUids") as? List<*>)?.filterIsInstance<String>() ?: emptyList()
                        if (!docMembers.contains(uid)) {
                            syncBatch.update(doc.reference, "memberUids", finalMembers)
                            count++
                        }
                    }
                    if (count > 0) syncBatch.commit().await()
                } catch (_: Exception) {
                    // Best-effort sync; rules protect reads/writes
                }
            }

            Result.success(
                FamilyGroup(
                    id = targetFamilyId,
                    name = updatedFamilySnap.getString("name") ?: familyName,
                    inviteCode = code,
                    creatorUid = updatedFamilySnap.getString("creatorUid") ?: "",
                    memberUids = finalMembers
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateFamilyName(familyId: String, newName: String): Result<Unit> {
        val clean = newName.trim().take(60)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("グループ名を入力してください。"))
        val path = "families/$familyId"
        return try {
            requireUserId()
            db.collection("families").document(familyId).update(
                mapOf(
                    "name" to clean,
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

    override suspend fun updateMyProfile(
        familyId: String,
        displayName: String,
        colorKey: MemberColor
    ): Result<Unit> {
        val cleanName = displayName.trim().take(50)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("表示名を入力してください。"))
        var path = "families/$familyId/members"
        return try {
            val uid = requireUserId()
            path = "families/$familyId/members/$uid"
            val batch = db.batch()
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "displayName" to cleanName,
                    "colorKey" to colorKey.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("families").document(familyId).collection("members").document(uid),
                mapOf(
                    "displayName" to cleanName,
                    "colorKey" to colorKey.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateMyLocation(
        familyId: String,
        latitude: Double,
        longitude: Double,
        placeLabel: String,
        accuracyMeters: Double,
        sharingEnabled: Boolean
    ): Result<Unit> {
        var path = "families/$familyId/members"
        return try {
            val uid = requireUserId()
            path = "families/$familyId/members/$uid"
            db.collection("families").document(familyId).collection("members").document(uid).update(
                mapOf(
                    "latitude" to latitude.coerceIn(-90.0, 90.0),
                    "longitude" to longitude.coerceIn(-180.0, 180.0),
                    "placeLabel" to placeLabel.trim().take(80),
                    "accuracyMeters" to accuracyMeters.coerceIn(0.0, 50000.0),
                    "sharingEnabled" to sharingEnabled,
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

    override suspend fun setLocationSharingEnabled(familyId: String, enabled: Boolean): Result<Unit> {
        var path = "families/$familyId/members"
        return try {
            val uid = requireUserId()
            path = "families/$familyId/members/$uid"
            db.collection("families").document(familyId).collection("members").document(uid).update(
                mapOf(
                    "sharingEnabled" to enabled,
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

    private suspend fun fetchMemberUids(familyId: String, fallbackUid: String): List<String> {
        val snap = db.collection("families").document(familyId).get().await()
        val list = (snap.get("memberUids") as? List<*>)?.filterIsInstance<String>()?.distinct()
        return if (!list.isNullOrEmpty()) list else listOf(fallbackUid)
    }

    override suspend fun saveEvent(
        familyId: String,
        event: CalendarEvent,
        previousVisibility: VisibilityScope?
    ): Result<Unit> {
        val title = event.title.trim().take(100)
        if (title.isEmpty()) return Result.failure(IllegalArgumentException("予定のタイトルを入力してください。"))
        var path = "families/$familyId/events"
        return try {
            val uid = requireUserId()
            val targetScope = event.scope
            val sharedCol = db.collection("families").document(familyId).collection("events")
            val privateCol = db.collection("users").document(uid).collection("privateEvents")
            val switchingVisibility = event.id.isNotBlank() && previousVisibility != null && previousVisibility != targetScope

            if (switchingVisibility) {
                val oldCol = if (previousVisibility == VisibilityScope.PRIVATE) privateCol else sharedCol
                oldCol.document(event.id).delete().await()
            }

            if (targetScope == VisibilityScope.PRIVATE) {
                val docRef = if (event.id.isBlank() || switchingVisibility) privateCol.document() else privateCol.document(event.id)
                path = docRef.path
                if (event.id.isBlank() || switchingVisibility) {
                    docRef.set(
                        mapOf(
                            "title" to title,
                            "dateKey" to event.dateKey,
                            "startTime" to if (event.allDay) "" else event.startTime.take(5),
                            "endTime" to if (event.allDay) "" else event.endTime.take(5),
                            "allDay" to event.allDay,
                            "location" to event.location.trim().take(120),
                            "notes" to event.notes.trim().take(500),
                            "ownerMemberUid" to uid,
                            "colorKey" to event.colorKey,
                            "creatorUid" to uid,
                            "visibility" to VisibilityScope.PRIVATE.name,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.update(
                        mapOf(
                            "title" to title,
                            "dateKey" to event.dateKey,
                            "startTime" to if (event.allDay) "" else event.startTime.take(5),
                            "endTime" to if (event.allDay) "" else event.endTime.take(5),
                            "allDay" to event.allDay,
                            "location" to event.location.trim().take(120),
                            "notes" to event.notes.trim().take(500),
                            "ownerMemberUid" to uid,
                            "colorKey" to event.colorKey,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                val docRef = if (event.id.isBlank() || switchingVisibility) sharedCol.document() else sharedCol.document(event.id)
                path = docRef.path
                if (event.id.isBlank() || switchingVisibility) {
                    val memberUids = fetchMemberUids(familyId, uid)
                    docRef.set(
                        mapOf(
                            "title" to title,
                            "dateKey" to event.dateKey,
                            "startTime" to if (event.allDay) "" else event.startTime.take(5),
                            "endTime" to if (event.allDay) "" else event.endTime.take(5),
                            "allDay" to event.allDay,
                            "location" to event.location.trim().take(120),
                            "notes" to event.notes.trim().take(500),
                            "ownerMemberUid" to event.ownerMemberUid.ifBlank { uid },
                            "colorKey" to event.colorKey,
                            "creatorUid" to uid,
                            "visibility" to VisibilityScope.FAMILY.name,
                            "memberUids" to memberUids,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.update(
                        mapOf(
                            "title" to title,
                            "dateKey" to event.dateKey,
                            "startTime" to if (event.allDay) "" else event.startTime.take(5),
                            "endTime" to if (event.allDay) "" else event.endTime.take(5),
                            "allDay" to event.allDay,
                            "location" to event.location.trim().take(120),
                            "notes" to event.notes.trim().take(500),
                            "ownerMemberUid" to event.ownerMemberUid.ifBlank { uid },
                            "colorKey" to event.colorKey,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteEvent(
        familyId: String,
        eventId: String,
        visibility: VisibilityScope
    ): Result<Unit> {
        var path = "families/$familyId/events/$eventId"
        return try {
            val uid = requireUserId()
            val ref = if (visibility == VisibilityScope.PRIVATE) {
                db.collection("users").document(uid).collection("privateEvents").document(eventId)
            } else {
                db.collection("families").document(familyId).collection("events").document(eventId)
            }
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun saveNote(
        familyId: String,
        note: SharedNote,
        previousVisibility: VisibilityScope?
    ): Result<Unit> {
        val title = note.title.trim().take(100)
        if (title.isEmpty()) return Result.failure(IllegalArgumentException("タイトルを入力してください。"))
        var path = "families/$familyId/notes"
        return try {
            val uid = requireUserId()
            val targetScope = note.scope
            val sharedCol = db.collection("families").document(familyId).collection("notes")
            val privateCol = db.collection("users").document(uid).collection("privateNotes")
            val switchingVisibility = note.id.isNotBlank() && previousVisibility != null && previousVisibility != targetScope
            val itemsPayload = note.checklistItems.take(50).map {
                mapOf("text" to it.text.trim().take(160), "checked" to it.checked)
            }

            if (switchingVisibility) {
                val oldCol = if (previousVisibility == VisibilityScope.PRIVATE) privateCol else sharedCol
                oldCol.document(note.id).delete().await()
            }

            if (targetScope == VisibilityScope.PRIVATE) {
                val docRef = if (note.id.isBlank() || switchingVisibility) privateCol.document() else privateCol.document(note.id)
                path = docRef.path
                if (note.id.isBlank() || switchingVisibility) {
                    docRef.set(
                        mapOf(
                            "title" to title,
                            "noteType" to note.noteType,
                            "body" to note.body.take(2000),
                            "checklistItems" to itemsPayload,
                            "pinned" to note.pinned,
                            "colorKey" to note.colorKey,
                            "authorUid" to uid,
                            "updatedByName" to note.updatedByName.trim().take(50).ifEmpty { "自分" },
                            "visibility" to VisibilityScope.PRIVATE.name,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.update(
                        mapOf(
                            "title" to title,
                            "noteType" to note.noteType,
                            "body" to note.body.take(2000),
                            "checklistItems" to itemsPayload,
                            "pinned" to note.pinned,
                            "colorKey" to note.colorKey,
                            "updatedByName" to note.updatedByName.trim().take(50).ifEmpty { "自分" },
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                val docRef = if (note.id.isBlank() || switchingVisibility) sharedCol.document() else sharedCol.document(note.id)
                path = docRef.path
                if (note.id.isBlank() || switchingVisibility) {
                    val memberUids = fetchMemberUids(familyId, uid)
                    docRef.set(
                        mapOf(
                            "title" to title,
                            "noteType" to note.noteType,
                            "body" to note.body.take(2000),
                            "checklistItems" to itemsPayload,
                            "pinned" to note.pinned,
                            "colorKey" to note.colorKey,
                            "authorUid" to uid,
                            "updatedByName" to note.updatedByName.trim().take(50).ifEmpty { "メンバー" },
                            "visibility" to VisibilityScope.FAMILY.name,
                            "memberUids" to memberUids,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    docRef.update(
                        mapOf(
                            "title" to title,
                            "noteType" to note.noteType,
                            "body" to note.body.take(2000),
                            "checklistItems" to itemsPayload,
                            "pinned" to note.pinned,
                            "colorKey" to note.colorKey,
                            "updatedByName" to note.updatedByName.trim().take(50).ifEmpty { "メンバー" },
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteNote(
        familyId: String,
        noteId: String,
        visibility: VisibilityScope
    ): Result<Unit> {
        var path = "families/$familyId/notes/$noteId"
        return try {
            val uid = requireUserId()
            val ref = if (visibility == VisibilityScope.PRIVATE) {
                db.collection("users").document(uid).collection("privateNotes").document(noteId)
            } else {
                db.collection("families").document(familyId).collection("notes").document(noteId)
            }
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    override suspend fun sendMessage(
        familyId: String,
        text: String,
        senderName: String,
        senderColor: MemberColor,
        messageType: MessageType
    ): Result<Unit> {
        val clean = text.trim().take(1000)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("メッセージを入力してください。"))
        var path = "families/$familyId/messages"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("families").document(familyId).collection("messages").document()
            path = docRef.path
            val memberUids = fetchMemberUids(familyId, uid)
            docRef.set(
                mapOf(
                    "text" to clean,
                    "senderUid" to uid,
                    "senderName" to senderName.trim().take(50).ifEmpty { "メンバー" },
                    "senderColorKey" to senderColor.name,
                    "messageType" to messageType.name,
                    "memberUids" to memberUids,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteMessage(familyId: String, messageId: String): Result<Unit> {
        val path = "families/$familyId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("families").document(familyId).collection("messages").document(messageId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
