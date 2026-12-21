package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CalendarEvent
import com.example.data.ChatMessage
import com.example.data.DeveloperLocalFamilyRepository
import com.example.data.FamilyGroup
import com.example.data.FamilyMember
import com.example.data.FamilyRepository
import com.example.data.MemberColor
import com.example.data.MessageType
import com.example.data.SharedNote
import com.example.data.UiState
import com.example.data.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FamilyHubViewModel(
    val repository: FamilyRepository,
    val familyId: String
) : ViewModel() {

    val isDeveloperMode: Boolean = repository.isDeveloperMode
    val currentUserId: String = repository.currentUserId

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    val familyGroup: StateFlow<UiState<FamilyGroup?>> =
        repository.observeFamilyGroup(familyId).toUiStateFlow("家族グループの取得に失敗しました。")

    val userProfile: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile().toUiStateFlow("プロフィールの取得に失敗しました。")

    val members: StateFlow<UiState<List<FamilyMember>>> =
        repository.observeMembers(familyId).toUiStateFlow("メンバー情報の取得に失敗しました。")

    val events: StateFlow<UiState<List<CalendarEvent>>> =
        repository.observeEvents(familyId).toUiStateFlow("予定の取得に失敗しました。")

    val notes: StateFlow<UiState<List<SharedNote>>> =
        repository.observeNotes(familyId).toUiStateFlow("メモの取得に失敗しました。")

    val messages: StateFlow<UiState<List<ChatMessage>>> =
        repository.observeMessages(familyId).toUiStateFlow("メッセージの取得に失敗しました。")

    private fun <T> Flow<T>.toUiStateFlow(fallbackError: String): StateFlow<UiState<T>> {
        return map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.message ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )
    }

    fun consumeToast() {
        _toastMessage.value = null
    }

    fun showToast(message: String) {
        _toastMessage.value = message
    }

    fun currentMember(): FamilyMember? {
        val list = (members.value as? UiState.Success)?.data ?: return null
        return list.firstOrNull { it.userId == currentUserId }
    }

    fun saveEvent(
        event: CalendarEvent,
        previousVisibility: com.example.data.VisibilityScope? = null,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveEvent(familyId, event, previousVisibility)
            _isBusy.value = false
            result.onSuccess {
                _toastMessage.value = when {
                    event.id.isBlank() && event.isPersonal -> "個人の予定を追加しました（非公開）"
                    event.id.isBlank() -> "家族の予定を追加しました"
                    else -> "予定を更新しました"
                }
                onSuccess()
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "予定の保存に失敗しました"
            }
        }
    }

    fun deleteEvent(
        eventId: String,
        visibility: com.example.data.VisibilityScope = com.example.data.VisibilityScope.FAMILY,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.deleteEvent(familyId, eventId, visibility)
            result.onSuccess {
                _toastMessage.value = "予定を削除しました"
                onSuccess()
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "予定の削除に失敗しました"
            }
        }
    }

    fun saveNote(
        note: SharedNote,
        silent: Boolean = false,
        previousVisibility: com.example.data.VisibilityScope? = null,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val me = currentMember()
            val noteToSave = note.copy(updatedByName = me?.displayName ?: note.updatedByName.ifBlank { "メンバー" })
            val result = repository.saveNote(familyId, noteToSave, previousVisibility)
            result.onSuccess {
                if (!silent) {
                    _toastMessage.value = when {
                        note.id.isBlank() && note.isPersonal -> "個人メモを追加しました（非公開）"
                        note.id.isBlank() -> "共有メモを追加しました"
                        else -> "メモを更新しました"
                    }
                }
                onSuccess()
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "メモの保存に失敗しました"
            }
        }
    }

    fun deleteNote(
        noteId: String,
        visibility: com.example.data.VisibilityScope = com.example.data.VisibilityScope.FAMILY
    ) {
        viewModelScope.launch {
            val result = repository.deleteNote(familyId, noteId, visibility)
            result.onSuccess {
                _toastMessage.value = "メモを削除しました"
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "メモの削除に失敗しました"
            }
        }
    }

    fun sendMessage(text: String, type: MessageType = MessageType.TEXT, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            val me = currentMember()
            val profile = (userProfile.value as? UiState.Success)?.data
            val name = me?.displayName ?: profile?.displayName ?: "メンバー"
            val color = me?.color ?: MemberColor.fromKey(profile?.colorKey)
            val result = repository.sendMessage(familyId, text, name, color, type)
            result.onSuccess {
                onSuccess()
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "送信できませんでした"
            }
        }
    }

    fun deleteMessage(messageId: String) {
        viewModelScope.launch {
            repository.deleteMessage(familyId, messageId).onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "削除できませんでした"
            }
        }
    }

    fun updateMyLocation(lat: Double, lon: Double, placeLabel: String, accuracy: Double = 15.0) {
        viewModelScope.launch {
            repository.updateMyLocation(
                familyId = familyId,
                latitude = lat,
                longitude = lon,
                placeLabel = placeLabel,
                accuracyMeters = accuracy,
                sharingEnabled = true
            ).onSuccess {
                _toastMessage.value = "現在地を「$placeLabel」に更新しました"
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "位置情報の更新に失敗しました"
            }
        }
    }

    fun setSharingEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setLocationSharingEnabled(familyId, enabled).onSuccess {
                _toastMessage.value = if (enabled) "位置情報の自動共有をオンにしました" else "位置情報の共有を一時停止しました"
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "設定変更に失敗しました"
            }
        }
    }

    fun updateFamilyName(newName: String) {
        viewModelScope.launch {
            repository.updateFamilyName(familyId, newName).onSuccess {
                _toastMessage.value = "グループ名を更新しました"
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "更新できませんでした"
            }
        }
    }

    fun updateMyProfile(displayName: String, color: MemberColor) {
        viewModelScope.launch {
            repository.updateMyProfile(familyId, displayName, color).onSuccess {
                _toastMessage.value = "プロフィールを更新しました"
            }.onFailure { err ->
                _toastMessage.value = err.localizedMessage ?: "更新できませんでした"
            }
        }
    }

    private val simStops = listOf(
        Triple(35.6812, 139.7671, "丸の内オフィス"),
        Triple(35.6762, 139.7490, "自宅"),
        Triple(35.6895, 139.7600, "市立小学校"),
        Triple(35.6695, 139.7630, "ピアノ教室"),
        Triple(35.6725, 139.7720, "スーパー前"),
        Triple(35.6850, 139.7520, "中央公園")
    )
    private var simTick = 0

    fun triggerSimulatedMovement() {
        val devRepo = repository as? DeveloperLocalFamilyRepository ?: return
        simTick++
        val list = (members.value as? UiState.Success)?.data ?: return
        list.forEachIndexed { idx, member ->
            val stop = simStops[(simTick + idx) % simStops.size]
            val jitterLat = (idx - 1.5) * 0.0008
            val jitterLon = (idx % 2 - 0.5) * 0.0010
            devRepo.simulateFamilyMovement(
                memberUid = member.userId,
                latitude = stop.first + jitterLat,
                longitude = stop.second + jitterLon,
                placeLabel = stop.third
            )
        }
        _toastMessage.value = "シミュレーション位置を更新しました"
    }
}
