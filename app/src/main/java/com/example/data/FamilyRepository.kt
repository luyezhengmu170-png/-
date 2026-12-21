package com.example.data

import kotlinx.coroutines.flow.Flow

/**
 * Shared contract used by both production FirestoreFamilyRepository (Google Sign-In)
 * and DeveloperLocalFamilyRepository (unauthenticated developer preview with simulated map).
 */
interface FamilyRepository {
    val isDeveloperMode: Boolean
    val currentUserId: String

    fun observeUserProfile(): Flow<UserProfile?>
    fun observeFamilyGroup(familyId: String): Flow<FamilyGroup?>
    fun observeMembers(familyId: String): Flow<List<FamilyMember>>
    fun observeEvents(familyId: String): Flow<List<CalendarEvent>>
    fun observeNotes(familyId: String): Flow<List<SharedNote>>
    fun observeMessages(familyId: String): Flow<List<ChatMessage>>

    suspend fun upsertUserProfile(displayName: String, colorKey: MemberColor): Result<Unit>
    suspend fun createFamily(familyName: String, displayName: String, colorKey: MemberColor): Result<FamilyGroup>
    suspend fun joinFamilyByCode(inviteCode: String, displayName: String, colorKey: MemberColor): Result<FamilyGroup>
    suspend fun updateFamilyName(familyId: String, newName: String): Result<Unit>
    suspend fun updateMyProfile(familyId: String, displayName: String, colorKey: MemberColor): Result<Unit>

    suspend fun updateMyLocation(
        familyId: String,
        latitude: Double,
        longitude: Double,
        placeLabel: String,
        accuracyMeters: Double = 15.0,
        sharingEnabled: Boolean = true
    ): Result<Unit>

    suspend fun setLocationSharingEnabled(familyId: String, enabled: Boolean): Result<Unit>

    suspend fun saveEvent(
        familyId: String,
        event: CalendarEvent,
        previousVisibility: VisibilityScope? = null
    ): Result<Unit>

    suspend fun deleteEvent(
        familyId: String,
        eventId: String,
        visibility: VisibilityScope = VisibilityScope.FAMILY
    ): Result<Unit>

    suspend fun saveNote(
        familyId: String,
        note: SharedNote,
        previousVisibility: VisibilityScope? = null
    ): Result<Unit>

    suspend fun deleteNote(
        familyId: String,
        noteId: String,
        visibility: VisibilityScope = VisibilityScope.FAMILY
    ): Result<Unit>

    suspend fun sendMessage(
        familyId: String,
        text: String,
        senderName: String,
        senderColor: MemberColor,
        messageType: MessageType
    ): Result<Unit>

    suspend fun deleteMessage(familyId: String, messageId: String): Result<Unit>
}
