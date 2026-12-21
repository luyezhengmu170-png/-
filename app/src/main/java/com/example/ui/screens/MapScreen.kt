package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Navigation
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Science
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.data.FamilyMember
import com.example.data.MemberColor
import com.example.data.PreferencesStore
import com.example.location.LocationSharingService
import com.example.ui.components.GlassBadge
import com.example.ui.components.GlassCard
import com.example.ui.components.GlassPrimaryButton
import com.example.ui.components.MemberAvatar
import com.example.ui.theme.LocalGlassTokens
import com.example.ui.theme.MemberMint
import com.example.ui.theme.WarningAmber
import com.example.utils.TimeFormatters
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.rememberCameraPositionState
import com.google.maps.android.compose.rememberUpdatedMarkerState
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private fun MemberColor.toMarkerHue(): Float = when (this) {
    MemberColor.SKY -> BitmapDescriptorFactory.HUE_AZURE
    MemberColor.CORAL -> BitmapDescriptorFactory.HUE_ORANGE
    MemberColor.MINT -> BitmapDescriptorFactory.HUE_GREEN
    MemberColor.AMBER -> BitmapDescriptorFactory.HUE_YELLOW
    MemberColor.IRIS -> BitmapDescriptorFactory.HUE_VIOLET
    MemberColor.ROSE -> BitmapDescriptorFactory.HUE_ROSE
}

@Composable
fun MapScreen(
    isDeveloperMode: Boolean,
    familyId: String,
    currentUserId: String,
    members: List<FamilyMember>,
    preferencesStore: PreferencesStore,
    onUpdateMyLocation: (lat: Double, lon: Double, label: String, accuracy: Double) -> Unit,
    onSetSharingEnabled: (Boolean) -> Unit,
    onSimulateMovement: () -> Unit,
    onShowMessage: (String) -> Unit,
    contentPadding: PaddingValues
) {
    val context = LocalContext.current
    val tokens = LocalGlassTokens.current
    val scope = rememberCoroutineScope()
    val disclosureAccepted by preferencesStore.locationDisclosureAccepted.collectAsState(initial = false)

    val hasMapsKey = remember {
        BuildConfig.MAPS_API_KEY.isNotBlank() && BuildConfig.MAPS_API_KEY != "MY_MAPS_API_KEY"
    }
    val useGoogleMap = hasMapsKey && !isDeveloperMode

    var selectedMemberUid by remember { mutableStateOf<String?>(members.firstOrNull()?.userId) }
    var zoom by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var showDisclosureDialog by remember { mutableStateOf(false) }
    var showBackgroundDialog by remember { mutableStateOf(false) }
    var mapLoaded by remember { mutableStateOf(false) }

    val me = members.firstOrNull { it.userId == currentUserId }
    val selectedMember = members.firstOrNull { it.userId == selectedMemberUid } ?: me

    val backgroundPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            LocationSharingService.start(context, familyId)
            scope.launch { preferencesStore.setBackgroundSharingActive(true) }
            onSetSharingEnabled(true)
            onShowMessage("バックグラウンド位置情報の自動更新を開始しました")
        } else {
            LocationSharingService.start(context, familyId)
            scope.launch { preferencesStore.setBackgroundSharingActive(true) }
            onSetSharingEnabled(true)
            onShowMessage("アプリ利用中の位置情報共有を有効にしました（常に許可するとバックグラウンド更新されます）")
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            !LocationSharingService.hasBackgroundLocationPermission(context)
        ) {
            showBackgroundDialog = true
        } else {
            LocationSharingService.start(context, familyId)
            scope.launch { preferencesStore.setBackgroundSharingActive(true) }
            onSetSharingEnabled(true)
        }
    }

    val foregroundPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            results[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            LocationSharingService.fetchCurrentLocationOnce(
                context = context,
                onResult = { lat, lon, acc, label ->
                    onUpdateMyLocation(lat, lon, label, acc)
                },
                onError = { /* non-fatal */ }
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
                !LocationSharingService.hasBackgroundLocationPermission(context)
            ) {
                showBackgroundDialog = true
            } else {
                LocationSharingService.start(context, familyId)
                scope.launch { preferencesStore.setBackgroundSharingActive(true) }
                onSetSharingEnabled(true)
            }
        } else {
            onShowMessage("位置情報の権限が拒否されたため共有を開始できませんでした。")
        }
    }

    fun startLocationFlow() {
        if (isDeveloperMode) {
            onSetSharingEnabled(true)
            onSimulateMovement()
            return
        }
        if (!disclosureAccepted) {
            showDisclosureDialog = true
            return
        }
        if (!LocationSharingService.hasForegroundLocationPermission(context)) {
            foregroundPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q &&
            !LocationSharingService.hasBackgroundLocationPermission(context)
        ) {
            showBackgroundDialog = true
        } else {
            LocationSharingService.start(context, familyId)
            scope.launch { preferencesStore.setBackgroundSharingActive(true) }
            onSetSharingEnabled(true)
            LocationSharingService.fetchCurrentLocationOnce(
                context = context,
                onResult = { lat, lon, acc, label -> onUpdateMyLocation(lat, lon, label, acc) },
                onError = { msg -> onShowMessage(msg) }
            )
        }
    }

    // Center coordinates for projection
    val centerLat = remember(members) {
        if (members.isEmpty()) 35.6812 else members.map { it.latitude }.average()
    }
    val centerLon = remember(members) {
        if (members.isEmpty()) 139.7671 else members.map { it.longitude }.average()
    }
    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(LatLng(centerLat, centerLon), 13f)
    }

    LaunchedEffect(selectedMemberUid, mapLoaded, useGoogleMap) {
        if (useGoogleMap && mapLoaded && selectedMember != null) {
            val targetZoom = cameraPositionState.position.zoom.coerceAtLeast(13.5f)
            cameraPositionState.animate(
                update = CameraUpdateFactory.newLatLngZoom(
                    LatLng(selectedMember.latitude, selectedMember.longitude),
                    targetZoom
                ),
                durationMs = 600
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (useGoogleMap) {
            GoogleMap(
                modifier = Modifier.fillMaxSize().testTag("google_map_view"),
                cameraPositionState = cameraPositionState,
                properties = MapProperties(
                    isMyLocationEnabled = LocationSharingService.hasForegroundLocationPermission(context)
                ),
                uiSettings = MapUiSettings(
                    zoomControlsEnabled = false,
                    myLocationButtonEnabled = false,
                    compassEnabled = false,
                    mapToolbarEnabled = false
                ),
                onMapLoaded = { mapLoaded = true }
            ) {
                members.forEach { member ->
                    key(member.userId) {
                        val markerState = rememberUpdatedMarkerState(
                            position = LatLng(member.latitude, member.longitude)
                        )
                        Marker(
                            state = markerState,
                            title = member.displayName,
                            snippet = if (member.sharingEnabled) {
                                "${member.placeLabel.ifBlank { "現在地" }}・${TimeFormatters.formatRelative(member.updatedAt)}"
                            } else {
                                "位置情報共有は一時停止中"
                            },
                            icon = BitmapDescriptorFactory.defaultMarker(member.color.toMarkerHue()),
                            onClick = {
                                selectedMemberUid = member.userId
                                false
                            }
                        )
                    }
                }
            }
        } else {
        // Interactive Glass Map Canvas (Developer simulation or missing MAPS_API_KEY fallback)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        zoom = (zoom * gestureZoom).coerceIn(0.65f, 3.2f)
                        panOffset = Offset(
                            x = (panOffset.x + pan.x).coerceIn(-600f, 600f),
                            y = (panOffset.y + pan.y).coerceIn(-800f, 800f)
                        )
                    }
                }
        ) {
            val mapBgTop = if (tokens.isDark) Color(0xFF0E1B31) else Color(0xFFE7F3FF)
            val mapBgBottom = if (tokens.isDark) Color(0xFF122640) else Color(0xFFD7ECFA)
            val roadColor = if (tokens.isDark) Color(0x389DC5EE) else Color(0xCCFFFFFF)
            val waterColor = if (tokens.isDark) Color(0x55184C78) else Color(0x709BD2FF)
            val parkColor = if (tokens.isDark) Color(0x381D6B53) else Color(0x457EE0B5)
            val ringColor = tokens.accentBlue.copy(alpha = if (tokens.isDark) 0.18f else 0.14f)

            Canvas(modifier = Modifier.fillMaxSize()) {
                drawRect(
                    brush = Brush.verticalGradient(listOf(mapBgTop, mapBgBottom))
                )
                val cx = size.width / 2f + panOffset.x
                val cy = size.height / 2f + panOffset.y

                // Soft decorative park & water shapes
                drawRoundRect(
                    color = parkColor,
                    topLeft = Offset(cx - 210f * zoom, cy - 260f * zoom),
                    size = Size(170f * zoom, 130f * zoom),
                    cornerRadius = CornerRadius(42f * zoom, 42f * zoom)
                )
                drawRoundRect(
                    color = parkColor,
                    topLeft = Offset(cx + 80f * zoom, cy + 90f * zoom),
                    size = Size(190f * zoom, 140f * zoom),
                    cornerRadius = CornerRadius(52f * zoom, 52f * zoom)
                )

                val river = Path().apply {
                    moveTo(cx - size.width, cy + 280f * zoom)
                    cubicTo(
                        cx - 180f * zoom, cy + 160f * zoom,
                        cx + 120f * zoom, cy - 120f * zoom,
                        cx + size.width, cy - 310f * zoom
                    )
                }
                drawPath(
                    path = river,
                    color = waterColor,
                    style = Stroke(width = 68f * zoom, cap = StrokeCap.Round)
                )

                // Concentric radius grid
                listOf(120f, 250f, 390f).forEach { r ->
                    drawCircle(
                        color = ringColor,
                        radius = r * zoom,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2f)
                    )
                }

                // Arterial roads
                val roadOffsets = listOf(-260f, -120f, 0f, 140f, 280f)
                roadOffsets.forEach { d ->
                    drawLine(
                        color = roadColor,
                        start = Offset(0f, cy + d * zoom),
                        end = Offset(size.width, cy + d * zoom),
                        strokeWidth = if (d == 0f) 9f * zoom else 4f * zoom
                    )
                    drawLine(
                        color = roadColor,
                        start = Offset(cx + d * zoom, 0f),
                        end = Offset(cx + d * zoom, size.height),
                        strokeWidth = if (d == 0f) 9f * zoom else 4f * zoom
                    )
                }
            }

            // Projected Member Pins
            val density = LocalDensity.current
            val widthPx = with(density) { maxWidth.toPx() }
            val heightPx = with(density) { maxHeight.toPx() }
            val scaleFactor = (widthPx.coerceAtMost(heightPx) * 14f) * zoom

            members.forEach { member ->
                val dx = ((member.longitude - centerLon) * scaleFactor).toFloat()
                val dy = (-(member.latitude - centerLat) * scaleFactor * 1.18f).toFloat()
                val px = (widthPx / 2f + panOffset.x + dx).roundToInt()
                val py = (heightPx / 2f + panOffset.y + dy).roundToInt()
                val isSelected = member.userId == selectedMember?.userId

                Column(
                    modifier = Modifier
                        .offset { IntOffset(px - with(density) { 42.dp.roundToPx() }, py - with(density) { 54.dp.roundToPx() }) }
                        .width(84.dp)
                        .clickable { selectedMemberUid = member.userId }
                        .testTag("map_pin_${member.userId}"),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .shadow(if (isSelected) 12.dp else 5.dp, CircleShape)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.92f))
                            .border(
                                width = if (isSelected) 3.dp else 2.dp,
                                color = member.color.color,
                                shape = CircleShape
                            )
                            .padding(3.dp)
                    ) {
                        MemberAvatar(
                            name = member.displayName,
                            memberColor = member.color,
                            size = if (isSelected) 46.dp else 38.dp,
                            showBorder = false
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(tokens.navBarFill)
                            .border(1.dp, tokens.borderTop, CircleShape)
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = member.displayName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = tokens.primaryText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
        }

        // Top Floating Header Overlay
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = contentPadding.calculateTopPadding() + 10.dp, start = 16.dp, end = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassCard(
                shape = RoundedCornerShape(24.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "家族マップ",
                                style = MaterialTheme.typography.titleLarge,
                                color = tokens.primaryText
                            )
                            Text(
                                text = when {
                                    isDeveloperMode -> "開発者モードのためシミュレーションマップを表示中"
                                    !hasMapsKey -> "SecretsでMAPS_API_KEYを設定するとGoogleマップを表示"
                                    else -> "Googleマップ連携・バックグラウンド自動更新"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.secondaryText
                            )
                        }
                        when {
                            isDeveloperMode -> {
                                GlassBadge(
                                    text = stringResource(R.string.sim_map_badge),
                                    color = WarningAmber,
                                    icon = Icons.Outlined.Science
                                )
                            }
                            !hasMapsKey -> {
                                GlassBadge(
                                    text = "APIキー未設定",
                                    color = WarningAmber,
                                    icon = Icons.Outlined.Map
                                )
                            }
                            else -> {
                                GlassBadge(
                                    text = if (me?.sharingEnabled == true) "自動共有中" else "停止中",
                                    color = if (me?.sharingEnabled == true) MemberMint else tokens.tertiaryText,
                                    icon = Icons.Outlined.Navigation
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Switch(
                                checked = me?.sharingEnabled == true,
                                onCheckedChange = { enabled ->
                                    if (enabled) {
                                        startLocationFlow()
                                    } else {
                                        if (!isDeveloperMode) {
                                            LocationSharingService.stop(context)
                                            scope.launch { preferencesStore.setBackgroundSharingActive(false) }
                                        }
                                        onSetSharingEnabled(false)
                                    }
                                },
                                modifier = Modifier.testTag("location_sharing_switch")
                            )
                            Text(
                                text = "自分の位置情報を自動共有",
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.primaryText
                            )
                        }

                        if (isDeveloperMode) {
                            GlassCard(
                                onClick = onSimulateMovement,
                                shape = CircleShape,
                                shadowElevation = 2.dp,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 7.dp),
                                modifier = Modifier.testTag("simulate_location_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Rounded.Refresh, null, tint = WarningAmber, modifier = Modifier.size(15.dp))
                                    Text("移動テスト", style = MaterialTheme.typography.labelSmall, color = tokens.primaryText)
                                }
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    if (LocationSharingService.hasForegroundLocationPermission(context)) {
                                        LocationSharingService.fetchCurrentLocationOnce(
                                            context = context,
                                            onResult = { lat, lon, acc, label -> onUpdateMyLocation(lat, lon, label, acc) },
                                            onError = { msg -> onShowMessage(msg) }
                                        )
                                    } else {
                                        startLocationFlow()
                                    }
                                },
                                modifier = Modifier.testTag("refresh_gps_button")
                            ) {
                                Icon(Icons.Outlined.MyLocation, "現在地を更新", tint = tokens.accentBlue)
                            }
                        }
                    }
                }
            }

            // Member chip strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                members.forEach { member ->
                    val active = member.userId == selectedMember?.userId
                    GlassCard(
                        onClick = {
                            selectedMemberUid = member.userId
                            panOffset = Offset.Zero
                        },
                        shape = CircleShape,
                        tintColor = if (active) member.color.softTint else null,
                        shadowElevation = 4.dp,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MemberAvatar(name = member.displayName, memberColor = member.color, size = 24.dp, showBorder = false)
                            Text(
                                text = member.displayName,
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.primaryText
                            )
                        }
                    }
                }
            }
        }

        // Right Zoom Controls
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GlassCard(shape = CircleShape, contentPadding = PaddingValues(0.dp)) {
                IconButton(onClick = {
                    if (useGoogleMap && mapLoaded) {
                        scope.launch { cameraPositionState.animate(CameraUpdateFactory.zoomIn()) }
                    } else {
                        zoom = (zoom * 1.25f).coerceAtMost(3.2f)
                    }
                }) {
                    Icon(Icons.Rounded.Add, "拡大", tint = tokens.primaryText)
                }
            }
            GlassCard(shape = CircleShape, contentPadding = PaddingValues(0.dp)) {
                IconButton(onClick = {
                    if (useGoogleMap && mapLoaded) {
                        scope.launch { cameraPositionState.animate(CameraUpdateFactory.zoomOut()) }
                    } else {
                        zoom = (zoom / 1.25f).coerceAtLeast(0.65f)
                    }
                }) {
                    Icon(Icons.Rounded.Remove, "縮小", tint = tokens.primaryText)
                }
            }
            GlassCard(shape = CircleShape, contentPadding = PaddingValues(0.dp)) {
                IconButton(onClick = {
                    if (useGoogleMap && mapLoaded) {
                        val target = selectedMember?.let { LatLng(it.latitude, it.longitude) }
                            ?: LatLng(centerLat, centerLon)
                        scope.launch {
                            cameraPositionState.animate(CameraUpdateFactory.newLatLngZoom(target, 14f))
                        }
                    } else {
                        zoom = 1f
                        panOffset = Offset.Zero
                    }
                }) {
                    Icon(Icons.Outlined.MyLocation, "中心に戻す", tint = tokens.accentBlue)
                }
            }
        }

        // Bottom Selected Member Detail Glass Card
        AnimatedVisibility(
            visible = selectedMember != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = contentPadding.calculateBottomPadding() + 92.dp
                )
        ) {
            selectedMember?.let { member ->
                val distFromMe = if (me != null && me.userId != member.userId) {
                    TimeFormatters.distanceMeters(me.latitude, me.longitude, member.latitude, member.longitude)
                } else null

                GlassCard(
                    shape = RoundedCornerShape(24.dp),
                    contentPadding = PaddingValues(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("map_selected_member_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        MemberAvatar(name = member.displayName, memberColor = member.color, size = 48.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = member.displayName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = tokens.primaryText
                                )
                                if (member.userId == currentUserId) {
                                    GlassBadge("あなた", tokens.accentBlue)
                                }
                            }
                            Text(
                                text = if (member.sharingEnabled) member.placeLabel.ifBlank { "現在地" } else "位置情報共有は一時停止中",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = if (member.sharingEnabled) member.color.color else tokens.tertiaryText
                            )
                            Text(
                                text = buildString {
                                    append("更新：${TimeFormatters.formatRelative(member.updatedAt)}")
                                    if (distFromMe != null) append(" ・ あなたから ${TimeFormatters.formatDistance(distFromMe)}")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = tokens.secondaryText
                            )
                        }
                        IconButton(
                            onClick = {
                                val geoUri = Uri.parse(
                                    "geo:${member.latitude},${member.longitude}?q=${member.latitude},${member.longitude}(${Uri.encode(member.displayName)})"
                                )
                                val webUri = Uri.parse(
                                    "https://www.google.com/maps/search/?api=1&query=${member.latitude},${member.longitude}"
                                )
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, geoUri))
                                }.recoverCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
                                }.onFailure {
                                    onShowMessage("地図アプリが見つかりませんでした。")
                                }
                            },
                            modifier = Modifier.testTag("open_external_map_button")
                        ) {
                            Icon(Icons.Outlined.OpenInNew, "Googleマップで開く", tint = tokens.accentBlue)
                        }
                        IconButton(onClick = { selectedMemberUid = null }) {
                            Icon(Icons.Rounded.Close, "閉じる", tint = tokens.tertiaryText)
                        }
                    }
                }
            }
        }
    }

    // Prominent Disclosure Dialog (Play Policy compliance for background location)
    if (showDisclosureDialog) {
        AlertDialog(
            onDismissRequest = { showDisclosureDialog = false },
            icon = { Icon(Icons.Outlined.Security, null, tint = tokens.accentBlue) },
            title = { Text("位置情報のバックグラウンド利用について") },
            text = {
                Text(
                    "Sora Home は、アプリを閉じている間も家族グループ内での見守りと自動更新を行うため、バックグラウンドでの位置情報を収集します。\n\n位置情報はあなたの家族グループメンバーのみに表示され、アプリ内のスイッチからいつでも一時停止できます。"
                )
            },
            confirmButton = {
                GlassPrimaryButton(
                    text = "同意して許可へ進む",
                    onClick = {
                        showDisclosureDialog = false
                        scope.launch { preferencesStore.setLocationDisclosureAccepted(true) }
                        foregroundPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { showDisclosureDialog = false }) {
                    Text("今はしない")
                }
            }
        )
    }

    // Second-step background permission dialog
    if (showBackgroundDialog && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        AlertDialog(
            onDismissRequest = { showBackgroundDialog = false },
            title = { Text("「常に許可」で自動更新を有効化") },
            text = {
                Text("バックグラウンドで家族に現在地を自動更新するには、次の画面で「常に許可」を選択してください。")
            },
            confirmButton = {
                GlassPrimaryButton(
                    text = "設定画面へ進む",
                    onClick = {
                        showBackgroundDialog = false
                        backgroundPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                    }
                )
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showBackgroundDialog = false
                        LocationSharingService.start(context, familyId)
                        scope.launch { preferencesStore.setBackgroundSharingActive(true) }
                        onSetSharingEnabled(true)
                    }
                ) {
                    Text("利用中のみで続行")
                }
            }
        )
    }
}
