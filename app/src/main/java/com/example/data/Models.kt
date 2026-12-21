package com.example.data

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.MemberAmber
import com.example.ui.theme.MemberCoral
import com.example.ui.theme.MemberIris
import com.example.ui.theme.MemberMint
import com.example.ui.theme.MemberRose
import com.example.ui.theme.MemberSky
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MemberColor(val labelJa: String, val color: Color, val softTint: Color) {
    SKY("スカイ", MemberSky, Color(0x280A84FF)),
    CORAL("コーラル", MemberCoral, Color(0x28FF6B5B)),
    MINT("ミント", MemberMint, Color(0x2820B88A)),
    AMBER("アンバー", MemberAmber, Color(0x28F59E0B)),
    IRIS("アイリス", MemberIris, Color(0x287C69EF)),
    ROSE("ローズ", MemberRose, Color(0x28EC4899));

    companion object {
        fun fromKey(raw: String?): MemberColor =
            entries.firstOrNull { it.name == raw } ?: SKY
    }
}

enum class NoteType {
    NOTE,
    CHECKLIST;

    companion object {
        fun fromKey(raw: String?): NoteType =
            entries.firstOrNull { it.name == raw } ?: NOTE
    }
}

enum class MessageType {
    TEXT,
    STAMP;

    companion object {
        fun fromKey(raw: String?): MessageType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

enum class SessionMode {
    LOGGED_OUT,
    GOOGLE_AUTH,
    DEVELOPER_MODE
}

enum class VisibilityScope(val labelJa: String) {
    FAMILY("家族に共有"),
    PRIVATE("自分のみ（非公開）");

    companion object {
        fun fromKey(raw: String?): VisibilityScope =
            entries.firstOrNull { it.name == raw } ?: FAMILY
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val colorKey: String = MemberColor.SKY.name,
    val familyId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FamilyGroup(
    @DocumentId val id: String = "",
    val name: String = "",
    val inviteCode: String = "",
    val creatorUid: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FamilyMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val colorKey: String = MemberColor.SKY.name,
    val sharingEnabled: Boolean = true,
    val latitude: Double = 35.6812,
    val longitude: Double = 139.7671,
    val placeLabel: String = "未設定",
    val accuracyMeters: Double = 20.0,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val color: MemberColor get() = MemberColor.fromKey(colorKey)
}

@Keep
@IgnoreExtraProperties
data class CalendarEvent(
    @DocumentId val id: String = "",
    val title: String = "",
    val dateKey: String = "",
    val startTime: String = "",
    val endTime: String = "",
    val allDay: Boolean = false,
    val location: String = "",
    val notes: String = "",
    val ownerMemberUid: String = "",
    val colorKey: String = MemberColor.SKY.name,
    val creatorUid: String = "",
    val visibility: String = VisibilityScope.FAMILY.name,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val color: MemberColor get() = MemberColor.fromKey(colorKey)
    val scope: VisibilityScope get() = VisibilityScope.fromKey(visibility)
    val isPersonal: Boolean get() = scope == VisibilityScope.PRIVATE
}

@Keep
@IgnoreExtraProperties
data class ChecklistItem(
    val text: String = "",
    val checked: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class SharedNote(
    @DocumentId val id: String = "",
    val title: String = "",
    val noteType: String = NoteType.NOTE.name,
    val body: String = "",
    val checklistItems: List<ChecklistItem> = emptyList(),
    val pinned: Boolean = false,
    val colorKey: String = MemberColor.SKY.name,
    val authorUid: String = "",
    val updatedByName: String = "",
    val visibility: String = VisibilityScope.FAMILY.name,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val type: NoteType get() = NoteType.fromKey(noteType)
    val color: MemberColor get() = MemberColor.fromKey(colorKey)
    val scope: VisibilityScope get() = VisibilityScope.fromKey(visibility)
    val isPersonal: Boolean get() = scope == VisibilityScope.PRIVATE
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val text: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val senderColorKey: String = MemberColor.SKY.name,
    val messageType: String = MessageType.TEXT.name,
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val color: MemberColor get() = MemberColor.fromKey(senderColorKey)
    val type: MessageType get() = MessageType.fromKey(messageType)
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
