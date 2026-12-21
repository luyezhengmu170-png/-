package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CalendarEvent
import com.example.data.FamilyMember
import com.example.data.MemberColor
import com.example.data.VisibilityScope
import com.example.ui.components.GlassBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.MemberIris
import com.example.utils.TimeFormatters
import java.util.Calendar

private enum class CalendarVisibilityFilter(val labelJa: String) {
    ALL("すべて"),
    FAMILY("家族共有"),
    PRIVATE("個人")
}

@Composable
fun CalendarScreen(
    currentUserId: String,
    members: List<FamilyMember>,
    events: List<CalendarEvent>,
    onSaveEvent: (CalendarEvent, VisibilityScope?) -> Unit,
    onDeleteEvent: (String, VisibilityScope) -> Unit,
    contentPadding: PaddingValues
) {
    val tokens = LocalGlassTokens.current
    val todayCal = remember { Calendar.getInstance() }
    val todayKey = remember { TimeFormatters.todayKey() }

    var displayYear by remember { mutableIntStateOf(todayCal.get(Calendar.YEAR)) }
    var displayMonth by remember { mutableIntStateOf(todayCal.get(Calendar.MONTH)) }
    var selectedDateKey by remember { mutableStateOf(todayKey) }
    var visibilityFilter by remember { mutableStateOf(CalendarVisibilityFilter.ALL) }
    var filterMemberUid by remember { mutableStateOf<String?>(null) }
    var editingEvent by remember { mutableStateOf<CalendarEvent?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val filteredEvents = remember(events, filterMemberUid, visibilityFilter) {
        events.filter { ev ->
            val visMatch = when (visibilityFilter) {
                CalendarVisibilityFilter.ALL -> true
                CalendarVisibilityFilter.FAMILY -> !ev.isPersonal
                CalendarVisibilityFilter.PRIVATE -> ev.isPersonal
            }
            val memberMatch = when {
                visibilityFilter == CalendarVisibilityFilter.PRIVATE -> true
                filterMemberUid == null -> true
                else -> ev.ownerMemberUid == filterMemberUid
            }
            visMatch && memberMatch
        }
    }
    val eventsByDate = remember(filteredEvents) { filteredEvents.groupBy { it.dateKey } }
    val selectedDayEvents = eventsByDate[selectedDateKey].orEmpty()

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "カレンダー",
                        style = MaterialTheme.typography.headlineMedium,
                        color = tokens.primaryText
                    )
                    GlassCard(
                        onClick = {
                            displayYear = todayCal.get(Calendar.YEAR)
                            displayMonth = todayCal.get(Calendar.MONTH)
                            selectedDateKey = todayKey
                        },
                        shape = CircleShape,
                        shadowElevation = 2.dp,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("calendar_today_button")
                    ) {
                        Text("今日", style = MaterialTheme.typography.labelMedium, color = tokens.accentBlue)
                    }
                }
            }

            // Visibility Filter Segmented Bar
            item {
                GlassCard(
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = PaddingValues(5.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        CalendarVisibilityFilter.entries.forEach { vf ->
                            val active = visibilityFilter == vf
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(
                                        when {
                                            active && vf == CalendarVisibilityFilter.PRIVATE -> MemberIris
                                            active -> tokens.accentBlue
                                            else -> Color.Transparent
                                        }
                                    )
                                    .clickable { visibilityFilter = vf }
                                    .testTag("calendar_visibility_filter_${vf.name.lowercase()}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = vf.labelJa,
                                    color = if (active) Color.White else tokens.secondaryText,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Member Filter Chips (hidden when viewing personal only)
            if (visibilityFilter != CalendarVisibilityFilter.PRIVATE && members.size > 1) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterGlassChip(
                            label = "全員",
                            color = tokens.accentBlue,
                            selected = filterMemberUid == null,
                            onClick = { filterMemberUid = null }
                        )
                        members.forEach { m ->
                            FilterGlassChip(
                                label = m.displayName,
                                color = m.color.color,
                                selected = filterMemberUid == m.userId,
                                onClick = {
                                    filterMemberUid = if (filterMemberUid == m.userId) null else m.userId
                                }
                            )
                        }
                    }
                }
            }

            // Month Grid Card
            item {
                GlassCard(contentPadding = PaddingValues(14.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    if (displayMonth == 0) {
                                        displayMonth = 11
                                        displayYear--
                                    } else displayMonth--
                                },
                                modifier = Modifier.testTag("calendar_prev_month")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "前の月", tint = tokens.primaryText)
                            }
                            Text(
                                text = TimeFormatters.formatMonthHeader(displayYear, displayMonth),
                                style = MaterialTheme.typography.titleMedium,
                                color = tokens.primaryText
                            )
                            IconButton(
                                onClick = {
                                    if (displayMonth == 11) {
                                        displayMonth = 0
                                        displayYear++
                                    } else displayMonth++
                                },
                                modifier = Modifier.testTag("calendar_next_month")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "次の月", tint = tokens.primaryText)
                            }
                        }

                        // Weekday row
                        Row(modifier = Modifier.fillMaxWidth()) {
                            listOf("日", "月", "火", "水", "木", "金", "土").forEachIndexed { idx, wd ->
                                Text(
                                    text = wd,
                                    textAlign = TextAlign.Center,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when (idx) {
                                        0 -> Color(0xFFE55353)
                                        6 -> tokens.accentBlue
                                        else -> tokens.tertiaryText
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        val cal = Calendar.getInstance().apply {
                            set(displayYear, displayMonth, 1)
                        }
                        val firstDayOffset = cal.get(Calendar.DAY_OF_WEEK) - 1
                        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                        val rows = (firstDayOffset + daysInMonth + 6) / 7

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (r in 0 until rows) {
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    for (c in 0 until 7) {
                                        val dayNum = r * 7 + c - firstDayOffset + 1
                                        if (dayNum in 1..daysInMonth) {
                                            val key = TimeFormatters.dateKeyOf(displayYear, displayMonth, dayNum)
                                            val dayEvents = eventsByDate[key].orEmpty()
                                            val isSelected = key == selectedDateKey
                                            val isToday = key == todayKey
                                            Column(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .background(
                                                        when {
                                                            isSelected -> tokens.accentBlue
                                                            isToday -> tokens.cardTintBlue
                                                            else -> Color.Transparent
                                                        }
                                                    )
                                                    .clickable { selectedDateKey = key }
                                                    .padding(vertical = 6.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(
                                                    text = dayNum.toString(),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = when {
                                                        isSelected -> Color.White
                                                        isToday -> tokens.accentBlue
                                                        c == 0 -> Color(0xFFE55353)
                                                        c == 6 -> tokens.accentBlue
                                                        else -> tokens.primaryText
                                                    }
                                                )
                                                Spacer(Modifier.height(3.dp))
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                    modifier = Modifier.height(6.dp)
                                                ) {
                                                    dayEvents.take(3).forEach { ev ->
                                                        Box(
                                                            modifier = Modifier
                                                                .size(5.dp)
                                                                .clip(CircleShape)
                                                                .background(if (isSelected) Color.White else ev.color.color)
                                                        )
                                                    }
                                                }
                                            }
                                        } else {
                                            Spacer(modifier = Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Day header
            item {
                Text(
                    text = "${TimeFormatters.formatDayHeader(selectedDateKey)} の予定（${selectedDayEvents.size}件）",
                    style = MaterialTheme.typography.titleMedium,
                    color = tokens.primaryText,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (selectedDayEvents.isEmpty()) {
                item {
                    GlassEmptyState(
                        icon = Icons.Outlined.CalendarMonth,
                        title = "この日の予定はありません",
                        subtitle = "右下の＋ボタンから家族の予定を追加できます。",
                        actionText = "予定を追加",
                        onAction = {
                            editingEvent = null
                            showEditor = true
                        }
                    )
                }
            } else {
                items(selectedDayEvents, key = { "${it.visibility}_${it.id}" }) { ev ->
                    val ownerName = if (ev.isPersonal) {
                        "あなた（非公開）"
                    } else {
                        members.firstOrNull { it.userId == ev.ownerMemberUid }?.displayName ?: "家族"
                    }
                    GlassCard(
                        onClick = {
                            editingEvent = ev
                            showEditor = true
                        },
                        modifier = Modifier.fillMaxWidth().testTag("calendar_event_${ev.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(5.dp)
                                    .height(48.dp)
                                    .clip(CircleShape)
                                    .background(ev.color.color)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = ev.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = tokens.primaryText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (ev.isPersonal) {
                                        GlassBadge(
                                            text = "個人",
                                            color = MemberIris,
                                            icon = Icons.Outlined.Lock
                                        )
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = buildString {
                                        append(if (ev.allDay) "終日" else "${ev.startTime.ifBlank { "未定" }} - ${ev.endTime.ifBlank { "未定" }}")
                                        append(" ・ $ownerName")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (ev.isPersonal) MemberIris else ev.color.color
                                )
                                if (ev.location.isNotBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Outlined.LocationOn, null, tint = tokens.tertiaryText, modifier = Modifier.size(13.dp))
                                        Text(
                                            text = ev.location,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = tokens.secondaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editingEvent = null
                showEditor = true
            },
            shape = CircleShape,
            containerColor = tokens.accentBlue,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = contentPadding.calculateBottomPadding() + 92.dp)
                .testTag("calendar_add_fab")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "予定を追加")
        }
    }

    if (showEditor) {
        EventEditorSheet(
            initial = editingEvent,
            defaultDateKey = selectedDateKey,
            defaultVisibility = if (visibilityFilter == CalendarVisibilityFilter.PRIVATE) VisibilityScope.PRIVATE else VisibilityScope.FAMILY,
            currentUserId = currentUserId,
            members = members,
            onDismiss = { showEditor = false },
            onSave = { ev, prevVis ->
                onSaveEvent(ev, prevVis)
                showEditor = false
            },
            onDelete = { id, vis ->
                onDeleteEvent(id, vis)
                showEditor = false
            }
        )
    }
}

@Composable
private fun FilterGlassChip(
    label: String,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(CircleShape)
            .background(if (selected) color else tokens.chipFill)
            .border(1.dp, if (selected) color else tokens.borderTop, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (!selected) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(color))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) Color.White else tokens.primaryText,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EventEditorSheet(
    initial: CalendarEvent?,
    defaultDateKey: String,
    defaultVisibility: VisibilityScope,
    currentUserId: String,
    members: List<FamilyMember>,
    onDismiss: () -> Unit,
    onSave: (CalendarEvent, VisibilityScope?) -> Unit,
    onDelete: (String, VisibilityScope) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tokens = LocalGlassTokens.current

    var title by remember { mutableStateOf(initial?.title ?: "") }
    var dateKey by remember { mutableStateOf(initial?.dateKey ?: defaultDateKey) }
    var allDay by remember { mutableStateOf(initial?.allDay ?: false) }
    var startTime by remember { mutableStateOf(initial?.startTime?.ifBlank { "18:00" } ?: "18:00") }
    var endTime by remember { mutableStateOf(initial?.endTime?.ifBlank { "19:00" } ?: "19:00") }
    var location by remember { mutableStateOf(initial?.location ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var visibility by remember { mutableStateOf(initial?.scope ?: defaultVisibility) }
    var ownerUid by remember { mutableStateOf(initial?.ownerMemberUid ?: currentUserId) }
    var color by remember { mutableStateOf(initial?.color ?: MemberColor.SKY) }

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
                    text = if (initial == null) "予定を追加" else "予定を編集",
                    style = MaterialTheme.typography.titleLarge,
                    color = tokens.primaryText
                )
                if (initial != null && initial.id.isNotBlank()) {
                    IconButton(onClick = { onDelete(initial.id, initial.scope) }) {
                        Icon(Icons.Outlined.Delete, "予定を削除", tint = MaterialTheme.colorScheme.error)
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
                            .clickable {
                                visibility = scope
                                if (scope == VisibilityScope.PRIVATE) {
                                    ownerUid = currentUserId
                                }
                            }
                            .testTag("event_visibility_${scope.name.lowercase()}")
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
                    text = "自分のみに設定すると、他の家族メンバーからは閲覧・検索できません。",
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
                modifier = Modifier.fillMaxWidth().testTag("event_title_input")
            )
            OutlinedTextField(
                value = dateKey,
                onValueChange = { dateKey = it.take(10) },
                label = { Text("日付（YYYY-MM-DD）") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("終日", style = MaterialTheme.typography.bodyMedium, color = tokens.primaryText)
                Switch(checked = allDay, onCheckedChange = { allDay = it })
            }
            if (!allDay) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = startTime,
                        onValueChange = { startTime = it.take(5) },
                        label = { Text("開始（HH:mm）") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = endTime,
                        onValueChange = { endTime = it.take(5) },
                        label = { Text("終了（HH:mm）") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            OutlinedTextField(
                value = location,
                onValueChange = { location = it.take(120) },
                label = { Text("場所（任意）") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it.take(500) },
                label = { Text("メモ（任意）") },
                minLines = 2,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            // Owner member selector (shared events only)
            if (visibility == VisibilityScope.FAMILY && members.isNotEmpty()) {
                Text("担当メンバー", style = MaterialTheme.typography.labelMedium, color = tokens.secondaryText)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    members.forEach { m ->
                        FilterGlassChip(
                            label = m.displayName,
                            color = m.color.color,
                            selected = ownerUid == m.userId,
                            onClick = {
                                ownerUid = m.userId
                                color = m.color
                            }
                        )
                    }
                }
            }

            Text("カラー", style = MaterialTheme.typography.labelMedium, color = tokens.secondaryText)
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
                    enabled = title.isNotBlank() && dateKey.matches(Regex("^[0-9]{4}-[0-9]{2}-[0-9]{2}$")),
                    onClick = {
                        onSave(
                            CalendarEvent(
                                id = initial?.id ?: "",
                                title = title.trim(),
                                dateKey = dateKey.trim(),
                                startTime = if (allDay) "" else startTime.trim(),
                                endTime = if (allDay) "" else endTime.trim(),
                                allDay = allDay,
                                location = location.trim(),
                                notes = notes.trim(),
                                ownerMemberUid = if (visibility == VisibilityScope.PRIVATE) currentUserId else ownerUid,
                                colorKey = color.name,
                                creatorUid = initial?.creatorUid ?: currentUserId,
                                visibility = visibility.name,
                                memberUids = initial?.memberUids ?: emptyList(),
                                createdAt = initial?.createdAt
                            ),
                            initial?.scope
                        )
                    },
                    modifier = Modifier.weight(1.5f).testTag("event_save_button")
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
