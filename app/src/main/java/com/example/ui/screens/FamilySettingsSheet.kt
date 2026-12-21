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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.FamilyGroup
import com.example.data.FamilyMember
import com.example.data.MemberColor
import com.example.ui.components.GlassBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.MemberAvatar
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.WarningAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FamilySettingsSheet(
    isDeveloperMode: Boolean,
    familyGroup: FamilyGroup?,
    currentMember: FamilyMember?,
    members: List<FamilyMember>,
    onCopyInviteCode: (String) -> Unit,
    onUpdateFamilyName: (String) -> Unit,
    onUpdateMyProfile: (String, MemberColor) -> Unit,
    onExitSession: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tokens = LocalGlassTokens.current
    val clipboard = LocalClipboardManager.current

    var familyName by remember(familyGroup?.name) { mutableStateOf(familyGroup?.name ?: "") }
    var displayName by remember(currentMember?.displayName) { mutableStateOf(currentMember?.displayName ?: "") }
    var selectedColor by remember(currentMember?.colorKey) { mutableStateOf(currentMember?.color ?: MemberColor.SKY) }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("家族グループ・設定", style = MaterialTheme.typography.titleLarge, color = tokens.primaryText)
                if (isDeveloperMode) {
                    GlassBadge("開発者モード", WarningAmber, icon = Icons.Outlined.Code)
                }
            }

            if (familyGroup != null) {
                GlassCard(
                    onClick = {
                        clipboard.setText(AnnotatedString(familyGroup.inviteCode))
                        onCopyInviteCode(familyGroup.inviteCode)
                    },
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("招待コード（家族に共有）", style = MaterialTheme.typography.labelSmall, color = tokens.secondaryText)
                            Text(
                                text = familyGroup.inviteCode,
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = tokens.accentBlue
                            )
                        }
                        IconButton(onClick = {
                            clipboard.setText(AnnotatedString(familyGroup.inviteCode))
                            onCopyInviteCode(familyGroup.inviteCode)
                        }) {
                            Icon(Icons.Outlined.ContentCopy, "招待コードをコピー", tint = tokens.accentBlue)
                        }
                    }
                }
            }

            OutlinedTextField(
                value = familyName,
                onValueChange = { familyName = it.take(60) },
                label = { Text("家族グループ名") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it.take(50) },
                label = { Text("あなたの表示名") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Text("あなたのカラー", style = MaterialTheme.typography.labelMedium, color = tokens.secondaryText)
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
                            .then(if (selectedColor == c) Modifier.border(3.dp, Color.White, CircleShape) else Modifier)
                            .clickable { selectedColor = c }
                    )
                }
            }

            GlassPrimaryButton(
                text = "変更を保存",
                onClick = {
                    if (familyName.isNotBlank() && familyName != familyGroup?.name) {
                        onUpdateFamilyName(familyName)
                    }
                    if (displayName.isNotBlank()) {
                        onUpdateMyProfile(displayName, selectedColor)
                    }
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth().testTag("settings_save_button")
            )

            HorizontalDivider(color = tokens.subtleDivider)

            Text("参加メンバー（${members.size}人）", style = MaterialTheme.typography.titleSmall, color = tokens.primaryText)
            members.forEach { m ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MemberAvatar(name = m.displayName, memberColor = m.color, size = 36.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(m.displayName, style = MaterialTheme.typography.bodyMedium, color = tokens.primaryText)
                        Text(
                            text = "${m.color.labelJa} ・ ${if (m.sharingEnabled) "位置共有オン" else "一時停止"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = tokens.secondaryText
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    onDismiss()
                    onExitSession()
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().height(50.dp).testTag("settings_exit_session_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(if (isDeveloperMode) "ログイン画面に戻る" else "ログアウト")
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
