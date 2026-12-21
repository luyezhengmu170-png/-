package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NoteAlt
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ChecklistItem
import com.example.data.MemberColor
import com.example.data.NoteType
import com.example.data.SharedNote
import com.example.data.VisibilityScope
import com.example.ui.components.GlassBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.MemberIris
import com.example.utils.TimeFormatters

private enum class NotesVisibilityFilter(val labelJa: String) {
    ALL("すべて"),
    FAMILY("家族共有"),
    PRIVATE("個人")
}

@Composable
fun NotesScreen(
    notes: List<SharedNote>,
    onSaveNote: (SharedNote, Boolean, VisibilityScope?) -> Unit,
    onDeleteNote: (String, VisibilityScope) -> Unit,
    contentPadding: PaddingValues
) {
    val tokens = LocalGlassTokens.current
    var selectedType by remember { mutableStateOf(NoteType.CHECKLIST) }
    var visibilityFilter by remember { mutableStateOf(NotesVisibilityFilter.ALL) }
    var editingNote by remember { mutableStateOf<SharedNote?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val visibleNotes = remember(notes, selectedType, visibilityFilter) {
        notes.filter { note ->
            val typeMatch = note.type == selectedType
            val visMatch = when (visibilityFilter) {
                NotesVisibilityFilter.ALL -> true
                NotesVisibilityFilter.FAMILY -> !note.isPersonal
                NotesVisibilityFilter.PRIVATE -> note.isPersonal
            }
            typeMatch && visMatch
        }.sortedWith(compareByDescending<SharedNote> { it.pinned }.thenByDescending { it.updatedAt?.seconds ?: 0L })
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(
                top = contentPadding.calculateTopPadding() + 12.dp,
                bottom = contentPadding.calculateBottomPadding() + 108.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "メモ・買い物",
                    style = MaterialTheme.typography.headlineMedium,
                    color = tokens.primaryText
                )
            }

            item {
                GlassCard(
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = PaddingValues(6.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf(
                            NoteType.CHECKLIST to "買い物・チェックリスト",
                            NoteType.NOTE to "メモ"
                        ).forEach { (type, label) ->
                            val active = selectedType == type
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (active) tokens.accentBlue else Color.Transparent)
                                    .clickable { selectedType = type }
                                    .testTag("notes_tab_${type.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) Color.White else tokens.secondaryText,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Visibility filter chips
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    NotesVisibilityFilter.entries.forEach { vf ->
                        val active = visibilityFilter == vf
                        val chipColor = if (vf == NotesVisibilityFilter.PRIVATE) MemberIris else tokens.accentBlue
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(if (active) chipColor else tokens.chipFill)
                                .border(1.dp, if (active) chipColor else tokens.borderTop, CircleShape)
                                .clickable { visibilityFilter = vf }
                                .testTag("notes_visibility_filter_${vf.name.lowercase()}")
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            if (vf == NotesVisibilityFilter.PRIVATE) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = if (active) Color.White else MemberIris,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            Text(
                                text = vf.labelJa,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (active) Color.White else tokens.primaryText,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (visibleNotes.isEmpty()) {
                item {
                    val emptySubtitle = when (visibilityFilter) {
                        NotesVisibilityFilter.PRIVATE -> "あなただけが見られる非公開アイテムを作成できます。"
                        NotesVisibilityFilter.FAMILY -> "家族みんなで編集できる共有アイテムを作成しましょう。"
                        NotesVisibilityFilter.ALL -> "右下の＋ボタンから共有または自分専用のアイテムを追加できます。"
                    }
                    GlassEmptyState(
                        icon = if (selectedType == NoteType.CHECKLIST) Icons.Outlined.Checklist else Icons.Outlined.NoteAlt,
                        title = if (selectedType == NoteType.CHECKLIST) "チェックリストがありません" else "メモがありません",
                        subtitle = emptySubtitle,
                        actionText = if (selectedType == NoteType.CHECKLIST) "リストを追加" else "メモを追加",
                        onAction = {
                            editingNote = null
                            showEditor = true
                        }
                    )
                }
            } else {
                items(visibleNotes, key = { "${it.visibility}_${it.id}" }) { note ->
                    if (note.type == NoteType.CHECKLIST) {
                        ChecklistNoteCard(
                            note = note,
                            onEdit = {
                                editingNote = note
                                showEditor = true
                            },
                            onTogglePin = { onSaveNote(note.copy(pinned = !note.pinned), true, note.scope) },
                            onToggleItem = { idx, checked ->
                                val updated = note.checklistItems.toMutableList()
                                if (idx in updated.indices) {
                                    updated[idx] = updated[idx].copy(checked = checked)
                                    onSaveNote(note.copy(checklistItems = updated), true, note.scope)
                                }
                            },
                            onClearChecked = {
                                val remaining = note.checklistItems.filterNot { it.checked }
                                onSaveNote(note.copy(checklistItems = remaining), false, note.scope)
                            }
                        )
                    } else {
                        TextNoteCard(
                            note = note,
                            onEdit = {
                                editingNote = note
                                showEditor = true
                            },
                            onTogglePin = { onSaveNote(note.copy(pinned = !note.pinned), true, note.scope) }
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingNote = null
                showEditor = true
            },
            shape = CircleShape,
            containerColor = tokens.accentBlue,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = contentPadding.calculateBottomPadding() + 92.dp)
                .testTag("notes_add_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "メモを追加")
        }
    }

    if (showEditor) {
        NoteEditorSheet(
            initial = editingNote,
            defaultType = selectedType,
            defaultVisibility = if (visibilityFilter == NotesVisibilityFilter.PRIVATE) VisibilityScope.PRIVATE else VisibilityScope.FAMILY,
            onDismiss = { showEditor = false },
            onSave = { n, prevVis ->
                onSaveNote(n, false, prevVis)
                showEditor = false
            },
            onDelete = { id, vis ->
                onDeleteNote(id, vis)
                showEditor = false
            }
        )
    }
}

@Composable
private fun ChecklistNoteCard(
    note: SharedNote,
    onEdit: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleItem: (Int, Boolean) -> Unit,
    onClearChecked: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val total = note.checklistItems.size
    val done = note.checklistItems.count { it.checked }

    GlassCard(
        onClick = onEdit,
        tintColor = if (note.pinned) note.color.softTint else null,
        modifier = Modifier.fillMaxWidth().testTag("checklist_card_${note.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(note.color.color))
                    Text(
                        text = note.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (note.isPersonal) {
                        GlassBadge("個人", MemberIris, icon = Icons.Outlined.Lock)
                    }
                }
                IconButton(onClick = onTogglePin) {
                    Icon(
                        imageVector = if (note.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                        contentDescription = "ピン留め切替",
                        tint = if (note.pinned) note.color.color else tokens.tertiaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (total > 0) {
                LinearProgressIndicator(
                    progress = { done.toFloat() / total.toFloat() },
                    color = note.color.color,
                    trackColor = note.color.color.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape)
                )
            }

            note.checklistItems.forEachIndexed { idx, item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onToggleItem(idx, !item.checked) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Checkbox(
                        checked = item.checked,
                        onCheckedChange = { onToggleItem(idx, it) }
                    )
                    Text(
                        text = item.text,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            textDecoration = if (item.checked) TextDecoration.LineThrough else TextDecoration.None
                        ),
                        color = if (item.checked) tokens.tertiaryText else tokens.primaryText,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (note.isPersonal) {
                        "あなた（非公開） ・ ${TimeFormatters.formatRelative(note.updatedAt)}"
                    } else {
                        "${note.updatedByName} ・ ${TimeFormatters.formatRelative(note.updatedAt)}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (note.isPersonal) MemberIris else tokens.tertiaryText
                )
                if (done > 0) {
                    TextButton(onClick = onClearChecked) {
                        Text("完了済みを整理", style = MaterialTheme.typography.labelMedium, color = note.color.color)
                    }
                }
            }
        }
    }
}

@Composable
private fun TextNoteCard(
    note: SharedNote,
    onEdit: () -> Unit,
    onTogglePin: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    GlassCard(
        onClick = onEdit,
        tintColor = if (note.pinned) note.color.softTint else null,
        modifier = Modifier.fillMaxWidth().testTag("note_card_${note.id}")
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(note.color.color))
                    Text(
                        text = note.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.primaryText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (note.isPersonal) {
                        GlassBadge("個人", MemberIris, icon = Icons.Outlined.Lock)
                    }
                    if (note.pinned) GlassBadge("ピン留め", note.color.color)
                }
                IconButton(onClick = onTogglePin) {
                    Icon(
                        imageVector = if (note.pinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                        contentDescription = "ピン留め切替",
                        tint = if (note.pinned) note.color.color else tokens.tertiaryText,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            if (note.body.isNotBlank()) {
                Text(
                    text = note.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = tokens.secondaryText,
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = if (note.isPersonal) {
                    "あなた（非公開） ・ ${TimeFormatters.formatRelative(note.updatedAt)}"
                } else {
                    "${note.updatedByName} ・ ${TimeFormatters.formatRelative(note.updatedAt)}"
                },
                style = MaterialTheme.typography.labelSmall,
                color = if (note.isPersonal) MemberIris else tokens.tertiaryText
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NoteEditorSheet(
    initial: SharedNote?,
    defaultType: NoteType,
    defaultVisibility: VisibilityScope,
    onDismiss: () -> Unit,
    onSave: (SharedNote, VisibilityScope?) -> Unit,
    onDelete: (String, VisibilityScope) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tokens = LocalGlassTokens.current

    val noteType = initial?.type ?: defaultType
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var body by remember { mutableStateOf(initial?.body ?: "") }
    var pinned by remember { mutableStateOf(initial?.pinned ?: false) }
    var visibility by remember { mutableStateOf(initial?.scope ?: defaultVisibility) }
    var color by remember { mutableStateOf(initial?.color ?: MemberColor.CORAL) }
    var newItemText by remember { mutableStateOf("") }
    val checklist = remember {
        mutableStateListOf<ChecklistItem>().apply {
            addAll(initial?.checklistItems ?: emptyList())
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        initial != null -> "編集"
                        noteType == NoteType.CHECKLIST -> "チェックリストを追加"
                        else -> "メモを追加"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.primaryText
                )
                if (initial != null && initial.id.isNotBlank()) {
                    IconButton(onClick = { onDelete(initial.id, initial.scope) }) {
                        Icon(Icons.Outlined.Delete, "削除", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            // Visibility scope selector
            Text("公開範囲", style = MaterialTheme.typography.labelMedium, color = tokens.secondaryText)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VisibilityScope.entries.forEach { scope ->
                    val active = visibility == scope
                    val activeColor = if (scope == VisibilityScope.PRIVATE) MemberIris else tokens.accentBlue
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (active) activeColor else tokens.chipFill)
                            .border(1.dp, if (active) activeColor else tokens.borderTop, RoundedCornerShape(14.dp))
                            .clickable { visibility = scope }
                            .testTag("note_visibility_${scope.name.lowercase()}")
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
                    ) {
                        Icon(
                            imageVector = if (scope == VisibilityScope.PRIVATE) Icons.Outlined.Lock else Icons.Outlined.Groups,
                            contentDescription = null,
                            tint = if (active) Color.White else tokens.secondaryText,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (scope == VisibilityScope.PRIVATE) "自分のみ" else "家族に共有",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (active) Color.White else tokens.primaryText,
                            maxLines = 1
                        )
                    }
                }
            }
            if (visibility == VisibilityScope.PRIVATE) {
                Text(
                    text = "自分のみに設定すると、他の家族メンバーからは閲覧・編集できません。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MemberIris
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(100) },
                label = { Text("タイトル") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth().testTag("note_title_input")
            )

            if (noteType == NoteType.CHECKLIST) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newItemText,
                        onValueChange = { newItemText = it.take(120) },
                        label = { Text("項目を追加（例：牛乳）") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).testTag("checklist_new_item_input")
                    )
                    IconButton(
                        onClick = {
                            if (newItemText.isNotBlank() && checklist.size < 50) {
                                checklist.add(ChecklistItem(newItemText.trim(), false))
                                newItemText = ""
                            }
                        },
                        modifier = Modifier.testTag("checklist_add_item_button")
                    ) {
                        Icon(Icons.Rounded.Add, "項目追加", tint = tokens.accentBlue)
                    }
                }
                checklist.forEachIndexed { idx, item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = item.checked,
                            onCheckedChange = { checklist[idx] = item.copy(checked = it) }
                        )
                        Text(item.text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                        IconButton(onClick = { checklist.removeAt(idx) }) {
                            Icon(Icons.Rounded.Close, "項目削除", tint = tokens.tertiaryText, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it.take(2000) },
                    label = { Text("メモ本文") },
                    minLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("note_body_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("上部にピン留め", style = MaterialTheme.typography.bodyMedium, color = tokens.primaryText)
                Switch(checked = pinned, onCheckedChange = { pinned = it })
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MemberColor.entries.forEach { c ->
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(c.color)
                            .then(if (color == c) Modifier.border(3.dp, Color.White, CircleShape) else Modifier)
                            .clickable { color = c }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("キャンセル")
                }
                GlassPrimaryButton(
                    text = "保存",
                    enabled = title.isNotBlank(),
                    onClick = {
                        onSave(
                            SharedNote(
                                id = initial?.id ?: "",
                                title = title.trim(),
                                noteType = noteType.name,
                                body = if (noteType == NoteType.NOTE) body else "",
                                checklistItems = if (noteType == NoteType.CHECKLIST) checklist.toList() else emptyList(),
                                pinned = pinned,
                                colorKey = color.name,
                                authorUid = initial?.authorUid ?: "",
                                updatedByName = initial?.updatedByName ?: "",
                                visibility = visibility.name,
                                memberUids = initial?.memberUids ?: emptyList(),
                                createdAt = initial?.createdAt
                            ),
                            initial?.scope
                        )
                    },
                    modifier = Modifier.weight(1.5f).testTag("note_save_button")
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
