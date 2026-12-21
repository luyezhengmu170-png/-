package com.example.data

import com.google.firebase.Timestamp
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Clean local in-memory repository for Developer Mode.
 * Starts completely empty (no pre-populated fake members, events, notes, or messages)
 * while maintaining strict separation between family-shared and owner-only personal items.
 */
class DeveloperLocalFamilyRepository : FamilyRepository {
    override val isDeveloperMode: Boolean = true
    override val currentUserId: String = "dev_user_me"

    private val familyId = "dev_family_sora"
    private val memberUids = listOf(currentUserId)
    private val nowTs = Timestamp.now()

    private val profileFlow = MutableStateFlow<UserProfile?>(
        UserProfile(
            id = currentUserId,
            userId = currentUserId,
            displayName = "あなた",
            colorKey = MemberColor.SKY.name,
            familyId = familyId,
            createdAt = nowTs,
            updatedAt = nowTs
        )
    )

    private val familyFlow = MutableStateFlow<FamilyGroup?>(
        FamilyGroup(
            id = familyId,
            name = "マイファミリー",
            inviteCode = "SORA26",
            creatorUid = currentUserId,
            memberUids = memberUids,
            createdAt = nowTs,
            updatedAt = nowTs
        )
    )

    private val membersFlow = MutableStateFlow(
        listOf(
            FamilyMember(
                id = currentUserId,
                userId = currentUserId,
                displayName = "あなた",
                colorKey = MemberColor.SKY.name,
                sharingEnabled = false,
                latitude = 35.6812,
                longitude = 139.7671,
                placeLabel = "未設定",
                accuracyMeters = 0.0,
                memberUids = memberUids,
                createdAt = nowTs,
                updatedAt = nowTs
            )
        )
    )

    private val familyEventsFlow = MutableStateFlow<List<CalendarEvent>>(emptyList())
    private val privateEventsFlow = MutableStateFlow<List<CalendarEvent>>(emptyList())

    private val familyNotesFlow = MutableStateFlow<List<SharedNote>>(emptyList())
    private val privateNotesFlow = MutableStateFlow<List<SharedNote>>(emptyList())

    private val messagesFlow = MutableStateFlow<List<ChatMessage>>(emptyList())

    override fun observeUserProfile(): Flow<UserProfile?> = profileFlow

    override fun observeFamilyGroup(familyId: String): Flow<FamilyGroup?> =
        familyFlow.map { if (it?.id == familyId) it else familyFlow.value }

    override fun observeMembers(familyId: String): Flow<List<FamilyMember>> = membersFlow

    override fun observeEvents(familyId: String): Flow<List<CalendarEvent>> =
        combine(familyEventsFlow, privateEventsFlow) { shared, priv ->
            (shared + priv.filter { it.creatorUid == currentUserId })
                .sortedWith(compareBy<CalendarEvent> { it.dateKey }.thenBy { if (it.allDay) "" else it.startTime })
        }

    override fun observeNotes(familyId: String): Flow<List<SharedNote>> =
        combine(familyNotesFlow, privateNotesFlow) { shared, priv ->
            (shared + priv.filter { it.authorUid == currentUserId })
                .sortedWith(compareByDescending<SharedNote> { it.pinned }.thenByDescending { it.updatedAt?.seconds ?: 0L })
        }

    override fun observeMessages(familyId: String): Flow<List<ChatMessage>> = messagesFlow

    override suspend fun upsertUserProfile(displayName: String, colorKey: MemberColor): Result<Unit> {
        profileFlow.update { current ->
            current?.copy(displayName = displayName.trim(), colorKey = colorKey.name, updatedAt = Timestamp.now())
        }
        return Result.success(Unit)
    }

    override suspend fun createFamily(
        familyName: String,
        displayName: String,
        colorKey: MemberColor
    ): Result<FamilyGroup> {
        val code = (1..6).map { "ABCDEFGHJKLMNPQRSTUVWXYZ23456789".random() }.joinToString("")
        val group = FamilyGroup(
            id = familyId,
            name = familyName.trim(),
            inviteCode = code,
            creatorUid = currentUserId,
            memberUids = memberUids,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
        familyFlow.value = group
        updateMyProfile(familyId, displayName, colorKey)
        return Result.success(group)
    }

    override suspend fun joinFamilyByCode(
        inviteCode: String,
        displayName: String,
        colorKey: MemberColor
    ): Result<FamilyGroup> {
        val group = familyFlow.value ?: return Result.failure(IllegalStateException("グループが見つかりません"))
        updateMyProfile(group.id, displayName, colorKey)
        return Result.success(group)
    }

    override suspend fun updateFamilyName(familyId: String, newName: String): Result<Unit> {
        val trimmed = newName.trim().take(60)
        if (trimmed.isEmpty()) return Result.failure(IllegalArgumentException("グループ名を入力してください"))
        familyFlow.update { it?.copy(name = trimmed, updatedAt = Timestamp.now()) }
        return Result.success(Unit)
    }

    override suspend fun updateMyProfile(
        familyId: String,
        displayName: String,
        colorKey: MemberColor
    ): Result<Unit> {
        val cleanName = displayName.trim().take(50)
        if (cleanName.isEmpty()) return Result.failure(IllegalArgumentException("表示名を入力してください"))
        profileFlow.update { it?.copy(displayName = cleanName, colorKey = colorKey.name, updatedAt = Timestamp.now()) }
        membersFlow.update { list ->
            list.map {
                if (it.userId == currentUserId) {
                    it.copy(displayName = cleanName, colorKey = colorKey.name, updatedAt = Timestamp.now())
                } else it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun updateMyLocation(
        familyId: String,
        latitude: Double,
        longitude: Double,
        placeLabel: String,
        accuracyMeters: Double,
        sharingEnabled: Boolean
    ): Result<Unit> {
        membersFlow.update { list ->
            list.map {
                if (it.userId == currentUserId) {
                    it.copy(
                        latitude = latitude.coerceIn(-90.0, 90.0),
                        longitude = longitude.coerceIn(-180.0, 180.0),
                        placeLabel = placeLabel.take(80),
                        accuracyMeters = accuracyMeters.coerceIn(0.0, 50000.0),
                        sharingEnabled = sharingEnabled,
                        updatedAt = Timestamp.now()
                    )
                } else it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun setLocationSharingEnabled(familyId: String, enabled: Boolean): Result<Unit> {
        membersFlow.update { list ->
            list.map {
                if (it.userId == currentUserId) {
                    it.copy(sharingEnabled = enabled, updatedAt = Timestamp.now())
                } else it
            }
        }
        return Result.success(Unit)
    }

    fun simulateFamilyMovement(memberUid: String, latitude: Double, longitude: Double, placeLabel: String) {
        membersFlow.update { list ->
            list.map {
                if (it.userId == memberUid) {
                    it.copy(
                        latitude = latitude,
                        longitude = longitude,
                        placeLabel = placeLabel,
                        sharingEnabled = true,
                        updatedAt = Timestamp.now()
                    )
                } else it
            }
        }
    }

    override suspend fun saveEvent(
        familyId: String,
        event: CalendarEvent,
        previousVisibility: VisibilityScope?
    ): Result<Unit> {
        val now = Timestamp.now()
        val id = event.id.ifBlank { "evt_${UUID.randomUUID().toString().take(8)}" }
        val normalized = event.copy(
            id = id,
            ownerMemberUid = event.ownerMemberUid.ifBlank { currentUserId },
            creatorUid = event.creatorUid.ifBlank { currentUserId },
            memberUids = if (event.isPersonal) emptyList() else memberUids,
            createdAt = event.createdAt ?: now,
            updatedAt = now
        )

        if (previousVisibility != null && previousVisibility != normalized.scope) {
            familyEventsFlow.update { it.filterNot { item -> item.id == id } }
            privateEventsFlow.update { it.filterNot { item -> item.id == id } }
        }

        val targetFlow = if (normalized.isPersonal) privateEventsFlow else familyEventsFlow
        targetFlow.update { list ->
            if (list.any { it.id == id }) list.map { if (it.id == id) normalized else it }
            else list + normalized
        }
        return Result.success(Unit)
    }

    override suspend fun deleteEvent(
        familyId: String,
        eventId: String,
        visibility: VisibilityScope
    ): Result<Unit> {
        familyEventsFlow.update { list -> list.filterNot { it.id == eventId } }
        privateEventsFlow.update { list -> list.filterNot { it.id == eventId } }
        return Result.success(Unit)
    }

    override suspend fun saveNote(
        familyId: String,
        note: SharedNote,
        previousVisibility: VisibilityScope?
    ): Result<Unit> {
        val now = Timestamp.now()
        val id = note.id.ifBlank { "note_${UUID.randomUUID().toString().take(8)}" }
        val normalized = note.copy(
            id = id,
            authorUid = note.authorUid.ifBlank { currentUserId },
            updatedByName = note.updatedByName.ifBlank { "あなた" },
            memberUids = if (note.isPersonal) emptyList() else memberUids,
            createdAt = note.createdAt ?: now,
            updatedAt = now
        )

        if (previousVisibility != null && previousVisibility != normalized.scope) {
            familyNotesFlow.update { it.filterNot { item -> item.id == id } }
            privateNotesFlow.update { it.filterNot { item -> item.id == id } }
        }

        val targetFlow = if (normalized.isPersonal) privateNotesFlow else familyNotesFlow
        targetFlow.update { list ->
            if (list.any { it.id == id }) list.map { if (it.id == id) normalized else it }
            else list + normalized
        }
        return Result.success(Unit)
    }

    override suspend fun deleteNote(
        familyId: String,
        noteId: String,
        visibility: VisibilityScope
    ): Result<Unit> {
        familyNotesFlow.update { list -> list.filterNot { it.id == noteId } }
        privateNotesFlow.update { list -> list.filterNot { it.id == noteId } }
        return Result.success(Unit)
    }

    override suspend fun sendMessage(
        familyId: String,
        text: String,
        senderName: String,
        senderColor: MemberColor,
        messageType: MessageType
    ): Result<Unit> {
        val clean = text.trim()
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("メッセージを入力してください"))
        messagesFlow.update { list ->
            list + ChatMessage(
                id = "msg_${UUID.randomUUID().toString().take(8)}",
                text = clean.take(1000),
                senderUid = currentUserId,
                senderName = senderName.ifBlank { "あなた" }.take(50),
                senderColorKey = senderColor.name,
                messageType = messageType.name,
                memberUids = memberUids,
                createdAt = Timestamp.now()
            )
        }
        return Result.success(Unit)
    }

    override suspend fun deleteMessage(familyId: String, messageId: String): Result<Unit> {
        messagesFlow.update { list -> list.filterNot { it.id == messageId && it.senderUid == currentUserId } }
        return Result.success(Unit)
    }
}
