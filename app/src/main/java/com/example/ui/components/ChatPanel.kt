package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.audio.TitleFormatter
import com.example.chat.ChatUiState
import com.example.chat.YahooEmoticons
import com.example.model.ChatMessage
import com.example.model.ChatStatus
import com.example.model.OnlineUser
import com.example.model.VoiceNote
import com.example.ui.theme.AdminGold
import com.example.ui.theme.CardSolid
import com.example.ui.theme.GlassIridescentCyan
import com.example.ui.theme.GlassSpecularSoft
import com.example.ui.theme.LiquidGlassChatBase
import com.example.ui.theme.NeonPink
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.NeonPurpleLight
import com.example.ui.theme.NeonPurpleSoft
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusErrorSoft
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceOverlay
import com.example.ui.theme.TextMain
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val NickPalette = listOf(
    Color(0xFFFF85B8),
    Color(0xFF67E8F9),
    Color(0xFFFDE047),
    Color(0xFFC4B5FD),
    Color(0xFF86EFAC),
    Color(0xFFFDBA74),
    Color(0xFFF9A8D4),
    Color(0xFF7DD3FC),
)

private fun nickColor(name: String): Color {
    var h = 0u
    for (ch in name) {
        h = h * 31u + ch.code.toUInt()
    }
    return NickPalette[(h % NickPalette.size.toUInt()).toInt()]
}

@Composable
fun ChatPanel(
    chatState: ChatUiState,
    isRecordingVoice: Boolean,
    recordingSeconds: Float,
    playingVoiceKey: String?,
    voicePlayProgress: Float,
    voicePlayCurrentSec: Float,
    onNicknameCommit: (String) -> Unit,
    onSendMessage: (String) -> Unit,
    onSwitchTab: (String) -> Unit,
    onOpenPrivateChat: (peerId: String, peerName: String) -> Unit,
    onClosePrivateChat: (peerId: String) -> Unit,
    onKickUser: (peerId: String, peerName: String) -> Unit,
    onStartRecording: () -> Unit,
    onFinishRecording: () -> Unit,
    onCancelRecording: () -> Unit,
    onTogglePlayVoice: (ChatMessage) -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var messageInput by remember { mutableStateOf("") }
    var nickInput by remember(chatState.myNick) { mutableStateOf(chatState.myNick) }
    var showEmoticons by remember { mutableStateOf(false) }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onStartRecording()
        } else {
            onShowToast("Bạn chưa cho phép dùng micro")
        }
    }

    val activeThread = chatState.privateThreads.find { it.peerId == chatState.activeChatId }
    val activeMessages = activeThread?.messages ?: chatState.roomMessages
    val listState = rememberLazyListState()

    LaunchedEffect(activeMessages.size, chatState.activeChatId) {
        if (activeMessages.isNotEmpty()) {
            listState.scrollToItem(activeMessages.lastIndex)
        }
    }

    LiquidGlassSurface(
        modifier = modifier.testTag("chat_panel"),
        shape = RoundedCornerShape(20.dp),
        baseColor = LiquidGlassChatBase,
        borderWidth = 1.dp,
        shadowElevation = 6.dp,
        accentRim = NeonPurpleLight.copy(alpha = 0.26f),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                NeonPurple.copy(alpha = 0.28f),
                                Color(0xB011131D),
                                Color(0xBA0B0D14),
                            )
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val dotColor = when (chatState.status) {
                    ChatStatus.CONNECTED -> StatusOnline
                    ChatStatus.ERROR -> StatusError
                    ChatStatus.CONNECTING -> TextMuted
                }
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
                Text(
                    text = stringResource(R.string.chat_room_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = TextMain,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                if (chatState.isAdmin) {
                    Text(
                        text = "👑 Admin",
                        style = MaterialTheme.typography.labelSmall,
                        color = AdminGold,
                    )
                }
                Text(
                    text = "${chatState.onlineUsers.size} online",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFE9D5FF),
                )
            }

            // Tabs (if any private chats exist)
            if (chatState.privateThreads.isNotEmpty()) {
                val onlineIds = remember(chatState.onlineUsers) { chatState.onlineUsers.map { it.id }.toSet() }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.25f))
                        .horizontalScroll(rememberScrollState())
                        .padding(start = 6.dp, end = 6.dp, top = 5.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    ChatTabChip(
                        label = "🌐 Phòng chung",
                        isActive = chatState.activeChatId == ChatUiState.ROOM_CHAT_ID,
                        isOffline = false,
                        unreadCount = 0,
                        closable = false,
                        onClick = { onSwitchTab(ChatUiState.ROOM_CHAT_ID) },
                        onClose = {},
                    )
                    chatState.privateThreads.forEach { thread ->
                        ChatTabChip(
                            label = "💬 ${thread.peerName}",
                            isActive = chatState.activeChatId == thread.peerId,
                            isOffline = !onlineIds.contains(thread.peerId),
                            unreadCount = thread.unreadCount,
                            closable = true,
                            onClick = { onSwitchTab(thread.peerId) },
                            onClose = { onClosePrivateChat(thread.peerId) },
                        )
                    }
                }
            }

            // Body: messages + online users sidebar
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
            ) {
                val sidebarWidth = if (maxWidth < 400.dp) 92.dp else 118.dp
                Row(modifier = Modifier.fillMaxSize()) {
                    // Left: messages list
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        items(activeMessages, key = { it.key }) { msg ->
                            ChatMessageRow(
                                message = msg,
                                isPlayingVoice = playingVoiceKey == msg.key,
                                voicePlayProgress = if (playingVoiceKey == msg.key) voicePlayProgress else 0f,
                                voicePlayCurrentSec = if (playingVoiceKey == msg.key) voicePlayCurrentSec else 0f,
                                onTogglePlayVoice = { onTogglePlayVoice(msg) },
                            )
                        }
                    }

                    // Right sidebar: Online users
                    Column(
                        modifier = Modifier
                            .width(sidebarWidth)
                            .fillMaxHeight()
                            .border(width = 1.dp, color = NeonPurple.copy(alpha = 0.3f))
                            .background(Color.Black.copy(alpha = 0.22f)),
                    ) {
                        Text(
                            text = stringResource(R.string.chat_online_users).uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp,
                            ),
                            color = Color(0xFFC4B5FD),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        )
                        HorizontalDivider(color = SurfaceBorder)
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(vertical = 4.dp),
                        ) {
                            items(chatState.onlineUsers, key = { it.id }) { user ->
                                OnlineUserRow(
                                    user = user,
                                    isAdminViewer = chatState.isAdmin,
                                    onPrivateChat = { onOpenPrivateChat(user.id, user.name) },
                                    onKick = { onKickUser(user.id, user.name) },
                                )
                            }
                        }
                    }
                }
            }

            // Yahoo Emoticons Picker
            AnimatedVisibility(visible = showEmoticons) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 150.dp)
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    shape = RoundedCornerShape(14.dp),
                    color = CardSolid.copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, GlassSpecularSoft),
                ) {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(minSize = 36.dp),
                        contentPadding = PaddingValues(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        items(YahooEmoticons.emoticonList) { (code, emoji) ->
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        messageInput = if (messageInput.isEmpty() || messageInput.endsWith(" ")) {
                                            "$messageInput$code "
                                        } else {
                                            "$messageInput $code "
                                        }
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(text = emoji, fontSize = 18.sp)
                            }
                        }
                    }
                }
            }

            // Full-width Input bar so Yahoo Emoticons and Voice Mic buttons never crowd or touch
            HorizontalDivider(color = SurfaceBorder)
            if (isRecordingVoice) {
                RecordingBar(
                    seconds = recordingSeconds,
                    onCancel = onCancelRecording,
                    onSend = onFinishRecording,
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.24f))
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Nick input
                    BasicTextField(
                        value = nickInput,
                        onValueChange = { nickInput = it.take(16) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(
                            color = Color(0xFFF0ABFC),
                            fontWeight = FontWeight.SemiBold,
                        ),
                        cursorBrush = SolidColor(NeonPurpleLight),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(
                            onDone = { onNicknameCommit(nickInput) },
                        ),
                        modifier = Modifier
                            .width(64.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SurfaceOverlay)
                            .border(1.dp, GlassSpecularSoft, RoundedCornerShape(10.dp))
                            .padding(horizontal = 7.dp, vertical = 8.dp)
                            .testTag("chat_nick_input"),
                        decorationBox = { inner ->
                            if (nickInput.isEmpty()) {
                                Text(
                                    text = stringResource(R.string.chat_nick_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted,
                                )
                            }
                            inner()
                        },
                    )

                    // Message input
                    BasicTextField(
                        value = messageInput,
                        onValueChange = { messageInput = it.take(300) },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodySmall.copy(color = TextMain),
                        cursorBrush = SolidColor(NeonPurpleLight),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (messageInput.isNotBlank()) {
                                    onSendMessage(messageInput)
                                    messageInput = ""
                                    showEmoticons = false
                                }
                            },
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(SurfaceOverlay)
                            .border(1.dp, GlassSpecularSoft, RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 8.dp)
                            .testTag("chat_message_input"),
                        decorationBox = { inner ->
                            if (messageInput.isEmpty()) {
                                Text(
                                    text = if (activeThread != null) {
                                        "Nhắn riêng ${activeThread.peerName}..."
                                    } else {
                                        stringResource(R.string.chat_input_hint)
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            inner()
                        },
                    )

                    // Yahoo Emoticon button
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (showEmoticons) Color(0x33FDE047) else SurfaceOverlay,
                            )
                            .border(
                                width = 1.dp,
                                color = if (showEmoticons) Color(0xAAFDE047) else Color(0x4DFDE047),
                                shape = RoundedCornerShape(10.dp),
                            )
                            .clickable { showEmoticons = !showEmoticons }
                            .testTag("chat_emo_button"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EmojiEmotions,
                            contentDescription = stringResource(R.string.cd_emoticon),
                            tint = Color(0xFFFDE047),
                            modifier = Modifier.size(18.dp),
                        )
                    }

                    // Explicit extra separation so Yahoo Emoticons and Voice Mic never touch
                    Spacer(modifier = Modifier.width(2.dp))

                    // Send or Mic button
                    if (messageInput.isNotBlank()) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(NeonPink)
                                .border(1.dp, Color.White.copy(alpha = 0.28f), CircleShape)
                                .clickable {
                                    onSendMessage(messageInput)
                                    messageInput = ""
                                    showEmoticons = false
                                }
                                .testTag("chat_send_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = stringResource(R.string.chat_send),
                                tint = TextMain,
                                modifier = Modifier.size(17.dp),
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(SurfaceOverlay)
                                .border(1.dp, GlassSpecularSoft, CircleShape)
                                .clickable {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.RECORD_AUDIO,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        onStartRecording()
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                                .testTag("chat_mic_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mic,
                                contentDescription = stringResource(R.string.cd_mic),
                                tint = TextMain,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatTabChip(
    label: String,
    isActive: Boolean,
    isOffline: Boolean,
    unreadCount: Int,
    closable: Boolean,
    onClick: () -> Unit,
    onClose: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
        color = if (isActive) NeonPurple.copy(alpha = 0.52f) else SurfaceOverlay,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = when {
                    isActive -> TextMain
                    isOffline -> TextMuted
                    else -> TextSecondary
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (unreadCount > 0) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(StatusError)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                ) {
                    Text(
                        text = unreadCount.toString(),
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                        color = TextMain,
                    )
                }
            }
            if (closable) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close),
                    tint = TextSecondary,
                    modifier = Modifier
                        .size(14.dp)
                        .clickable(onClick = onClose),
                )
            }
        }
    }
}

@Composable
private fun OnlineUserRow(
    user: OnlineUser,
    isAdminViewer: Boolean,
    onPrivateChat: () -> Unit,
    onKick: () -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (!user.isMe) Modifier.clickable { menuExpanded = true } else Modifier)
                .padding(horizontal = 7.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(StatusOnline),
            )
            if (user.isAdmin) {
                Text(text = "👑", fontSize = 10.sp)
            }
            Text(
                text = user.name,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = if (user.isMe) FontWeight.Bold else FontWeight.Normal,
                ),
                color = if (user.isMe) TextMain else TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (!user.isMe) {
            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = CardSolid,
            ) {
                DropdownMenuItem(
                    text = { Text("💬 Chat riêng (${user.name})", color = TextMain) },
                    onClick = {
                        menuExpanded = false
                        onPrivateChat()
                    },
                )
                if (isAdminViewer) {
                    DropdownMenuItem(
                        text = { Text("🚫 Đuổi", color = StatusErrorSoft) },
                        onClick = {
                            menuExpanded = false
                            onKick()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatMessageRow(
    message: ChatMessage,
    isPlayingVoice: Boolean,
    voicePlayProgress: Float,
    voicePlayCurrentSec: Float,
    onTogglePlayVoice: () -> Unit,
) {
    if (message.isSystem) {
        Text(
            text = message.text,
            style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
            color = TextMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
        )
        return
    }

    val timeStr = remember(message.timestampMs) {
        SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(message.timestampMs))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val voice = message.voiceNote
        if (voice != null) {
            Text(
                text = "$timeStr ",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = Color(0xFF64748B),
            )
            Text(
                text = (if (message.isAdmin) "👑 " else "") + message.senderName + ": ",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = nickColor(message.senderName),
            )
            VoiceBubble(
                voice = voice,
                isMine = message.isMine,
                isPlaying = isPlayingVoice,
                progressRatio = voicePlayProgress,
                currentSec = voicePlayCurrentSec,
                onClick = onTogglePlayVoice,
            )
        } else {
            val formattedBody = remember(message.text) {
                YahooEmoticons.formatMessageWithEmoticons(message.text)
            }
            Text(
                text = androidx.compose.ui.text.buildAnnotatedString {
                    pushStyle(
                        androidx.compose.ui.text.SpanStyle(
                            color = Color(0xFF64748B),
                            fontSize = 10.sp,
                        )
                    )
                    append("$timeStr ")
                    pop()
                    pushStyle(
                        androidx.compose.ui.text.SpanStyle(
                            color = nickColor(message.senderName),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                        )
                    )
                    append((if (message.isAdmin) "👑 " else "") + message.senderName + ": ")
                    pop()
                    pushStyle(
                        androidx.compose.ui.text.SpanStyle(
                            color = if (message.isMine) TextMain else TextSecondary,
                            fontSize = 12.5.sp,
                        )
                    )
                    append(formattedBody)
                    pop()
                },
                lineHeight = 18.sp,
            )
        }
    }
}

@Composable
private fun VoiceBubble(
    voice: VoiceNote,
    isMine: Boolean,
    isPlaying: Boolean,
    progressRatio: Float,
    currentSec: Float,
    onClick: () -> Unit,
) {
    val bgBrush = if (isMine) {
        Brush.horizontalGradient(listOf(NeonPurple, NeonPink))
    } else {
        Brush.horizontalGradient(listOf(NeonPurple.copy(alpha = 0.6f), NeonPink.copy(alpha = 0.4f)))
    }
    val bars = 24
    val activeBars = (progressRatio * bars).toInt()

    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bgBrush)
            .clickable(onClick = onClick)
            .padding(start = 4.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(CircleShape)
                .background(TextMain),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = NeonPurple,
                modifier = Modifier.size(16.dp),
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            modifier = Modifier.height(20.dp),
        ) {
            for (i in 0 until bars) {
                val lv = if (voice.waveformDigits.length >= 8) {
                    val idx = (i * voice.waveformDigits.length) / bars
                    voice.waveformDigits[idx].digitToIntOrNull() ?: 4
                } else {
                    3 + (i * 7) % 5
                }
                Box(
                    modifier = Modifier
                        .width(2.5.dp)
                        .height((4 + lv * 2).dp)
                        .background(
                            color = if (isPlaying && i < activeBars) TextMain else TextMain.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(1.dp),
                        ),
                )
            }
        }
        Text(
            text = TitleFormatter.formatSeconds(if (isPlaying) currentSec else voice.durationSec),
            style = MaterialTheme.typography.labelSmall,
            color = TextMain,
        )
    }
}

@Composable
private fun RecordingBar(
    seconds: Float,
    onCancel: () -> Unit,
    onSend: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.35f))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(StatusError),
        )
        Text(
            text = TitleFormatter.formatSeconds(seconds),
            style = MaterialTheme.typography.labelMedium,
            color = TextMain,
        )
        Text(
            text = "Đang ghi âm...",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = onCancel,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(SurfaceOverlay)
                .testTag("voice_cancel_button"),
        ) {
            Icon(
                imageVector = Icons.Rounded.Delete,
                contentDescription = "Hủy ghi âm",
                tint = StatusErrorSoft,
                modifier = Modifier.size(18.dp),
            )
        }
        IconButton(
            onClick = onSend,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(NeonPink)
                .testTag("voice_send_button"),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Send,
                contentDescription = "Gửi tin nhắn thoại",
                tint = TextMain,
                modifier = Modifier.size(17.dp),
            )
        }
    }
}
