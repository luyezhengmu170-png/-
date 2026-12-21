package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.DeveloperLocalFamilyRepository
import com.example.data.FamilyRepository
import com.example.data.FirestoreFamilyRepository
import com.example.data.PreferencesStore
import com.example.data.SessionMode
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.location.LocationSharingService
import com.example.ui.components.AuroraBackdrop
import com.example.ui.components.FloatingGlassNavBar
import com.example.ui.components.NavTabItem
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CalendarScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.FamilyOnboardingScreen
import com.example.ui.screens.FamilySettingsSheet
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MapScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.SoraHomeTheme
import com.example.viewmodel.FamilyHubViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SoraHomeTheme {
                SoraHomeApp()
            }
        }
    }
}

@Composable
private fun SoraHomeApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val preferencesStore = remember(context) { PreferencesStore(context.applicationContext) }

    var firebaseUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var developerMode by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            firebaseUser = auth.currentUser
            if (auth.currentUser != null) {
                developerMode = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val mode = when {
        firebaseUser != null -> SessionMode.GOOGLE_AUTH
        developerMode -> SessionMode.DEVELOPER_MODE
        else -> SessionMode.LOGGED_OUT
    }

    when (mode) {
        SessionMode.LOGGED_OUT -> {
            AuthScreen(
                onGoogleAuthSuccess = {
                    developerMode = false
                    firebaseUser = Firebase.auth.currentUser
                },
                onEnterDeveloperMode = {
                    developerMode = true
                }
            )
        }
        SessionMode.DEVELOPER_MODE -> {
            key("developer_mode_session") {
                val devRepo = remember { DeveloperLocalFamilyRepository() }
                FamilyHubHost(
                    sessionKey = "developer_mode",
                    familyId = "dev_family_sora",
                    repository = devRepo,
                    preferencesStore = preferencesStore,
                    onExitSession = { developerMode = false }
                )
            }
        }
        SessionMode.GOOGLE_AUTH -> {
            val uid = firebaseUser!!.uid
            key(uid) {
                val firestoreRepo = remember(uid) { FirestoreFamilyRepository(context.applicationContext) }
                var profileLoaded by remember { mutableStateOf(false) }
                var currentProfile by remember { mutableStateOf<UserProfile?>(null) }
                var manualFamilyId by remember { mutableStateOf<String?>(null) }

                LaunchedEffect(uid) {
                    firestoreRepo.observeUserProfile()
                        .catch { err ->
                            if (err is CancellationException) throw err
                            profileLoaded = true
                        }
                        .collect { prof ->
                            currentProfile = prof
                            profileLoaded = true
                        }
                }

                val activeFamilyId = manualFamilyId ?: currentProfile?.familyId.orEmpty()

                val performSignOut: () -> Unit = {
                    LocationSharingService.stop(context)
                    scope.launch { preferencesStore.setBackgroundSharingActive(false) }
                    signOutUser(credentialManager, scope) {
                        firebaseUser = null
                    }
                }

                when {
                    !profileLoaded && manualFamilyId == null -> {
                        AuroraBackdrop {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = LocalGlassTokens.current.accentBlue)
                            }
                        }
                    }
                    activeFamilyId.isBlank() -> {
                        FamilyOnboardingScreen(
                            repository = firestoreRepo,
                            defaultDisplayName = firebaseUser?.displayName ?: "メンバー",
                            onFamilyReady = { group -> manualFamilyId = group.id },
                            onSignOut = performSignOut
                        )
                    }
                    else -> {
                        FamilyHubHost(
                            sessionKey = "${uid}_$activeFamilyId",
                            familyId = activeFamilyId,
                            repository = firestoreRepo,
                            preferencesStore = preferencesStore,
                            onExitSession = performSignOut
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FamilyHubHost(
    sessionKey: String,
    familyId: String,
    repository: FamilyRepository,
    preferencesStore: PreferencesStore,
    onExitSession: () -> Unit
) {
    val vm: FamilyHubViewModel = viewModel(
        key = sessionKey,
        factory = viewModelFactory {
            initializer { FamilyHubViewModel(repository, familyId) }
        }
    )

    val familyState by vm.familyGroup.collectAsStateWithLifecycle()
    val membersState by vm.members.collectAsStateWithLifecycle()
    val eventsState by vm.events.collectAsStateWithLifecycle()
    val notesState by vm.notes.collectAsStateWithLifecycle()
    val messagesState by vm.messages.collectAsStateWithLifecycle()
    val toastMessage by vm.toastMessage.collectAsStateWithLifecycle()

    val familyGroup = (familyState as? UiState.Success)?.data
    val members = (membersState as? UiState.Success)?.data.orEmpty()
    val events = (eventsState as? UiState.Success)?.data.orEmpty()
    val notes = (notesState as? UiState.Success)?.data.orEmpty()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val currentMember = members.firstOrNull { it.userId == vm.currentUserId }

    val navItems = listOf(
        NavTabItem("home", stringResource(R.string.nav_home), Icons.Rounded.Home, Icons.Outlined.Home, "tab_home"),
        NavTabItem("calendar", stringResource(R.string.nav_calendar), Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, "tab_calendar"),
        NavTabItem("map", stringResource(R.string.nav_map), Icons.Rounded.LocationOn, Icons.Outlined.LocationOn, "tab_map"),
        NavTabItem("notes", stringResource(R.string.nav_notes), Icons.Rounded.Checklist, Icons.Outlined.Checklist, "tab_notes"),
        NavTabItem("chat", stringResource(R.string.nav_chat), Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline, "tab_chat")
    )

    var selectedTab by remember { mutableStateOf("home") }
    var showSettings by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            vm.consumeToast()
        }
    }

    BackHandler(enabled = selectedTab != "home") {
        selectedTab = "home"
    }

    val tokens = LocalGlassTokens.current

    AuroraBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 700.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(bottom = if (isWide) 16.dp else 88.dp)
                    )
                }
            ) { innerPadding ->
                Row(modifier = Modifier.fillMaxSize()) {
                    if (isWide) {
                        NavigationRail(
                            containerColor = tokens.navBarFill,
                            modifier = Modifier
                                .fillMaxHeight()
                                .width(84.dp)
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                                .clip(RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp))
                                .border(1.dp, tokens.borderTop, RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp))
                        ) {
                            Column(
                                modifier = Modifier.fillMaxHeight(),
                                verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                navItems.forEach { item ->
                                    val selected = item.route == selectedTab
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { selectedTab = item.route },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = { Text(item.label) }
                                    )
                                }
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.weight(1f).fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        val contentModifier = if (selectedTab == "map") {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier.widthIn(max = 760.dp).fillMaxSize()
                        }
                        Box(modifier = contentModifier) {
                            Crossfade(targetState = selectedTab, label = "tab_crossfade") { tab ->
                                when (tab) {
                                    "home" -> HomeScreen(
                                        isDeveloperMode = vm.isDeveloperMode,
                                        familyGroup = familyGroup,
                                        members = members,
                                        events = events,
                                        notes = notes,
                                        messages = messages,
                                        onOpenSettings = { showSettings = true },
                                        onNavigateTab = { selectedTab = it },
                                        onCopyInviteCode = { code -> vm.showToast("招待コード「$code」をコピーしました") },
                                        contentPadding = innerPadding
                                    )
                                    "calendar" -> CalendarScreen(
                                        currentUserId = vm.currentUserId,
                                        members = members,
                                        events = events,
                                        onSaveEvent = { ev, prevVis -> vm.saveEvent(ev, prevVis) },
                                        onDeleteEvent = { id, vis -> vm.deleteEvent(id, vis) },
                                        contentPadding = innerPadding
                                    )
                                    "map" -> MapScreen(
                                        isDeveloperMode = vm.isDeveloperMode,
                                        familyId = familyId,
                                        currentUserId = vm.currentUserId,
                                        members = members,
                                        preferencesStore = preferencesStore,
                                        onUpdateMyLocation = { lat, lon, label, acc ->
                                            vm.updateMyLocation(lat, lon, label, acc)
                                        },
                                        onSetSharingEnabled = { vm.setSharingEnabled(it) },
                                        onSimulateMovement = { vm.triggerSimulatedMovement() },
                                        onShowMessage = { vm.showToast(it) },
                                        contentPadding = PaddingValues(
                                            top = innerPadding.calculateTopPadding(),
                                            bottom = if (isWide) innerPadding.calculateBottomPadding() else innerPadding.calculateBottomPadding()
                                        )
                                    )
                                    "notes" -> NotesScreen(
                                        notes = notes,
                                        onSaveNote = { n, silent, prevVis -> vm.saveNote(n, silent, prevVis) },
                                        onDeleteNote = { id, vis -> vm.deleteNote(id, vis) },
                                        contentPadding = innerPadding
                                    )
                                    "chat" -> ChatScreen(
                                        currentUserId = vm.currentUserId,
                                        messages = messages,
                                        onSendMessage = { text, type -> vm.sendMessage(text, type) },
                                        onDeleteMessage = { vm.deleteMessage(it) },
                                        contentPadding = innerPadding
                                    )
                                }
                            }
                        }

                        if (!isWide) {
                            FloatingGlassNavBar(
                                items = navItems,
                                selectedRoute = selectedTab,
                                onSelect = { selectedTab = it },
                                modifier = Modifier.align(Alignment.BottomCenter)
                            )
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        FamilySettingsSheet(
            isDeveloperMode = vm.isDeveloperMode,
            familyGroup = familyGroup,
            currentMember = currentMember,
            members = members,
            onCopyInviteCode = { code -> vm.showToast("招待コード「$code」をコピーしました") },
            onUpdateFamilyName = { vm.updateFamilyName(it) },
            onUpdateMyProfile = { name, color -> vm.updateMyProfile(name, color) },
            onExitSession = onExitSession,
            onDismiss = { showSettings = false }
        )
    }
}
