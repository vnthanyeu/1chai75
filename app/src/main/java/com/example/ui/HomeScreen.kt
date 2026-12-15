package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.TitleFormatter
import com.example.model.PlayerSource
import com.example.model.RepeatMode
import com.example.model.WaveTheme
import com.example.ui.components.ChatPanel
import com.example.ui.components.LiquidAmbientBackground
import com.example.ui.components.LiquidGlassSurface
import com.example.ui.components.PlaylistPopupCard
import com.example.ui.components.VinylVisualizer
import com.example.ui.components.liquidGlassPill
import com.example.ui.theme.GlassIridescentCyan
import com.example.ui.theme.GlassIridescentPink
import com.example.ui.theme.GlassSpecularSoft
import com.example.ui.theme.GlassSpecularStrong
import com.example.ui.theme.LiquidGlassCardBase
import com.example.ui.theme.LiquidGlassControlBase
import com.example.ui.theme.LiquidGlassPopupBase
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.NeonCyanDark
import com.example.ui.theme.NeonCyanSoft
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPinkLight
import com.example.ui.theme.NeonPinkSoft
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonPurpleLight
import com.example.ui.theme.NeonPurpleSoft
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorSoft
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary

@Composable
fun HomeScreen(
    viewModel: PlayerViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val chatState by viewModel.chatState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.onImportOfflineUris(uris)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                PlayerUiEvent.LaunchAudioPicker -> {
                    audioPickerLauncher.launch(arrayOf("audio/*"))
                }
            }
        }
    }

    BackHandler(enabled = uiState.isPlaylistOpen) {
        viewModel.onClosePlaylistPopup()
    }
    BackHandler(enabled = uiState.isChatOpen && !uiState.isPlaylistOpen) {
        viewModel.closeChat()
    }

    fun openExternalUrl(url: String) {
        try {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            viewModel.showToast("Không mở được liên kết.")
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Fluid luminous orbs drifting behind the Liquid Glass surfaces
        LiquidAmbientBackground()

        // Hidden SoundCloud Widget WebView for streaming playlist
        AndroidView(
            factory = { ctx -> viewModel.getSoundCloudWebView(ctx) },
            modifier = Modifier
                .size(1.dp)
                .alpha(0f),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Main Smoked Liquid Glass Card
            LiquidGlassSurface(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 760.dp)
                    .fillMaxWidth(),
                shape = RoundedCornerShape(30.dp),
                baseColor = LiquidGlassCardBase,
                borderWidth = 1.dp,
                shadowElevation = 8.dp,
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    val isWide = maxWidth >= 600.dp
                    val cardMaxHeight = maxHeight

                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        // Top Bar: Online (Home), Offline, Chat, Clear Offline
                        TopActionBar(
                            source = uiState.source,
                            isChatOpen = uiState.isChatOpen,
                            savedOfflineCount = uiState.savedOfflineCount,
                            onOnlineClick = { viewModel.onOnlineClicked() },
                            onOfflineClick = { viewModel.onOfflineClicked() },
                            onChatClick = { viewModel.onChatClicked() },
                            onClearOfflineClick = { viewModel.onClearOfflineTracks() },
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Middle Stage + Controls + Right-side Playlist Popup
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = if (uiState.isChatOpen) {
                                    Arrangement.spacedBy(6.dp)
                                } else {
                                    Arrangement.SpaceBetween
                                },
                            ) {
                                if (uiState.isChatOpen) {
                                    ChatPanel(
                                        chatState = chatState,
                                        isRecordingVoice = uiState.isRecordingVoice,
                                        recordingSeconds = uiState.recordingSeconds,
                                        playingVoiceKey = uiState.playingVoiceKey,
                                        voicePlayProgress = uiState.voicePlayProgress,
                                        voicePlayCurrentSec = uiState.voicePlayCurrentSec,
                                        onNicknameCommit = viewModel::onChatNicknameChanged,
                                        onSendMessage = viewModel::onSendChatText,
                                        onSwitchTab = viewModel::onSwitchChatTab,
                                        onOpenPrivateChat = viewModel::onOpenPrivateChat,
                                        onClosePrivateChat = viewModel::onClosePrivateChat,
                                        onKickUser = viewModel::onKickUser,
                                        onStartRecording = viewModel::startVoiceRecording,
                                        onFinishRecording = viewModel::finishAndSendVoiceRecording,
                                        onCancelRecording = viewModel::cancelVoiceRecording,
                                        onTogglePlayVoice = viewModel::togglePlayVoiceMessage,
                                        onShowToast = viewModel::showToast,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth(),
                                    )

                                    Text(
                                        text = uiState.currentTitle,
                                        style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp),
                                        color = TextMain,
                                        maxLines = 1,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .basicMarquee(),
                                        textAlign = TextAlign.Center,
                                    )
                                } else {
                                    Spacer(modifier = Modifier.height(2.dp))

                                    val vinylSize = (cardMaxHeight * 0.36f).coerceIn(155.dp, 235.dp)
                                    VinylVisualizer(
                                        isPlaying = uiState.isPlaying,
                                        waveTheme = uiState.waveTheme,
                                        modifier = Modifier.size(vinylSize),
                                    )

                                    // Song title inside subtle frosted glass badge
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Text(
                                            text = uiState.currentTitle,
                                            style = MaterialTheme.typography.titleMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.6.sp,
                                            ),
                                            color = TextMain,
                                            maxLines = 1,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 8.dp)
                                                .basicMarquee(),
                                        )
                                        if (uiState.currentArtist.isNotBlank()) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = uiState.currentArtist,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 12.dp),
                                            )
                                        }
                                    }

                                    // 4 Wave Color Theme Dots inside a Liquid Glass capsule
                                    WaveColorBar(
                                        selectedTheme = uiState.waveTheme,
                                        onSelectTheme = viewModel::onSelectWaveTheme,
                                    )
                                }

                                // Progress bar
                                ProgressSection(
                                    progressRatio = uiState.progressRatio,
                                    currentPosMs = uiState.currentPositionMs,
                                    totalTimeText = uiState.totalTimeText,
                                    onSeek = viewModel::onSeekRatio,
                                )

                                // 5 Music Control Buttons + Right-Side Playlist Popup Toggle Button
                                ControlsRow(
                                    isPlaying = uiState.isPlaying,
                                    isShuffle = uiState.isShuffle,
                                    repeatMode = uiState.repeatMode,
                                    isPlaylistOpen = uiState.isPlaylistOpen,
                                    onToggleShuffle = viewModel::onToggleShuffle,
                                    onPrev = viewModel::onPreviousClicked,
                                    onTogglePlay = viewModel::onTogglePlayPause,
                                    onNext = viewModel::onNextClicked,
                                    onCycleRepeat = viewModel::onCycleRepeatMode,
                                    onTogglePlaylist = viewModel::onTogglePlaylistPopup,
                                )
                            }

                            // Scrim to close playlist popup on outside tap
                            if (uiState.isPlaylistOpen) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable(
                                            interactionSource = remember { MutableInteractionSource() },
                                            indication = null,
                                            onClick = { viewModel.onClosePlaylistPopup() },
                                        ),
                                )
                            }

                            // Right-Side Playlist Popup anchored right next to / above the 5 music controls
                            androidx.compose.animation.AnimatedVisibility(
                                visible = uiState.isPlaylistOpen,
                                enter = fadeIn() + scaleIn(
                                    initialScale = 0.88f,
                                    transformOrigin = TransformOrigin(1f, 1f),
                                ),
                                exit = fadeOut() + scaleOut(
                                    targetScale = 0.88f,
                                    transformOrigin = TransformOrigin(1f, 1f),
                                ),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(
                                        bottom = if (isWide) 68.dp else 66.dp,
                                        end = 0.dp,
                                    ),
                            ) {
                                PlaylistPopupCard(
                                    songs = uiState.songs,
                                    currentIndex = uiState.currentIndex,
                                    isPlaying = uiState.isPlaying,
                                    source = uiState.source,
                                    modeLabel = uiState.modeLabel,
                                    trackCounterText = uiState.trackCounterText,
                                    isLoadingOnline = uiState.isLoadingOnline,
                                    onlineError = uiState.onlineError,
                                    onSelectSong = viewModel::onSelectSong,
                                    onAddOfflineMusic = viewModel::onAddMoreOfflineClicked,
                                    onClearOfflineMusic = viewModel::onClearOfflineTracks,
                                    onClose = viewModel::onClosePlaylistPopup,
                                )
                            }
                        }

                        if (!uiState.isChatOpen) {
                            Spacer(modifier = Modifier.height(8.dp))
                            HorizontalDivider(
                                color = Color.White.copy(alpha = 0.08f),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            SocialFooter(
                                onDownloadApk = {
                                    viewModel.showToast("Đang tải bản APK mới nhất...")
                                    openExternalUrl("https://github.com/vnthanyeu/1chai65/releases/latest/download/app-debug.apk")
                                },
                                onOpenFacebook = { openExternalUrl("https://web.facebook.com/qtksnb") },
                                onOpenTikTok = { openExternalUrl("https://www.tiktok.com/@1chai65") },
                                onOpenZalo = { openExternalUrl("https://zalo.me/0987196074") },
                            )
                        }
                    }
                }
            }

            // Bottom Smoked Black Glass Ticker Strip
            Spacer(modifier = Modifier.height(8.dp))
            LiquidGlassSurface(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth(),
                shape = CircleShape,
                baseColor = Color(0xBA0C0D12),
                borderWidth = 0.9.dp,
                shadowElevation = 2.dp,
                accentRim = GlassIridescentPink.copy(alpha = 0.45f),
            ) {
                Text(
                    text = stringResource(R.string.ticker_message),
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary,
                    maxLines = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .basicMarquee(iterations = Int.MAX_VALUE),
                )
            }
        }

        // Floating Liquid Glass Toast Banner
        androidx.compose.animation.AnimatedVisibility(
            visible = uiState.toastMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 22.dp),
        ) {
            LiquidGlassSurface(
                shape = CircleShape,
                baseColor = LiquidGlassPopupBase,
                borderWidth = 1.2.dp,
                shadowElevation = 6.dp,
                accentRim = NeonPink.copy(alpha = 0.8f),
            ) {
                Text(
                    text = uiState.toastMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = TextMain,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                )
            }
        }
    }
}

@Composable
private fun TopActionBar(
    source: PlayerSource,
    isChatOpen: Boolean,
    savedOfflineCount: Int,
    onOnlineClick: () -> Unit,
    onOfflineClick: () -> Unit,
    onChatClick: () -> Unit,
    onClearOfflineClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val onlineActive = source == PlayerSource.ONLINE && !isChatOpen
        TopGlassPillButton(
            label = stringResource(R.string.btn_online),
            icon = Icons.Rounded.Public,
            active = onlineActive,
            accentColor = NeonPink,
            softTextColor = NeonPinkSoft,
            testTag = "online_button",
            onClick = onOnlineClick,
        )

        Spacer(modifier = Modifier.width(6.dp))

        val offlineActive = source == PlayerSource.OFFLINE
        val offlineLabel = when {
            savedOfflineCount > 0 && offlineActive -> "Offline ($savedOfflineCount) +"
            savedOfflineCount > 0 -> "Offline ($savedOfflineCount)"
            else -> stringResource(R.string.btn_offline)
        }
        TopGlassPillButton(
            label = offlineLabel,
            icon = Icons.Rounded.FolderOpen,
            active = offlineActive,
            accentColor = NeonCyanDark,
            softTextColor = NeonCyanSoft,
            testTag = "offline_button",
            onClick = onOfflineClick,
        )

        Spacer(modifier = Modifier.width(6.dp))

        TopGlassPillButton(
            label = stringResource(R.string.btn_chat),
            icon = Icons.AutoMirrored.Rounded.Chat,
            active = isChatOpen,
            accentColor = NeonPurple,
            softTextColor = NeonPurpleSoft,
            testTag = "chat_button",
            onClick = onChatClick,
        )

        if (source == PlayerSource.OFFLINE && savedOfflineCount > 0) {
            Spacer(modifier = Modifier.width(6.dp))
            TopGlassPillButton(
                label = stringResource(R.string.btn_clear_offline),
                icon = Icons.Rounded.DeleteOutline,
                active = false,
                accentColor = StatusError,
                softTextColor = StatusErrorSoft,
                testTag = "clear_offline_button",
                onClick = onClearOfflineClick,
            )
        }
    }
}

@Composable
private fun TopGlassPillButton(
    label: String,
    icon: ImageVector,
    active: Boolean,
    accentColor: Color,
    softTextColor: Color,
    testTag: String,
    onClick: () -> Unit,
) {
    val fillBrush = if (active) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.12f),
                accentColor.copy(alpha = 0.78f),
                accentColor.copy(alpha = 0.56f),
            ),
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xA6161822),
                Color(0xB80E1018),
            ),
        )
    }

    val borderBrush = Brush.linearGradient(
        colors = if (active) {
            listOf(GlassSpecularStrong, accentColor.copy(alpha = 0.6f), Color.Black.copy(alpha = 0.25f))
        } else {
            listOf(GlassSpecularSoft, Color.Black.copy(alpha = 0.32f))
        },
    )

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .then(
                if (active) {
                    Modifier.shadow(3.dp, CircleShape, ambientColor = accentColor, spotColor = accentColor)
                } else {
                    Modifier
                }
            )
            .liquidGlassPill(CircleShape, fillBrush, borderBrush)
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 13.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) TextMain else softTextColor,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (active) TextMain else softTextColor,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun WaveColorBar(
    selectedTheme: WaveTheme,
    onSelectTheme: (WaveTheme) -> Unit,
) {
    Row(
        modifier = Modifier
            .liquidGlassPill(
                shape = CircleShape,
                fillBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xA6161822),
                        Color(0xB80E1018),
                    ),
                ),
                borderBrush = Brush.linearGradient(
                    colors = listOf(GlassSpecularSoft, Color.Black.copy(alpha = 0.32f)),
                ),
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        WaveColorDot(
            selected = selectedTheme == WaveTheme.PINK,
            brush = Brush.linearGradient(listOf(NeonPink, NeonPink)),
            testTag = "wave_color_pink",
            onClick = { onSelectTheme(WaveTheme.PINK) },
        )
        WaveColorDot(
            selected = selectedTheme == WaveTheme.CYAN,
            brush = Brush.linearGradient(listOf(NeonCyan, NeonCyan)),
            testTag = "wave_color_cyan",
            onClick = { onSelectTheme(WaveTheme.CYAN) },
        )
        WaveColorDot(
            selected = selectedTheme == WaveTheme.RAINBOW,
            brush = Brush.sweepGradient(
                listOf(
                    Color(0xFFFF2E88),
                    Color(0xFFFACC15),
                    Color(0xFF00F5D4),
                    Color(0xFFA855F7),
                    Color(0xFFFF2E88),
                )
            ),
            testTag = "wave_color_rainbow",
            onClick = { onSelectTheme(WaveTheme.RAINBOW) },
        )
        WaveColorDot(
            selected = selectedTheme == WaveTheme.WHITE,
            brush = Brush.linearGradient(listOf(Color.White, Color.White)),
            testTag = "wave_color_white",
            onClick = { onSelectTheme(WaveTheme.WHITE) },
        )
    }
}

@Composable
private fun WaveColorDot(
    selected: Boolean,
    brush: Brush,
    testTag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(28.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(if (selected) 20.dp else 16.dp)
                .clip(CircleShape)
                .background(brush)
                .border(
                    width = 2.dp,
                    color = if (selected) TextMain else TextMain.copy(alpha = 0.35f),
                    shape = CircleShape,
                ),
        )
    }
}

@Composable
private fun ProgressSection(
    progressRatio: Float,
    currentPosMs: Long,
    totalTimeText: String,
    onSeek: (Float) -> Unit,
) {
    var trackWidthPx by remember { mutableFloatStateOf(1f) }
    val clamped = progressRatio.coerceIn(0f, 1f)

    Column(modifier = Modifier.fillMaxWidth()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
                .onSizeChanged { trackWidthPx = it.width.toFloat().coerceAtLeast(1f) }
                .pointerInput(Unit) {
                    detectTapGestures { offset ->
                        onSeek((offset.x / trackWidthPx).coerceIn(0f, 1f))
                    }
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        onSeek((change.position.x / trackWidthPx).coerceIn(0f, 1f))
                    }
                }
                .testTag("progress_bar"),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.09f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.10f), CircleShape),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(clamped)
                        .height(7.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(NeonPink, NeonPinkLight, NeonCyan.copy(alpha = 0.85f)),
                            )
                        ),
                )
            }
            val thumbOffsetDp = with(androidx.compose.ui.platform.LocalDensity.current) {
                ((trackWidthPx * clamped) - 7.dp.toPx()).coerceAtLeast(0f).toDp()
            }
            Box(
                modifier = Modifier
                    .offset(x = thumbOffsetDp)
                    .size(14.dp)
                    .shadow(2.dp, CircleShape, ambientColor = NeonPink, spotColor = NeonCyan)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            colors = listOf(Color.White, Color(0xFFE2F5FF)),
                        )
                    )
                    .border(1.dp, Color.White, CircleShape),
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = TitleFormatter.formatPlaybackMs(currentPosMs),
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )
            Text(
                text = totalTimeText,
                style = MaterialTheme.typography.labelSmall,
                color = TextMuted,
            )
        }
    }
}

@Composable
private fun ControlsRow(
    isPlaying: Boolean,
    isShuffle: Boolean,
    repeatMode: RepeatMode,
    isPlaylistOpen: Boolean,
    onToggleShuffle: () -> Unit,
    onPrev: () -> Unit,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onCycleRepeat: () -> Unit,
    onTogglePlaylist: () -> Unit,
) {
    // Controls dock inside a balanced frosted smoked glass pill bar
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlassPill(
                shape = CircleShape,
                fillBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xB0151722),
                        Color(0xC20D0F18),
                    ),
                ),
                borderBrush = Brush.linearGradient(
                    colors = listOf(GlassSpecularStrong, Color.Black.copy(alpha = 0.3f)),
                ),
            )
            .padding(horizontal = 6.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 1. Shuffle
            ModeControlButton(
                icon = Icons.Rounded.Shuffle,
                contentDescription = stringResource(R.string.cd_shuffle),
                active = isShuffle,
                badgeText = null,
                testTag = "shuffle_button",
                onClick = onToggleShuffle,
            )

            // 2. Previous
            CircleControlButton(
                icon = Icons.Rounded.SkipPrevious,
                contentDescription = stringResource(R.string.cd_previous),
                testTag = "prev_button",
                onClick = onPrev,
            )

            // 3. Smoked Liquid Glass Play / Pause Orb
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .shadow(5.dp, CircleShape, ambientColor = Color.Black, spotColor = NeonPink)
                    .clip(CircleShape)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.16f),
                                NeonPink,
                                Color(0xFFD41E68),
                            ),
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                GlassSpecularStrong,
                                NeonPink.copy(alpha = 0.72f),
                                Color.Black.copy(alpha = 0.25f),
                            ),
                        ),
                        shape = CircleShape,
                    )
                    .clickable(onClick = onTogglePlay)
                    .testTag("play_pause_button"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.cd_play_pause),
                    tint = TextMain,
                    modifier = Modifier.size(30.dp),
                )
            }

            // 4. Next
            CircleControlButton(
                icon = Icons.Rounded.SkipNext,
                contentDescription = stringResource(R.string.cd_next),
                testTag = "next_button",
                onClick = onNext,
            )

            // 5. Repeat
            ModeControlButton(
                icon = Icons.Rounded.Repeat,
                contentDescription = stringResource(R.string.cd_repeat),
                active = repeatMode != RepeatMode.OFF,
                badgeText = if (repeatMode == RepeatMode.ONE) "1" else null,
                testTag = "repeat_button",
                onClick = onCycleRepeat,
            )

            // Right-side Playlist popup button next to the 5 music controls
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .liquidGlassPill(
                        shape = CircleShape,
                        fillBrush = if (isPlaylistOpen) {
                            Brush.verticalGradient(
                                colors = listOf(NeonPink.copy(alpha = 0.34f), Color(0xBA14121C)),
                            )
                        } else {
                            Brush.verticalGradient(
                                colors = listOf(Color(0xB4191B26), Color(0xC410121A)),
                            )
                        },
                        borderBrush = Brush.linearGradient(
                            colors = if (isPlaylistOpen) {
                                listOf(GlassSpecularStrong, NeonPink.copy(alpha = 0.7f))
                            } else {
                                listOf(GlassSpecularSoft, Color.Black.copy(alpha = 0.32f))
                            },
                        ),
                    )
                    .clickable(onClick = onTogglePlaylist)
                    .testTag("playlist_button"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = stringResource(R.string.cd_playlist),
                    tint = if (isPlaylistOpen) TextMain else TextSecondary,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}

@Composable
private fun CircleControlButton(
    icon: ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(44.dp)
            .liquidGlassPill(
                shape = CircleShape,
                fillBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xB4191B26),
                        Color(0xC410121A),
                    ),
                ),
                borderBrush = Brush.linearGradient(
                    colors = listOf(GlassSpecularSoft, Color.Black.copy(alpha = 0.32f)),
                ),
            )
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = TextMain,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun ModeControlButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    badgeText: String?,
    testTag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .then(
                if (active) {
                    Modifier
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.22f),
                                    NeonPink.copy(alpha = 0.28f),
                                ),
                            )
                        )
                        .border(1.dp, NeonPink.copy(alpha = 0.65f), CircleShape)
                } else {
                    Modifier
                }
            )
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (active) NeonPinkSoft else TextMuted,
            modifier = Modifier.size(19.dp),
        )
        if (badgeText != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp, end = 4.dp)
                    .size(13.dp)
                    .clip(CircleShape)
                    .background(NeonPink),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    color = TextMain,
                )
            }
        }
    }
}

@Composable
private fun SocialFooter(
    onDownloadApk: () -> Unit,
    onOpenFacebook: () -> Unit,
    onOpenTikTok: () -> Unit,
    onOpenZalo: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SocialChip(
            label = stringResource(R.string.social_apk),
            showDownloadIcon = true,
            testTag = "social_apk_button",
            onClick = onDownloadApk,
        )
        Spacer(modifier = Modifier.width(6.dp))
        SocialChip(
            label = stringResource(R.string.social_facebook),
            showDownloadIcon = false,
            testTag = "social_facebook_button",
            onClick = onOpenFacebook,
        )
        Spacer(modifier = Modifier.width(6.dp))
        SocialChip(
            label = stringResource(R.string.social_tiktok),
            showDownloadIcon = false,
            testTag = "social_tiktok_button",
            onClick = onOpenTikTok,
        )
        Spacer(modifier = Modifier.width(6.dp))
        SocialChip(
            label = stringResource(R.string.social_zalo),
            showDownloadIcon = false,
            testTag = "social_zalo_button",
            onClick = onOpenZalo,
        )
    }
}

@Composable
private fun SocialChip(
    label: String,
    showDownloadIcon: Boolean,
    testTag: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .liquidGlassPill(
                shape = CircleShape,
                fillBrush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xA6161822),
                        Color(0xBA0E1018),
                    ),
                ),
                borderBrush = Brush.linearGradient(
                    colors = listOf(GlassSpecularSoft, Color.Black.copy(alpha = 0.32f)),
                ),
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 11.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (showDownloadIcon) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    tint = TextSecondary,
                    modifier = Modifier.size(13.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = TextSecondary,
            )
        }
    }
}
