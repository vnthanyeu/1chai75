package com.example.model

enum class PlayerSource {
    ONLINE,
    OFFLINE,
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE,
}

enum class WaveTheme {
    PINK,
    CYAN,
    RAINBOW,
    WHITE,
}

data class Song(
    val id: String,
    val title: String,
    val fullTitle: String,
    val artist: String,
    val durationText: String,
    val durationMs: Long,
    val isSoundCloud: Boolean,
    val scIndex: Int = 0,
    val localPath: String? = null,
    val isLoadedMeta: Boolean = false,
)

enum class ChatStatus {
    CONNECTING,
    CONNECTED,
    ERROR,
}

data class VoiceNote(
    val dataUri: String,
    val durationSec: Float,
    val waveformDigits: String,
)

data class ChatMessage(
    val key: String,
    val senderId: String,
    val senderName: String,
    val text: String,
    val timestampMs: Long,
    val isAdmin: Boolean = false,
    val isSystem: Boolean = false,
    val isMine: Boolean = false,
    val voiceNote: VoiceNote? = null,
)

data class OnlineUser(
    val id: String,
    val name: String,
    val lastSeenMs: Long,
    val isAdmin: Boolean = false,
    val isMe: Boolean = false,
)

data class PrivateChatThread(
    val peerId: String,
    val peerName: String,
    val messages: List<ChatMessage> = emptyList(),
    val unreadCount: Int = 0,
)
