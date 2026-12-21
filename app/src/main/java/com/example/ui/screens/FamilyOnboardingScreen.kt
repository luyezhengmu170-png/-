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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.GroupAdd
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.FamilyGroup
import com.example.data.FamilyRepository
import com.example.data.MemberColor
import com.example.ui.components.AuroraBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.theme.LocalGlassTokens
import kotlinx.coroutines.launch

@Composable
fun FamilyOnboardingScreen(
    repository: FamilyRepository,
    defaultDisplayName: String,
    onFamilyReady: (FamilyGroup) -> Unit,
    onSignOut: () -> Unit
) {
    val tokens = LocalGlassTokens.current
    val scope = rememberCoroutineScope()

    var modeCreate by remember { mutableStateOf(true) }
    var displayName by remember { mutableStateOf(defaultDisplayName.ifBlank { "メンバー" }) }
    var familyName by remember { mutableStateOf("") }
    var inviteCode by remember { mutableStateOf("") }
    var selectedColor by remember { mutableStateOf(MemberColor.SKY) }
    var isBusy by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = tokens.accentBlue,
        unfocusedBorderColor = tokens.subtleDivider,
        focusedTextColor = tokens.primaryText,
        unfocusedTextColor = tokens.primaryText,
        focusedLabelColor = tokens.accentBlue,
        unfocusedLabelColor = tokens.secondaryText,
        focusedContainerColor = Color.White.copy(alpha = if (tokens.isDark) 0.08f else 0.45f),
        unfocusedContainerColor = Color.White.copy(alpha = if (tokens.isDark) 0.04f else 0.30f)
    )

    AuroraBackdrop {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 460.dp)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "家族グループを設定",
                            style = MaterialTheme.typography.headlineMedium,
                            color = tokens.primaryText
                        )
                        Text(
                            text = "新しく作るか、6桁の招待コードで参加できます",
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.secondaryText
                        )
                    }
                    IconButton(onClick = onSignOut, modifier = Modifier.testTag("onboarding_logout_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "ログアウト",
                            tint = tokens.secondaryText
                        )
                    }
                }

                // Segmented glass switcher
                GlassCard(
                    shape = RoundedCornerShape(22.dp),
                    contentPadding = PaddingValues(6.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        listOf(true to "新しく作成", false to "招待コードで参加").forEach { (isCreate, label) ->
                            val active = modeCreate == isCreate
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (active) tokens.accentBlue else Color.Transparent)
                                    .clickable {
                                        modeCreate = isCreate
                                        errorMsg = null
                                    }
                                    .testTag(if (isCreate) "tab_create_family" else "tab_join_family"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    color = if (active) Color.White else tokens.secondaryText,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }

                GlassCard(contentPadding = PaddingValues(20.dp)) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it.take(50) },
                            label = { Text("あなたの表示名") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            colors = fieldColors,
                            modifier = Modifier.fillMaxWidth().testTag("onboarding_display_name")
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "メンバーカラー",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.secondaryText
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                MemberColor.entries.forEach { color ->
                                    val selected = selectedColor == color
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(color.color)
                                            .then(
                                                if (selected) {
                                                    Modifier.border(3.dp, Color.White, CircleShape)
                                                } else Modifier
                                            )
                                            .clickable { selectedColor = color }
                                    )
                                }
                            }
                        }

                        if (modeCreate) {
                            OutlinedTextField(
                                value = familyName,
                                onValueChange = { familyName = it.take(60) },
                                label = { Text("家族グループ名（例：山田家）") },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(Icons.Outlined.Home, contentDescription = null, tint = tokens.accentBlue)
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth().testTag("create_family_name_input")
                            )
                        } else {
                            OutlinedTextField(
                                value = inviteCode,
                                onValueChange = { inviteCode = it.uppercase().filter { ch -> ch.isLetterOrDigit() }.take(6) },
                                label = { Text("6桁の招待コード（例：SORA26）") },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(Icons.Outlined.GroupAdd, contentDescription = null, tint = tokens.accentBlue)
                                },
                                shape = RoundedCornerShape(16.dp),
                                colors = fieldColors,
                                modifier = Modifier.fillMaxWidth().testTag("join_invite_code_input")
                            )
                        }

                        if (!errorMsg.isNullOrBlank()) {
                            Text(
                                text = errorMsg ?: "",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.error
                            )
                        }

                        Spacer(Modifier.height(4.dp))

                        if (isBusy) {
                            Box(modifier = Modifier.fillMaxWidth().height(52.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = tokens.accentBlue, modifier = Modifier.size(28.dp))
                            }
                        } else {
                            GlassPrimaryButton(
                                text = if (modeCreate) "グループを作成して始める" else "家族グループに参加する",
                                onClick = {
                                    errorMsg = null
                                    isBusy = true
                                    scope.launch {
                                        val res = if (modeCreate) {
                                            repository.createFamily(familyName, displayName, selectedColor)
                                        } else {
                                            repository.joinFamilyByCode(inviteCode, displayName, selectedColor)
                                        }
                                        isBusy = false
                                        res.onSuccess(onFamilyReady)
                                            .onFailure { err -> errorMsg = err.localizedMessage ?: "処理に失敗しました" }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth().testTag("onboarding_submit_button")
                            )
                        }
                    }
                }
            }
        }
    }
}
