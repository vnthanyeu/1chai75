package com.example.ui

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.OfflineMusicStore
import com.example.audio.SoundCloudBridge
import com.example.audio.SoundCloudListener
import com.example.audio.TitleFormatter
import com.example.chat.ChatUiState
import com.example.chat.FirebaseChatClient
import com.example.chat.VoiceAudioHelper
import com.example.model.ChatMessage
import com.example.model.PlayerSource
import com.example.model.RepeatMode
import com.example.model.Song
import com.example.model.WaveTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

data class PlayerUiState(
    val source: PlayerSource = PlayerSource.ONLINE,
    val isChatOpen: Boolean = false,
    val isPlaylistOpen: Boolean = false,
    val songs: List<Song> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isShuffle: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val waveTheme: WaveTheme = WaveTheme.PINK,
    val progressRatio: Float = 0f,
    val currentPositionMs: Long = 0L,
    val totalDurationMs: Long = 0L,
    val currentTitle: String = "ĐANG TẢI PLAYLIST...",
    val currentArtist: String = "",
    val totalTimeText: String = "00:00",
    val savedOfflineCount: Int = 0,
    val isLoadingOnline: Boolean = true,
    val onlineError: String? = null,
    val toastMessage: String? = null,
    val isRecordingVoice: Boolean = false,
    val recordingSeconds: Float = 0f,
    val playingVoiceKey: String? = null,
    val voicePlayProgress: Float = 0f,
    val voicePlayCurrentSec: Float = 0f,
) {
    val currentSong: Song? get() = songs.getOrNull(currentIndex)
    val trackCounterText: String
        get() = if (songs.isEmpty()) "0 / 0" else "${currentIndex + 1} / ${songs.size}"
    val modeLabel: String
        get() {
            val parts = mutableListOf<String>()
            if (isShuffle) parts.add("Ngẫu nhiên")
            if (repeatMode == RepeatMode.ALL) parts.add("Lặp tất cả")
            if (repeatMode == RepeatMode.ONE) parts.add("Lặp 1 bài")
            return if (parts.isEmpty()) "Tuần tự" else parts.joinToString(" • ")
        }
}

sealed interface PlayerUiEvent {
    data object LaunchAudioPicker : PlayerUiEvent
}

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<PlayerUiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<PlayerUiEvent> = _events.asSharedFlow()

    private var onlineSongs: List<Song> = emptyList()
    private var onlineIndex: Int = 0
    private var offlineSongs: List<Song> = emptyList()
    private var toastJob: Job? = null
    private var musicHeldByVoice = false

    private val offlineStore = OfflineMusicStore(
        context = application,
        scope = viewModelScope,
        onProgress = { ratio, curMs, durMs ->
            if (_uiState.value.source == PlayerSource.OFFLINE) {
                val formattedTotal = TitleFormatter.formatMs(durMs)
                _uiState.update { state ->
                    val updatedSongs = state.songs.mapIndexed { idx, song ->
                        if (idx == state.currentIndex && durMs > 0L) {
                            song.copy(durationMs = durMs, durationText = formattedTotal)
                        } else {
                            song
                        }
                    }
                    state.copy(
                        songs = updatedSongs,
                        progressRatio = ratio,
                        currentPositionMs = curMs,
                        totalDurationMs = durMs,
                        totalTimeText = if (durMs > 0L) formattedTotal else state.totalTimeText,
                    )
                }
            }
        },
        onCompletion = {
            if (_uiState.value.source == PlayerSource.OFFLINE) {
                handleSongEnded()
            }
        },
        onError = { msg -> showToast(msg) },
    )

    private val soundCloudListener = object : SoundCloudListener {
        override fun onSoundsReady(songs: List<Song>) {
            onlineSongs = songs
            if (_uiState.value.source == PlayerSource.ONLINE) {
                _uiState.update {
                    it.copy(
                        songs = songs,
                        isLoadingOnline = false,
                        onlineError = null,
                    )
                }
                if (songs.isNotEmpty()) {
                    loadSong(0, autoPlay = false)
                }
            }
        }

        override fun onSoundsMetadataUpdated(songs: List<Song>) {
            if (songs.isEmpty()) return
            val merged = onlineSongs.mapIndexed { idx, old ->
                val fresh = songs.getOrNull(idx)
                if (fresh != null && fresh.isLoadedMeta) fresh else old
            }
            onlineSongs = merged
            if (_uiState.value.source == PlayerSource.ONLINE) {
                val cur = merged.getOrNull(_uiState.value.currentIndex)
                _uiState.update { state ->
                    state.copy(
                        songs = merged,
                        currentTitle = cur?.title ?: state.currentTitle,
                        currentArtist = cur?.artist ?: state.currentArtist,
                        totalDurationMs = cur?.durationMs ?: state.totalDurationMs,
                        totalTimeText = cur?.durationText ?: state.totalTimeText,
                    )
                }
            }
        }

        override fun onCurrentSoundMeta(
            index: Int,
            title: String,
            fullTitle: String,
            artist: String,
            durationMs: Long,
        ) {
            val durText = TitleFormatter.formatMs(durationMs)
            val updatedOnline = onlineSongs.mapIndexed { idx, song ->
                if (idx == index) {
                    song.copy(
                        title = title,
                        fullTitle = fullTitle,
                        artist = artist,
                        durationMs = durationMs,
                        durationText = durText,
                        isLoadedMeta = true,
                    )
                } else {
                    song
                }
            }
            onlineSongs = updatedOnline
            if (_uiState.value.source == PlayerSource.ONLINE) {
                _uiState.update { state ->
                    if (state.currentIndex == index) {
                        state.copy(
                            songs = updatedOnline,
                            currentTitle = title,
                            currentArtist = artist,
                            totalDurationMs = durationMs,
                            totalTimeText = durText,
                        )
                    } else {
                        state.copy(songs = updatedOnline)
                    }
                }
            }
        }

        override fun onPlayProgress(relativePosition: Float, currentPositionMs: Long) {
            if (_uiState.value.source == PlayerSource.ONLINE) {
                _uiState.update {
                    it.copy(
                        progressRatio = relativePosition,
                        currentPositionMs = currentPositionMs,
                    )
                }
            }
        }

        override fun onPlaybackStarted() {
            if (_uiState.value.source == PlayerSource.ONLINE) {
                _uiState.update { it.copy(isPlaying = true) }
            }
        }

        override fun onPlaybackPaused() {
            if (_uiState.value.source == PlayerSource.ONLINE) {
                _uiState.update { it.copy(isPlaying = false) }
            }
        }

        override fun onTrackFinished() {
            if (_uiState.value.source == PlayerSource.ONLINE) {
                handleSongEnded()
            }
        }

        override fun onWidgetError(message: String) {
            if (_uiState.value.source == PlayerSource.ONLINE) {
                _uiState.update { it.copy(isLoadingOnline = false, onlineError = message) }
            }
        }
    }

    val soundCloudBridge = SoundCloudBridge(soundCloudListener)

    private val chatClient = FirebaseChatClient(
        context = application,
        scope = viewModelScope,
        onToast = { showToast(it) },
        onKickedSelf = { closeChatInternal() },
    )
    val chatState: StateFlow<ChatUiState> = chatClient.state

    private val voiceHelper = VoiceAudioHelper(application, viewModelScope)

    init {
        viewModelScope.launch {
            offlineSongs = offlineStore.loadSavedTracks()
            _uiState.update { it.copy(savedOfflineCount = offlineSongs.size) }
        }
    }

    fun getSoundCloudWebView(context: Context) = soundCloudBridge.createOrGetWebView(context)

    /**
     * Bấm vào nút Online -> quay về Trang chủ (đóng Chat & đóng Playlist popup),
     * nếu đang ở Offline thì chuyển về chế độ nhạc Online.
     */
    fun onOnlineClicked() {
        val wasOffline = _uiState.value.source == PlayerSource.OFFLINE
        if (_uiState.value.isChatOpen) {
            closeChatInternal()
        }
        _uiState.update { it.copy(isPlaylistOpen = false) }

        if (wasOffline) {
            stopPlayback()
            _uiState.update {
                it.copy(
                    source = PlayerSource.ONLINE,
                    songs = onlineSongs,
                    progressRatio = 0f,
                    currentPositionMs = 0L,
                )
            }
            if (onlineSongs.isNotEmpty()) {
                loadSong(onlineIndex.coerceIn(0, onlineSongs.lastIndex), autoPlay = false)
            } else {
                _uiState.update {
                    it.copy(
                        currentIndex = 0,
                        currentTitle = "ĐANG TẢI PLAYLIST...",
                        currentArtist = "",
                        totalTimeText = "00:00",
                    )
                }
            }
            showToast("Đã chuyển sang nhạc online")
        }
    }

    fun onOfflineClicked() {
        if (_uiState.value.isChatOpen) {
            closeChatInternal()
        }
        if (_uiState.value.source == PlayerSource.OFFLINE) {
            _events.tryEmit(PlayerUiEvent.LaunchAudioPicker)
        } else if (offlineSongs.isNotEmpty()) {
            enterOfflineMode(startIndex = 0, autoPlay = true)
            showToast("Đã mở ${offlineSongs.size} bài offline đã lưu")
        } else {
            _events.tryEmit(PlayerUiEvent.LaunchAudioPicker)
        }
    }

    fun onAddMoreOfflineClicked() {
        _events.tryEmit(PlayerUiEvent.LaunchAudioPicker)
    }

    fun onImportOfflineUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            val prevCount = offlineSongs.size
            offlineSongs = offlineStore.importAudioUris(uris)
            _uiState.update { it.copy(savedOfflineCount = offlineSongs.size) }
            if (offlineSongs.isNotEmpty()) {
                val startIdx = prevCount.coerceIn(0, offlineSongs.lastIndex)
                enterOfflineMode(startIndex = startIdx, autoPlay = true)
                showToast("Đã lưu thêm ${uris.size} bài • tổng ${offlineSongs.size} bài offline")
            }
        }
    }

    fun onClearOfflineTracks() {
        viewModelScope.launch {
            offlineStore.clearAllTracks()
            offlineSongs = emptyList()
            _uiState.update { it.copy(savedOfflineCount = 0) }
            if (_uiState.value.source == PlayerSource.OFFLINE) {
                onOnlineClicked()
            }
            showToast("Đã xóa nhạc offline đã lưu")
        }
    }

    fun onChatClicked() {
        if (_uiState.value.isChatOpen) {
            closeChatInternal()
        } else {
            val banMins = chatClient.banRemainingMinutes()
            if (banMins > 0) {
                showToast("Bạn đang bị cấm vào phòng chat thêm $banMins phút")
                return
            }
            _uiState.update { it.copy(isChatOpen = true, isPlaylistOpen = false) }
            chatClient.connect()
        }
    }

    fun closeChat() {
        if (_uiState.value.isChatOpen) {
            closeChatInternal()
        }
    }

    private fun closeChatInternal() {
        cancelVoiceRecording()
        stopVoicePlayback()
        _uiState.update { it.copy(isChatOpen = false) }
        chatClient.disconnect()
    }

    fun onTogglePlaylistPopup() {
        _uiState.update { it.copy(isPlaylistOpen = !it.isPlaylistOpen) }
    }

    fun onClosePlaylistPopup() {
        if (_uiState.value.isPlaylistOpen) {
            _uiState.update { it.copy(isPlaylistOpen = false) }
        }
    }

    fun onSelectSong(index: Int) {
        loadSong(index, autoPlay = true)
        _uiState.update { it.copy(isPlaylistOpen = false) }
    }

    fun onTogglePlayPause() {
        if (_uiState.value.isPlaying) pauseSong() else playSong()
    }

    fun onPreviousClicked() {
        val list = _uiState.value.songs
        if (list.isEmpty()) return
        val prevIdx = if (_uiState.value.isShuffle) {
            getRandomIndex(list.size, _uiState.value.currentIndex)
        } else {
            (_uiState.value.currentIndex - 1 + list.size) % list.size
        }
        loadSong(prevIdx, autoPlay = true)
    }

    fun onNextClicked() {
        val list = _uiState.value.songs
        if (list.isEmpty()) return
        val nextIdx = if (_uiState.value.isShuffle) {
            getRandomIndex(list.size, _uiState.value.currentIndex)
        } else {
            (_uiState.value.currentIndex + 1) % list.size
        }
        loadSong(nextIdx, autoPlay = true)
    }

    fun onToggleShuffle() {
        _uiState.update { it.copy(isShuffle = !it.isShuffle) }
    }

    fun onCycleRepeatMode() {
        _uiState.update { state ->
            val next = when (state.repeatMode) {
                RepeatMode.OFF -> RepeatMode.ALL
                RepeatMode.ALL -> RepeatMode.ONE
                RepeatMode.ONE -> RepeatMode.OFF
            }
            state.copy(repeatMode = next)
        }
    }

    fun onSelectWaveTheme(theme: WaveTheme) {
        _uiState.update { it.copy(waveTheme = theme) }
    }

    fun onSeekRatio(ratio: Float) {
        val clamped = ratio.coerceIn(0f, 1f)
        val song = _uiState.value.currentSong ?: return
        if (song.isSoundCloud) {
            soundCloudBridge.seekToRatio(clamped)
            val estPos = (_uiState.value.totalDurationMs * clamped).toLong()
            _uiState.update { it.copy(progressRatio = clamped, currentPositionMs = estPos) }
        } else {
            offlineStore.seekToRatio(clamped)
        }
    }

    private fun enterOfflineMode(startIndex: Int, autoPlay: Boolean) {
        stopPlayback()
        if (_uiState.value.source == PlayerSource.ONLINE) {
            onlineIndex = _uiState.value.currentIndex
        }
        _uiState.update {
            it.copy(
                source = PlayerSource.OFFLINE,
                songs = offlineSongs,
                savedOfflineCount = offlineSongs.size,
            )
        }
        loadSong(startIndex.coerceIn(0, (offlineSongs.size - 1).coerceAtLeast(0)), autoPlay)
    }

    private fun loadSong(index: Int, autoPlay: Boolean) {
        val list = _uiState.value.songs
        if (list.isEmpty()) return
        val safeIdx = index.coerceIn(0, list.lastIndex)
        val song = list[safeIdx]

        _uiState.update {
            it.copy(
                currentIndex = safeIdx,
                currentTitle = song.title,
                currentArtist = song.artist,
                totalDurationMs = song.durationMs,
                totalTimeText = song.durationText,
                progressRatio = 0f,
                currentPositionMs = 0L,
            )
        }

        if (song.isSoundCloud) {
            offlineStore.stop()
            soundCloudBridge.skip(song.scIndex)
            if (autoPlay) {
                soundCloudBridge.play()
                _uiState.update { it.copy(isPlaying = true) }
            } else {
                soundCloudBridge.pause()
                _uiState.update { it.copy(isPlaying = false) }
            }
        } else {
            soundCloudBridge.pause()
            val path = song.localPath ?: return
            offlineStore.prepareAndPlay(path, autoPlay)
            _uiState.update { it.copy(isPlaying = autoPlay) }
        }
    }

    private fun playSong() {
        val song = _uiState.value.currentSong ?: return
        if (song.isSoundCloud) {
            soundCloudBridge.play()
        } else {
            offlineStore.play()
        }
        _uiState.update { it.copy(isPlaying = true) }
    }

    private fun pauseSong() {
        val song = _uiState.value.currentSong
        if (song?.isSoundCloud == true) {
            soundCloudBridge.pause()
        } else {
            offlineStore.pause()
        }
        _uiState.update { it.copy(isPlaying = false) }
    }

    private fun stopPlayback() {
        soundCloudBridge.pause()
        offlineStore.stop()
        _uiState.update { it.copy(isPlaying = false) }
    }

    private fun handleSongEnded() {
        val state = _uiState.value
        val list = state.songs
        if (list.isEmpty()) return
        when {
            state.repeatMode == RepeatMode.ONE -> {
                val song = state.currentSong ?: return
                if (song.isSoundCloud) {
                    soundCloudBridge.seekToRatio(0f)
                    soundCloudBridge.play()
                } else {
                    offlineStore.seekToRatio(0f)
                    offlineStore.play()
                }
            }
            state.isShuffle -> loadSong(getRandomIndex(list.size, state.currentIndex), autoPlay = true)
            state.currentIndex < list.lastIndex -> loadSong(state.currentIndex + 1, autoPlay = true)
            state.repeatMode == RepeatMode.ALL -> loadSong(0, autoPlay = true)
            else -> pauseSong()
        }
    }

    private fun getRandomIndex(size: Int, current: Int): Int {
        if (size <= 1) return current
        var next: Int
        do {
            next = Random.nextInt(size)
        } while (next == current)
        return next
    }

    // Chat actions
    fun onChatNicknameChanged(newNick: String) = chatClient.updateNickname(newNick)
    fun onSendChatText(text: String) = chatClient.sendTextMessage(text)
    fun onSwitchChatTab(chatId: String) = chatClient.switchChat(chatId)
    fun onOpenPrivateChat(peerId: String, peerName: String) = chatClient.openPrivateChat(peerId, peerName)
    fun onClosePrivateChat(peerId: String) = chatClient.closePrivateChat(peerId)
    fun onKickUser(peerId: String, peerName: String) = chatClient.kickUser(peerId, peerName)

    fun startVoiceRecording() {
        if (_uiState.value.isRecordingVoice) return
        if (chatClient.banRemainingMinutes() > 0) {
            showToast("Bạn đang bị cấm chat")
            return
        }
        stopVoicePlayback()
        if (_uiState.value.isPlaying) {
            musicHeldByVoice = true
            pauseSong()
        }
        val started = voiceHelper.startRecording(
            onTick = { sec -> _uiState.update { it.copy(recordingSeconds = sec) } },
            onMaxReached = {
                finishAndSendVoiceRecording()
                showToast("Đã đạt tối đa 60 giây")
            },
            onError = { err ->
                releaseMusicHold()
                _uiState.update { it.copy(isRecordingVoice = false, recordingSeconds = 0f) }
                showToast(err)
            },
        )
        if (started) {
            _uiState.update { it.copy(isRecordingVoice = true, recordingSeconds = 0f) }
        }
    }

    fun finishAndSendVoiceRecording() {
        if (!_uiState.value.isRecordingVoice) return
        _uiState.update { it.copy(isRecordingVoice = false, recordingSeconds = 0f) }
        val result = voiceHelper.finishRecording()
        releaseMusicHold()
        result.onSuccess { recorded ->
            chatClient.sendVoiceMessage(recorded)
        }.onFailure { err ->
            showToast(err.message ?: "Không gửi được tin nhắn thoại")
        }
    }

    fun cancelVoiceRecording() {
        if (!_uiState.value.isRecordingVoice) return
        _uiState.update { it.copy(isRecordingVoice = false, recordingSeconds = 0f) }
        voiceHelper.cancelRecording()
        releaseMusicHold()
    }

    fun togglePlayVoiceMessage(message: ChatMessage) {
        val voice = message.voiceNote ?: return
        if (_uiState.value.playingVoiceKey == message.key) {
            stopVoicePlayback()
            return
        }
        stopVoicePlayback()
        if (_uiState.value.isPlaying) {
            musicHeldByVoice = true
            pauseSong()
        }
        _uiState.update {
            it.copy(
                playingVoiceKey = message.key,
                voicePlayProgress = 0f,
                voicePlayCurrentSec = 0f,
            )
        }
        voiceHelper.playVoiceDataUri(
            dataUri = voice.dataUri,
            onProgress = { ratio, sec ->
                _uiState.update {
                    it.copy(voicePlayProgress = ratio, voicePlayCurrentSec = sec)
                }
            },
            onFinished = {
                _uiState.update {
                    it.copy(
                        playingVoiceKey = null,
                        voicePlayProgress = 0f,
                        voicePlayCurrentSec = 0f,
                    )
                }
                releaseMusicHold()
            },
            onError = { err ->
                _uiState.update {
                    it.copy(
                        playingVoiceKey = null,
                        voicePlayProgress = 0f,
                        voicePlayCurrentSec = 0f,
                    )
                }
                releaseMusicHold()
                showToast(err)
            },
        )
    }

    private fun stopVoicePlayback() {
        if (_uiState.value.playingVoiceKey != null) {
            voiceHelper.stopVoicePlayback(notify = false)
            _uiState.update {
                it.copy(
                    playingVoiceKey = null,
                    voicePlayProgress = 0f,
                    voicePlayCurrentSec = 0f,
                )
            }
            releaseMusicHold()
        }
    }

    private fun releaseMusicHold() {
        if (musicHeldByVoice) {
            musicHeldByVoice = false
            if (!_uiState.value.isPlaying) {
                playSong()
            }
        }
    }

    fun showToast(message: String) {
        toastJob?.cancel()
        _uiState.update { it.copy(toastMessage = message) }
        toastJob = viewModelScope.launch {
            delay(2800L)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        chatClient.disconnect()
        voiceHelper.cancelRecording()
        voiceHelper.stopVoicePlayback(notify = false)
        offlineStore.stop()
        soundCloudBridge.destroy()
    }
}
