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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.ChatMessage
import com.example.data.MessageType
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassEmptyState
import com.example.ui.components.MemberAvatar
import com.example.ui.theme.LocalGlassTokens
import com.example.utils.TimeFormatters

private val QUICK_STAMPS = listOf(
    "了解！",
    "今から帰るよ",
    "着いたよ",
    "買い物ある？",
    "ありがとう！"
)

@Composable
fun ChatScreen(
    currentUserId: String,
    messages: List<ChatMessage>,
    onSendMessage: (String, MessageType) -> Unit,
    onDeleteMessage: (String) -> Unit,
    contentPadding: PaddingValues
) {
    val tokens = LocalGlassTokens.current
    val listState = rememberLazyListState()
    var inputText by remember { mutableStateOf("") }
    var deleteCandidate by remember { mutableStateOf<ChatMessage?>(null) }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(
                top = contentPadding.calculateTopPadding() + 10.dp,
                bottom = contentPadding.calculateBottomPadding() + 86.dp
            )
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "家族チャット",
                style = MaterialTheme.typography.headlineMedium,
                color = tokens.primaryText
            )
            Text(
                text = "${messages.size}件",
                style = MaterialTheme.typography.labelMedium,
                color = tokens.secondaryText
            )
        }

        // Messages list
        if (messages.isEmpty()) {
            Box(
                modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassEmptyState(
                    icon = Icons.Outlined.ChatBubbleOutline,
                    title = "まだメッセージがありません",
                    subtitle = "下のクイックスタンプか入力欄から挨拶してみましょう。"
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                contentPadding = PaddingValues(vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(messages, key = { it.id }) { msg ->
                    val isMine = msg.senderUid == currentUserId
                    ChatBubbleRow(
                        message = msg,
                        isMine = isMine,
                        onTapOwn = { if (isMine) deleteCandidate = msg }
                    )
                }
            }
        }

        // Quick Stamps Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 14.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QUICK_STAMPS.forEach { stamp ->
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(tokens.chipFill)
                        .border(1.dp, tokens.borderTop, CircleShape)
                        .clickable { onSendMessage(stamp, MessageType.STAMP) }
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stamp,
                        style = MaterialTheme.typography.labelMedium,
                        color = tokens.accentBlue
                    )
                }
            }
        }

        // Composer Pill
        GlassCard(
            shape = RoundedCornerShape(28.dp),
            contentPadding = PaddingValues(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it.take(1000) },
                    placeholder = { Text("メッセージを入力...", color = tokens.tertiaryText) },
                    singleLine = false,
                    maxLines = 3,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedTextColor = tokens.primaryText,
                        unfocusedTextColor = tokens.primaryText
                    ),
                    modifier = Modifier.weight(1f).testTag("chat_message_input")
                )
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = {
                        val trimmed = inputText.trim()
                        if (trimmed.isNotEmpty()) {
                            onSendMessage(trimmed, MessageType.TEXT)
                            inputText = ""
                        }
                    },
                    enabled = inputText.isNotBlank(),
                    modifier = Modifier.testTag("chat_send_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (inputText.isNotBlank()) tokens.accentBlue else tokens.accentBlue.copy(alpha = 0.35f)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "送信",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }

    deleteCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("メッセージを削除") },
            text = { Text("「${target.text.take(40)}」を削除しますか？") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteMessage(target.id)
                    deleteCandidate = null
                }) {
                    Text("削除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) {
                    Text("キャンセル")
                }
            }
        )
    }
}

@Composable
private fun ChatBubbleRow(
    message: ChatMessage,
    isMine: Boolean,
    onTapOwn: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val isStamp = message.type == MessageType.STAMP

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom
    ) {
        if (!isMine) {
            MemberAvatar(name = message.senderName, memberColor = message.color, size = 34.dp)
            Spacer(Modifier.width(8.dp))
        }

        Column(
            horizontalAlignment = if (isMine) Alignment.End else Alignment.Start,
            modifier = Modifier.widthIn(max = 270.dp)
        ) {
            if (!isMine) {
                Text(
                    text = message.senderName,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = message.color.color,
                    modifier = Modifier.padding(start = 6.dp, bottom = 2.dp)
                )
            }

            val bubbleShape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (isMine) 20.dp else 6.dp,
                bottomEnd = if (isMine) 6.dp else 20.dp
            )

            val bubbleBrush = when {
                isMine -> Brush.linearGradient(
                    listOf(tokens.accentBlue.copy(alpha = 0.92f), tokens.accentBlue.copy(alpha = 0.78f))
                )
                else -> Brush.linearGradient(listOf(tokens.fillStart, tokens.fillEnd))
            }

            Box(
                modifier = Modifier
                    .clip(bubbleShape)
                    .background(bubbleBrush)
                    .border(
                        width = 1.dp,
                        color = if (isMine) Color.White.copy(alpha = 0.35f) else tokens.borderTop,
                        shape = bubbleShape
                    )
                    .clickable(enabled = isMine, onClick = onTapOwn)
                    .padding(horizontal = if (isStamp) 18.dp else 14.dp, vertical = if (isStamp) 12.dp else 10.dp)
            ) {
                Text(
                    text = message.text,
                    style = if (isStamp) {
                        MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    } else {
                        MaterialTheme.typography.bodyMedium
                    },
                    color = if (isMine) Color.White else tokens.primaryText
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = TimeFormatters.formatClock(message.createdAt),
                style = MaterialTheme.typography.labelSmall,
                color = tokens.tertiaryText,
                modifier = Modifier.padding(horizontal = 6.dp)
            )
        }
    }
}
