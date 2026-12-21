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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CalendarEvent
import com.example.data.ChatMessage
import com.example.data.FamilyGroup
import com.example.data.FamilyMember
import com.example.data.NoteType
import com.example.data.SharedNote
import com.example.ui.components.GlassBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.MemberAvatar
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.MemberCoral
import com.example.ui.theme.MemberIris
import com.example.ui.theme.MemberMint
import com.example.ui.theme.WarningAmber
import com.example.utils.TimeFormatters

@Composable
fun HomeScreen(
    isDeveloperMode: Boolean,
    familyGroup: FamilyGroup?,
    members: List<FamilyMember>,
    events: List<CalendarEvent>,
    notes: List<SharedNote>,
    messages: List<ChatMessage>,
    onOpenSettings: () -> Unit,
    onNavigateTab: (String) -> Unit,
    onCopyInviteCode: (String) -> Unit,
    contentPadding: PaddingValues
) {
    val tokens = LocalGlassTokens.current
    val clipboard = LocalClipboardManager.current
    val todayKey = TimeFormatters.todayKey()
    val todayEvents = events.filter { it.dateKey == todayKey }
    val checklistNotes = notes.filter { it.type == NoteType.CHECKLIST }
    val totalItems = checklistNotes.sumOf { it.checklistItems.size }
    val doneItems = checklistNotes.sumOf { note -> note.checklistItems.count { it.checked } }
    val remainingItems = (totalItems - doneItems).coerceAtLeast(0)
    val latestMessage = messages.lastOrNull()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(
            top = contentPadding.calculateTopPadding() + 12.dp,
            bottom = contentPadding.calculateBottomPadding() + 96.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = familyGroup?.name ?: stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            color = tokens.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isDeveloperMode) {
                            GlassBadge(
                                text = stringResource(R.string.dev_mode_badge),
                                color = WarningAmber,
                                icon = Icons.Outlined.Code
                            )
                        }
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = TimeFormatters.formatDayHeader(todayKey),
                        style = MaterialTheme.typography.bodySmall,
                        color = tokens.secondaryText
                    )
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("home_settings_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(tokens.chipFill)
                            .border(1.dp, tokens.borderTop, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Settings,
                            contentDescription = "設定と招待コード",
                            tint = tokens.primaryText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Invite code pill
        if (familyGroup != null && familyGroup.inviteCode.isNotBlank()) {
            item {
                GlassCard(
                    onClick = {
                        clipboard.setText(AnnotatedString(familyGroup.inviteCode))
                        onCopyInviteCode(familyGroup.inviteCode)
                    },
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 4.dp,
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier.fillMaxWidth().testTag("home_invite_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "招待コード",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.secondaryText
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = familyGroup.inviteCode,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = MaterialTheme.typography.titleMedium.letterSpacing
                                ),
                                color = tokens.accentBlue
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "招待コードをコピー",
                            tint = tokens.accentBlue,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Family Live Status Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "家族のいま",
                        style = MaterialTheme.typography.titleMedium,
                        color = tokens.primaryText
                    )
                    GlassBadge(
                        text = if (isDeveloperMode) "シミュレーション" else "${members.count { it.sharingEnabled }}人共有中",
                        color = MemberMint,
                        icon = Icons.Outlined.LocationOn
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    members.forEach { member ->
                        GlassCard(
                            onClick = { onNavigateTab("map") },
                            shape = RoundedCornerShape(22.dp),
                            shadowElevation = 6.dp,
                            contentPadding = PaddingValues(12.dp),
                            modifier = Modifier.width(126.dp).testTag("home_member_card_${member.userId}")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                MemberAvatar(name = member.displayName, memberColor = member.color, size = 44.dp)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = member.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = tokens.primaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = if (member.sharingEnabled) member.placeLabel.ifBlank { "現在地" } else "共有オフ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (member.sharingEnabled) member.color.color else tokens.tertiaryText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = TimeFormatters.formatRelative(member.updatedAt),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = tokens.tertiaryText
                                )
                            }
                        }
                    }
                }
            }
        }

        // Today's Schedule Card
        item {
            GlassCard(
                onClick = { onNavigateTab("calendar") },
                modifier = Modifier.fillMaxWidth().testTag("home_calendar_summary")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier.size(34.dp).clip(CircleShape).background(tokens.cardTintBlue),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.CalendarMonth, null, tint = tokens.accentBlue, modifier = Modifier.size(18.dp))
                            }
                            Text("今日の予定", style = MaterialTheme.typography.titleMedium, color = tokens.primaryText)
                        }
                        Icon(Icons.AutoMirrored.Rounded.ArrowForwardIos, null, tint = tokens.tertiaryText, modifier = Modifier.size(14.dp))
                    }

                    if (todayEvents.isEmpty()) {
                        Text(
                            text = "今日の予定はまだありません。タップして追加できます。",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.secondaryText
                        )
                    } else {
                        todayEvents.take(3).forEach { event ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(28.dp)
                                        .clip(CircleShape)
                                        .background(event.color.color)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = event.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            color = tokens.primaryText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (event.isPersonal) {
                                            GlassBadge(
                                                text = "個人",
                                                color = MemberIris,
                                                icon = Icons.Outlined.Lock
                                            )
                                        }
                                    }
                                    Text(
                                        text = buildString {
                                            append(if (event.allDay) "終日" else "${event.startTime} - ${event.endTime}")
                                            if (event.location.isNotBlank()) append(" ・ ${event.location}")
                                        },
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

        // Shopping / Notes Card
        item {
            GlassCard(
                onClick = { onNavigateTab("notes") },
                modifier = Modifier.fillMaxWidth().testTag("home_notes_summary")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier.size(34.dp).clip(CircleShape).background(MemberCoral.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.Checklist, null, tint = MemberCoral, modifier = Modifier.size(18.dp))
                            }
                            Text("買い物・メモ", style = MaterialTheme.typography.titleMedium, color = tokens.primaryText)
                        }
                        GlassBadge(
                            text = if (remainingItems > 0) "残り${remainingItems}件" else if (totalItems > 0) "完了" else "0件",
                            color = if (remainingItems > 0) MemberCoral else MemberMint
                        )
                    }
                    if (totalItems > 0) {
                        LinearProgressIndicator(
                            progress = { doneItems.toFloat() / totalItems.toFloat() },
                            color = MemberCoral,
                            trackColor = MemberCoral.copy(alpha = 0.16f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(CircleShape)
                        )
                        val personalCount = notes.count { it.isPersonal }
                        Text(
                            text = buildString {
                                append("$totalItems 件中 $doneItems 件チェック済み ・ メモ ${notes.count { it.type == NoteType.NOTE }} 件")
                                if (personalCount > 0) append("（うち個人 $personalCount 件）")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.secondaryText
                        )
                    } else {
                        val noteCount = notes.count { it.type == NoteType.NOTE }
                        Text(
                            text = if (noteCount > 0) {
                                "メモが $noteCount 件あります。タップして確認できます。"
                            } else {
                                "家族で共有したいメモや、自分専用のメモを追加できます。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.secondaryText
                        )
                    }
                }
            }
        }

        // Latest Chat Preview Card
        item {
            GlassCard(
                onClick = { onNavigateTab("chat") },
                modifier = Modifier.fillMaxWidth().testTag("home_chat_summary")
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Box(
                                modifier = Modifier.size(34.dp).clip(CircleShape).background(MemberIris.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Outlined.ChatBubbleOutline, null, tint = MemberIris, modifier = Modifier.size(18.dp))
                            }
                            Text("最新のメッセージ", style = MaterialTheme.typography.titleMedium, color = tokens.primaryText)
                        }
                        Icon(Icons.AutoMirrored.Rounded.ArrowForwardIos, null, tint = tokens.tertiaryText, modifier = Modifier.size(14.dp))
                    }

                    if (latestMessage == null) {
                        Text(
                            text = "まだメッセージがありません。ひとこと送ってみましょう。",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.secondaryText
                        )
                    } else {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            MemberAvatar(name = latestMessage.senderName, memberColor = latestMessage.color, size = 34.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = latestMessage.senderName,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = tokens.primaryText
                                    )
                                    Text(
                                        text = TimeFormatters.formatRelative(latestMessage.createdAt),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = tokens.tertiaryText
                                    )
                                }
                                Text(
                                    text = latestMessage.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tokens.secondaryText,
                                    maxLines = 2,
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
