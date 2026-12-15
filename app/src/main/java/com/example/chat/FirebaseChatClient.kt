package com.example.chat

import android.content.Context
import com.example.model.ChatMessage
import com.example.model.ChatStatus
import com.example.model.OnlineUser
import com.example.model.PrivateChatThread
import com.example.model.VoiceNote
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.TimeUnit
import kotlin.random.Random

data class ChatUiState(
    val status: ChatStatus = ChatStatus.CONNECTING,
    val myId: String = "",
    val myNick: String = "",
    val isAdmin: Boolean = false,
    val roomMessages: List<ChatMessage> = emptyList(),
    val onlineUsers: List<OnlineUser> = emptyList(),
    val privateThreads: List<PrivateChatThread> = emptyList(),
    val activeChatId: String = ROOM_CHAT_ID,
) {
    companion object {
        const val ROOM_CHAT_ID = "room"
    }
}

class FirebaseChatClient(
    context: Context,
    private val scope: CoroutineScope,
    private val onToast: (String) -> Unit,
    private val onKickedSelf: () -> Unit,
) {
    private val prefs = context.getSharedPreferences("chai65_chat", Context.MODE_PRIVATE)
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val sseClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()

    private val myId: String = prefs.getString("chat_id", null) ?: run {
        val generated = "${System.currentTimeMillis().toString(36)}${(100000..999999).random().toString(36)}"
        prefs.edit().putString("chat_id", generated).apply()
        generated
    }

    private var myNick: String = prefs.getString("chat_nick", null)
        ?: "Khách${Random.nextInt(100, 999)}"

    private var adminToken: String = prefs.getString("admin_token", "")?.takeIf {
        it.isNotBlank() && YahooEmoticons.sha256(it) == YahooEmoticons.ADMIN_CHECK
    } ?: ""

    private val _state = MutableStateFlow(
        ChatUiState(
            myId = myId,
            myNick = myNick,
            isAdmin = adminToken.isNotBlank(),
        )
    )
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    private val seenKeys = HashSet<String>()
    private val usersMap = LinkedHashMap<String, OnlineUser>()
    private val kickedUntilMap = HashMap<String, Long>()
    private val privateThreadsMap = LinkedHashMap<String, PrivateChatThread>()

    private var sseCall: okhttp3.Call? = null
    private var sseJob: Job? = null
    private var heartbeatJob: Job? = null
    private var openedAtMs: Long = 0L
    private var lastSendMs: Long = 0L
    private var isConnectedOpen = false

    fun banRemainingMinutes(): Int {
        val until = prefs.getLong("kick_until", 0L)
        val left = until - System.currentTimeMillis()
        return if (left > 0L) ((left + 59_999L) / 60_000L).toInt() else 0
    }

    fun connect() {
        if (isConnectedOpen) return
        val banMins = banRemainingMinutes()
        if (banMins > 0) {
            onToast("Bạn đang bị cấm vào phòng chat thêm $banMins phút")
            return
        }
        isConnectedOpen = true
        openedAtMs = System.currentTimeMillis()

        if (_state.value.roomMessages.isEmpty()) {
            appendRoomSystem("Chào mừng đến phòng chat chung! Mọi người trong phòng đều thấy tin nhắn của bạn.")
        }

        usersMap[myId] = OnlineUser(
            id = myId,
            name = myNick,
            lastSeenMs = System.currentTimeMillis(),
            isAdmin = adminToken.isNotBlank(),
            isMe = true,
        )
        publishUsers()

        startSseStream()
        sendStateEvent("join")

        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && isConnectedOpen) {
                delay(40_000L)
                sendStateEvent("presence")
                publishUsers()
            }
        }
    }

    fun disconnect() {
        if (!isConnectedOpen) return
        isConnectedOpen = false
        heartbeatJob?.cancel()
        heartbeatJob = null
        sendStateEvent("leave")
        sseCall?.cancel()
        sseCall = null
        sseJob?.cancel()
        sseJob = null
        _state.update { it.copy(status = ChatStatus.CONNECTING) }
    }

    fun updateNickname(rawNick: String) {
        val cleaned = rawNick.replace(Regex("\\s+"), " ").trim().take(16)
        if (cleaned.isEmpty()) return
        if (isNickTaken(cleaned)) {
            onToast("Tên \"$cleaned\" đã có người dùng, hãy chọn tên khác")
            return
        }
        myNick = cleaned
        prefs.edit().putString("chat_nick", cleaned).apply()
        usersMap[myId] = OnlineUser(
            id = myId,
            name = cleaned,
            lastSeenMs = System.currentTimeMillis(),
            isAdmin = adminToken.isNotBlank(),
            isMe = true,
        )
        _state.update { it.copy(myNick = cleaned) }
        publishUsers()
        if (isConnectedOpen) {
            sendStateEvent("presence")
        }
        onToast("Đã đổi tên hiển thị: $cleaned")
    }

    fun sendTextMessage(rawText: String) {
        val text = rawText.trim()
        if (text.isEmpty()) return
        if (text.startsWith("/") && handleCommand(text)) return
        if (banRemainingMinutes() > 0) {
            onToast("Bạn đang bị cấm chat")
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastSendMs < 1000L) {
            onToast("Gửi chậm một chút nhé!")
            return
        }
        lastSendMs = now

        val activeId = _state.value.activeChatId
        val payload = JSONObject().apply {
            val thread = privateThreadsMap[activeId]
            if (thread != null) {
                put("t", "pm")
                put("to", activeId)
                put("tn", thread.peerName)
            } else {
                put("t", "msg")
            }
            put("m", text.take(300))
        }
        postChatPayload(payload)
    }

    fun sendVoiceMessage(voice: VoiceAudioHelper.RecordedVoice) {
        if (banRemainingMinutes() > 0) {
            onToast("Bạn đang bị cấm chat")
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastSendMs < 1000L) {
            onToast("Gửi chậm một chút nhé!")
            return
        }
        lastSendMs = now

        val activeId = _state.value.activeChatId
        val payload = JSONObject().apply {
            val thread = privateThreadsMap[activeId]
            if (thread != null) {
                put("t", "pm")
                put("to", activeId)
                put("tn", thread.peerName)
            } else {
                put("t", "msg")
            }
            put("m", "")
            put("a", voice.dataUri)
            put("d", voice.durationSec.toDouble())
            put("w", voice.waveformDigits)
        }
        postChatPayload(payload)
    }

    fun openPrivateChat(peerId: String, peerName: String) {
        if (peerId == myId) return
        ensureThread(peerId, peerName)
        switchChat(peerId)
    }

    fun closePrivateChat(peerId: String) {
        privateThreadsMap.remove(peerId)
        val nextActive = if (_state.value.activeChatId == peerId) ChatUiState.ROOM_CHAT_ID else _state.value.activeChatId
        _state.update {
            it.copy(
                privateThreads = privateThreadsMap.values.toList(),
                activeChatId = nextActive,
            )
        }
    }

    fun switchChat(chatId: String) {
        val target = if (chatId != ChatUiState.ROOM_CHAT_ID && !privateThreadsMap.containsKey(chatId)) {
            ChatUiState.ROOM_CHAT_ID
        } else {
            chatId
        }
        privateThreadsMap[target]?.let { thread ->
            if (thread.unreadCount > 0) {
                privateThreadsMap[target] = thread.copy(unreadCount = 0)
            }
        }
        _state.update {
            it.copy(
                activeChatId = target,
                privateThreads = privateThreadsMap.values.toList(),
            )
        }
    }

    fun kickUser(targetId: String, targetName: String) {
        if (adminToken.isBlank()) return
        val payload = JSONObject().apply {
            put("t", "kick")
            put("tid", targetId)
            put("tn", targetName)
            put("k", adminToken)
        }
        postChatPayload(payload)
    }

    private fun handleCommand(text: String): Boolean {
        val parts = text.split(Regex("\\s+"))
        val cmd = parts.firstOrNull()?.lowercase() ?: return false
        val arg = text.drop(cmd.length).trim()
        when (cmd) {
            "/admin" -> {
                val tk = YahooEmoticons.sha256("chai65-admin|$arg")
                if (YahooEmoticons.sha256(tk) == YahooEmoticons.ADMIN_CHECK) {
                    adminToken = tk
                    prefs.edit().putString("admin_token", tk).apply()
                    _state.update { it.copy(isAdmin = true) }
                    appendSystemToActive("👑 Bạn đã là admin. Chạm vào tên người dùng để đuổi, hoặc gõ /kick tên. Gõ /unadmin để thoát.")
                    updateSelfAdminPresence()
                } else {
                    appendSystemToActive("Sai mật khẩu admin.")
                }
                return true
            }
            "/unadmin" -> {
                adminToken = ""
                prefs.edit().remove("admin_token").apply()
                _state.update { it.copy(isAdmin = false) }
                appendSystemToActive("Đã thoát quyền admin.")
                updateSelfAdminPresence()
                return true
            }
            "/kick" -> {
                if (adminToken.isBlank()) {
                    appendSystemToActive("Bạn không có quyền admin.")
                    return true
                }
                val q = arg.lowercase()
                val candidates = onlineListSnapshot().filter { !it.isMe }
                val target = candidates.find { it.name.lowercase() == q }
                    ?: candidates.find { q.isNotEmpty() && it.name.lowercase().startsWith(q) }
                if (target != null) {
                    kickUser(target.id, target.name)
                } else {
                    appendSystemToActive("Không tìm thấy người dùng: $arg")
                }
                return true
            }
        }
        return false
    }

    private fun updateSelfAdminPresence() {
        usersMap[myId] = OnlineUser(
            id = myId,
            name = myNick,
            lastSeenMs = System.currentTimeMillis(),
            isAdmin = adminToken.isNotBlank(),
            isMe = true,
        )
        publishUsers()
        if (isConnectedOpen) sendStateEvent("presence")
    }

    private fun startSseStream() {
        sseJob?.cancel()
        _state.update { it.copy(status = ChatStatus.CONNECTING) }
        val since = openedAtMs - CHAT_WINDOW_MS
        val url = "$CHAT_URL.json?orderBy=%22ts%22&startAt=$since"

        sseJob = scope.launch(Dispatchers.IO) {
            while (isActive && isConnectedOpen) {
                try {
                    val req = Request.Builder()
                        .url(url)
                        .header("Accept", "text/event-stream")
                        .build()
                    val call = sseClient.newCall(req)
                    sseCall = call
                    call.execute().use { resp ->
                        if (!resp.isSuccessful) {
                            withContext(Dispatchers.Main) {
                                _state.update { it.copy(status = ChatStatus.ERROR) }
                            }
                            delay(3000L)
                            return@use
                        }
                        withContext(Dispatchers.Main) {
                            _state.update { it.copy(status = ChatStatus.CONNECTED) }
                        }
                        val body = resp.body ?: return@use
                        val reader = BufferedReader(InputStreamReader(body.byteStream()))
                        var currentEvent = ""
                        val dataBuilder = StringBuilder()

                        while (isActive && isConnectedOpen) {
                            val line = reader.readLine() ?: break
                            when {
                                line.startsWith("event:") -> {
                                    currentEvent = line.removePrefix("event:").trim()
                                }
                                line.startsWith("data:") -> {
                                    if (dataBuilder.isNotEmpty()) dataBuilder.append('\n')
                                    dataBuilder.append(line.removePrefix("data:").trimStart())
                                }
                                line.isEmpty() -> {
                                    if (dataBuilder.isNotEmpty()) {
                                        val eventName = currentEvent
                                        val payloadStr = dataBuilder.toString()
                                        dataBuilder.setLength(0)
                                        currentEvent = ""
                                        if (eventName == "put" || eventName == "patch") {
                                            withContext(Dispatchers.Main) {
                                                processFirebaseSseData(payloadStr)
                                            }
                                        } else if (eventName == "cancel") {
                                            withContext(Dispatchers.Main) {
                                                _state.update { it.copy(status = ChatStatus.ERROR) }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                    if (isConnectedOpen) {
                        withContext(Dispatchers.Main) {
                            _state.update { it.copy(status = ChatStatus.ERROR) }
                        }
                        delay(3000L)
                    }
                }
            }
        }
    }

    private fun processFirebaseSseData(jsonText: String) {
        val ev = try {
            JSONObject(jsonText)
        } catch (_: Exception) {
            return
        }
        val path = ev.optString("path", "")
        if (path.isEmpty()) return

        val items = mutableListOf<Pair<String, JSONObject>>()
        if (path == "/") {
            val dataObj = ev.optJSONObject("data")
            if (dataObj != null) {
                val keys = dataObj.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val item = dataObj.optJSONObject(key)
                    if (item != null) items.add(key to item)
                }
            }
        } else {
            val key = path.trim('/')
            if (!key.contains('/')) {
                val item = ev.optJSONObject("data")
                if (item != null) items.add(key to item)
            }
        }

        items
            .filter { (_, obj) -> obj.has("ts") && obj.optLong("ts", 0L) > 0L }
            .sortedBy { (_, obj) -> obj.optLong("ts", 0L) }
            .forEach { (key, obj) ->
                handleChatPayload(key, obj)
            }
    }

    private fun handleChatPayload(key: String, p: JSONObject) {
        val tMs = p.optLong("ts", System.currentTimeMillis())
        val live = tMs >= openedAtMs - 3000L
        val type = p.optString("t", "")
        val uid = p.optString("id", "").take(40)
        val uname = p.optString("u", "").take(16)
        if (uid.isEmpty() || uname.isEmpty()) return

        if (type == "kick") {
            handleKickEvent(p, tMs, live)
            return
        }
        if ((kickedUntilMap[uid] ?: 0L) > tMs) return

        val isAdminSender = p.optInt("ad", 0) == 1 || p.optBoolean("ad", false)

        when (type) {
            "pm" -> {
                if (!seenKeys.add(key)) return
                val to = p.optString("to", "").take(40)
                if (uid != myId && to != myId) return
                val rawMsg = p.optString("m", "").take(300)
                val voice = parseVoice(p)
                if (rawMsg.isBlank() && voice == null) return

                usersMap[uid] = OnlineUser(uid, uname, tMs, isAdminSender, uid == myId)
                val mine = uid == myId
                val peerId = if (mine) to else uid
                if (peerId.isEmpty() || peerId == myId) return
                val peerName = if (mine) p.optString("tn", "?").take(16) else uname
                val thread = ensureThread(peerId, peerName)
                val chatMsg = ChatMessage(
                    key = key,
                    senderId = uid,
                    senderName = uname,
                    text = rawMsg,
                    timestampMs = tMs,
                    isAdmin = isAdminSender,
                    isMine = mine,
                    voiceNote = voice,
                )
                val unread = if (!mine && live && _state.value.activeChatId != peerId) {
                    onToast("💬 $uname: ${if (voice != null) "🎤 Tin nhắn thoại" else rawMsg.take(40)}")
                    thread.unreadCount + 1
                } else {
                    thread.unreadCount
                }
                privateThreadsMap[peerId] = thread.copy(
                    peerName = peerName,
                    messages = (thread.messages + chatMsg).takeLast(200),
                    unreadCount = unread,
                )
                _state.update { it.copy(privateThreads = privateThreadsMap.values.toList()) }
                publishUsers()
            }
            "msg" -> {
                if (!seenKeys.add(key)) return
                val rawMsg = p.optString("m", "").take(300)
                val voice = parseVoice(p)
                if (rawMsg.isBlank() && voice == null) return
                usersMap[uid] = OnlineUser(uid, uname, tMs, isAdminSender, uid == myId)
                val chatMsg = ChatMessage(
                    key = key,
                    senderId = uid,
                    senderName = uname,
                    text = rawMsg,
                    timestampMs = tMs,
                    isAdmin = isAdminSender,
                    isMine = uid == myId,
                    voiceNote = voice,
                )
                _state.update { state ->
                    state.copy(roomMessages = (state.roomMessages + chatMsg).takeLast(200))
                }
                publishUsers()
            }
            "presence", "join" -> {
                val prev = usersMap[uid]
                val isNew = prev == null || prev.lastSeenMs < System.currentTimeMillis() - 100_000L
                usersMap[uid] = OnlineUser(uid, uname, tMs, isAdminSender, uid == myId)
                if (type == "join" && live && uid != myId && isNew) {
                    appendRoomSystem("$uname vào phòng")
                }
                publishUsers()
            }
            "leave" -> {
                usersMap.remove(uid)
                if (live && uid != myId) {
                    appendRoomSystem("$uname đã rời phòng")
                }
                publishUsers()
            }
        }
    }

    private fun handleKickEvent(p: JSONObject, tMs: Long, live: Boolean) {
        val k = p.optString("k", "")
        if (YahooEmoticons.sha256(k) != YahooEmoticons.ADMIN_CHECK) return
        val tid = p.optString("tid", "").take(40)
        val tn = p.optString("tn", "?").take(16)
        if (tid.isEmpty()) return

        kickedUntilMap[tid] = tMs + BAN_MS
        usersMap.remove(tid)
        if (live) appendRoomSystem("$tn đã bị admin đuổi khỏi phòng")
        if (tid == myId && live) {
            prefs.edit().putLong("kick_until", tMs + BAN_MS).apply()
            disconnect()
            onToast("Bạn đã bị admin đuổi khỏi phòng chat")
            onKickedSelf()
        }
        publishUsers()
    }

    private fun parseVoice(p: JSONObject): VoiceNote? {
        val a = p.optString("a", "")
        if (a.isEmpty() || a.length > 800_000) return null
        val prefix = a.take(100)
        if (!Regex("^data:audio/[\\w.+-]+(;[\\w=.,+-]+)*;base64,").containsMatchIn(prefix)) return null
        val dur = p.optDouble("d", 0.0).toFloat().coerceIn(0f, 120f)
        val wave = p.optString("w", "").replace(Regex("[^1-9]"), "").take(28)
        return VoiceNote(dataUri = a, durationSec = dur, waveformDigits = wave)
    }

    private fun ensureThread(peerId: String, peerName: String): PrivateChatThread {
        return privateThreadsMap[peerId] ?: PrivateChatThread(
            peerId = peerId,
            peerName = peerName,
            messages = listOf(
                ChatMessage(
                    key = "sys_pm_${peerId}_${System.currentTimeMillis()}",
                    senderId = "sys",
                    senderName = "",
                    text = "Chat riêng với $peerName (người khác trong phòng không thấy cuộc trò chuyện này).",
                    timestampMs = System.currentTimeMillis(),
                    isSystem = true,
                )
            ),
        ).also {
            privateThreadsMap[peerId] = it
            _state.update { s -> s.copy(privateThreads = privateThreadsMap.values.toList()) }
        }
    }

    private fun appendRoomSystem(text: String) {
        val msg = ChatMessage(
            key = "sys_${System.currentTimeMillis()}_${Random.nextInt(1000)}",
            senderId = "sys",
            senderName = "",
            text = text,
            timestampMs = System.currentTimeMillis(),
            isSystem = true,
        )
        _state.update { it.copy(roomMessages = (it.roomMessages + msg).takeLast(200)) }
    }

    private fun appendSystemToActive(text: String) {
        val activeId = _state.value.activeChatId
        val thread = privateThreadsMap[activeId]
        if (thread != null) {
            val msg = ChatMessage(
                key = "sys_${System.currentTimeMillis()}_${Random.nextInt(1000)}",
                senderId = "sys",
                senderName = "",
                text = text,
                timestampMs = System.currentTimeMillis(),
                isSystem = true,
            )
            privateThreadsMap[activeId] = thread.copy(messages = (thread.messages + msg).takeLast(200))
            _state.update { it.copy(privateThreads = privateThreadsMap.values.toList()) }
        } else {
            appendRoomSystem(text)
        }
    }

    private fun sendStateEvent(eventType: String) {
        val payload = JSONObject().apply {
            put("t", eventType)
        }
        val url = "$CHAT_URL/s_$myId.json"
        sendJsonRequest("PUT", url, payload, reportError = eventType == "join")
    }

    private fun postChatPayload(payload: JSONObject) {
        val url = "$CHAT_URL.json"
        sendJsonRequest("POST", url, payload, reportError = true)
    }

    private fun sendJsonRequest(method: String, url: String, payload: JSONObject, reportError: Boolean) {
        payload.put("id", myId)
        payload.put("u", myNick)
        if (adminToken.isNotBlank()) payload.put("ad", 1)
        payload.put("ts", JSONObject().put(".sv", "timestamp"))

        scope.launch(Dispatchers.IO) {
            try {
                val body = payload.toString().toRequestBody(jsonMediaType)
                val req = Request.Builder()
                    .url(url)
                    .method(method, body)
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful && reportError) {
                        withContext(Dispatchers.Main) {
                            _state.update { it.copy(status = ChatStatus.ERROR) }
                            val msg = when (resp.code) {
                                401 -> "Firebase từ chối (401): kiểm tra Rules"
                                404 -> "Sai URL database (404)"
                                else -> "Lỗi Firebase HTTP ${resp.code}"
                            }
                            onToast(msg)
                        }
                    }
                }
            } catch (_: Exception) {
                if (reportError) {
                    withContext(Dispatchers.Main) {
                        _state.update { it.copy(status = ChatStatus.ERROR) }
                        onToast("Không kết nối được tới Firebase: kiểm tra kết nối mạng")
                    }
                }
            }
        }
    }

    private fun onlineListSnapshot(): List<OnlineUser> {
        val cutoff = System.currentTimeMillis() - 100_000L
        return usersMap.values
            .filter { it.lastSeenMs > cutoff || it.isMe }
            .sortedWith(compareByDescending<OnlineUser> { it.isMe }.thenBy { it.name.lowercase() })
    }

    private fun isNickTaken(name: String): Boolean {
        val q = name.lowercase()
        return onlineListSnapshot().any { !it.isMe && it.name.lowercase() == q }
    }

    private fun resolveDupNick() {
        val q = myNick.lowercase()
        val hasConflict = onlineListSnapshot().any { !it.isMe && it.name.lowercase() == q && it.id < myId }
        if (!hasConflict) return
        var candidate: String
        do {
            candidate = myNick.take(12) + Random.nextInt(100, 999)
        } while (isNickTaken(candidate))
        myNick = candidate
        prefs.edit().putString("chat_nick", candidate).apply()
        usersMap[myId] = OnlineUser(myId, candidate, System.currentTimeMillis(), adminToken.isNotBlank(), true)
        _state.update { it.copy(myNick = candidate) }
        if (isConnectedOpen) sendStateEvent("presence")
        onToast("Tên đã có người dùng, bạn được đổi thành \"$candidate\"")
    }

    private fun publishUsers() {
        if (isConnectedOpen) resolveDupNick()
        val list = onlineListSnapshot()
        list.forEach { user ->
            privateThreadsMap[user.id]?.let { thread ->
                if (thread.peerName != user.name) {
                    privateThreadsMap[user.id] = thread.copy(peerName = user.name)
                }
            }
        }
        _state.update {
            it.copy(
                onlineUsers = list,
                privateThreads = privateThreadsMap.values.toList(),
            )
        }
    }

    companion object {
        private const val FIREBASE_DB_URL = "https://chai65chatnew-default-rtdb.asia-southeast1.firebasedatabase.app"
        private const val CHAT_URL = "$FIREBASE_DB_URL/chat"
        private const val CHAT_WINDOW_MS = 20L * 60L * 1000L
        private const val BAN_MS = 10L * 60L * 1000L
    }
}
